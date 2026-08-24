package com.trackmate.app.ui.splash

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────
//  Design tokens — mirrors splash_screen.dart's literal Color(...) values
// ─────────────────────────────────────────────
private object SplashColors {
    val bgTop = Color(0xFF0A1628)
    val bgMid = Color(0xFF0D2137)
    val accent = Color(0xFF00C2FF)
    val accent2 = Color(0xFF0077FF)
    val errorBanner = Color(0xFFB71C1C)
}

/** Single-overshoot approximation of Dart's `Curves.elasticOut` within a fixed 900ms tween. */
private val LogoBounceEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/**
 * Mirrors the Dart client's `SplashScreen` (splash_screen.dart): a full-screen branded, blocking
 * gate that requests the native location permission/service prompts (via [SplashViewModel]'s
 * location gate) before ever handing off to Login/Home. The permission-request flow itself has
 * to live here rather than in the ViewModel since `ActivityResultContracts` launchers require a
 * Compose host; the ViewModel just exposes [SplashViewModel.waitingForLocation]/[SplashViewModel.fetchState]
 * and re-derives availability via [SplashViewModel.onLocationPermissionResult] after each result.
 *
 * The visual chrome (gradient background, pulsing ripple logo, title/subtitle/tagline entrance,
 * dot indicator, version label, error/retry banner) ports splash_screen.dart's 5-AnimationController
 * sequence onto Compose's `Animatable`/`rememberInfiniteTransition` — see the animation block below
 * for how each Dart controller maps over.
 */
@Composable
fun SplashScreen(
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val waitingForLocation by viewModel.waitingForLocation.collectAsState()
    val fetchState by viewModel.fetchState.collectAsState()
    val context = LocalContext.current

    var showSettingsExplainer by remember { mutableStateOf(false) }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.onLocationPermissionResult() }

    val appSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.onLocationPermissionResult() }

    // Two-step location permission request — mirrors the Dart client's `attemptEnableLocation`
    // (location_status_service.dart): foreground (fine/coarse) first, then — only once that's
    // granted, and only on API 29+ where it's a separate grant — background location.
    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && !ActivityCompat.shouldShowRequestPermissionRationale(
                context as android.app.Activity,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
            )
        ) {
            // "Allow all the time" declined without a further rationale prompt available —
            // Android only shows that inline dialog once, so mirror Dart's deniedForever path:
            // explain, then hand off to Settings.
            showSettingsExplainer = true
        }
        viewModel.onLocationPermissionResult()
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val foregroundGranted = results.values.any { it }
        if (foregroundGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else if (!foregroundGranted) {
            showSettingsExplainer = true
            viewModel.onLocationPermissionResult()
        } else {
            viewModel.onLocationPermissionResult()
        }
    }

    // Fires once each time the gate opens (mirrors Dart's `attemptEnableLocation(context)` call
    // at the top of `_waitForLocationReady`), then relies on the launcher callbacks above +
    // `onLocationPermissionResult` to unblock `SplashViewModel`'s `available.first { it }` await.
    LaunchedEffect(waitingForLocation) {
        if (waitingForLocation) {
            foregroundPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
    }

    if (showSettingsExplainer) {
        AlertDialog(
            onDismissRequest = { /* not dismissible — Settings is the only way forward here */ },
            title = { Text("Allow location all the time") },
            text = {
                Text(
                    "TrackMate shares your location with the group even when the app is " +
                        "closed. On the next screen, set Location permission to " +
                        "\"Allow all the time\".",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSettingsExplainer = false
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    appSettingsLauncher.launch(intent)
                }) {
                    Text("Open Settings")
                }
            },
        )
    }

    // ── Entrance sequence — mirrors Dart's `_startSequence`: staged delays before each
    // animation controller starts (logo -> ripple -> text), rather than everything firing at once.
    var logoStarted by remember { mutableStateOf(false) }
    var rippleStarted by remember { mutableStateOf(false) }
    var textStarted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(200)
        logoStarted = true
        delay(500)
        rippleStarted = true
        delay(300)
        textStarted = true
    }

    // Scale and alpha are separate drivers (mirrors Dart's `_logoScaleAnimation` /
    // `_logoOpacityAnimation`, two curves on one 900ms controller): scale overshoots past 100%
    // like `Curves.elasticOut` before settling, while alpha reaches full well before the bounce
    // finishes (Dart's `Interval(0.0, 0.5, curve: easeIn)`, i.e. ~450ms of the 900ms).
    val logoScale = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    LaunchedEffect(logoStarted) {
        if (logoStarted) {
            launch { logoScale.animateTo(1f, tween(900, easing = LogoBounceEasing)) }
            launch { logoAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        }
    }
    val textProgress = remember { Animatable(0f) }
    LaunchedEffect(textStarted) {
        if (textStarted) textProgress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }

    // Title/subtitle/tagline cascade in staggered, not simultaneously — mirrors Dart's three
    // different `Interval`s on the shared 800ms `_textController` (title 0.0-0.7, subtitle
    // 0.2-0.9, tagline 0.5-1.0): each starts later and subtitle/tagline are still animating in
    // after title has settled.
    val titleProgress = remember { Animatable(0f) }
    val subtitleProgress = remember { Animatable(0f) }
    val taglineProgress = remember { Animatable(0f) }
    LaunchedEffect(textStarted) {
        if (textStarted) {
            launch { titleProgress.animateTo(1f, tween(560, easing = FastOutSlowInEasing)) }
            launch {
                delay(160)
                subtitleProgress.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
            }
            launch {
                delay(400)
                taglineProgress.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
            }
        }
    }

    // Continuous pulse (pin icon breathing) — mirrors `_pulseController` (1500ms yoyo).
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    // Ripple cycle — mirrors `_rippleController` (2400ms repeating, non-reversing); the three
    // rings each derive their own progress from this shared cycle via the same Interval math
    // Dart applies (`_ripple1/2/3Animation`), rather than three independent controllers.
    val rippleCycle by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "rippleCycle",
    )
    fun intervalProgress(start: Float, end: Float): Float =
        ((rippleCycle - start) / (end - start)).coerceIn(0f, 1f)

    var showErrorBanner by remember { mutableStateOf(false) }
    LaunchedEffect(fetchState) {
        if (fetchState == FetchState.ERROR) {
            showErrorBanner = true
            delay(3000)
            showErrorBanner = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(SplashColors.bgTop, SplashColors.bgMid, SplashColors.bgTop))),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacing = 36.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(SplashColors.accent.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += spacing
            }
            var y = 0f
            while (y < size.height) {
                drawLine(SplashColors.accent.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += spacing
            }
            var i = -size.height
            while (i < size.width + size.height) {
                drawLine(
                    SplashColors.accent.copy(alpha = 0.025f),
                    Offset(i, 0f),
                    Offset(i + size.height, size.height),
                    strokeWidth = 1f,
                )
                i += 80.dp.toPx()
            }
            var dx = spacing / 2
            while (dx < size.width) {
                var dy = spacing / 2
                while (dy < size.height) {
                    drawCircle(SplashColors.accent.copy(alpha = 0.15f), radius = 1.2.dp.toPx(), center = Offset(dx, dy))
                    dy += spacing
                }
                dx += spacing
            }
        }

        // Glowing orb behind the logo.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(260.dp)
                .background(
                    Brush.radialGradient(
                        listOf(SplashColors.accent.copy(alpha = 0.12f * logoScale.value), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                if (rippleStarted) {
                    RippleRing(progress = intervalProgress(0f, 0.8f), maxRadius = 90.dp)
                    RippleRing(progress = intervalProgress(0.25f, 1f), maxRadius = 90.dp)
                    RippleRing(progress = intervalProgress(0.5f, 1f), maxRadius = 90.dp)
                }

                // Tight glow ring immediately around the icon — distinct from the larger, fainter
                // 260dp ambient orb behind the whole logo; mirrors Dart's `BoxShadow(blurRadius:
                // 28, spreadRadius: 4)` on the icon circle itself.
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .graphicsLayer { alpha = logoScale.value }
                        .background(
                            Brush.radialGradient(listOf(SplashColors.accent.copy(alpha = 0.5f), Color.Transparent)),
                            CircleShape,
                        ),
                )

                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .graphicsLayer {
                            val scale = logoScale.value * pulse
                            scaleX = scale
                            scaleY = scale
                            alpha = logoAlpha.value
                        }
                        .background(Brush.linearGradient(listOf(SplashColors.accent, SplashColors.accent2)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp),
                    )
                }
            }

            Box(modifier = Modifier.padding(top = 36.dp)) {
                Text(
                    text = "TrackMate",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = Color.White,
                    modifier = Modifier
                        .offset(y = 24.dp * (1f - titleProgress.value))
                        .graphicsLayer {
                            alpha = titleProgress.value.coerceIn(0f, 1f)
                            // SrcAtop below needs an isolated layer to blend against only this
                            // element's own drawn pixels — without forcing it, Compose skips
                            // creating one whenever alpha == 1f, and the blend paints a solid
                            // rect against the shared canvas instead of just the glyph shapes.
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        }
                        .drawWithCache {
                            // Explicit horizontal start/end — mirrors Dart's `ShaderMask`
                            // `LinearGradient` with default `centerLeft`->`centerRight` alignment;
                            // an unspecified `Brush.linearGradient` defaults to a diagonal instead.
                            val brush = Brush.linearGradient(
                                colors = listOf(Color.White, SplashColors.accent),
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(brush, blendMode = BlendMode.SrcAtop)
                            }
                        },
                )
            }

            Box(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "Live Location Sharing",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.5.sp,
                    color = SplashColors.accent.copy(alpha = 0.85f),
                    modifier = Modifier
                        .offset(y = 20.dp * (1f - subtitleProgress.value))
                        .graphicsLayer { alpha = subtitleProgress.value.coerceIn(0f, 1f) },
                )
            }

            Box(modifier = Modifier.padding(top = 20.dp)) {
                Text(
                    text = "Stay close to the ones you love",
                    fontSize = 13.sp,
                    letterSpacing = 0.3.sp,
                    color = Color.White.copy(alpha = 0.38f),
                    modifier = Modifier.graphicsLayer { alpha = taglineProgress.value.coerceIn(0f, 1f) },
                )
            }
        }

        Text(
            text = viewModel.versionLabel,
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
            color = Color.White.copy(alpha = 0.28f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 90.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SplashStatusArea(
                fetchState = fetchState,
                waitingForLocation = waitingForLocation,
                showErrorBanner = showErrorBanner,
                onRetry = viewModel::retry,
                onOpenLocationSettings = {
                    locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                },
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 52.dp)
                .graphicsLayer { alpha = textProgress.value.coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(3) { index ->
                val active = index == 1
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = if (active) 24.dp else 6.dp, height = 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (active) SplashColors.accent.copy(alpha = 0.5f * pulse) else Color.White.copy(alpha = 0.18f)),
                )
            }
        }
    }
}

@Composable
private fun RippleRing(progress: Float, maxRadius: androidx.compose.ui.unit.Dp) {
    if (progress <= 0f) return
    Box(
        modifier = Modifier
            .size(maxRadius * 2 * progress)
            .clip(CircleShape)
            .then(
                Modifier.drawWithCache {
                    onDrawWithContent {
                        drawCircle(
                            color = SplashColors.accent.copy(alpha = (1f - progress) * 0.5f),
                            radius = size.minDimension / 2 - 0.75.dp.toPx(),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                },
            ),
    )
}

/** Startup fetch status only — mirrors Dart's `_buildStatusArea`. */
@Composable
private fun SplashStatusArea(
    fetchState: FetchState,
    waitingForLocation: Boolean,
    showErrorBanner: Boolean,
    onRetry: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    if (fetchState == FetchState.SUCCESS && waitingForLocation) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SplashColors.accent, strokeWidth = 2.dp)
            Text(
                text = "Allow location \"all the time\" to continue",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 10.dp),
            )
            TextButton(onClick = onOpenLocationSettings) {
                Text("Location settings", color = SplashColors.accent)
            }
        }
        return
    }
    when (fetchState) {
        FetchState.WAITING -> CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SplashColors.accent, strokeWidth = 2.dp)
        FetchState.ERROR -> ErrorStatusBanner(showBanner = showErrorBanner, onRetry = onRetry)
        FetchState.SUCCESS -> Unit
    }
}

@Composable
private fun ErrorStatusBanner(showBanner: Boolean, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            visible = showBanner,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SplashColors.errorBanner.copy(alpha = 0.85f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("Can't reach server", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White)
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(SplashColors.accent, SplashColors.accent2)))
                .clickable(onClick = onRetry)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Box(modifier = Modifier.padding(start = 6.dp)) {
                Text("Retry", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
