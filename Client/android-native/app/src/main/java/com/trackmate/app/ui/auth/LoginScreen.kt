package com.trackmate.app.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.ui.components.TmSnackbarHost
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSize
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme

/**
 * Google-only sign-in: brand hero (pulsing pin, name, tagline) over a bottom card with the Google
 * button and a privacy note. Errors surface in a snackbar.
 */
@Composable
fun LoginScreen(
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = TrackMateTheme.colors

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

    // 700ms fade + slight upward slide entrance (6% of the content's own height).
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(700)) }
    var columnHeightPx by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { TmSnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0),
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
                    .weight(1f)
                    .statusBarsPadding(),
                contentAlignment = BiasAlignment(0f, -0.3f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RadarPin()
                    Spacer(Modifier.height(TmSpacing.xl))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(TmSpacing.sm))
                    Text(
                        text = stringResource(R.string.login_tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = TmSpacing.xxl),
                    )
                }
            }
            Surface(
                color = colors.surface,
                shape = TmShapes.sheetTop,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, TmShapes.sheetTop, ambientColor = colors.shadow, spotColor = colors.shadow),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(TmSpacing.xl),
                ) {
                    Text(
                        text = stringResource(R.string.login_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(TmSpacing.xs))
                    Text(
                        text = stringResource(R.string.login_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(TmSpacing.xl))
                    GoogleSignInButton(
                        isLoading = uiState.isLoading,
                        onClick = { launcher.launch(viewModel.googleSignInHelper.signInIntent()) },
                    )
                    Spacer(Modifier.height(TmSpacing.lg))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(TmSpacing.xs + 2.dp))
                        Text(
                            text = stringResource(R.string.login_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
            }
        }
    }
}

/** Brand pin on a gradient tile with 3 staggered pulsing rings (one 2800ms cycle). */
@Composable
private fun RadarPin() {
    val cycle by rememberInfiniteCycle()
    val colors = TrackMateTheme.colors
    Box(modifier = Modifier.size(140.dp), contentAlignment = Alignment.Center) {
        repeat(3) { index ->
            val t = (cycle + index / 3f) % 1f
            val eased = LinearOutSlowInEasing.transform(t)
            val scale = 0.55f + eased * (1.7f - 0.55f)
            val alpha = ((1f - eased) * 0.55f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .border(1.5.dp, colors.primary, CircleShape),
            )
        }
        val tile = MaterialTheme.shapes.extraLarge
        Box(
            modifier = Modifier
                .size(76.dp)
                .shadow(16.dp, tile, ambientColor = colors.primary.copy(alpha = 0.4f), spotColor = colors.primary.copy(alpha = 0.4f))
                .clip(tile)
                .background(colors.primaryGradient),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(40.dp))
        }
    }
}

@Composable
private fun rememberInfiniteCycle(): State<Float> =
    rememberInfiniteTransition(label = "radarPulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "radarPulse",
    )

/**
 * Google-branded sign-in button: light theme = white with grey outline, dark theme = Google's
 * dark variant (#131314 fill, #8E918F outline, #E3E3E3 text). Brand colors are Google's, so
 * they stay literal rather than coming from TrackMate's tokens.
 */
@Composable
private fun GoogleSignInButton(isLoading: Boolean, onClick: () -> Unit) {
    val dark = TrackMateTheme.colors.isDark
    val fill = if (dark) Color(0xFF131314) else Color.White
    val outline = if (dark) Color(0xFF8E918F) else Color(0xFF747775)
    val ink = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val shape = MaterialTheme.shapes.medium
    val signingIn = stringResource(R.string.login_cd_signing_in)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TmSize.button)
            .clip(shape)
            .background(fill)
            .border(TmSize.hairline, outline, shape)
            .clickable(enabled = !isLoading, role = Role.Button, onClick = onClick)
            .then(if (isLoading) Modifier.semantics { contentDescription = signingIn } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ink, strokeWidth = 2.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoogleLogo(punch = fill)
                Spacer(Modifier.width(TmSpacing.md))
                Text(
                    text = stringResource(R.string.login_continue_google),
                    style = MaterialTheme.typography.labelLarge,
                    color = ink,
                )
            }
        }
    }
}

/** Simplified 4-color "G" mark: a pie with the center punched out in the button's fill. */
@Composable
private fun GoogleLogo(punch: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val radius = size.width / 2
        val rect = Rect(Offset.Zero, size)
        drawArc(Color(0xFF4285F4), -90f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFFEA4335), 180f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFFFBBC05), 90f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawArc(Color(0xFF34A853), 0f, 90f, useCenter = true, topLeft = rect.topLeft, size = rect.size)
        drawCircle(punch, radius = radius * 0.6f, center = center)
    }
}
