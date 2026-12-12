package com.sc.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import kotlin.math.exp
import kotlin.math.min
import kotlinx.coroutines.launch

internal fun scrolledTopBarBackgroundAlpha(disableBlur: Boolean): Float =
  if (disableBlur) 1f else POPUP_BLUR_ACTIVE_ALPHA

internal val StickyBarDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
internal val StickyBarAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
internal val WaterCanvasSlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

internal const val WATER_LAUNCH_SLIDE_MS = 520
internal const val WATER_CLOSE_SLIDE_MS = 520
internal const val WATER_BACKDROP_MAX_BLUR_PX = 14f
internal const val WATER_BACKDROP_OVERLAY_ALPHA = 0.40f
internal val WATER_MENU_MAX_BOTTOM_CORNER_DP = 28.dp

internal enum class WaterCanvasTarget {
  MENU,
  WATER,
}

@Stable
internal class OverscrollMotionState(
  val triggerThresholdPx: Float,
  val maxRawPullPx: Float,
  val maxBayHeightPx: Float,
  val stiffnessPullPx: Float,
  initialOpen: Boolean = false,
) {
  val pullRawPx = mutableFloatStateOf(0f)
  var isUserDraggingPullFlag: Boolean = false
  var isEggReady by mutableStateOf(false)
  var releaseReturnSeq by mutableIntStateOf(0)
  var pendingFlingPeekVelocityY by mutableFloatStateOf(0f)
  var flingPeekSeq by mutableIntStateOf(0)

  var target by mutableStateOf(if (initialOpen) WaterCanvasTarget.WATER else WaterCanvasTarget.MENU)
  var isBackGestureActive by mutableStateOf(false)
  var animateTargetSeq by mutableIntStateOf(0)
  var hasActiveWaterSession by mutableStateOf(initialOpen)

  var landscapePullArmed: Boolean = false
  var landscapeBlockedNotified: Boolean = false
  var landscapeBlockedAccumPx: Float = 0f

  val releaseReturnAnim = Animatable(0f)
  val transitionAnim = Animatable(if (initialOpen) 1f else 0f)

  val hasOverscrollPull by derivedStateOf { pullRawPx.floatValue > 0.5f }
  val isWaterLayerVisible by derivedStateOf {
    hasActiveWaterSession ||
      hasOverscrollPull ||
      target == WaterCanvasTarget.WATER ||
      transitionAnim.value > 0.001f ||
      isBackGestureActive
  }
  val isWaterSettledInteractive by derivedStateOf {
    target == WaterCanvasTarget.WATER &&
      transitionAnim.value >= 0.999f &&
      !isBackGestureActive
  }
  val isTransitionChromeActive by derivedStateOf {
    (hasActiveWaterSession || target == WaterCanvasTarget.WATER || transitionAnim.value > 0.001f || isBackGestureActive) &&
      !isWaterSettledInteractive
  }

  fun visualBayHeightPx(): Float {
    val raw = pullRawPx.floatValue.coerceAtLeast(0f)
    return if (raw <= 0.5f) 0f else maxBayHeightPx * (1f - exp(-raw / stiffnessPullPx))
  }

  fun menuTranslationY(rootHeightPx: Float): Float {
    val p = transitionAnim.value.coerceIn(0f, 1f)
    val remainingPull = visualBayHeightPx() * (1f - p)
    return -remainingPull - (p * rootHeightPx)
  }

  /**
   * 0dp -> 28dp over 0%..20% when opening; holds 28dp through 80% when closing;
   * unrounds 28dp -> 0dp over final 20% of closing.
   */
  fun menuBottomCornerFrac(): Float = (transitionAnim.value.coerceIn(0f, 1f) / 0.20f).coerceIn(0f, 1f)

  fun waterTopBarMorphBlend(): Float =
    ((transitionAnim.value.coerceIn(0f, 1f) - 0.30f) / 0.58f).coerceIn(0f, 1f)

  fun transitionTopBarAlpha(showStickyTopBar: Boolean): Float =
    if (showStickyTopBar) 1f else (transitionAnim.value.coerceIn(0f, 1f) / 0.32f).coerceIn(0f, 1f)

  fun backdropOverlayFraction(): Float =
    when {
      isWaterSettledInteractive -> 0f
      target == WaterCanvasTarget.WATER || transitionAnim.value > 0.001f || isBackGestureActive ->
        (1f - transitionAnim.value.coerceIn(0f, 1f))
      pullRawPx.floatValue > 0.5f -> 1f
      else -> 0f
    }
}

internal class DynamicBottomRoundedShape(
  private val maxCornerDp: Dp = WATER_MENU_MAX_BOTTOM_CORNER_DP,
  private val cornerFractionProvider: () -> Float,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val frac = cornerFractionProvider().coerceIn(0f, 1f)
    if (frac <= 0.002f) {
      return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
    }
    val radiusPx = with(density) { maxCornerDp.toPx() } * frac
    val cr = CornerRadius(radiusPx, radiusPx)
    return Outline.Rounded(
      RoundRect(
        left = 0f,
        top = 0f,
        right = size.width,
        bottom = size.height,
        topLeftCornerRadius = CornerRadius.Zero,
        topRightCornerRadius = CornerRadius.Zero,
        bottomLeftCornerRadius = cr,
        bottomRightCornerRadius = cr,
      )
    )
  }
}

private object WaterBackdropBlurCache {
  // Quantize blur radius in 0.5px steps (0..28 => 0f..14f) to eliminate per-frame native BlurEffect allocation.
  private const val STEP = 0.5f
  private val slots = arrayOfNulls<BlurEffect>(29)

  fun getOrNull(rawRadiusPx: Float): BlurEffect? {
    if (rawRadiusPx < 1f) return null
    val idx = ((rawRadiusPx / STEP).toInt()).coerceIn(2, slots.lastIndex)
    slots[idx]?.let { return it }
    val radius = idx * STEP
    return BlurEffect(radius, radius, TileMode.Clamp).also { slots[idx] = it }
  }
}

internal fun GraphicsLayerScope.applyWaterBackdropBlur(
  disableBlur: Boolean,
  backdropFraction: Float,
) {
  if (disableBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
    renderEffect = null
    return
  }
  val blurRadius = (WATER_BACKDROP_MAX_BLUR_PX * backdropFraction.coerceIn(0f, 1f))
  renderEffect = WaterBackdropBlurCache.getOrNull(blurRadius)
}

internal fun createEasterEggNestedScrollConnection(
  motion: OverscrollMotionState,
  view: View,
  isEnabledProvider: () -> Boolean,
  isLandscapeBlockedProvider: () -> Boolean = { false },
  isAtBottomProvider: () -> Boolean = { true },
  onBlockedLandscapePull: () -> Unit = {},
  onHandleRelease: () -> Unit,
): NestedScrollConnection =
  object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
      if (isLandscapeBlockedProvider()) {
        if (!isAtBottomProvider() || available.y > 0f) {
          motion.landscapePullArmed = false
          motion.landscapeBlockedNotified = false
          motion.landscapeBlockedAccumPx = 0f
        }
      }
      if (!isEnabledProvider()) return Offset.Zero
      if (
        source == NestedScrollSource.UserInput &&
          motion.pullRawPx.floatValue > 0f &&
          available.y > 0f
      ) {
        val consumedY = minOf(available.y, motion.pullRawPx.floatValue)
        motion.pullRawPx.floatValue = (motion.pullRawPx.floatValue - consumedY).coerceAtLeast(0f)
        motion.isUserDraggingPullFlag = true
        if (motion.pullRawPx.floatValue < motion.triggerThresholdPx * 0.85f && motion.isEggReady) {
          motion.isEggReady = false
        }
        return Offset(0f, consumedY)
      }
      return Offset.Zero
    }

    override fun onPostScroll(
      consumed: Offset,
      available: Offset,
      source: NestedScrollSource,
    ): Offset {
      if (isLandscapeBlockedProvider()) {
        if (consumed.y < -0.5f || !isAtBottomProvider()) {
          // Gesture is still scrolling downward to reach the bottom — never trigger toast now.
          motion.landscapePullArmed = false
          motion.landscapeBlockedAccumPx = 0f
        } else if (
          source == NestedScrollSource.UserInput &&
            motion.landscapePullArmed &&
            available.y < 0f &&
            !motion.landscapeBlockedNotified
        ) {
          motion.landscapeBlockedAccumPx += -available.y
          if (motion.landscapeBlockedAccumPx >= 24f) {
            motion.landscapeBlockedNotified = true
            onBlockedLandscapePull()
          }
        }
        return Offset.Zero
      }
      if (!isEnabledProvider()) return Offset.Zero
      if (source == NestedScrollSource.UserInput && available.y < 0f) {
        motion.pullRawPx.floatValue =
          (motion.pullRawPx.floatValue - available.y).coerceIn(0f, motion.maxRawPullPx)
        motion.isUserDraggingPullFlag = true
        if (motion.pullRawPx.floatValue >= motion.triggerThresholdPx && !motion.isEggReady) {
          motion.isEggReady = true
          view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        return Offset(0f, available.y)
      }
      return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
      if (!isEnabledProvider()) return Velocity.Zero
      if (motion.pullRawPx.floatValue > 0.5f || motion.isUserDraggingPullFlag) {
        onHandleRelease()
        return available
      }
      return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
      if (isLandscapeBlockedProvider()) {
        val canNotify =
          motion.landscapePullArmed && !motion.landscapeBlockedNotified && isAtBottomProvider()
        motion.landscapePullArmed = false
        motion.landscapeBlockedNotified = false
        motion.landscapeBlockedAccumPx = 0f
        if (canNotify && available.y < -380f) {
          onBlockedLandscapePull()
        }
        return Velocity.Zero
      }
      if (!isEnabledProvider()) return Velocity.Zero
      // Fast upward fling that hits the bottom briefly peeks the egg/backdrop against spring tension
      if (motion.pullRawPx.floatValue <= 0.5f && available.y < -380f) {
        motion.pendingFlingPeekVelocityY = -available.y
        motion.flingPeekSeq++
        return available
      }
      return Velocity.Zero
    }
  }

internal fun desaturateColor(color: Color, saturationScale: Float): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  hsv[1] = (hsv[1] * saturationScale).coerceIn(0f, 1f)
  return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
internal fun WaterBackdropOverlayScrim(
  motion: OverscrollMotionState,
  fractionProvider: () -> Float,
  modifier: Modifier = Modifier,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val desaturatedPrimary = remember(primaryColor) { desaturateColor(primaryColor, 0.80f) }
  val softerPrimary = remember(primaryColor) { desaturateColor(primaryColor, 0.70f) }
  val readyColor by
    animateColorAsState(
      targetValue = if (motion.isEggReady) desaturatedPrimary else softerPrimary,
      animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
      label = "waterBackdropTintReady",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .drawBehind {
          val overlayFraction = fractionProvider().coerceIn(0f, 1f)
          if (overlayFraction <= 0.004f) return@drawBehind
          val pullProgress =
            (motion.pullRawPx.floatValue / motion.triggerThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
          val dynamicTint = lerp(readyColor, desaturatedPrimary, 0.35f + 0.65f * pullProgress)
          drawRect(color = dynamicTint.copy(alpha = WATER_BACKDROP_OVERLAY_ALPHA * overlayFraction))
        }
        .testTag("water_backdrop_overlay_scrim"),
  )
}

@Composable
internal fun EasterEggOverscrollBay(
  motion: OverscrollMotionState,
  eggReady: Boolean,
  maxBayHeightDp: Dp,
  modifier: Modifier = Modifier,
) {
  val eggTilt = remember { Animatable(0f) }
  val eggCrackProgress = remember { Animatable(0f) }

  LaunchedEffect(eggReady) {
    if (eggReady) {
      val crackJob = launch {
        eggCrackProgress.animateTo(
          targetValue = 1f,
          animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        )
      }
      eggTilt.animateTo(-5.5f, tween(65, easing = FastOutSlowInEasing))
      eggTilt.animateTo(4.5f, tween(65, easing = FastOutSlowInEasing))
      eggTilt.animateTo(0f, tween(80, easing = FastOutSlowInEasing))
      crackJob.join()
    } else {
      eggTilt.snapTo(0f)
      eggCrackProgress.snapTo(0f)
    }
  }

  val eggShellColor = Color(0xFFFFF8EB)
  val eggShellOutline = Color(0xFFD5C5A7)
  val chickHeadColor = Color(0xFFFACC15)
  val chickBeakColor = Color(0xFFF97316)
  val chickEyeColor = Color(0xFF1E293B)

  // Transparent bay overlaid cleanly on the blurred & 40%-tinted Water Canvas backdrop;
  // fixed height avoids per-frame layout invalidation while reading pull inside draw phase only.
  Box(
    contentAlignment = Alignment.BottomCenter,
    modifier =
      modifier
        .fillMaxWidth()
        .height(maxBayHeightDp)
        .graphicsLayer {
          val slide = motion.transitionAnim.value.coerceIn(0f, 1f)
          alpha = (1f - slide * 1.55f).coerceIn(0f, 1f)
        }
        .testTag("easter_egg_overscroll_bay"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val bayH = motion.visualBayHeightPx()
      if (bayH <= 0.5f) return@Canvas
      val slide = motion.transitionAnim.value.coerceIn(0f, 1f)
      val eggOpacity = (1f - slide * 1.25f).coerceIn(0f, 1f)
      if (eggOpacity <= 0.01f) return@Canvas

      val progress =
        (motion.pullRawPx.floatValue / motion.triggerThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
      val cx = size.width * 0.5f
      val revealedH = bayH * (1f - slide)
      val cy = size.height - min(revealedH * 0.44f, 76.dp.toPx())
      val eggScale = (0.52f + 0.48f * progress).coerceIn(0.52f, 1.02f)
      val eggW = 46.dp.toPx() * eggScale
      val eggH = 60.dp.toPx() * eggScale
      val crackT = eggCrackProgress.value.coerceIn(0f, 1f)
      val tiltDeg = eggTilt.value
      val eggLeft = cx - eggW * 0.5f
      val eggTop = cy - eggH * 0.5f
      val strokePx = 2.dp.toPx()

      rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
        if (crackT > 0.02f) {
          val chickPopY = cy - eggH * 0.11f - crackT * eggH * 0.17f
          val headR = eggW * 0.33f
          drawCircle(
            color = chickHeadColor.copy(alpha = eggOpacity),
            radius = headR,
            center = Offset(cx, chickPopY),
          )
          val tuftPath =
            Path().apply {
              moveTo(cx - headR * 0.10f, chickPopY - headR * 0.90f)
              quadraticTo(
                cx - headR * 0.02f,
                chickPopY - headR * 1.24f,
                cx + headR * 0.16f,
                chickPopY - headR * 1.12f,
              )
            }
          drawPath(
            tuftPath,
            color = chickHeadColor.copy(alpha = eggOpacity),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawCircle(
            color = chickEyeColor.copy(alpha = eggOpacity),
            radius = headR * 0.11f,
            center = Offset(cx - headR * 0.34f, chickPopY - headR * 0.10f),
          )
          drawCircle(
            color = chickEyeColor.copy(alpha = eggOpacity),
            radius = headR * 0.11f,
            center = Offset(cx + headR * 0.34f, chickPopY - headR * 0.10f),
          )
          val beakW = headR * 0.42f
          val beakH = headR * 0.24f
          drawRoundRect(
            color = chickBeakColor.copy(alpha = eggOpacity),
            topLeft = Offset(cx - beakW * 0.5f, chickPopY + headR * 0.06f),
            size = Size(beakW, beakH),
            cornerRadius = CornerRadius(beakH * 0.5f, beakH * 0.5f),
          )
        }

        val eggFullPath =
          Path().apply {
            addOval(Rect(eggLeft, eggTop, eggLeft + eggW, eggTop + eggH))
          }

        if (crackT <= 0.02f) {
          drawPath(eggFullPath, color = eggShellColor.copy(alpha = eggOpacity))
          drawPath(
            eggFullPath,
            color = eggShellOutline.copy(alpha = eggOpacity),
            style = Stroke(width = strokePx),
          )
          if (progress > 0.72f) {
            val hairline =
              Path().apply {
                moveTo(cx - eggW * 0.24f, cy - eggH * 0.03f)
                quadraticTo(cx - eggW * 0.08f, cy + eggH * 0.06f, cx, cy - eggH * 0.01f)
                quadraticTo(cx + eggW * 0.09f, cy - eggH * 0.07f, cx + eggW * 0.20f, cy + eggH * 0.02f)
              }
            drawPath(
              hairline,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        } else {
          val seamY = cy - eggH * 0.01f
          val amp = eggH * 0.065f
          val roundedSeamStroke =
            Path().apply {
              moveTo(cx - eggW * 0.52f, seamY)
              quadraticTo(cx - eggW * 0.26f, seamY + amp, cx, seamY)
              quadraticTo(cx + eggW * 0.26f, seamY - amp, cx + eggW * 0.52f, seamY)
            }
          val bottomClipPath =
            Path().apply {
              moveTo(eggLeft - 8f, seamY)
              quadraticTo(cx - eggW * 0.26f, seamY + amp, cx, seamY)
              quadraticTo(cx + eggW * 0.26f, seamY - amp, eggLeft + eggW + 8f, seamY)
              lineTo(eggLeft + eggW + 8f, eggTop + eggH + 8f)
              lineTo(eggLeft - 8f, eggTop + eggH + 8f)
              close()
            }
          clipPath(bottomClipPath) {
            drawPath(eggFullPath, color = eggShellColor.copy(alpha = eggOpacity))
            drawPath(
              eggFullPath,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = strokePx),
            )
          }
          drawPath(
            roundedSeamStroke,
            color = eggShellOutline.copy(alpha = eggOpacity),
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )

          val capLiftY = -crackT * eggH * 0.34f
          val capTilt = -crackT * 18f
          rotate(degrees = capTilt, pivot = Offset(cx - eggW * 0.22f, cy + capLiftY)) {
            val topSeamY = seamY + capLiftY
            val topClipPath =
              Path().apply {
                moveTo(eggLeft - 8f, eggTop + capLiftY - 8f)
                lineTo(eggLeft + eggW + 8f, eggTop + capLiftY - 8f)
                lineTo(eggLeft + eggW + 8f, topSeamY)
                quadraticTo(cx + eggW * 0.26f, topSeamY - amp, cx, topSeamY)
                quadraticTo(cx - eggW * 0.26f, topSeamY + amp, eggLeft - 8f, topSeamY)
                close()
              }
            clipPath(topClipPath) {
              drawOval(
                color = eggShellColor.copy(alpha = eggOpacity),
                topLeft = Offset(eggLeft, eggTop + capLiftY),
                size = Size(eggW, eggH),
              )
              drawOval(
                color = eggShellOutline.copy(alpha = eggOpacity),
                topLeft = Offset(eggLeft, eggTop + capLiftY),
                size = Size(eggW, eggH),
                style = Stroke(width = strokePx),
              )
            }
            val topSeamStroke =
              Path().apply {
                moveTo(cx - eggW * 0.50f, topSeamY)
                quadraticTo(cx - eggW * 0.26f, topSeamY + amp, cx, topSeamY)
                quadraticTo(cx + eggW * 0.26f, topSeamY - amp, cx + eggW * 0.50f, topSeamY)
              }
            drawPath(
              topSeamStroke,
              color = eggShellOutline.copy(alpha = eggOpacity),
              style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }
      }
    }
  }
}
