package com.sc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LineWeight
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.drawing.DrawingRepository
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SectionExpandEasing = CubicBezierEasing(0.18f, 0.9f, 0.28f, 1f)
private val SectionCollapseEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

internal val ExpressiveCollapseBounceEasing = Easing { raw ->
  val t = raw.coerceIn(0f, 1f)
  when {
    t < 0.46f -> {
      val u = t / 0.46f
      u * u
    }
    t < 0.78f -> {
      val v = (t - 0.46f) / 0.32f
      1f - 0.24f * sin(v * PI.toFloat())
    }
    else -> {
      val w = (t - 0.78f) / 0.22f
      1f - 0.055f * sin(w * PI.toFloat())
    }
  }
}

internal val ExpressiveCollapseSizeSpec: FiniteAnimationSpec<IntSize> =
  tween(durationMillis = 420, easing = ExpressiveCollapseBounceEasing)

internal val ExpressiveCollapseOffsetSpec: FiniteAnimationSpec<IntOffset> =
  tween(durationMillis = 420, easing = ExpressiveCollapseBounceEasing)

internal val ExpressiveCollapseDpSpec: FiniteAnimationSpec<Dp> =
  tween(durationMillis = 380, easing = ExpressiveCollapseBounceEasing)

internal fun expressiveCollapseFadeOut(): ExitTransition =
  fadeOut(
    animationSpec = tween(durationMillis = 190, delayMillis = 190, easing = FastOutSlowInEasing)
  )

internal val ExpressiveExpandSizeSpring =
  spring(
    dampingRatio = 0.44f,
    stiffness = 340f,
    visibilityThreshold = IntSize.VisibilityThreshold,
  )

internal val ExpressiveExpandOffsetSpring =
  spring(
    dampingRatio = 0.46f,
    stiffness = 340f,
    visibilityThreshold = IntOffset.VisibilityThreshold,
  )

internal val ExpressiveChevronSpring =
  spring<Float>(
    dampingRatio = 0.45f,
    stiffness = 380f,
  )

@Composable
internal fun ExpressiveExpandableSection(
  expanded: Boolean,
  modifier: Modifier = Modifier,
  slideUpFraction: Float = 0.14f,
  content: @Composable () -> Unit,
) {
  val progress = remember { Animatable(if (expanded) 1f else 0f) }
  val contentAlpha = remember { Animatable(if (expanded) 1f else 0f) }
  var isTransitioning by remember { mutableStateOf(false) }
  var hasInitialized by remember { mutableStateOf(false) }

  LaunchedEffect(expanded) {
    if (!hasInitialized) {
      hasInitialized = true
      progress.snapTo(if (expanded) 1f else 0f)
      contentAlpha.snapTo(if (expanded) 1f else 0f)
      isTransitioning = false
      return@LaunchedEffect
    }
    isTransitioning = true
    if (expanded) {
      launch {
        contentAlpha.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 130, easing = LinearOutSlowInEasing),
        )
      }
      progress.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 340f),
      )
      isTransitioning = false
    } else {
      val startP = progress.value.coerceIn(0f, 1f)
      if (startP <= 0.01f) {
        contentAlpha.snapTo(0f)
        progress.snapTo(0f)
        isTransitioning = false
        return@LaunchedEffect
      }
      val snapMs = (95 + 75 * startP).roundToInt().coerceIn(95, 170)
      val peak = (0.055f * startP).coerceIn(0.018f, 0.055f)
      val fadeMs = (snapMs + 50).coerceIn(130, 220)
      launch {
        contentAlpha.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = fadeMs, easing = FastOutSlowInEasing),
        )
      }
      progress.animateTo(
        targetValue = 0f,
        animationSpec =
          tween(durationMillis = snapMs, easing = CubicBezierEasing(0.32f, 0f, 0.65f, 1f)),
      )
      progress.animateTo(
        targetValue = peak,
        animationSpec =
          tween(durationMillis = 52, easing = CubicBezierEasing(0.18f, 0.88f, 0.32f, 1f)),
      )
      progress.animateTo(
        targetValue = 0f,
        animationSpec =
          tween(durationMillis = 64, easing = CubicBezierEasing(0.35f, 0f, 0.72f, 1f)),
      )
      contentAlpha.snapTo(0f)
      progress.snapTo(0f)
      isTransitioning = false
    }
  }

  val shouldComposeContent = expanded || isTransitioning || progress.value > 0.001f
  if (shouldComposeContent) {
    Layout(
      content = {
        Box(
          modifier =
            Modifier.fillMaxWidth().graphicsLayer {
              val p = progress.value.coerceAtLeast(0f)
              val inv = (1f - p).coerceAtLeast(0f)
              val overshoot = (p - 1f).coerceAtLeast(0f)
              alpha = contentAlpha.value.coerceIn(0f, 1f)
              transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
              scaleY = 1f + overshoot * 0.045f
              translationY = (-inv * size.height * slideUpFraction) + (overshoot * size.height * 0.22f)
            }
        ) {
          content()
        }
      },
      modifier = Modifier.fillMaxWidth().clipToBounds().then(modifier),
    ) { measurables, constraints ->
      val placeable = measurables.first().measure(constraints)
      val p = progress.value.coerceAtLeast(0f)
      val visibleHeight = (placeable.height * p).roundToInt().coerceAtLeast(0)
      layout(placeable.width, visibleHeight) {
        placeable.placeRelative(0, 0)
      }
    }
  }
}

internal enum class SettingsGroupIconAnim {
  NONE,
  APP,
  CANVAS,
  OVERLAY,
  BRUSH,
  HIGHLIGHTER,
  TEXT,
  ERASER,
  SAVES,
  TOOLS,
  SOUND,
}

@Composable
internal fun AnimatedSaveLoadIcon(
  triggerKey: Int,
  tint: Color = LocalContentColor.current,
  modifier: Modifier = Modifier.size(20.dp),
) {
  val line1 = remember { Animatable(1f) }
  val line2 = remember { Animatable(1f) }
  val line3 = remember { Animatable(1f) }

  LaunchedEffect(triggerKey) {
    if (triggerKey <= 0) return@LaunchedEffect
    line1.snapTo(1f)
    line2.snapTo(1f)
    line3.snapTo(1f)
    launch {
      line1.animateTo(0.12f, tween(55, easing = FastOutSlowInEasing))
      line1.animateTo(1f, tween(75, easing = FastOutSlowInEasing))
    }
    launch {
      delay(35)
      line2.animateTo(0.12f, tween(55, easing = FastOutSlowInEasing))
      line2.animateTo(1f, tween(75, easing = FastOutSlowInEasing))
    }
    launch {
      delay(70)
      line3.animateTo(0.12f, tween(55, easing = FastOutSlowInEasing))
      line3.animateTo(1f, tween(75, easing = FastOutSlowInEasing))
    }
  }

  Canvas(modifier = modifier) {
    val sx = size.width / 24f
    val sy = size.height / 24f
    val strokePx = 2.0f * minOf(sx, sy)
    // Fixed outer rounded rectangle matching ic_save_load_page.xml (3.5..20.5)
    drawRoundRect(
      color = tint,
      topLeft = Offset(3.5f * sx, 3.5f * sy),
      size = Size(17f * sx, 17f * sy),
      cornerRadius = CornerRadius(2.7f * sx, 2.7f * sy),
      style = Stroke(width = strokePx, join = StrokeJoin.Round),
    )
    // 3 horizontal paragraph lines anchored on the left (x = 7.5)
    val startX = 7.5f * sx
    drawLine(
      color = tint,
      start = Offset(startX, 8.5f * sy),
      end = Offset((7.5f + 9.0f * line1.value) * sx, 8.5f * sy),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(startX, 12.0f * sy),
      end = Offset((7.5f + 9.0f * line2.value) * sx, 12.0f * sy),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(startX, 15.5f * sy),
      end = Offset((7.5f + 5.5f * line3.value) * sx, 15.5f * sy),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
  }
}
@Composable
internal fun SettingsGroupBox(
  title: String,
  testTag: String,
  initiallyExpanded: Boolean = false,
  enabled: Boolean = true,
  forceCollapsed: Boolean = false,
  containerColor: Color =
    MaterialTheme.colorScheme.surfaceContainer.copy(
      alpha = if (LocalBlurEnabled.current) 0.86f else 1f
    ),
  iconAnimKind: SettingsGroupIconAnim = SettingsGroupIconAnim.NONE,
  modifier: Modifier = Modifier,
  iconContent: @Composable () -> Unit,
  content: @Composable () -> Unit,
) {
  var expanded by rememberSaveable(testTag) { mutableStateOf(initiallyExpanded) }
  LaunchedEffect(enabled, forceCollapsed) {
    if (!enabled || forceCollapsed) {
      expanded = false
    }
  }
  val effectiveExpanded = expanded && enabled && !forceCollapsed
  var animTriggerCount by remember { mutableIntStateOf(0) }
  val iconRot = remember { Animatable(0f) }
  val iconScale = remember { Animatable(1f) }
  val iconTx = remember { Animatable(0f) }
  val iconTy = remember { Animatable(0f) }
  val density = LocalDensity.current

  LaunchedEffect(animTriggerCount, iconAnimKind) {
    if (animTriggerCount <= 0) return@LaunchedEffect
    iconRot.snapTo(0f)
    iconScale.snapTo(1f)
    iconTx.snapTo(0f)
    iconTy.snapTo(0f)
    when (iconAnimKind) {
      SettingsGroupIconAnim.NONE -> Unit
      SettingsGroupIconAnim.APP -> {
        iconScale.animateTo(1.18f, tween(90, easing = FastOutSlowInEasing))
        iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
      }
      SettingsGroupIconAnim.CANVAS -> {
        launch {
          iconRot.animateTo(-22f, tween(95, easing = FastOutSlowInEasing))
          iconRot.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
        }
        launch {
          iconScale.animateTo(1.12f, tween(95, easing = FastOutSlowInEasing))
          iconScale.animateTo(1f, tween(105, easing = FastOutSlowInEasing))
        }
      }
      SettingsGroupIconAnim.OVERLAY -> {
        val lift = with(density) { -3.5.dp.toPx() }
        launch {
          iconTy.animateTo(lift, tween(90, easing = FastOutSlowInEasing))
          iconTy.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
        }
        launch {
          iconScale.animateTo(1.15f, tween(90, easing = FastOutSlowInEasing))
          iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
        }
      }
      SettingsGroupIconAnim.BRUSH -> {
        launch {
          iconScale.snapTo(1.1f)
          iconRot.animateTo(-18f, tween(60, easing = FastOutSlowInEasing))
          iconRot.animateTo(14f, tween(70, easing = FastOutSlowInEasing))
          iconRot.animateTo(0f, tween(70, easing = FastOutSlowInEasing))
          iconScale.snapTo(1f)
        }
      }
      SettingsGroupIconAnim.HIGHLIGHTER -> {
        val dx = with(density) { 2.5.dp.toPx() }
        val dy = with(density) { -2.dp.toPx() }
        launch {
          iconTx.animateTo(dx, tween(95, easing = FastOutSlowInEasing))
          iconTx.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
        }
        launch {
          iconTy.animateTo(dy, tween(95, easing = FastOutSlowInEasing))
          iconTy.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
        }
        launch {
          iconRot.animateTo(-12f, tween(95, easing = FastOutSlowInEasing))
          iconRot.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
        }
      }
      SettingsGroupIconAnim.TEXT -> {
        iconScale.animateTo(1.26f, tween(90, easing = FastOutSlowInEasing))
        iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
      }
      SettingsGroupIconAnim.ERASER -> {
        val dx = with(density) { 2.5.dp.toPx() }
        iconTx.animateTo(-dx, tween(60, easing = FastOutSlowInEasing))
        iconTx.animateTo(dx, tween(70, easing = FastOutSlowInEasing))
        iconTx.animateTo(0f, tween(70, easing = FastOutSlowInEasing))
      }
      SettingsGroupIconAnim.SAVES -> {
        // Handled by AnimatedSaveLoadIcon
        iconScale.animateTo(1.06f, tween(90, easing = FastOutSlowInEasing))
        iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
      }
      SettingsGroupIconAnim.TOOLS -> {
        launch {
          iconRot.animateTo(-20f, tween(95, easing = FastOutSlowInEasing))
          iconRot.animateTo(0f, tween(105, easing = FastOutSlowInEasing))
        }
        launch {
          iconScale.animateTo(1.2f, tween(95, easing = FastOutSlowInEasing))
          iconScale.animateTo(1f, tween(105, easing = FastOutSlowInEasing))
        }
      }
      SettingsGroupIconAnim.SOUND -> {
        iconScale.animateTo(1.20f, tween(90, easing = FastOutSlowInEasing))
        iconScale.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
      }
    }
  }

  val view = LocalView.current
  val headerInteraction = remember { MutableInteractionSource() }
  val headerTactile = rememberTactileMotion(headerInteraction, pressedScale = 0.97f)
  val chevronRotation =
    animateFloatAsState(
      targetValue = if (effectiveExpanded) 180f else 0f,
      animationSpec = ExpressiveChevronSpring,
      label = "settingsGroupChevron",
    )

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = containerColor,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
        .testTag(testTag),
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .tactileScale(headerTactile)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
              enabled = enabled && !forceCollapsed,
              interactionSource = headerInteraction,
              indication = LocalIndication.current,
              role = Role.Button,
              onClick = {
                val nextExpanded = !expanded
                headerTactile.triggerClickBounce(performHaptic = false)
                AppHaptics.performExpandCollapse(view, expanded = nextExpanded)
                animTriggerCount++
                expanded = nextExpanded
              },
            )
            .semantics { stateDescription = if (effectiveExpanded) "Expanded" else "Collapsed" }
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("${testTag}_header"),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(34.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.graphicsLayer {
                rotationZ = iconRot.value
                scaleX = iconScale.value
                scaleY = iconScale.value
                translationX = iconTx.value
                translationY = iconTy.value
              },
          ) {
            if (iconAnimKind == SettingsGroupIconAnim.SAVES) {
              AnimatedSaveLoadIcon(
                triggerKey = animTriggerCount,
                modifier = Modifier.size(20.dp),
              )
            } else {
              iconContent()
            }
          }
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.Rounded.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = chevronRotation.value },
        )
      }

      ExpressiveExpandableSection(
        expanded = effectiveExpanded,
        slideUpFraction = 0.16f,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          content()
        }
      }
    }
  }
}

@Composable
internal fun SettingsDivider() {
  HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    thickness = 1.dp,
  )
}

@Composable
internal fun SettingTitleRow(
  icon: ImageVector,
  title: String,
) {
  val titleColor = MaterialTheme.colorScheme.onSurface
  Column(
    modifier = Modifier.width(IntrinsicSize.Max),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = titleColor,
      )
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(1.5.dp)
          .clip(CircleShape)
          .background(titleColor.copy(alpha = 0.65f))
    )
  }
}

@Composable
internal fun SettingsToggleCard(
  title: String,
  subtitle: String,
  checked: Boolean,
  cardTag: String,
  switchTag: String,
  onToggle: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = RoundedCornerShape(20.dp),
  border: BorderStroke? =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
  iconContent: (@Composable () -> Unit)? = null,
) {
  val rowInteraction = remember { MutableInteractionSource() }
  val rowTactile = rememberTactileMotion(rowInteraction, pressedScale = 0.97f)
  Surface(
    enabled = enabled,
    onClick = {
      if (!enabled) return@Surface
      rowTactile.triggerClickBounce()
      onToggle(!checked)
    },
    interactionSource = rowInteraction,
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = border,
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
        .tactileScale(rowTactile)
        .testTag(cardTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (iconContent != null) {
          iconContent()
        }
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = { next ->
          if (!enabled) return@Switch
          rowTactile.triggerClickBounce()
          onToggle(next)
        },
        interactionSource = rowInteraction,
        modifier = Modifier.testTag(switchTag),
      )
    }
  }
}

@Composable
internal fun OverlayDirectionSection(
  selectedDirection: OverlayDirection,
  horizontalLeftToRight: Boolean,
  onSelectDirection: (OverlayDirection) -> Unit,
  onToggleHorizontalLtr: (Boolean) -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("overlay_direction_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.OpenWith,
      title = stringResource(R.string.overlay_direction_title),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      DirectionOptionPill(
        label = stringResource(R.string.direction_vertical),
        icon = Icons.Rounded.SwapVert,
        selected = selectedDirection == OverlayDirection.VERTICAL,
        testTag = "direction_vertical_button",
        onClick = { onSelectDirection(OverlayDirection.VERTICAL) },
        modifier = Modifier.weight(1f),
      )
      DirectionOptionPill(
        label = stringResource(R.string.direction_horizontal),
        icon = Icons.Rounded.SwapHoriz,
        selected = selectedDirection == OverlayDirection.HORIZONTAL,
        testTag = "direction_horizontal_button",
        onClick = { onSelectDirection(OverlayDirection.HORIZONTAL) },
        modifier = Modifier.weight(1f),
      )
    }

    ExpressiveExpandableSection(
      expanded = selectedDirection == OverlayDirection.HORIZONTAL,
      slideUpFraction = 0.18f,
    ) {
      SettingsToggleCard(
        title = stringResource(R.string.horizontal_ltr_title),
        subtitle = stringResource(R.string.horizontal_ltr_subtitle),
        checked = horizontalLeftToRight,
        cardTag = "horizontal_ltr_card",
        switchTag = "horizontal_ltr_switch",
        onToggle = onToggleHorizontalLtr,
        modifier = Modifier.padding(top = 2.dp),
        iconContent = {
          Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        },
      )
    }
  }
}

@Composable
internal fun OverlaySizeSection(
  selectedSize: OverlaySize,
  onSelectSize: (OverlaySize) -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("overlay_size_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.PhotoSizeSelectLarge,
      title = stringResource(R.string.overlay_size_title),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SizeOptionPill(
        label = stringResource(R.string.size_small),
        icon = Icons.Rounded.CloseFullscreen,
        selected = selectedSize == OverlaySize.SMALL,
        testTag = "overlay_size_small_button",
        onClick = { onSelectSize(OverlaySize.SMALL) },
        modifier = Modifier.weight(1f),
      )
      SizeOptionPill(
        label = stringResource(R.string.size_medium),
        icon = Icons.Rounded.AspectRatio,
        selected = selectedSize == OverlaySize.MEDIUM,
        testTag = "overlay_size_medium_button",
        onClick = { onSelectSize(OverlaySize.MEDIUM) },
        modifier = Modifier.weight(1f),
      )
      SizeOptionPill(
        label = stringResource(R.string.size_big),
        icon = Icons.Rounded.OpenInFull,
        selected = selectedSize == OverlaySize.BIG,
        testTag = "overlay_size_big_button",
        onClick = { onSelectSize(OverlaySize.BIG) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun SizeOptionPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "sizeBg",
    )
  val fg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "sizeFg",
    )
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.93f)

  Surface(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interactionSource,
    shape = CircleShape,
    color = bg,
    contentColor = fg,
    modifier = modifier.height(48.dp).tactileScale(tactile).testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(5.dp))
      SingleLineAutoSizeText(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f, fill = false),
      )
    }
  }
}

@Composable
internal fun OverlayTransparencySection(
  selectedTransparency: OverlayTransparency,
  onSelectTransparency: (OverlayTransparency) -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("overlay_transparency_card"),
  ) {
    SettingTitleRow(
      icon = Icons.Rounded.Opacity,
      title = stringResource(R.string.overlay_transparency_title),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TransparencyOptionPill(
        label = stringResource(R.string.transparency_opaque),
        icon = Icons.Rounded.Circle,
        selected = selectedTransparency == OverlayTransparency.OPAQUE,
        testTag = "overlay_transparency_opaque_button",
        onClick = { onSelectTransparency(OverlayTransparency.OPAQUE) },
        modifier = Modifier.weight(1f),
      )
      TransparencyOptionPill(
        label = stringResource(R.string.transparency_semi),
        icon = Icons.Rounded.Contrast,
        selected = selectedTransparency == OverlayTransparency.SEMI_TRANSPARENT,
        testTag = "overlay_transparency_semi_button",
        onClick = { onSelectTransparency(OverlayTransparency.SEMI_TRANSPARENT) },
        modifier = Modifier.weight(1f),
      )
      TransparencyOptionPill(
        label = stringResource(R.string.transparency_transparent),
        icon = Icons.Rounded.RadioButtonUnchecked,
        selected = selectedTransparency == OverlayTransparency.TRANSPARENT,
        testTag = "overlay_transparency_transparent_button",
        onClick = { onSelectTransparency(OverlayTransparency.TRANSPARENT) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun TransparencyOptionPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "transBg",
    )
  val fg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "transFg",
    )
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.93f)

  Surface(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interactionSource,
    shape = RoundedCornerShape(20.dp),
    color = bg,
    contentColor = fg,
    modifier = modifier.height(68.dp).tactileScale(tactile).testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.height(4.dp))
      SingleLineAutoSizeText(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun DirectionOptionPill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "dirBg",
    )
  val fg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(150, easing = FastOutSlowInEasing),
      label = "dirFg",
    )
  val interactionSource = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interactionSource, pressedScale = 0.94f)

  Surface(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interactionSource,
    shape = CircleShape,
    color = bg,
    contentColor = fg,
    modifier = modifier.height(48.dp).tactileScale(tactile).testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      SingleLineAutoSizeText(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f, fill = false),
      )
    }
  }
}

@Composable
internal fun BrushSizeSection(
  thicknessPx: Float,
  selectedColor: Color,
  onThicknessChange: (Float) -> Unit,
) {
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = thicknessPx.roundToInt(),
      isActive = sliderMotion.isActive,
    )

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("app_brush_size_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      SettingTitleRow(
        icon = Icons.Rounded.LineWeight,
        title = stringResource(R.string.brush_thickness_label),
      )
      Surface(
        shape = CircleShape,
        color =
          if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
          Modifier.graphicsLayer {
            val s = sliderMotion.badgeScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Text(
          text = stringResource(R.string.unit_px_value, thicknessPx.roundToInt()),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val previewDp =
        with(LocalDensity.current) {
          thicknessPx
            .coerceIn(
              DrawingRepository.MIN_THICKNESS_PX,
              DrawingRepository.MAX_THICKNESS_PX,
            )
            .toDp()
        }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(32.dp).graphicsLayer {
            val s = sliderMotion.dotScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Box(
          modifier =
            Modifier.size(previewDp.coerceIn(2.dp, 30.dp))
              .clip(CircleShape)
              .background(selectedColor)
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
      }

      Slider(
        value = thicknessPx,
        onValueChange = { newValue ->
          sliderHaptics.onStepCandidate(newValue.roundToInt())
          onThicknessChange(newValue)
        },
        valueRange = DrawingRepository.MIN_THICKNESS_PX..DrawingRepository.MAX_THICKNESS_PX,
        interactionSource = sliderInteraction,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = selectedColor,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier =
          Modifier.weight(1f)
            .graphicsLayer {
              scaleX = sliderMotion.trackScaleX()
              scaleY = sliderMotion.trackScaleY()
            }
            .testTag("app_brush_size_slider"),
      )
    }
  }
}

@Composable
internal fun HighlightSizeSection(
  thicknessPx: Float,
  selectedColor: Color,
  opacityAlpha: Float,
  onThicknessChange: (Float) -> Unit,
) {
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = thicknessPx.roundToInt(),
      isActive = sliderMotion.isActive,
    )

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("app_highlight_size_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      SettingTitleRow(
        icon = Icons.Rounded.BorderColor,
        title = stringResource(R.string.highlight_size_label),
      )
      Surface(
        shape = CircleShape,
        color =
          if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
          Modifier.graphicsLayer {
            val s = sliderMotion.badgeScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Text(
          text = stringResource(R.string.unit_px_value, thicknessPx.roundToInt()),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val previewDp =
        with(LocalDensity.current) {
          thicknessPx
            .coerceIn(
              DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
              DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
            )
            .toDp()
        }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(32.dp).graphicsLayer {
            val s = sliderMotion.dotScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Box(
          modifier =
            Modifier.size(width = 24.dp, height = (previewDp * 0.44f).coerceIn(3.dp, 28.dp))
              .background(selectedColor.copy(alpha = opacityAlpha))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
        )
      }

      Slider(
        value = thicknessPx,
        onValueChange = { newValue ->
          sliderHaptics.onStepCandidate(newValue.roundToInt())
          onThicknessChange(newValue)
        },
        valueRange =
          DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX..DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
        interactionSource = sliderInteraction,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = selectedColor.copy(alpha = opacityAlpha.coerceAtLeast(0.35f)),
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier =
          Modifier.weight(1f)
            .graphicsLayer {
              scaleX = sliderMotion.trackScaleX()
              scaleY = sliderMotion.trackScaleY()
            }
            .testTag("app_highlight_size_slider"),
      )
    }
  }
}

@Composable
internal fun HighlightOpacitySection(
  opacityPercent: Int,
  selectedColor: Color,
  onOpacityChange: (Int) -> Unit,
) {
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = opacityPercent,
      isActive = sliderMotion.isActive,
    )
  val alpha = opacityPercent.coerceIn(10, 100) / 100f

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("app_highlight_opacity_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      SettingTitleRow(
        icon = Icons.Rounded.Tonality,
        title = stringResource(R.string.highlight_opacity_label),
      )
      Surface(
        shape = CircleShape,
        color =
          if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
          Modifier.graphicsLayer {
            val s = sliderMotion.badgeScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Text(
          text = "$opacityPercent%",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(32.dp).graphicsLayer {
            val s = sliderMotion.dotScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Box(
          modifier =
            Modifier.size(width = 24.dp, height = 14.dp)
              .background(MaterialTheme.colorScheme.surfaceContainerHighest)
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize().background(selectedColor.copy(alpha = alpha))
          )
        }
      }

      Slider(
        value = opacityPercent.toFloat(),
        onValueChange = { value ->
          val nextPercent = value.roundToInt()
          sliderHaptics.onStepCandidate(nextPercent)
          onOpacityChange(nextPercent)
        },
        valueRange =
          DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT.toFloat()..DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT.toFloat(),
        interactionSource = sliderInteraction,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = selectedColor.copy(alpha = alpha.coerceAtLeast(0.3f)),
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier =
          Modifier.weight(1f)
            .graphicsLayer {
              scaleX = sliderMotion.trackScaleX()
              scaleY = sliderMotion.trackScaleY()
            }
            .testTag("app_highlight_opacity_slider"),
      )
    }
  }
}

@Composable
internal fun EraserSizeSection(
  thicknessPx: Float,
  onThicknessChange: (Float) -> Unit,
) {
  val sliderInteraction = remember { MutableInteractionSource() }
  val sliderMotion = rememberSliderTouchMotion(sliderInteraction)
  val sliderHaptics =
    rememberSliderHaptics(
      currentStep = thicknessPx.roundToInt(),
      isActive = sliderMotion.isActive,
    )

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("app_eraser_size_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          painter = painterResource(id = R.drawable.ic_eraser_tool),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.eraser_size_label),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Surface(
        shape = CircleShape,
        color =
          if (sliderMotion.isActive) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
          Modifier.graphicsLayer {
            val s = sliderMotion.badgeScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Text(
          text = stringResource(R.string.unit_px_value, thicknessPx.roundToInt()),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color =
            if (sliderMotion.isActive) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val clamped =
        thicknessPx.coerceIn(
          DrawingRepository.MIN_ERASER_THICKNESS_PX,
          DrawingRepository.MAX_ERASER_THICKNESS_PX,
        )
      val previewDp =
        (3f + ((clamped - DrawingRepository.MIN_ERASER_THICKNESS_PX) /
          (DrawingRepository.MAX_ERASER_THICKNESS_PX - DrawingRepository.MIN_ERASER_THICKNESS_PX)) *
          26f)
          .dp
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(32.dp).graphicsLayer {
            val s = sliderMotion.dotScale()
            scaleX = s
            scaleY = s
          },
      ) {
        Box(
          modifier =
            Modifier.size(previewDp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceContainerHighest)
              .border(1.5.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
        )
      }

      Slider(
        value = clamped,
        onValueChange = { newValue ->
          sliderHaptics.onStepCandidate(newValue.roundToInt())
          onThicknessChange(newValue)
        },
        valueRange =
          DrawingRepository.MIN_ERASER_THICKNESS_PX..DrawingRepository.MAX_ERASER_THICKNESS_PX,
        interactionSource = sliderInteraction,
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.tertiary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier =
          Modifier.weight(1f)
            .graphicsLayer {
              scaleX = sliderMotion.trackScaleX()
              scaleY = sliderMotion.trackScaleY()
            }
            .testTag("app_eraser_size_slider"),
      )
    }
  }
}

@Composable
internal fun StrokeEraserSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.stroke_eraser_title),
    subtitle = stringResource(R.string.stroke_eraser_subtitle),
    checked = enabled,
    cardTag = "stroke_eraser_card",
    switchTag = "stroke_eraser_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        painter = painterResource(id = R.drawable.ic_eraser_tool),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun GesturesSection(
  activeGestureCount: Int,
  subtitle: String = stringResource(R.string.gestures_subtitle),
  onOpenConfigurator: () -> Unit,
) {
  val btnInteraction = remember { MutableInteractionSource() }
  val btnTactile = rememberTactileMotion(btnInteraction, pressedScale = 0.94f)

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().testTag("gestures_settings_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.BackHand,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.gestures_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
          Text(
            text = stringResource(R.string.gestures_active_count, activeGestureCount),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Button(
        onClick = {
          btnTactile.triggerClickBounce()
          onOpenConfigurator()
        },
        interactionSource = btnInteraction,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .tactileScale(btnTactile)
            .testTag("configure_gestures_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Build,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        SingleLineAutoSizeText(
          text = stringResource(R.string.configure_gestures_button),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
    }
  }
}

internal fun Modifier.openTopDrawerBorder(
  color: Color,
  cornerRadius: Dp = 20.dp,
  strokeWidth: Dp = 1.dp,
): Modifier =
  this.drawWithContent {
    drawContent()
    val strokePx = strokeWidth.toPx()
    if (strokePx > 0f && color.alpha > 0f && size.width > 0f && size.height > 0f) {
      val halfStroke = strokePx * 0.5f
      val r = cornerRadius.toPx().coerceAtMost(size.width * 0.5f).coerceAtMost(size.height)
      val path =
        Path().apply {
          if (r > halfStroke) {
            moveTo(halfStroke, 0f)
            lineTo(halfStroke, size.height - r)
            arcTo(
              rect =
                Rect(
                  left = halfStroke,
                  top = size.height - 2f * r + halfStroke,
                  right = 2f * r - halfStroke,
                  bottom = size.height - halfStroke,
                ),
              startAngleDegrees = 180f,
              sweepAngleDegrees = -90f,
              forceMoveTo = false,
            )
            lineTo(size.width - r, size.height - halfStroke)
            arcTo(
              rect =
                Rect(
                  left = size.width - 2f * r + halfStroke,
                  top = size.height - 2f * r + halfStroke,
                  right = size.width - halfStroke,
                  bottom = size.height - halfStroke,
                ),
              startAngleDegrees = 90f,
              sweepAngleDegrees = -90f,
              forceMoveTo = false,
            )
            lineTo(size.width - halfStroke, 0f)
          } else {
            moveTo(halfStroke, 0f)
            lineTo(halfStroke, size.height - halfStroke)
            lineTo(size.width - halfStroke, size.height - halfStroke)
            lineTo(size.width - halfStroke, 0f)
          }
        }
      drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
      )
    }
  }

@Composable
internal fun ShapeAutoCorrectionSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
  alignToEightAxisEnabled: Boolean = true,
  onToggleAlignToEightAxis: ((Boolean) -> Unit)? = null,
) {
  val hasSubDrawer = onToggleAlignToEightAxis != null
  val drawerExpanded = enabled && hasSubDrawer
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
  val parentBottomCornerDp by
    animateDpAsState(
      targetValue = if (drawerExpanded) 0.dp else 20.dp,
      animationSpec =
        if (drawerExpanded) {
          spring(dampingRatio = 0.56f, stiffness = 380f, visibilityThreshold = Dp.VisibilityThreshold)
        } else {
          spring(dampingRatio = 0.65f, stiffness = 420f, visibilityThreshold = Dp.VisibilityThreshold)
        },
      label = "shapeAutoCorrectionParentBottomCorner",
    )
  val safeParentBottomCornerDp = parentBottomCornerDp.coerceAtLeast(0.dp)
  val parentShape =
    RoundedCornerShape(
      topStart = 20.dp,
      topEnd = 20.dp,
      bottomStart = safeParentBottomCornerDp,
      bottomEnd = safeParentBottomCornerDp,
    )
  val drawerShape =
    RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 20.dp, bottomEnd = 20.dp)

  Column(verticalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.fillMaxWidth()) {
    SettingsToggleCard(
      title = stringResource(R.string.shape_auto_correction_title),
      subtitle = stringResource(R.string.shape_auto_correction_subtitle),
      checked = enabled,
      cardTag = "shape_auto_correction_card",
      switchTag = "shape_auto_correction_switch",
      onToggle = onToggle,
      shape = parentShape,
      border = BorderStroke(1.dp, borderColor),
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      },
    )
    if (onToggleAlignToEightAxis != null) {
      ExpressiveExpandableSection(
        expanded = enabled,
        slideUpFraction = 0.08f,
      ) {
        Surface(
          shape = drawerShape,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = null,
          modifier =
            Modifier.fillMaxWidth()
              .openTopDrawerBorder(
                color = borderColor,
                cornerRadius = 20.dp,
                strokeWidth = 1.dp,
              )
              .testTag("align_to_eight_axis_container"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
          ) {
            SettingsToggleCard(
              title = stringResource(R.string.align_to_eight_axis_title),
              subtitle = stringResource(R.string.align_to_eight_axis_subtitle),
              checked = alignToEightAxisEnabled,
              cardTag = "align_to_eight_axis_card",
              switchTag = "align_to_eight_axis_switch",
              onToggle = onToggleAlignToEightAxis,
              modifier = Modifier.fillMaxWidth(),
              iconContent = {
                Icon(
                  imageVector = Icons.Rounded.Straighten,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
              },
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun AppearanceSubsectionHeader(
  icon: ImageVector,
  title: String,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  Column(
    modifier = modifier.width(IntrinsicSize.Max).padding(top = 2.dp, bottom = 2.dp).testTag(testTag),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(17.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(1.5.dp)
          .clip(CircleShape)
          .background(accentColor.copy(alpha = 0.72f))
    )
  }
}

@Composable
internal fun DoubleClickToCollapseSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
  cardTag: String = "double_click_to_collapse_card",
  switchTag: String = "double_click_to_collapse_switch",
) {
  SettingsToggleCard(
    title = stringResource(R.string.double_click_to_collapse_title),
    subtitle = stringResource(R.string.double_click_to_collapse_subtitle),
    checked = enabled,
    cardTag = cardTag,
    switchTag = switchTag,
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.TouchApp,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun AutoCollapseOverlaySection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
  cardTag: String = "auto_collapse_overlay_card",
  switchTag: String = "auto_collapse_overlay_switch",
) {
  SettingsToggleCard(
    title = stringResource(R.string.auto_collapse_overlay_title),
    subtitle = stringResource(R.string.auto_collapse_overlay_subtitle),
    checked = enabled,
    cardTag = cardTag,
    switchTag = switchTag,
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.Timer,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun ExpandedOverlaySubsectionHeader(testTag: String = "appearance_subsection_expanded_overlay") {
  AppearanceSubsectionHeader(
    icon = Icons.Rounded.ViewAgenda,
    title = stringResource(R.string.appearance_subsection_expanded_overlay),
    testTag = testTag,
  )
}

@Composable
internal fun CollapsedBubbleSubsectionHeader(testTag: String = "appearance_subsection_collapsed_bubble") {
  AppearanceSubsectionHeader(
    icon = Icons.Rounded.BubbleChart,
    title = stringResource(R.string.appearance_subsection_collapsed_bubble),
    testTag = testTag,
  )
}

