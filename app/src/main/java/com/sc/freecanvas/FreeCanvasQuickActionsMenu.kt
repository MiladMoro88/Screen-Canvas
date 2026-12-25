package com.sc.freecanvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import kotlin.math.roundToInt

private val QuickActionsOutEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val QuickActionsInEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

/**
 * Compact anchored Quick Actions dropdown shown on long-press of the Free Canvas top bar title.
 *
 * Uses a non-consuming [PointerEventPass.Initial] observer so tapping outside closes the menu
 * while passing the touch straight through to the underlying canvas, overlay, or top bar.
 */
@Composable
internal fun FreeCanvasQuickActionsMenu(
  visible: Boolean,
  visibleState: MutableTransitionState<Boolean>,
  isLandscape: Boolean,
  anchorRectInRoot: Rect,
  fallbackTopBarBottomPx: Int,
  fallbackTopBarWidthPx: Int,
  isInfiniteCanvas: Boolean,
  isPagedCanvas: Boolean,
  isPdfViewMode: Boolean,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  scrollOffsetProvider: () -> Int,
  onDismiss: () -> Unit,
  onSaveNow: () -> Unit,
  onCenterViewpoint: () -> Unit,
  onAppendPage: () -> Unit,
  onInsertImage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!visibleState.currentState && !visibleState.targetState) return

  val density = LocalDensity.current
  val blurEnabled = !disableBlur && backdrop != null
  val menuShape = RoundedCornerShape(22.dp)
  val menuTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.98f
    )
  val gapPx = with(density) { 8.dp.roundToPx() }
  val minEdgePx = with(density) { 12.dp.roundToPx() }

  var menuBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

  val transition = updateTransition(transitionState = visibleState, label = "quickActionsTransition")
  val panelProgress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          spring(dampingRatio = 0.84f, stiffness = 460f)
        } else {
          tween(durationMillis = 155, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsPanelProgress",
    ) { target ->
      if (target) 1f else 0f
    }
  val contentAlpha by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          tween(durationMillis = 180, delayMillis = 45, easing = QuickActionsOutEasing)
        } else {
          tween(durationMillis = 95, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsContentAlpha",
    ) { target ->
      if (target) 1f else 0f
    }

  val slideOffsetPx = with(density) { 14.dp.toPx() }
  val origin = if (isLandscape) TransformOrigin(0f, 0.15f) else TransformOrigin(0.15f, 0f)

  val anchorX =
    if (isLandscape) {
      val barRight =
        if (anchorRectInRoot.right > 0f) anchorRectInRoot.right.roundToInt()
        else fallbackTopBarWidthPx
      maxOf(minEdgePx, barRight + gapPx)
    } else {
      val left =
        if (anchorRectInRoot.width > 0f) anchorRectInRoot.left.roundToInt()
        else minEdgePx
      maxOf(minEdgePx, left)
    }
  val anchorY =
    if (isLandscape) {
      val top =
        if (anchorRectInRoot.height > 0f) anchorRectInRoot.top.roundToInt()
        else minEdgePx
      maxOf(minEdgePx, top)
    } else {
      val barBottom =
        if (anchorRectInRoot.bottom > 0f) anchorRectInRoot.bottom.roundToInt()
        else fallbackTopBarBottomPx
      maxOf(minEdgePx, barBottom + gapPx)
    }

  val appLayoutDirection = LocalLayoutDirection.current

  // Root-aligned LTR box so physical left/top positioning stays pinned to the topbar trigger
  // even when Persian RTL is active (while inner text/content respects appLayoutDirection).
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .then(
            if (visible) {
              Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val downChange = event.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                    if (downChange != null) {
                      val pos = downChange.position
                      val bounds = menuBoundsInRoot
                      if (bounds == null || !bounds.contains(pos)) {
                        // Do NOT consume: let the tap pass straight through underneath.
                        onDismiss()
                      }
                    }
                  }
                }
              }
            } else {
              Modifier
            }
          )
    ) {
      Box(
        modifier =
          Modifier.offset { IntOffset(anchorX, anchorY) }
            .onGloballyPositioned { coords ->
              menuBoundsInRoot = coords.boundsInRoot()
            }
            .graphicsLayer {
              val p = panelProgress.coerceIn(0f, 1.05f)
              transformOrigin = origin
              alpha = (panelProgress.coerceIn(0f, 1f) * 1.15f).coerceIn(0f, 1f)
              if (isLandscape) {
                translationX = (1f - p) * -slideOffsetPx
                scaleX = 0.82f + 0.18f * p
                scaleY = 0.90f + 0.10f * p
              } else {
                translationY = (1f - p) * -slideOffsetPx
                scaleX = 0.90f + 0.10f * p
                scaleY = 0.72f + 0.28f * p
              }
            }
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
          Surface(
            shape = menuShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            tonalElevation = if (blurEnabled) 0.dp else 6.dp,
            shadowElevation = if (blurEnabled) 0.dp else 10.dp,
            modifier =
              Modifier.widthIn(min = 210.dp, max = 248.dp)
                .testTag("free_canvas_quick_actions_menu"),
          ) {
            Column(
              modifier =
                Modifier.liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = blurEnabled,
                  shape = menuShape,
                  scrollOffsetProvider = scrollOffsetProvider,
                )
                  .background(menuTint)
                  .padding(horizontal = 12.dp, vertical = 12.dp)
                  .graphicsLayer { alpha = contentAlpha.coerceIn(0f, 1f) },
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              // Category 1: Save
              QuickActionCategoryHeader(
                icon = Icons.Rounded.Save,
                title = stringResource(R.string.quick_actions_category_save),
              )
              if (!isPdfViewMode) {
                val saveInteraction = remember { MutableInteractionSource() }
                val saveTactile = rememberTactileMotion(saveInteraction, pressedScale = 0.96f)
                Button(
                  onClick = {
                    saveTactile.triggerClickBounce()
                    onDismiss()
                    onSaveNow()
                  },
                  interactionSource = saveInteraction,
                  shape = RoundedCornerShape(14.dp),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                  modifier =
                    Modifier.fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .tactileScale(saveTactile)
                      .testTag("quick_actions_save_now_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = stringResource(R.string.free_canvas_save_now),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              // Category 2: Viewpoint (ONLY on Infinite Canvas)
              if (isInfiniteCanvas) {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                QuickActionCategoryHeader(
                  icon = Icons.Rounded.FilterCenterFocus,
                  title = stringResource(R.string.quick_actions_category_viewpoint),
                )
                QuickActionMenuButton(
                  icon = Icons.Rounded.MyLocation,
                  label = stringResource(R.string.quick_actions_center_viewpoint),
                  testTag = "quick_actions_center_viewpoint_button",
                  onClick = {
                    onDismiss()
                    onCenterViewpoint()
                  },
                )
              }

              // Category 3: Insert
              HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              )
              QuickActionCategoryHeader(
                icon = Icons.Rounded.AddBox,
                title = stringResource(R.string.quick_actions_category_insert),
              )
              if (isPagedCanvas) {
                QuickActionMenuButton(
                  icon = Icons.Rounded.PostAdd,
                  label = stringResource(R.string.quick_actions_append_page),
                  testTag = "quick_actions_append_page_button",
                  onClick = {
                    onDismiss()
                    onAppendPage()
                  },
                )
              }
              QuickActionMenuButton(
                icon = Icons.Rounded.AddPhotoAlternate,
                label = stringResource(R.string.quick_actions_insert_image),
                testTag = "quick_actions_insert_image_button",
                onClick = {
                  onDismiss()
                  onInsertImage()
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionCategoryHeader(
  icon: ImageVector,
  title: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.padding(horizontal = 4.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun QuickActionMenuButton(
  icon: ImageVector,
  label: String,
  testTag: String,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interaction, pressedScale = 0.96f)
  FilledTonalButton(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interaction,
    shape = RoundedCornerShape(14.dp),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .tactileScale(tactile)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
