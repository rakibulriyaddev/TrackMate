package com.trackmate.app.ui.splash

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.trackmate.app.R
import com.trackmate.app.ui.theme.TmShapes
import com.trackmate.app.ui.theme.TmSpacing
import com.trackmate.app.ui.theme.TrackMateTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Single-overshoot "elastic" ease for the logo pop within a fixed 900ms tween. */
private val LogoBounceEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/**
 * Full-screen branded, blocking gate: runs the location permission/service prompts
 * ([rememberLocationPermissionGate]) and the startup fetch before handing off to Login/Home.
 * Always dark navy in both themes, so it forces light status-bar icons while shown.
 *
 * Visuals: gradient + grid background, logo pop with breathing pulse and ripple rings, staggered
 * title/subtitle/tagline entrance, dot indicator, version label, and an error/retry banner.
 */
@Composable
fun SplashScreen(
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val waitingForLocation by viewModel.waitingForLocation.collectAsState()
    val fetchState by viewModel.fetchState.collectAsState()
    val colors = TrackMateTheme.colors

    LightSystemBarIcons()

    val openLocationSettings = rememberLocationPermissionGate(
        waitingForLocation = waitingForLocation,
        onResult = viewModel::onLocationPermissionResult,
    )

    // ── Staged entrance: logo -> ripple -> text.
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

    // Scale overshoots before settling while alpha reaches full in the first half.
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

    // Title, subtitle and tagline cascade in staggered.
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

    // Breathing pin (1500ms yoyo) and a shared 2400ms ripple cycle for the three rings.
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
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

    val glow = colors.splashGlow
    val glowDeep = colors.splashGlowDeep
    val onSplash = Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(colors.splashBg, colors.splashBgDeep, colors.splashBg))),
    ) {
        GridBackdrop(glow)

        // Glowing orb behind the logo.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(260.dp)
                .background(
                    Brush.radialGradient(listOf(glow.copy(alpha = 0.14f * logoScale.value), Color.Transparent)),
                    CircleShape,
                ),
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                if (rippleStarted) {
                    RippleRing(progress = intervalProgress(0f, 0.8f), maxRadius = 90.dp, color = glow)
                    RippleRing(progress = intervalProgress(0.25f, 1f), maxRadius = 90.dp, color = glow)
                    RippleRing(progress = intervalProgress(0.5f, 1f), maxRadius = 90.dp, color = glow)
                }

                // Tight glow immediately around the icon.
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .graphicsLayer { alpha = logoScale.value }
                        .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.45f), Color.Transparent)), CircleShape),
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
                        .background(Brush.linearGradient(listOf(glow, glowDeep)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = onSplash, modifier = Modifier.size(46.dp))
                }
            }

            Spacer(Modifier.height(TmSpacing.xxl + TmSpacing.xs))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 42.sp, lineHeight = 48.sp),
                color = onSplash,
                modifier = Modifier
                    .offset { IntOffset(0, (24.dp * (1f - titleProgress.value)).roundToPx()) }
                    .graphicsLayer {
                        alpha = titleProgress.value.coerceIn(0f, 1f)
                        // SrcAtop below needs an isolated layer so the gradient only tints glyphs.
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithCache {
                        val brush = Brush.linearGradient(
                            colors = listOf(onSplash, glow),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(brush, blendMode = BlendMode.SrcAtop)
                        }
                    },
            )

            Spacer(Modifier.height(TmSpacing.sm))
            Text(
                text = stringResource(R.string.splash_subtitle),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.5.sp),
                color = glow.copy(alpha = 0.9f),
                modifier = Modifier
                    .offset { IntOffset(0, (20.dp * (1f - subtitleProgress.value)).roundToPx()) }
                    .graphicsLayer { alpha = subtitleProgress.value.coerceIn(0f, 1f) },
            )

            Spacer(Modifier.height(TmSpacing.lg + TmSpacing.xs))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = onSplash.copy(alpha = 0.5f),
                modifier = Modifier.graphicsLayer { alpha = taglineProgress.value.coerceIn(0f, 1f) },
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = TmSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SplashStatusArea(
                fetchState = fetchState,
                waitingForLocation = waitingForLocation,
                showErrorBanner = showErrorBanner,
                onRetry = viewModel::retry,
                onOpenLocationSettings = openLocationSettings,
            )
            Spacer(Modifier.height(TmSpacing.xl))
            Row(
                modifier = Modifier.graphicsLayer { alpha = textProgress.value.coerceIn(0f, 1f) },
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(3) { index ->
                    val active = index == 1
                    Box(
                        modifier = Modifier
                            .padding(horizontal = TmSpacing.xs)
                            .size(width = if (active) 24.dp else 6.dp, height = 6.dp)
                            .clip(TmShapes.pill)
                            .background(if (active) glow.copy(alpha = 0.6f * pulse) else onSplash.copy(alpha = 0.18f)),
                    )
                }
            }
            Spacer(Modifier.height(TmSpacing.lg))
            Text(
                text = viewModel.versionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = onSplash.copy(alpha = 0.4f),
            )
        }
    }
}

/** Forces light status/nav-bar icons while composed (the splash is dark in both themes). */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val isDark = TrackMateTheme.colors.isDark
    if (view.isInEditMode) return
    DisposableEffect(view, isDark) {
        val window = (view.context as Activity).window
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }
}

/** Faint grid + diagonal hatching + dot lattice. */
@Composable
private fun GridBackdrop(glow: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val spacing = 36.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(glow.copy(alpha = 0.04f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += spacing
        }
        var y = 0f
        while (y < size.height) {
            drawLine(glow.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += spacing
        }
        var i = -size.height
        while (i < size.width + size.height) {
            drawLine(glow.copy(alpha = 0.025f), Offset(i, 0f), Offset(i + size.height, size.height), strokeWidth = 1f)
            i += 80.dp.toPx()
        }
        var dx = spacing / 2
        while (dx < size.width) {
            var dy = spacing / 2
            while (dy < size.height) {
                drawCircle(glow.copy(alpha = 0.15f), radius = 1.2.dp.toPx(), center = Offset(dx, dy))
                dy += spacing
            }
            dx += spacing
        }
    }
}

@Composable
private fun RippleRing(progress: Float, maxRadius: Dp, color: Color) {
    if (progress <= 0f) return
    Box(
        modifier = Modifier
            .size(maxRadius * 2 * progress)
            .clip(CircleShape)
            .drawWithCache {
                onDrawWithContent {
                    drawCircle(
                        color = color.copy(alpha = (1f - progress) * 0.5f),
                        radius = size.minDimension / 2 - 0.75.dp.toPx(),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            },
    )
}

/** Startup status: spinner while fetching, location prompt, or error + Retry. */
@Composable
private fun SplashStatusArea(
    fetchState: FetchState,
    waitingForLocation: Boolean,
    showErrorBanner: Boolean,
    onRetry: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val glow = TrackMateTheme.colors.splashGlow
    Box(modifier = Modifier.height(96.dp), contentAlignment = Alignment.BottomCenter) {
        if (fetchState == FetchState.SUCCESS && waitingForLocation) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = glow, strokeWidth = 2.dp)
                Text(
                    text = stringResource(R.string.splash_waiting_location),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = TmSpacing.sm),
                )
                TextButton(onClick = onOpenLocationSettings) {
                    Text(stringResource(R.string.splash_location_settings), style = MaterialTheme.typography.labelLarge, color = glow)
                }
            }
            return@Box
        }
        when (fetchState) {
            FetchState.WAITING -> CircularProgressIndicator(modifier = Modifier.size(22.dp), color = glow, strokeWidth = 2.dp)
            FetchState.ERROR -> ErrorStatusBanner(showBanner = showErrorBanner, onRetry = onRetry)
            FetchState.SUCCESS -> Unit
        }
    }
}

@Composable
private fun ErrorStatusBanner(showBanner: Boolean, onRetry: () -> Unit) {
    val colors = TrackMateTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(visible = showBanner, enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
            Box(
                modifier = Modifier
                    .padding(bottom = TmSpacing.md)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.danger.copy(alpha = 0.9f))
                    .padding(horizontal = TmSpacing.md + 2.dp, vertical = TmSpacing.sm),
            ) {
                Text(stringResource(R.string.splash_cant_reach_server), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .background(Brush.linearGradient(listOf(colors.splashGlow, colors.splashGlowDeep)))
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = TmSpacing.xl, vertical = TmSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(TmSpacing.sm))
            Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}
