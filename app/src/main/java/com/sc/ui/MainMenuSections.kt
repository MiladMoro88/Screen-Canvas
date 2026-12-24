package com.sc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BlurLinear
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.ExpressiveExpandableSection
import com.sc.ui.components.SettingsToggleCard
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.bottomCurvedTopBarBorder
import com.sc.ui.components.endCurvedSideBarBorder
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.openTopDrawerBorder
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import com.sc.ui.theme.OverlayStatusActiveBgDark
import com.sc.ui.theme.OverlayStatusActiveBgLight
import com.sc.ui.theme.OverlayStatusActiveBorderDark
import com.sc.ui.theme.OverlayStatusActiveBorderLight
import com.sc.ui.theme.OverlayStatusActiveDotDark
import com.sc.ui.theme.OverlayStatusActiveDotLight
import com.sc.ui.theme.OverlayStatusActiveTextDark
import com.sc.ui.theme.OverlayStatusActiveTextLight
import com.sc.ui.theme.OverlayStatusInactiveBgDark
import com.sc.ui.theme.OverlayStatusInactiveBgLight
import com.sc.ui.theme.OverlayStatusInactiveBorderDark
import com.sc.ui.theme.OverlayStatusInactiveBorderLight
import com.sc.ui.theme.OverlayStatusInactiveDotDark
import com.sc.ui.theme.OverlayStatusInactiveDotLight
import com.sc.ui.theme.OverlayStatusInactiveTextDark
import com.sc.ui.theme.OverlayStatusInactiveTextLight
import kotlinx.coroutines.launch

@Composable
internal fun ScrolledTopAppBar(
  isOverlayActive: Boolean,
  hasOverlayPermission: Boolean,
  disableBlur: Boolean,
  isLandscape: Boolean = false,
  waterMorphActive: Boolean = false,
  waterBlendProvider: () -> Float = { 0f },
  waterLevelNumber: Int = 1,
  waterScore: Int = 0,
  screenBackdrop: BackdropCaptureState?,
  scrollOffsetProvider: () -> Int,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onWidthMeasured: (Int) -> Unit = {},
) {
  val blurEnabled = !disableBlur
  val barShape =
    if (isLandscape) AbsoluteRoundedCornerShape(topRight = 24.dp, bottomRight = 24.dp)
    else RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
  val barTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = scrolledTopBarBackgroundAlpha(disableBlur)
    )
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
  val buttonColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "topBarOverlayBtnBg",
    )
  val buttonContentColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.onSecondary
        else MaterialTheme.colorScheme.onPrimary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "topBarOverlayBtnContent",
    )
  val buttonInteraction = remember { MutableInteractionSource() }
  val buttonTactile = rememberTactileMotion(buttonInteraction, pressedScale = 0.94f)

  if (isLandscape) {
    val overlayBtnDesc =
      if (isOverlayActive) stringResource(R.string.hide_overlay)
      else stringResource(R.string.show_overlay)
    Surface(
      shape = barShape,
      color = Color.Transparent,
      border = null,
      tonalElevation = if (blurEnabled) 0.dp else 6.dp,
      shadowElevation = if (blurEnabled) 0.dp else 6.dp,
      modifier =
        Modifier.fillMaxHeight()
          .width(92.dp)
          .onSizeChanged { onWidthMeasured(it.width) }
          .testTag("scrolled_top_bar"),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .liveBackdropBlur(
              backdrop = screenBackdrop,
              enabled = blurEnabled,
              shape = barShape,
              scrollOffsetProvider = scrollOffsetProvider,
              isDockedScrollChrome = true,
              alwaysLive = true,
            )
            .background(barTint)
            .endCurvedSideBarBorder(
              color = borderColor,
              cornerRadius = 24.dp,
              strokeWidth = 1.dp,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 8.dp, vertical = 14.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(38.dp).testTag("scrolled_top_bar_icon"),
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
            Text(
              text = stringResource(R.string.app_name_landscape_two_line),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              lineHeight = 16.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("scrolled_top_bar_title"),
            )
          }

          FilledTonalIconButton(
            onClick = {
              buttonTactile.triggerClickBounce()
              if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
            },
            interactionSource = buttonInteraction,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = buttonColor,
                contentColor = buttonContentColor,
              ),
            modifier =
              Modifier.size(48.dp)
                .tactileScale(buttonTactile)
                .semantics { contentDescription = overlayBtnDesc }
                .testTag("scrolled_top_bar_overlay_button"),
          ) {
            AnimatedPlayStopIcon(isOverlayActive = isOverlayActive, iconSize = 20.dp)
          }
        }
      }
    }
    return
  }

  Surface(
    shape = barShape,
    color = Color.Transparent,
    border = null,
    tonalElevation = if (blurEnabled) 0.dp else 6.dp,
    shadowElevation = if (blurEnabled) 0.dp else 6.dp,
    modifier =
      Modifier.fillMaxWidth()
        .onSizeChanged { onWidthMeasured(0) }
        .testTag("scrolled_top_bar"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .liveBackdropBlur(
            backdrop = screenBackdrop,
            enabled = blurEnabled,
            shape = barShape,
            scrollOffsetProvider = scrollOffsetProvider,
            isDockedScrollChrome = true,
            alwaysLive = true,
          )
          .background(barTint)
          .bottomCurvedTopBarBorder(
            color = borderColor,
            cornerRadius = 24.dp,
            strokeWidth = 1.dp,
          )
          .statusBarsPadding()
          .padding(horizontal = if (waterMorphActive) 12.dp else 14.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        // Screen Canvas sticky bar content (cross-fades purely inside graphicsLayer with 0 recompositions)
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.Center)
              .graphicsLayer {
                alpha =
                  if (waterMorphActive) (1f - waterBlendProvider().coerceIn(0f, 1f)).coerceIn(0f, 1f)
                  else 1f
              },
        ) {
          Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (waterMorphActive) 8.dp else 10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier =
                Modifier.size(if (waterMorphActive) 36.dp else 38.dp)
                  .testTag("scrolled_top_bar_icon"),
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier =
                if (!waterMorphActive) Modifier.testTag("scrolled_top_bar_title") else Modifier,
            )
          }

          Button(
            onClick = {
              buttonTactile.triggerClickBounce()
              if (hasOverlayPermission) onToggleOverlay() else onRequestOverlayPermission()
            },
            enabled = !waterMorphActive,
            interactionSource = buttonInteraction,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = buttonColor,
                contentColor = buttonContentColor,
                disabledContainerColor = buttonColor,
                disabledContentColor = buttonContentColor,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier =
              Modifier.align(Alignment.CenterEnd)
                .heightIn(min = 48.dp)
                .tactileScale(buttonTactile)
                .graphicsLayer {
                  if (waterMorphActive) {
                    alpha = (1f - waterBlendProvider().coerceIn(0f, 1f) * 1.35f).coerceIn(0f, 1f)
                  }
                }
                .let {
                  if (!waterMorphActive) it.testTag("scrolled_top_bar_overlay_button") else it
                },
          ) {
            AnimatedPlayStopIcon(isOverlayActive = isOverlayActive, iconSize = 18.dp)
            Spacer(modifier = Modifier.width(6.dp))
            SingleLineAutoSizeText(
              text =
                if (isOverlayActive) stringResource(R.string.hide_overlay)
                else stringResource(R.string.show_overlay),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
        }

        // Morph target aligned pixel-for-pixel with WaterCanvasTopBar during Water Canvas launch/close
        if (waterMorphActive) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.Center)
                .graphicsLayer { alpha = waterBlendProvider().coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f).padding(end = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WaterDrop,
                  contentDescription = stringResource(R.string.water_canvas_title),
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.fillMaxSize().padding(7.dp),
                )
              }
              SingleLineAutoSizeText(
                text = stringResource(R.string.water_canvas_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                minVisualFontSizeSp = 10f,
                modifier = Modifier.weight(1f, fill = false),
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(1.dp),
              modifier = Modifier.padding(horizontal = 4.dp),
            ) {
              Text(
                text = stringResource(R.string.water_canvas_level_label, waterLevelNumber),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
              )
              Text(
                text = stringResource(R.string.water_canvas_score_label, waterScore),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
              )
            }

            Row(
              modifier = Modifier.weight(1f).padding(start = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
              FilledTonalIconButton(
                onClick = {},
                enabled = false,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  ),
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
              FilledTonalIconButton(
                onClick = {},
                enabled = false,
                colors =
                  IconButtonDefaults.filledTonalIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.secondary,
                    disabledContentColor = MaterialTheme.colorScheme.onSecondary,
                  ),
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowUpward,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun AnimatedPlayStopIcon(
  isOverlayActive: Boolean,
  iconSize: Dp,
) {
  AnimatedContent(
    targetState = isOverlayActive,
    transitionSpec = {
      (slideInHorizontally(
        initialOffsetX = { -it },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
      ) + fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)))
        .togetherWith(
          slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
          ) + fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing))
        )
        .using(SizeTransform(clip = false) { _, _ -> snap() })
    },
    label = "playStopIconTransition",
  ) { active ->
    Icon(
      imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
internal fun StudioHeaderCard(
  isOverlayActive: Boolean,
  hasOverlayPermission: Boolean,
  morphToWaterCanvas: Boolean = false,
  onToggleOverlay: () -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onOpenFreeCanvas: () -> Unit,
  onFreeCanvasBoundsChanged: (Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  val buttonColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.primary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnBg",
    )
  val buttonContentColor by
    animateColorAsState(
      targetValue =
        if (isOverlayActive) MaterialTheme.colorScheme.onSecondary
        else MaterialTheme.colorScheme.onPrimary,
      animationSpec = tween(140, easing = FastOutSlowInEasing),
      label = "overlayBtnContent",
    )
  val buttonInteraction = remember { MutableInteractionSource() }
  val buttonTactile = rememberTactileMotion(buttonInteraction, pressedScale = 0.95f)
  val freeCanvasInteraction = remember { MutableInteractionSource() }
  val freeCanvasTactile = rememberTactileMotion(freeCanvasInteraction, pressedScale = 0.95f)

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 4.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(22.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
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
            label = "studioHeaderIconMorph",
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
              Icon(
                painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                contentDescription = stringResource(R.string.app_name),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
          }
        }
        Column {
          AnimatedContent(
            targetState = morphToWaterCanvas,
            transitionSpec = {
              (slideInVertically { it / 2 } + fadeIn(tween(240)))
                .togetherWith(slideOutVertically { -it / 2 } + fadeOut(tween(180)))
            },
            label = "studioHeaderTitleMorph",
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

      val animScope = rememberCoroutineScope()
      val brushWiggleRot = remember { Animatable(0f) }
      val statusDrawerBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
      val statusOverlapDp = 27.dp

      Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .zIndex(0f)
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
                .zIndex(1f)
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
        val drawerPlaceable = measurables[0].measure(constraints.copy(minHeight = 0))
        val buttonPlaceable = measurables[1].measure(constraints.copy(minHeight = 0))
        val drawerTopPx = buttonPlaceable.height / 2
        val totalHeight = maxOf(buttonPlaceable.height, drawerTopPx + drawerPlaceable.height)
        layout(constraints.maxWidth, totalHeight) {
          drawerPlaceable.placeRelative(0, drawerTopPx)
          buttonPlaceable.placeRelative(0, 0)
        }
      }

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
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
          ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .onGloballyPositioned { coords -> onFreeCanvasBoundsChanged(coords.boundsInRoot()) }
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
            modifier =
              Modifier.size(22.dp).graphicsLayer { rotationZ = brushWiggleRot.value },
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
    }
  }
}

@Composable
internal fun OverlayStatusPill(isOverlayActive: Boolean) {
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val targetBg =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveBgDark
      isOverlayActive -> OverlayStatusActiveBgLight
      isDark -> OverlayStatusInactiveBgDark
      else -> OverlayStatusInactiveBgLight
    }
  val targetBorder =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveBorderDark
      isOverlayActive -> OverlayStatusActiveBorderLight
      isDark -> OverlayStatusInactiveBorderDark
      else -> OverlayStatusInactiveBorderLight
    }
  val targetDot =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveDotDark
      isOverlayActive -> OverlayStatusActiveDotLight
      isDark -> OverlayStatusInactiveDotDark
      else -> OverlayStatusInactiveDotLight
    }
  val targetText =
    when {
      isOverlayActive && isDark -> OverlayStatusActiveTextDark
      isOverlayActive -> OverlayStatusActiveTextLight
      isDark -> OverlayStatusInactiveTextDark
      else -> OverlayStatusInactiveTextLight
    }

  val bgColor by
    animateColorAsState(
      targetValue = targetBg,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillBg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = targetBorder,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillBorder",
    )
  val dotColor by
    animateColorAsState(
      targetValue = targetDot,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillDot",
    )
  val textColor by
    animateColorAsState(
      targetValue = targetText,
      animationSpec = tween(160, easing = FastOutSlowInEasing),
      label = "statusPillText",
    )

  Surface(
    shape = CircleShape,
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier.testTag("overlay_status_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
      Box(
        modifier =
          Modifier.size(8.dp)
            .clip(CircleShape)
            .background(dotColor)
            .testTag("overlay_status_dot")
      )
      Text(
        text =
          if (isOverlayActive) stringResource(R.string.overlay_status_active)
          else stringResource(R.string.overlay_status_inactive),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VersionLabelPillButton(
  versionName: String,
  easterEggDiscovered: Boolean,
  canForgetEasterEgg: Boolean,
  onClickUnlock: () -> Unit,
  onLongPressForget: () -> Unit,
) {
  var flashHoldActive by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val latestOnClickUnlock by rememberUpdatedState(onClickUnlock)
  val latestOnLongPressForget by rememberUpdatedState(onLongPressForget)

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
  ) {
    key(easterEggDiscovered, canForgetEasterEgg) {
      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val pillTactile = rememberTactileMotion(interactionSource, pressedScale = 0.94f)
      val showHighlight = isPressed || flashHoldActive
      val highlightAlpha by
        androidx.compose.animation.core.animateFloatAsState(
          targetValue = if (showHighlight) 1f else 0f,
          animationSpec =
            tween(
              durationMillis = if (showHighlight) 130 else 220,
              easing = FastOutSlowInEasing,
            ),
          label = "versionLabelHighlightAlpha",
        )
      val pillBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f * highlightAlpha)
      val labelColor =
        lerp(
          MaterialTheme.colorScheme.onSurfaceVariant,
          MaterialTheme.colorScheme.onSecondaryContainer,
          highlightAlpha,
        )

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.heightIn(min = 48.dp)
            .tactileScale(pillTactile)
            .clip(CircleShape)
            .background(pillBg)
            .combinedClickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Button,
              onClick = {
                pillTactile.triggerClickBounce()
                scope.launch {
                  flashHoldActive = true
                  kotlinx.coroutines.delay(140L)
                  flashHoldActive = false
                }
                latestOnClickUnlock()
              },
              onLongClick = {
                if (canForgetEasterEgg) {
                  latestOnLongPressForget()
                }
              },
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("app_version_text"),
      ) {
        Text(
          text = stringResource(R.string.app_version_text, versionName),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Medium,
          color = labelColor,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
internal fun ScreenAlwaysOnSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.screen_always_on_title),
    subtitle = stringResource(R.string.screen_always_on_subtitle),
    checked = enabled,
    cardTag = "screen_always_on_card",
    switchTag = "screen_always_on_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.BrightnessHigh,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun AutoHideTopBarSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.auto_hide_topbar_title),
    subtitle = stringResource(R.string.auto_hide_topbar_subtitle),
    checked = enabled,
    cardTag = "auto_hide_topbar_card",
    switchTag = "auto_hide_topbar_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.VerticalAlignTop,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun RotateScreenIndependentlySection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.rotate_screen_independently_title),
    subtitle = stringResource(R.string.rotate_screen_independently_subtitle),
    checked = enabled,
    cardTag = "rotate_screen_independently_card",
    switchTag = "rotate_screen_independently_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.ScreenRotation,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun EnableBlurSection(
  enabled: Boolean,
  enhancedBlurEnabled: Boolean,
  onToggleEnableBlur: (Boolean) -> Unit,
  onToggleEnhancedBlur: (Boolean) -> Unit,
) {
  val borderColor = MaterialTheme.colorScheme.outlineVariant
  val parentBottomCornerDp by
    animateDpAsState(
      targetValue = if (enabled) 0.dp else 20.dp,
      animationSpec =
        if (enabled) {
          spring(dampingRatio = 0.56f, stiffness = 380f, visibilityThreshold = Dp.VisibilityThreshold)
        } else {
          spring(dampingRatio = 0.65f, stiffness = 420f, visibilityThreshold = Dp.VisibilityThreshold)
        },
      label = "enableBlurParentBottomCorner",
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
      title = stringResource(R.string.disable_blur_title),
      subtitle = stringResource(R.string.disable_blur_subtitle),
      checked = enabled,
      cardTag = "enable_blur_card",
      switchTag = "enable_blur_switch",
      onToggle = onToggleEnableBlur,
      shape = parentShape,
      border = BorderStroke(1.dp, borderColor),
      iconContent = {
        Icon(
          imageVector = Icons.Rounded.BlurOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      },
    )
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
            .testTag("enhanced_blur_container"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
          SettingsToggleCard(
            title = stringResource(R.string.enhanced_blur_title),
            subtitle = stringResource(R.string.enhanced_blur_subtitle),
            checked = enhancedBlurEnabled,
            cardTag = "enhanced_blur_card",
            switchTag = "enhanced_blur_switch",
            onToggle = onToggleEnhancedBlur,
            modifier = Modifier.fillMaxWidth(),
            iconContent = {
              Icon(
                imageVector = Icons.Rounded.BlurLinear,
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

@Composable
internal fun ToggleEasterEggSection(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  SettingsToggleCard(
    title = stringResource(R.string.toggle_easter_egg_title),
    subtitle = stringResource(R.string.toggle_easter_egg_subtitle),
    checked = enabled,
    cardTag = "toggle_easter_egg_card",
    switchTag = "toggle_easter_egg_switch",
    onToggle = onToggle,
    iconContent = {
      Icon(
        imageVector = Icons.Rounded.WaterDrop,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    },
  )
}

@Composable
internal fun OverlayPermissionCard(
  visible: Boolean,
  onRequestOverlayPermission: () -> Unit,
) {
  com.sc.ui.components.ExpressiveExpandableSection(
    expanded = visible,
    slideUpFraction = 0.12f,
    modifier = Modifier.fillMaxWidth(),
  ) {
    val permInteraction = remember { MutableInteractionSource() }
    val permTactile = rememberTactileMotion(permInteraction, pressedScale = 0.94f)
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = Modifier.fillMaxWidth().testTag("overlay_permission_card"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.overlay_permission_title),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = stringResource(R.string.overlay_permission_body),
          style = MaterialTheme.typography.bodyMedium,
        )
        Button(
          onClick = {
            permTactile.triggerClickBounce()
            onRequestOverlayPermission()
          },
          interactionSource = permInteraction,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.tertiary,
              contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
          modifier =
            Modifier.height(48.dp)
              .tactileScale(permTactile)
              .testTag("grant_overlay_permission_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SingleLineAutoSizeText(
            text = stringResource(R.string.grant_overlay_permission),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
      }
    }
  }
}
