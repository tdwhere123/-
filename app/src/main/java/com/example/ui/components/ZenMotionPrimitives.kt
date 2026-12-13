package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ZenNumeralFamily
import com.example.ui.theme.ZenRadius
import com.example.ui.theme.ZenSpacing
import com.example.ui.theme.ZenTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Global Three-Tier Organic Motion Contract (`三层禅意气韵动效契约`):
 * 1. Micro (160ms): gentle opacity, ink wash, and tactile press sink.
 * 2. Continuity (260ms / Critically-damped zero-overshoot spring): tab indicators, disclosures, mode cross-fades.
 * 3. Ceremony (460ms): unhurried spatial transitions entering and completing stillness.
 */
object ZenMotion {
    val MicroEasing = CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f)
    val ContinuityEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val CeremonyEasing = CubicBezierEasing(0.20f, 0.80f, 0.20f, 1f)

    fun <T> microTween() = tween<T>(durationMillis = 160, easing = MicroEasing)
    fun <T> continuityTween() = tween<T>(durationMillis = 260, easing = ContinuityEasing)
    fun <T> ceremonyTween() = tween<T>(durationMillis = 460, easing = CeremonyEasing)

    fun <T> fastTween() = microTween<T>()

    val pressScaleSpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 460f
    )

    val pillSlideSpring = spring<Dp>(
        dampingRatio = 0.90f,
        stiffness = 340f
    )

    val sliderSpring = spring<Float>(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessLow
    )

    val disclosureEnter = expandVertically(
        animationSpec = tween(durationMillis = 240, easing = ContinuityEasing),
        expandFrom = Alignment.Top
    ) + fadeIn(animationSpec = tween(durationMillis = 180, easing = MicroEasing))

    val disclosureExit = shrinkVertically(
        animationSpec = tween(durationMillis = 200, easing = ContinuityEasing),
        shrinkTowards = Alignment.Top
    ) + fadeOut(animationSpec = tween(durationMillis = 140, easing = MicroEasing))
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/** Keep the ink and its controls on one axis. On short windows, let the controls
 * scroll into reach rather than squeezing or clipping the bottom action. */
@Composable
internal fun ZenSittingStage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(diameter: Dp) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val diameter = minOf(
            maxWidth - ZenSpacing.pageHorizontal * 2,
            (maxHeight * 0.48f).coerceIn(248.dp, 292.dp)
        ).coerceAtLeast(1.dp)
        Column(
            modifier = Modifier
                .widthIn(max = ZenSpacing.maxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = ZenSpacing.pageHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            content(diameter)
        }
    }
}

/**
 * Continuous Single-Path Calligraphic Open Zen Ensō (`单路径无结节温润圆相`).
 * - Drawn as ONE continuous closed contour Path (`0..progress`) so translucent ink never forms
 *   overlapping round-cap bumps and sub-second progress glides smoothly at 60fps.
 * - Includes an optional incense-ember tip (`香头微光`) during active countdowns and
 *   multi-layered organic breathing wash.
 */
@Composable
fun ZenEnsoVessel(
    progress: Float = 1f,
    isContinuousFrameDriven: Boolean = false,
    isFreeMode: Boolean = false,
    showBreathHalo: Boolean = false,
    showActiveEmber: Boolean = false,
    breathPhase: Float = 0.5f,
    diameter: Dp = 268.dp,
    modifier: Modifier = Modifier,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val palette = ZenTheme.palette
    val reducedMotion = rememberReducedMotionEnabled()

    val smoothedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (isContinuousFrameDriven) {
            tween(durationMillis = 64, easing = LinearEasing)
        } else {
            ZenMotion.continuityTween()
        },
        label = "enso_smooth_progress"
    )
    val effectiveProgress = if (isContinuousFrameDriven) {
        progress.coerceIn(0f, 1f)
    } else {
        smoothedProgress
    }

    val inkMasterAlpha by animateFloatAsState(
        targetValue = if (isFreeMode) 0.44f else 0.86f,
        animationSpec = ZenMotion.continuityTween(),
        label = "enso_mode_alpha"
    )

    // Subtle idle ambient ink breath so the home screen Ensō feels quietly alive
    val idleTransition = rememberInfiniteTransition(label = "enso_ambient_qi")
    val ambientQiPhase by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "enso_qi_angle"
    )
    val ambientBreathWave = if (reducedMotion) 0.5f else (0.5f - 0.5f * cos(ambientQiPhase))

    val reusableFullPath = remember { Path() }
    val reusableActivePath = remember { Path() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .testTag("zen_enso_vessel")
    ) {
        val baseInkColor = palette.text
        val ghostTrackColor = palette.softFill
        val haloWashColor = palette.accentSoft
        val emberColor = palette.accent
        val glowCenterColor = palette.canvasGlow

        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 18.dp.toPx()
            val radius = (size.minDimension / 2f) - pad

            // 0. Subtle warm Xuan-paper luminance behind the Ensō
            val idleGlowScale = 0.96f + 0.04f * ambientBreathWave
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowCenterColor.copy(alpha = if (palette.isDark) 0.45f else 0.85f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.12f * idleGlowScale
                ),
                radius = radius * 1.12f * idleGlowScale,
                center = center
            )

            // 1. Multi-layered organic cosine-wave breathing aura during active meditation
            if (showBreathHalo) {
                val outerBreathR = radius * (0.76f + 0.24f * breathPhase)
                val innerBreathR = radius * (0.62f + 0.20f * breathPhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloWashColor.copy(alpha = haloWashColor.alpha * (0.75f + 0.35f * breathPhase)),
                            haloWashColor.copy(alpha = haloWashColor.alpha * 0.28f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerBreathR.coerceAtLeast(1f)
                    ),
                    radius = outerBreathR.coerceAtLeast(1f),
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloWashColor.copy(alpha = haloWashColor.alpha * 0.55f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = innerBreathR.coerceAtLeast(1f)
                    ),
                    radius = innerBreathR.coerceAtLeast(1f),
                    center = center
                )
            }

            // Enso geometry: starts at -54 deg (upper-right) and sweeps 330 deg clockwise,
            // leaving a poised 30-degree breathing opening (`留一气口`) at the upper-right.
            val startDeg = -54f
            val totalSweepDeg = 330f
            val maxHalfWidthPx = 2.95.dp.toPx()
            val minHalfWidthPx = 0.52.dp.toPx()

            fun brushHalfWidthAt(t: Float): Float {
                val u = t.coerceIn(0f, 1f)
                // Smooth calligraphic pressure curve:
                // 0..0.10: gentle cosine entry press
                // 0.10..0.65: grounded sumi belly with subtle organic breath
                // 0.65..1.00: feibai lifting taper
                val factor = when {
                    u < 0.10f -> {
                        val k = u / 0.10f
                        0.46f + 0.54f * (0.5f - 0.5f * cos(k * PI.toFloat()))
                    }
                    u < 0.65f -> {
                        val k = (u - 0.10f) / 0.55f
                        1.0f - 0.22f * k + 0.025f * sin(k * PI.toFloat() * 2f)
                    }
                    else -> {
                        val k = (u - 0.65f) / 0.35f
                        val ease = 1f - k * k * (3f - 2f * k)
                        0.15f + 0.63f * ease
                    }
                }
                return minHalfWidthPx + (maxHalfWidthPx - minHalfWidthPx) * factor.coerceIn(0f, 1f)
            }

            fun populateRibbonPath(target: Path, endFraction: Float) {
                target.reset()
                if (endFraction <= 0.0015f) return

                val contourSteps = (136 * endFraction).toInt().coerceIn(14, 136)

                fun angleRadAt(u: Float): Double =
                    Math.toRadians((startDeg + totalSweepDeg * u).toDouble())

                // Start cap at u = 0 (semicircle from inner -> back -> outer)
                val rad0 = angleRadAt(0f)
                val nx0 = cos(rad0).toFloat()
                val ny0 = sin(rad0).toFloat()
                val tx0 = -ny0
                val ty0 = nx0
                val hw0 = brushHalfWidthAt(0f)
                val cx0 = center.x + nx0 * radius
                val cy0 = center.y + ny0 * radius

                val capSteps = 8
                for (c in 0..capSteps) {
                    val phi = (PI * c / capSteps).toFloat() // 0 (inner) -> PI/2 (back) -> PI (outer)
                    val radialOffset = -cos(phi) * hw0
                    val tangentOffset = -sin(phi) * hw0
                    val px = cx0 + nx0 * radialOffset + tx0 * tangentOffset
                    val py = cy0 + ny0 * radialOffset + ty0 * tangentOffset
                    if (c == 0) target.moveTo(px, py) else target.lineTo(px, py)
                }

                // Outer edge forward: u from 0 -> endFraction
                for (i in 1..contourSteps) {
                    val u = endFraction * (i.toFloat() / contourSteps.toFloat())
                    val rad = angleRadAt(u)
                    val nx = cos(rad).toFloat()
                    val ny = sin(rad).toFloat()
                    val hw = brushHalfWidthAt(u)
                    target.lineTo(
                        center.x + nx * (radius + hw),
                        center.y + ny * (radius + hw)
                    )
                }

                // End tip cap at u = endFraction (semicircle from outer -> forward -> inner)
                val radEnd = angleRadAt(endFraction)
                val nxE = cos(radEnd).toFloat()
                val nyE = sin(radEnd).toFloat()
                val txE = -nyE
                val tyE = nxE
                val hwE = brushHalfWidthAt(endFraction)
                val cxE = center.x + nxE * radius
                val cyE = center.y + nyE * radius

                for (c in 1..capSteps) {
                    val phi = (PI * c / capSteps).toFloat() // 0 (outer) -> PI/2 (forward) -> PI (inner)
                    val radialOffset = cos(phi) * hwE
                    val tangentOffset = sin(phi) * hwE
                    val px = cxE + nxE * radialOffset + txE * tangentOffset
                    val py = cyE + nyE * radialOffset + tyE * tangentOffset
                    target.lineTo(px, py)
                }

                // Inner edge backward: u from endFraction -> 0
                for (i in (contourSteps - 1) downTo 0) {
                    val u = endFraction * (i.toFloat() / contourSteps.toFloat())
                    val rad = angleRadAt(u)
                    val nx = cos(rad).toFloat()
                    val ny = sin(rad).toFloat()
                    val hw = brushHalfWidthAt(u)
                    target.lineTo(
                        center.x + nx * (radius - hw),
                        center.y + ny * (radius - hw)
                    )
                }

                target.close()
            }

            // 2. Resting full ink-wash track silhouette when progress < 1f
            if (effectiveProgress < 0.997f) {
                populateRibbonPath(reusableFullPath, 1f)
                drawPath(
                    path = reusableFullPath,
                    color = ghostTrackColor
                )
            }

            // 3. Single-path active sumi brushstroke
            if (effectiveProgress > 0.002f) {
                populateRibbonPath(reusableActivePath, effectiveProgress)
                val subtleLivingAlpha = inkMasterAlpha * (0.96f + 0.04f * ambientBreathWave)
                drawPath(
                    path = reusableActivePath,
                    color = baseInkColor.copy(alpha = subtleLivingAlpha.coerceIn(0f, 1f))
                )

                // 4. Optional glowing incense-ember point (`一炷香微光`) at the active brush tip
                if (showActiveEmber && effectiveProgress in 0.005f..0.998f) {
                    val tipRad = Math.toRadians((startDeg + totalSweepDeg * effectiveProgress).toDouble())
                    val tipPos = Offset(
                        x = center.x + cos(tipRad).toFloat() * radius,
                        y = center.y + sin(tipRad).toFloat() * radius
                    )
                    val emberPulse = 0.85f + 0.25f * ambientBreathWave
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                emberColor.copy(alpha = 0.42f * emberPulse),
                                Color.Transparent
                            ),
                            center = tipPos,
                            radius = 9.5.dp.toPx() * emberPulse
                        ),
                        radius = 9.5.dp.toPx() * emberPulse,
                        center = tipPos
                    )
                    drawCircle(
                        color = emberColor.copy(alpha = 0.92f),
                        radius = 2.4.dp.toPx(),
                        center = tipPos
                    )
                }
            }
        }

        centerContent()
    }
}

/**
 * Borderless Edge-Faded Horizontal Vernier Time Ruler (`水平渐隐微刻度游标拨尺`).
 * Linearly spans 1..180 minutes (up to 3 hours) with silky inertial coasting and haptic detents.
 */
@Composable
fun ZenVernierTimeRuler(
    minutes: Int,
    visible: Boolean,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minMinutes: Int = 1,
    maxMinutes: Int = 180,
    onDragStateChange: ((Boolean) -> Unit)? = null
) {
    val palette = ZenTheme.palette
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    val currentMinutes by rememberUpdatedState(minutes.coerceIn(minMinutes, maxMinutes))
    val currentOnChange by rememberUpdatedState(onMinutesChange)
    val currentOnDragState by rememberUpdatedState(onDragStateChange)

    val pxPerMinute = with(density) { 10.5.dp.toPx() }
    val rulerAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = ZenMotion.continuityTween(),
        label = "vernier_visibility_alpha"
    )

    val continuousValue = remember { Animatable(minutes.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(isDragging) {
        currentOnDragState?.invoke(isDragging)
    }

    LaunchedEffect(minutes, isDragging) {
        if (!isDragging && abs(continuousValue.value - minutes.toFloat()) > 0.35f) {
            continuousValue.animateTo(
                targetValue = minutes.toFloat(),
                animationSpec = tween(durationMillis = 180, easing = ZenMotion.ContinuityEasing)
            )
        }
    }

    fun dispatchMinuteIfChanged(rawFloat: Float) {
        val clamped = rawFloat.roundToInt().coerceIn(minMinutes, maxMinutes)
        if (clamped != currentMinutes) {
            if (clamped % 15 == 0) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            currentOnChange(clamped)
        }
    }

    val tickLabelStyle = remember(palette.textMuted) {
        TextStyle(
            fontFamily = ZenNumeralFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Light,
            color = palette.textMuted,
            fontFeatureSettings = "tnum"
        )
    }

    val gestureMod = if (visible) {
        Modifier
            .pointerInput(minMinutes, maxMinutes) {
                detectTapGestures { tapOffset ->
                    val deltaFromCenter = tapOffset.x - (size.width / 2f)
                    val step = when {
                        abs(deltaFromCenter) < 36.dp.toPx() -> if (deltaFromCenter >= 0f) 1 else -1
                        else -> if (deltaFromCenter >= 0f) 5 else -5
                    }
                    val next = (currentMinutes + step).coerceIn(minMinutes, maxMinutes)
                    if (next != currentMinutes) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnChange(next)
                        scope.launch {
                            continuousValue.animateTo(
                                next.toFloat(),
                                tween(180, easing = ZenMotion.ContinuityEasing)
                            )
                        }
                    }
                }
            }
            .pointerInput(minMinutes, maxMinutes, pxPerMinute) {
                val velocityTracker = VelocityTracker()
                val decay = exponentialDecay<Float>(frictionMultiplier = 2.2f)

                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        velocityTracker.resetTracking()
                        scope.launch {
                            continuousValue.snapTo(currentMinutes.toFloat())
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val deltaMinutes = -dragAmount / pxPerMinute
                        val target = (continuousValue.value + deltaMinutes)
                            .coerceIn(minMinutes.toFloat(), maxMinutes.toFloat())
                        scope.launch {
                            continuousValue.snapTo(target)
                        }
                        dispatchMinuteIfChanged(target)
                    },
                    onDragEnd = {
                        val vxPx = velocityTracker.calculateVelocity().x
                        val vMinutesPerSec = (-vxPx / pxPerMinute).coerceIn(-160f, 160f)
                        scope.launch {
                            if (abs(vMinutesPerSec) > 12f) {
                                continuousValue.animateDecay(
                                    initialVelocity = vMinutesPerSec,
                                    animationSpec = decay
                                ) {
                                    val clamped = value.coerceIn(minMinutes.toFloat(), maxMinutes.toFloat())
                                    if (clamped != value) {
                                        scope.launch { continuousValue.snapTo(clamped) }
                                    }
                                    dispatchMinuteIfChanged(clamped)
                                }
                            }
                            val snapped = continuousValue.value.roundToInt().coerceIn(minMinutes, maxMinutes)
                            dispatchMinuteIfChanged(snapped.toFloat())
                            continuousValue.animateTo(
                                targetValue = snapped.toFloat(),
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 420f)
                            )
                            isDragging = false
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .width(264.dp)
            .height(48.dp)
            .graphicsLayer {
                alpha = rulerAlpha
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.25f to Color.Black,
                        0.75f to Color.Black,
                        1.00f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
            .then(gestureMod)
            .testTag("zen_vernier_time_ruler")
    ) {
        val minorColor = palette.textMuted.copy(alpha = 0.24f)
        val fiveColor = palette.textMuted.copy(alpha = 0.46f)
        val majorColor = palette.text.copy(alpha = 0.76f)
        val pointerColor = palette.accent

        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerMinute = continuousValue.value.coerceIn(minMinutes.toFloat(), maxMinutes.toFloat())
            val visibleHalfSpan = ((size.width / 2f) / pxPerMinute).toInt() + 2
            val firstTick = (centerMinute.toInt() - visibleHalfSpan).coerceAtLeast(minMinutes)
            val lastTick = (centerMinute.toInt() + visibleHalfSpan).coerceAtMost(maxMinutes)

            val trackCenterY = 14.dp.toPx()

            for (m in firstTick..lastTick) {
                val x = centerX + (m - centerMinute) * pxPerMinute
                val isMajor15 = (m % 15 == 0) || m == 1
                val isFive = m % 5 == 0

                val halfH = when {
                    isMajor15 -> 6.dp.toPx()
                    isFive -> 3.8.dp.toPx()
                    else -> 2.1.dp.toPx()
                }
                val tickColor = when {
                    isMajor15 -> majorColor
                    isFive -> fiveColor
                    else -> minorColor
                }
                val strokeW = if (isMajor15) 1.25.dp.toPx() else 0.9.dp.toPx()

                drawLine(
                    color = tickColor,
                    start = Offset(x, trackCenterY - halfH),
                    end = Offset(x, trackCenterY + halfH),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )

                if (m % 15 == 0) {
                    val labelText = if (m >= 60 && m % 60 == 0) {
                        "${m / 60}h"
                    } else {
                        m.toString()
                    }
                    val measured = textMeasurer.measure(labelText, style = tickLabelStyle)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            x = x - measured.size.width / 2f,
                            y = trackCenterY + 9.dp.toPx()
                        )
                    )
                }
            }

            // Center fixed cinnabar/pine hairline needle with tiny dot cap
            drawLine(
                color = pointerColor,
                start = Offset(centerX, trackCenterY - 9.dp.toPx()),
                end = Offset(centerX, trackCenterY + 8.dp.toPx()),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = pointerColor,
                radius = 2.dp.toPx(),
                center = Offset(centerX, trackCenterY - 9.5.dp.toPx())
            )
        }
    }
}

/**
 * Poised Ink-Inverted Primary Action Pill (`--ex-action-bg` / `--ex-action-fg`).
 */
@Composable
fun ZenPrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    cornerRadius: Dp = 999.dp
) {
    val palette = ZenTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.968f else 1f,
        animationSpec = ZenMotion.pressScaleSpring,
        label = "cta_press_scale"
    )
    val bgAlpha = if (enabled) 1f else 0.42f
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .clip(shape)
            .background(palette.actionBg.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 30.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = palette.actionFg
        )
    }
}

/**
 * Borderless Soft Tonal Secondary Button (`~6%` warm ink wash, 0 border).
 */
@Composable
fun ZenSoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    height: Dp = 40.dp,
    cornerRadius: Dp = 999.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    content: @Composable RowScope.() -> Unit
) {
    val palette = ZenTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = ZenMotion.pressScaleSpring,
        label = "soft_btn_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> palette.actionBg
            isPressed -> palette.softFillPressed
            else -> palette.softFill
        },
        animationSpec = ZenMotion.microTween(),
        label = "soft_btn_bg"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun ZenSoftIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    subtle: Boolean = false,
    size: Dp = 36.dp,
    content: @Composable () -> Unit
) {
    val palette = ZenTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = ZenMotion.pressScaleSpring,
        label = "icon_btn_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            active -> palette.softFillPressed
            isPressed -> palette.softFillPressed
            subtle -> Color.Transparent
            else -> palette.softFill
        },
        animationSpec = ZenMotion.microTween(),
        label = "icon_btn_bg"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        content()
    }
}

@Composable
fun <T> ZenSegmentedControl(
    items: List<Pair<T, String>>,
    selectedItem: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
    itemTestTag: ((T) -> String)? = null
) {
    val palette = ZenTheme.palette
    val selectedIndex = items.indexOfFirst { it.first == selectedItem }.coerceAtLeast(0)
    val count = items.size.coerceAtLeast(1)

    BoxWithConstraints(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(palette.surfaceSubtle)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = ZenMotion.pillSlideSpring,
            label = "segmented_pill_offset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = if (palette.isDark) 0.dp else 1.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                    spotColor = Color.Black.copy(alpha = 0.05f)
                )
                .clip(CircleShape)
                .background(if (palette.isDark) palette.softFillPressed else palette.surface)
        )

        Row(modifier = Modifier.fillMaxSize().selectableGroup()) {
            items.forEach { (value, label) ->
                val isSelected = value == selectedItem
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) palette.text else palette.textMuted,
                    animationSpec = ZenMotion.microTween(),
                    label = "seg_text_color"
                )
                val tagMod = itemTestTag?.invoke(value)?.let { Modifier.testTag(it) } ?: Modifier
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(value) }
                        )
                        .then(tagMod)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            letterSpacing = 0.6.sp
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ZenSoftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    val palette = ZenTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bgColor by animateColorAsState(
        targetValue = if (isFocused) palette.canvas else palette.fieldBg,
        animationSpec = ZenMotion.microTween(),
        label = "soft_field_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) palette.accent.copy(alpha = 0.45f) else Color.Transparent,
        animationSpec = ZenMotion.microTween(),
        label = "soft_field_border"
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        interactionSource = interactionSource,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
        cursorBrush = SolidColor(palette.accent),
        modifier = modifier
            .fillMaxWidth()
            .clip(ZenRadius.field)
            .background(bgColor)
            .border(1.dp, borderColor, ZenRadius.field)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 21.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = palette.textMuted
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun ZenPebbleVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZenTheme.palette
    var isDragging by remember { mutableStateOf(false) }
    val clamped = value.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (isDragging) tween(20) else ZenMotion.sliderSpring,
        label = "vol_fraction"
    )
    val thumbStretchX by animateFloatAsState(
        targetValue = if (isDragging) 1.09f else 1f,
        animationSpec = ZenMotion.pressScaleSpring,
        label = "vol_stretch_x"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pad = 14.dp.toPx()
                    val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                    onValueChange(((offset.x - pad) / usable).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val pad = 14.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        onValueChange(((offset.x - pad) / usable).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 14.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        onValueChange(((change.position.x - pad) / usable).coerceIn(0f, 1f))
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                )
            }
    ) {
        val cavityColor = palette.fieldBg
        val fillColor = palette.surfaceSubtle
        val pebbleFill = if (palette.isDark) palette.text else palette.surface
        val pebbleBorder = palette.hairlineBorder

        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val radius = h / 2f
            val pad = radius
            val usableWidth = (size.width - pad * 2f).coerceAtLeast(0f)
            val thumbX = pad + usableWidth * animatedFraction

            drawRoundRect(
                color = cavityColor,
                cornerRadius = CornerRadius(radius, radius),
                size = size
            )

            val inset = 3.dp.toPx()
            val fillRight = (thumbX + (radius - inset)).coerceAtMost(size.width - inset)
            if (fillRight > inset) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(inset, inset),
                    size = Size(fillRight - inset, h - inset * 2f),
                    cornerRadius = CornerRadius(radius - inset, radius - inset)
                )
            }

            val tr = 10.dp.toPx()
            val rx = tr * thumbStretchX
            drawRoundRect(
                color = Color.Black.copy(alpha = if (palette.isDark) 0.35f else 0.08f),
                topLeft = Offset(thumbX - rx, h / 2f - tr + 1.dp.toPx()),
                size = Size(rx * 2f, tr * 2f),
                cornerRadius = CornerRadius(tr, tr)
            )
            drawRoundRect(
                color = pebbleFill,
                topLeft = Offset(thumbX - rx, h / 2f - tr),
                size = Size(rx * 2f, tr * 2f),
                cornerRadius = CornerRadius(tr, tr)
            )
            if (!palette.isDark) {
                drawRoundRect(
                    color = pebbleBorder,
                    topLeft = Offset(thumbX - rx, h / 2f - tr),
                    size = Size(rx * 2f, tr * 2f),
                    cornerRadius = CornerRadius(tr, tr),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun ZenPebbleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZenTheme.palette
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.actionBg else palette.softFill,
        animationSpec = ZenMotion.microTween(),
        label = "pebble_switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 3.dp,
        animationSpec = ZenMotion.pillSlideSpring,
        label = "pebble_switch_thumb"
    )
    val thumbColor = if (checked) palette.actionFg else palette.surface

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            )
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .width(42.dp)
                .height(24.dp)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}
