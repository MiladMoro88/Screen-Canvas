package com.sc.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sc.R
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasSlotPreview
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.ui.components.ExpressiveExpandSizeSpring
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.openTopDrawerBorder
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import com.sc.ui.components.verticalScrollEdgeFade
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
internal fun CardSectionHeader(
  icon: ImageVector,
  title: String,
  modifier: Modifier = Modifier,
  dividerColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(
      modifier = Modifier.width(IntrinsicSize.Max),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(1.5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
      )
    }
    HorizontalDivider(
      thickness = 1.dp,
      color = dividerColor,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
  }
}

@Composable
internal fun WelcomeCard(
  morphToWaterCanvas: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "welcomeCardGradient")
  val orbitPhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 10500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "welcomeGradientOrbitPhase",
    )

  val baseColor = MaterialTheme.colorScheme.surfaceContainer
  val primaryAccent = MaterialTheme.colorScheme.primaryContainer
  val tertiaryAccent = MaterialTheme.colorScheme.tertiaryContainer
  val primaryColor = MaterialTheme.colorScheme.primary
  val isDark = baseColor.luminance() < 0.5f

  val brightestStop =
    remember(baseColor, primaryAccent, primaryColor, isDark) {
      lerp(primaryAccent, primaryColor, if (isDark) 0.28f else 0.18f).copy(
        alpha = if (isDark) 0.62f else 0.72f
      )
    }
  val middleStop =
    remember(baseColor, tertiaryAccent, isDark) {
      lerp(baseColor, tertiaryAccent, if (isDark) 0.34f else 0.38f).copy(alpha = 0.85f)
    }
  val farStop =
    remember(baseColor, primaryAccent, isDark) {
      lerp(baseColor, primaryAccent, if (isDark) 0.12f else 0.14f)
    }

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = baseColor,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth().testTag("welcome_card"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth().drawBehind {
          val w = size.width.coerceAtLeast(1f)
          val h = size.height.coerceAtLeast(1f)
          val orbitX = 0.5f + 0.52f * cos(orbitPhase)
          val orbitY = 0.5f + 0.52f * sin(orbitPhase)
          val oppX = 1f - orbitX
          val oppY = 1f - orbitY
          drawRect(
            brush =
              Brush.linearGradient(
                colorStops =
                  arrayOf(
                    0.0f to brightestStop,
                    0.46f to middleStop,
                    1.0f to farStop,
                  ),
                start = Offset(orbitX * w, orbitY * h),
                end = Offset(oppX * w, oppY * h),
              )
          )
        }
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(54.dp),
        ) {
          AnimatedContent(
            targetState = morphToWaterCanvas,
            transitionSpec = {
              fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "welcomeIconMorph",
          ) { isWater ->
            if (isWater) {
              Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = stringResource(R.string.water_canvas_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                  Modifier.fillMaxSize()
                    .padding(11.dp)
                    .testTag("water_canvas_launch_transition"),
              )
            } else {
              val context = LocalContext.current
              val launcherBgDrawable =
                remember(context) {
                  ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.mutate()
                }
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .drawBehind {
                      launcherBgDrawable?.let { bg ->
                        drawIntoCanvas { canvas ->
                          bg.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                          bg.draw(canvas.nativeCanvas)
                        }
                      }
                    }
                    .testTag("welcome_app_icon_color"),
              ) {
                Image(
                  painter = painterResource(id = R.drawable.ic_launcher_foreground),
                  contentDescription = stringResource(R.string.app_name),
                  contentScale = ContentScale.Fit,
                  modifier =
                    Modifier.fillMaxSize()
                      .graphicsLayer {
                        scaleX = 1.45f
                        scaleY = 1.45f
                      },
                )
              }
            }
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          AnimatedContent(
            targetState = morphToWaterCanvas,
            transitionSpec = {
              (slideInVertically { it / 2 } + fadeIn(tween(240)))
                .togetherWith(slideOutVertically { -it / 2 } + fadeOut(tween(180)))
            },
            label = "welcomeTitleMorph",
          ) { isWater ->
            Text(
              text =
                if (isWater) stringResource(R.string.water_canvas_title)
                else stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("studio_header_title"),
            )
          }
          Text(
            text = stringResource(R.string.studio_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
internal fun OverlayCard(
  isOverlayActive: Boolean,
  hasOverlayPermission: Boolean,
  overlayDirection: OverlayDirection,
  horizontalLeftToRight: Boolean,
  overlaySize: OverlaySize,
  overlayTransparency: OverlayTransparency,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val buttonColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.tertiary
        else MaterialTheme.colorScheme.secondary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnBg",
    )
  val buttonContentColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.onTertiary
        else MaterialTheme.colorScheme.onSecondary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnContent",
    )
  val buttonInteraction = remember { MutableInteractionSource() }
  val buttonTactile = rememberTactileMotion(buttonInteraction, pressedScale = 0.95f)
  val statusDrawerBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
  val statusOverlapDp = 27.dp
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val previewOverlapDp = if (isLandscape) 34.dp else 44.dp

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth().testTag("overlay_card"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CardSectionHeader(
        icon = Icons.Rounded.Layers,
        title = stringResource(R.string.overlay_card_title),
      )

      Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
          OverlayScreenPreview(
            overlayDirection = overlayDirection,
            horizontalLeftToRight = horizontalLeftToRight,
            overlaySize = overlaySize,
            overlayTransparency = overlayTransparency,
            modifier = Modifier.zIndex(0f),
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .zIndex(1f)
                .openTopDrawerBorder(
                  color = statusDrawerBorderColor,
                  cornerRadius = 20.dp,
                  strokeWidth = 1.dp,
                )
                .testTag("overlay_status_container")
                .padding(
                  start = 12.dp,
                  end = 12.dp,
                  top = statusOverlapDp + 6.dp,
                  bottom = 6.dp,
                ),
          ) {
            OverlayStatusPill(isOverlayActive = isOverlayActive)
          }

          Button(
            onClick = {
              buttonTactile.triggerClickBounce()
              if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
            },
            interactionSource = buttonInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = buttonColor,
                contentColor = buttonContentColor,
              ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .height(54.dp)
                .zIndex(2f)
                .tactileScale(buttonTactile)
                .testTag("launch_overlay_button"),
          ) {
            AnimatedPlayStopIcon(isOverlayActive = isOverlayActive, iconSize = 22.dp)
            Spacer(modifier = Modifier.width(8.dp))
            SingleLineAutoSizeText(
              text =
                if (isOverlayActive) stringResource(R.string.stop_overlay)
                else stringResource(R.string.launch_overlay),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
        },
      ) { measurables, constraints ->
        val previewPlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val drawerPlaceable = measurables[1].measure(constraints.copy(minHeight = 0))
        val buttonPlaceable = measurables[2].measure(constraints.copy(minHeight = 0))
        val overlapPx = previewOverlapDp.roundToPx().coerceAtMost(previewPlaceable.height / 2)
        val buttonTopPx = (previewPlaceable.height - overlapPx).coerceAtLeast(0)
        val drawerTopPx = buttonTopPx + buttonPlaceable.height / 2
        val totalHeight =
          maxOf(previewPlaceable.height, buttonTopPx + buttonPlaceable.height, drawerTopPx + drawerPlaceable.height)
        val previewX = ((constraints.maxWidth - previewPlaceable.width) / 2).coerceAtLeast(0)
        layout(constraints.maxWidth, totalHeight) {
          previewPlaceable.placeRelative(previewX, 0)
          drawerPlaceable.placeRelative(0, drawerTopPx)
          buttonPlaceable.placeRelative(0, buttonTopPx)
        }
      }
    }
  }
}

@Composable
internal fun OverlayScreenPreview(
  overlayDirection: OverlayDirection,
  horizontalLeftToRight: Boolean,
  overlaySize: OverlaySize,
  overlayTransparency: OverlayTransparency,
  modifier: Modifier = Modifier,
) {
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val frameWidth by
    animateDpAsState(
      targetValue = if (isLandscape) 166.dp else 108.dp,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
      label = "overlayPreviewFrameW",
    )
  val frameHeight by
    animateDpAsState(
      targetValue = if (isLandscape) 94.dp else 134.dp,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
      label = "overlayPreviewFrameH",
    )

  val isVertical = overlayDirection == OverlayDirection.VERTICAL
  val targetLongDp =
    when (overlaySize) {
      OverlaySize.SMALL -> 44.dp
      OverlaySize.MEDIUM -> 58.dp
      OverlaySize.BIG -> 72.dp
    }
  val targetShortDp =
    when (overlaySize) {
      OverlaySize.SMALL -> 11.dp
      OverlaySize.MEDIUM -> 14.dp
      OverlaySize.BIG -> 17.dp
    }
  val pillWidth by
    animateDpAsState(
      targetValue = if (isVertical) targetShortDp else targetLongDp,
      animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
      label = "overlayPreviewPillW",
    )
  val pillHeight by
    animateDpAsState(
      targetValue = if (isVertical) targetLongDp else targetShortDp,
      animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
      label = "overlayPreviewPillH",
    )
  val targetPillAlpha =
    when (overlayTransparency) {
      OverlayTransparency.OPAQUE -> 0.96f
      OverlayTransparency.SEMI_TRANSPARENT -> 0.56f
      OverlayTransparency.TRANSPARENT -> 0.24f
    }
  val pillAlpha by
    animateFloatAsState(
      targetValue = targetPillAlpha,
      animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      label = "overlayPreviewPillAlpha",
    )

  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val borderColor = if (isDark) Color(0xFF52525B) else Color(0xFF6B7280)
  val screenBgTop = MaterialTheme.colorScheme.surfaceContainerHighest
  val screenBgBottom = MaterialTheme.colorScheme.surfaceContainerLow
  val accentGlow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.24f else 0.34f)
  val genericBlockColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.14f else 0.11f)
  val pillFillColor =
    lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, 0.42f)
  val pillBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
  val deviceShape = RoundedCornerShape(22.dp)

  BoxWithConstraints(
    modifier =
      modifier
        .size(width = frameWidth, height = frameHeight)
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
          drawContent()
          drawRect(
            brush =
              Brush.verticalGradient(
                0.0f to Color.White,
                0.44f to Color.White,
                0.96f to Color.Transparent,
                1.0f to Color.Transparent,
              ),
            blendMode = BlendMode.DstIn,
          )
        }
        .clip(deviceShape)
        .background(Brush.verticalGradient(listOf(screenBgTop, screenBgBottom)))
        .drawBehind {
          drawCircle(
            color = accentGlow,
            radius = size.maxDimension * 0.52f,
            center = Offset(size.width * 0.30f, size.height * 0.25f),
          )
        }
        .border(width = 1.6.dp, color = borderColor, shape = deviceShape)
        .testTag("overlay_screen_preview"),
  ) {
    val density = LocalDensity.current
    val edgeInsetDp = 7.dp
    val topBarOffsetDp = 12.dp

    // Minimal generic device UI silhouette (purely aesthetic)
    Box(
      modifier =
        Modifier.align(Alignment.TopCenter)
          .padding(top = 6.dp)
          .size(width = 24.dp, height = 3.5.dp)
          .clip(CircleShape)
          .background(genericBlockColor),
    )
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(start = 14.dp, end = 24.dp, top = if (isLandscape) 26.dp else 34.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth(0.74f)
            .height(if (isLandscape) 12.dp else 16.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(genericBlockColor),
      )
      Box(
        modifier =
          Modifier.fillMaxWidth(0.52f)
            .height(if (isLandscape) 9.dp else 12.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(genericBlockColor.copy(alpha = genericBlockColor.alpha * 0.72f)),
      )
    }

    // Adaptive floating pill indicator (no buttons)
    val availW = maxWidth
    val availH = maxHeight
    val targetXPx =
      with(density) {
        when {
          isVertical -> (availW - pillWidth - edgeInsetDp).toPx()
          horizontalLeftToRight -> edgeInsetDp.toPx()
          else -> (availW - pillWidth - edgeInsetDp).toPx()
        }
      }
    val targetYPx =
      with(density) {
        if (isVertical) {
          ((availH - pillHeight) * 0.42f).toPx()
        } else {
          topBarOffsetDp.toPx()
        }
      }
    val animXPx by
      animateFloatAsState(
        targetValue = targetXPx,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 360f),
        label = "overlayPreviewPillX",
      )
    val animYPx by
      animateFloatAsState(
        targetValue = targetYPx,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 360f),
        label = "overlayPreviewPillY",
      )

    Box(
      modifier =
        Modifier.graphicsLayer {
            translationX = animXPx
            translationY = animYPx
            alpha = pillAlpha
          }
          .size(width = pillWidth, height = pillHeight)
          .clip(CircleShape)
          .background(pillFillColor)
          .border(width = 1.dp, color = pillBorderColor, shape = CircleShape)
          .testTag("overlay_preview_pill"),
    )
  }
}

@Composable
internal fun FreeCanvasCard(
  freeCanvasState: FreeCanvasUiState,
  morphToWaterCanvas: Boolean = false,
  hideFreeCanvasButton: Boolean = false,
  onOpenFreeCanvas: () -> Unit,
  onOpenSaveSlot: (slotIndex: Int, originBounds: Rect?) -> Unit,
  onLongPressSaveSlot: (slotIndex: Int) -> Unit = {},
  onClickNew: () -> Unit,
  onFreeCanvasBoundsChanged: (Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val animScope = rememberCoroutineScope()
  val brushWiggleRot = remember { Animatable(0f) }
  val freeCanvasInteraction = remember { MutableInteractionSource() }
  val freeCanvasTactile = rememberTactileMotion(freeCanvasInteraction, pressedScale = 0.95f)
  val newInteraction = remember { MutableInteractionSource() }
  val newTactile = rememberTactileMotion(newInteraction, pressedScale = 0.96f)
  val slotsScrollState = rememberScrollState()

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth().testTag("free_canvas_card"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CardSectionHeader(
        icon = Icons.Rounded.Brush,
        title = stringResource(R.string.free_canvas_card_title),
      )

      // Part 1: Free Canvas launch button with original opening morph animation
      Button(
        onClick = {
          freeCanvasTactile.triggerClickBounce()
          animScope.launch {
            brushWiggleRot.animateTo(-18f, tween(55, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(14f, tween(55, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(-7f, tween(45, easing = FastOutSlowInEasing))
            brushWiggleRot.animateTo(0f, tween(45, easing = FastOutSlowInEasing))
          }
          onOpenFreeCanvas()
        },
        interactionSource = freeCanvasInteraction,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .onGloballyPositioned { coords ->
              val pos = coords.positionInRoot()
              val sz = coords.size
              onFreeCanvasBoundsChanged(
                Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
              )
            }
            .graphicsLayer { alpha = if (hideFreeCanvasButton) 0f else 1f }
            .tactileScale(freeCanvasTactile)
            .testTag("free_canvas_button"),
      ) {
        AnimatedContent(
          targetState = morphToWaterCanvas,
          transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
          label = "freeCanvasBtnIconMorph",
        ) { isWater ->
          Icon(
            imageVector = if (isWater) Icons.Rounded.WaterDrop else Icons.Rounded.Brush,
            contentDescription = null,
            modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = brushWiggleRot.value },
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        SingleLineAutoSizeText(
          text = stringResource(R.string.free_canvas_button),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f, fill = false),
        )
      }

      // Track initially visible save IDs so existing saves render immediately while newly added
      // saves (including the temporary Save 1 on a fresh Free Canvas launch) fade & scale in.
      val initialSlotIds = remember { freeCanvasState.saveSlots.map { it.id }.toSet() }
      var seenSlotIds by remember { mutableStateOf(initialSlotIds) }
      val currentSlotIds = remember(freeCanvasState.saveSlots) { freeCanvasState.saveSlots.map { it.id }.toSet() }
      LaunchedEffect(currentSlotIds) {
        if (currentSlotIds != seenSlotIds) {
          seenSlotIds = currentSlotIds
        }
      }

      // Part 2: Rounded container box listing Free Canvas saves with floating New pill at bottom
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 168.dp, max = 276.dp)
            .animateContentSize(animationSpec = ExpressiveExpandSizeSpring)
            .testTag("main_menu_free_canvas_saves_box"),
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          if (freeCanvasState.saveSlots.isEmpty()) {
            val emptyVisibleState = remember { MutableTransitionState(initialSlotIds.isEmpty()) }.apply { targetState = true }
            androidx.compose.animation.AnimatedVisibility(
              visibleState = emptyVisibleState,
              enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
              exit = fadeOut(tween(150, easing = FastOutSlowInEasing)),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 168.dp)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 72.dp)
                    .testTag("main_menu_free_canvas_empty_saves"),
              ) {
                Text(
                  text = stringResource(R.string.free_canvas_no_saves_message),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          } else {
            Box(
              modifier = Modifier.fillMaxWidth().verticalScrollEdgeFade(slotsScrollState),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .verticalScroll(slotsScrollState)
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                freeCanvasState.saveSlots.forEachIndexed { index, slot ->
                  key(slot.id) {
                    val wasAlreadyPresent = remember(slot.id) { slot.id in seenSlotIds }
                    val rowVisibleState =
                      remember(slot.id) { MutableTransitionState(wasAlreadyPresent) }.apply {
                        targetState = true
                      }
                    AnimatedVisibility(
                      visibleState = rowVisibleState,
                      enter =
                        fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                          scaleIn(
                            initialScale = 0.86f,
                            animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
                          ) +
                          expandVertically(animationSpec = ExpressiveExpandSizeSpring),
                      exit =
                        fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                          scaleOut(targetScale = 0.90f, animationSpec = tween(180)) +
                          shrinkVertically(animationSpec = ExpressiveExpandSizeSpring),
                    ) {
                      MainMenuFreeCanvasSaveRow(
                        index = index,
                        slot = slot,
                        freeCanvasState = freeCanvasState,
                        onClick = { bounds -> onOpenSaveSlot(index, bounds) },
                        onLongPress = { onLongPressSaveSlot(index) },
                      )
                    }
                  }
                }
              }
            }
          }

          // Floating smaller toned-down accent New pill inside the saves box
          Button(
            onClick = {
              newTactile.triggerClickBounce()
              onClickNew()
            },
            interactionSource = newInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
            elevation =
              ButtonDefaults.buttonElevation(
                defaultElevation = 3.dp,
                pressedElevation = 1.dp,
              ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .fillMaxWidth(0.60f)
                .heightIn(min = 48.dp)
                .zIndex(1f)
                .tactileScale(newTactile)
                .testTag("main_menu_free_canvas_new_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text = stringResource(R.string.free_canvas_new_button),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun MainMenuFreeCanvasSaveSlotContent(
  index: Int,
  slot: FreeCanvasSaveSlot,
  freeCanvasState: FreeCanvasUiState,
  previewTestTag: String? = null,
  badgeTestTag: String? = null,
  modifier: Modifier = Modifier,
) {
  val slotTitle =
    slot.name.ifBlank { stringResource(R.string.free_canvas_slot_default_name, index + 1) }

  Row(
    modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    FreeCanvasSlotPreview(
      slot = slot,
      fallbackBackgroundColor = freeCanvasState.canvasBackgroundColor,
      fallbackDecoration = freeCanvasState.pageDecoration,
      fallbackDecorationType = freeCanvasState.pageDecorationType,
      isDarkTheme = freeCanvasState.isDarkTheme,
      preserveBackground = freeCanvasState.preserveCanvasBackground,
      isEmptySlot = false,
      textPaletteColors = freeCanvasState.textPaletteColors,
      importedFonts = freeCanvasState.importedFonts,
      fallbackTextFont = freeCanvasState.defaultTextFont,
      fallbackCustomFontId = freeCanvasState.defaultCustomFontId,
      previewSize = 54.dp,
      modifier = if (previewTestTag != null) Modifier.testTag(previewTestTag) else Modifier,
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Text(
        text = slotTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val isPdf = slot.isPdfDocument
      val badgeContainerColor =
        if (isPdf) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.58f)
        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)
      val badgeContentColor =
        if (isPdf) MaterialTheme.colorScheme.onTertiaryContainer
        else MaterialTheme.colorScheme.onPrimaryContainer
      val badgeBorderColor =
        if (isPdf) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
      val badgeLabel =
        if (isPdf) stringResource(R.string.free_canvas_save_type_pdf)
        else stringResource(R.string.free_canvas_save_type_canvas)
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = badgeContainerColor,
        contentColor = badgeContentColor,
        border = BorderStroke(0.8.dp, badgeBorderColor),
        modifier = if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
          if (isPdf) {
            Icon(
              painter = painterResource(id = R.drawable.ic_save_load_page),
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
          } else {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(14.dp)
                  .border(
                    width = 1.3.dp,
                    color = badgeContentColor,
                    shape = RoundedCornerShape(3.5.dp),
                  ),
            ) {
              Icon(
                imageVector = Icons.Rounded.Brush,
                contentDescription = null,
                modifier = Modifier.size(9.dp),
              )
            }
          }
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainMenuFreeCanvasSaveRow(
  index: Int,
  slot: FreeCanvasSaveSlot,
  freeCanvasState: FreeCanvasUiState,
  onClick: (Rect?) -> Unit,
  onLongPress: () -> Unit = {},
) {
  val slotInteraction = remember(slot.id) { MutableInteractionSource() }
  val slotTactile = rememberTactileMotion(slotInteraction, pressedScale = 0.97f)
  var cardBounds by remember(slot.id) { mutableStateOf<Rect?>(null) }
  val view = androidx.compose.ui.platform.LocalView.current

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)),
    modifier =
      Modifier.fillMaxWidth()
        .onGloballyPositioned { coords ->
          val pos = coords.positionInRoot()
          val sz = coords.size
          cardBounds = Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
        }
        .tactileScale(slotTactile),
  ) {
    MainMenuFreeCanvasSaveSlotContent(
      index = index,
      slot = slot,
      freeCanvasState = freeCanvasState,
      previewTestTag = "main_menu_save_slot_preview_$index",
      badgeTestTag = "main_menu_save_slot_type_badge_$index",
      modifier =
        Modifier.clip(RoundedCornerShape(18.dp))
          .combinedClickable(
            interactionSource = slotInteraction,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = {
              slotTactile.triggerClickBounce()
              onClick(cardBounds)
            },
            onLongClick = {
              view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
              onLongPress()
            },
          )
          .testTag("main_menu_save_slot_$index"),
    )
  }
}
