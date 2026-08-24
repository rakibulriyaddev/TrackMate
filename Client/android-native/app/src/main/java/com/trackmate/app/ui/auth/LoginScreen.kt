package com.trackmate.app.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

// ─────────────────────────────────────────────
//  Design tokens — mirrors login_screen.dart's literal Color(...) values
// ─────────────────────────────────────────────
private val Background = Color(0xFFF7F8FC)
private val Ink = Color(0xFF0A1628)
private val RingColor = Color(0xFF2C4A8F)
private val SubtitleGray = Color(0xFF9E9E9E)
private val ButtonBorderGray = Color(0xFFE0E0E0)
private val DragHandleGray = Color(0xFFE0E0E0)

@Composable
fun LoginScreen(
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val idToken = viewModel.googleSignInHelper.extractIdToken(result.data)
        if (idToken != null) {
            viewModel.signIn(idToken)
        } else {
            viewModel.signInCancelledOrFailed()
        }
    }

    LaunchedEffect(uiState.signedIn) {
        if (uiState.signedIn) onSignedIn()
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // 700ms fade+slide entrance — mirrors login_screen.dart's `_animController`.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(700)) }

    // Mirrors Dart's `Offset(0, 0.06)` slide, a fraction of the sliding widget's own rendered
    // height — captured via onGloballyPositioned rather than a fixed pixel offset, so it scales
    // consistently across screen sizes/densities the way Flutter's fractional translate does.
    var columnHeightPx by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onGloballyPositioned { columnHeightPx = it.size.height }
                .graphicsLayer {
                    alpha = entrance.value
                    translationY = columnHeightPx * 0.06f * (1f - entrance.value)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = androidx.compose.ui.BiasAlignment(0f, -0.5f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "TrackMate",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp,
                        color = Ink,
                    )
                    Box(modifier = Modifier.padding(top = 40.dp)) {
                        RadarPin()
                    }
                }
            }
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        // Navy-tinted shadow cast upward — mirrors Dart's
                        // `BoxShadow(color: Color(0xFF0A1628).withValues(alpha: 0.08))` rather
                        // than the platform-default black-based elevation shadow.
                        ambientColor = Ink.copy(alpha = 0.08f),
                        spotColor = Ink.copy(alpha = 0.08f),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(DragHandleGray),
                    )
                    Box(modifier = Modifier.padding(top = 18.dp)) {
                        Text(
                            text = "Sign in to your account",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.1.sp,
                            color = SubtitleGray,
                        )
                    }
                    Box(modifier = Modifier.padding(top = 18.dp)) {
                        GoogleSignInButton(
                            isLoading = uiState.isLoading,
                            onClick = { launcher.launch(viewModel.googleSignInHelper.signInIntent()) },
                        )
                    }
                }
            }
        }
    }
}

/** Mirrors `login_screen.dart`'s `_buildRadarPin`/`_buildRing` — a location-pin icon with 3
 * staggered pulsing rings, driven by one continuously repeating 2800ms cycle. */
@Composable
private fun RadarPin() {
    val cycle by rememberInfiniteCycle()
    Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        repeat(3) { index ->
            val t = (cycle + index / 3f) % 1f
            val eased = LinearOutSlowInEasing.transform(t) // mirrors Dart's Curves.easeOut
            val scale = 0.55f + eased * (1.7f - 0.55f)
            val alpha = ((1f - eased) * 0.55f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .border(1.5.dp, RingColor, CircleShape),
            )
        }
        Icon(
            Icons.Filled.LocationOn,
            contentDescription = null,
            tint = Ink,
            modifier = Modifier.size(54.dp),
        )
    }
}

@Composable
private fun rememberInfiniteCycle(): androidx.compose.runtime.State<Float> {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "radarPulse")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "radarPulse",
    )
}

/** Mirrors `google_sign_in_button.dart`: a white outlined button with a 4-color pie "G" mark. */
@Composable
private fun GoogleSignInButton(isLoading: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isLoading) Color.White.copy(alpha = 0.6f) else Color.White)
            .border(1.dp, ButtonBorderGray, RoundedCornerShape(14.dp))
            .then(if (isLoading) Modifier else Modifier.clickable(onClick = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Ink, strokeWidth = 2.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoogleLogo()
                Box(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = "Continue with Google",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        color = Ink,
                    )
                }
            }
        }
    }
}

/** Mirrors `_GoogleLogoPainter`: a 4-color pie (blue/red/yellow/green) with a white center circle
 * punched out — not a literal "G" glyph, a simplified pie-chart approximation of one. */
@Composable
private fun GoogleLogo() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val radius = size.width / 2
        val rect = androidx.compose.ui.geometry.Rect(Offset.Zero, size)
        drawArc(Color(0xFF4285F4), -90f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFFEA4335), 180f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFFFBBC05), 90f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFF34A853), 0f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawCircle(Color.White, radius = radius * 0.6f, center = center)
    }
}
