package com.sc.freecanvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.tactileScale
import kotlin.math.roundToInt

private val QuickActionsOutEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val QuickActionsInEasing = CubicBezierEasing(0.32f, 0f, 0.58f, 1f)

internal fun computeQuickActionsAnchorX(
  isLandscape: Boolean,
  isRtl: Boolean,
  anchorRectInRoot: Rect,
  fallbackTopBarWidthPx: Int,
  containerWidthPx: Int,
  menuWidthPx: Int,
  gapPx: Int,
  minEdgePx: Int,
): Int {
  val rawX =
    if (isLandscape) {
      val barRight =
        maxOf(
          fallbackTopBarWidthPx,
          if (anchorRectInRoot.right > 0f) anchorRectInRoot.right.roundToInt() else 0,
        )
      maxOf(minEdgePx, barRight + gapPx)
    } else if (isRtl) {
      val rightEdge =
        if (anchorRectInRoot.width > 0f) anchorRectInRoot.right.roundToInt()
        else if (containerWidthPx > 0) containerWidthPx - minEdgePx
        else minEdgePx + menuWidthPx
      rightEdge - menuWidthPx
    } else {
      val left =
        if (anchorRectInRoot.width > 0f) anchorRectInRoot.left.roundToInt()
        else minEdgePx
      maxOf(minEdgePx, left)
    }
  return if (containerWidthPx > 0) {
    val maxAllowedX = (containerWidthPx - menuWidthPx - minEdgePx).coerceAtLeast(minEdgePx)
    rawX.coerceIn(minEdgePx, maxAllowedX)
  } else {
    maxOf(minEdgePx, rawX)
  }
}

/**
 * Compact anchored Quick Actions dropdown shown on click of the Free Canvas top bar title.
 *
 * Uses a non-consuming [PointerEventPass.Initial] observer so tapping outside closes the menu
 * while passing the touch straight through to the underlying canvas, overlay, or top bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
  isPdfEditMode: Boolean = false,
  canRemovePage: Boolean = false,
  isPdfViewMode: Boolean,
  pdfViewOpenedFromInAppSave: Boolean = false,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  scrollOffsetProvider: () -> Int,
  onDismiss: () -> Unit,
  onSaveNow: () -> Unit,
  onImportToEdit: () -> Unit = {},
  onCenterViewpoint: () -> Unit,
  onAppendPage: () -> Unit,
  onRemovePage: () -> Unit = {},
  onInsertImage: () -> Unit,
  bookmarks: List<FreeCanvasBookmark> = emptyList(),
  isCurrentBookmarked: Boolean = false,
  onJumpToBookmark: (FreeCanvasBookmark) -> Unit = {},
  onAddBookmark: () -> Unit = {},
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
  val gapPx = maxOf(10, with(density) { 12.dp.roundToPx() })
  val minEdgePx = with(density) { 12.dp.roundToPx() }

  var menuBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
  var containerWidthPx by remember { mutableIntStateOf(0) }
  var containerHeightPx by remember { mutableIntStateOf(0) }
  var measuredMenuWidthPx by remember { mutableIntStateOf(0) }
  val estimatedMenuWidthPx = with(density) { 204.dp.roundToPx() }
  val resolvedMenuWidthPx = if (measuredMenuWidthPx > 0) measuredMenuWidthPx else estimatedMenuWidthPx

  val transition = rememberTransition(transitionState = visibleState, label = "quickActionsTransition")
  val panelProgress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          spring(
            dampingRatio = 0.54f,
            stiffness = 360f,
            visibilityThreshold = 0.001f,
          )
        } else {
          tween(durationMillis = 145, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsPanelProgress",
    ) { target ->
      if (target) 1f else 0f
    }
  val panelAlpha by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          tween(durationMillis = 135, easing = QuickActionsOutEasing)
        } else {
          tween(durationMillis = 120, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsPanelAlpha",
    ) { target ->
      if (target) 1f else 0f
    }
  val section0Progress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          spring(
            dampingRatio = 0.62f,
            stiffness = 420f,
            visibilityThreshold = 0.001f,
          )
        } else {
          tween(durationMillis = 85, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsSection0Progress",
    ) { target ->
      if (target) 1f else 0f
    }
  val section1Progress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          tween(durationMillis = 220, delayMillis = 45, easing = QuickActionsOutEasing)
        } else {
          tween(durationMillis = 80, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsSection1Progress",
    ) { target ->
      if (target) 1f else 0f
    }
  val section2Progress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          tween(durationMillis = 240, delayMillis = 85, easing = QuickActionsOutEasing)
        } else {
          tween(durationMillis = 75, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsSection2Progress",
    ) { target ->
      if (target) 1f else 0f
    }
  val section3Progress by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          tween(durationMillis = 240, delayMillis = 120, easing = QuickActionsOutEasing)
        } else {
          tween(durationMillis = 70, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsSection3Progress",
    ) { target ->
      if (target) 1f else 0f
    }
  val sectionBounce1 by
    transition.animateFloat(
      transitionSpec = {
        if (targetState) {
          spring(
            dampingRatio = 0.56f,
            stiffness = 380f,
            visibilityThreshold = 0.001f,
          )
        } else {
          tween(durationMillis = 90, easing = QuickActionsInEasing)
        }
      },
      label = "quickActionsSectionBounce1",
    ) { target ->
      if (target) 1f else 0f
    }

  val appLayoutDirection = LocalLayoutDirection.current
  val isRtl = appLayoutDirection == LayoutDirection.Rtl
  val slideOffsetPx = with(density) { 22.dp.toPx() }
  val itemLiftPx = with(density) { 10.dp.toPx() }
  val origin =
    when {
      isLandscape -> TransformOrigin(0f, 0.12f)
      isRtl -> TransformOrigin(0.86f, 0f)
      else -> TransformOrigin(0.14f, 0f)
    }

  val anchorX =
    computeQuickActionsAnchorX(
      isLandscape = isLandscape,
      isRtl = isRtl,
      anchorRectInRoot = anchorRectInRoot,
      fallbackTopBarWidthPx = fallbackTopBarWidthPx,
      containerWidthPx = containerWidthPx,
      menuWidthPx = resolvedMenuWidthPx,
      gapPx = gapPx,
      minEdgePx = minEdgePx,
    )
  val anchorY =
    if (isLandscape) {
      val top =
        if (anchorRectInRoot.height > 0f) anchorRectInRoot.top.roundToInt()
        else minEdgePx
      maxOf(minEdgePx, top)
    } else {
      val barBottom =
        maxOf(
          fallbackTopBarBottomPx,
          if (anchorRectInRoot.bottom > 0f) anchorRectInRoot.bottom.roundToInt() else 0,
        )
      maxOf(minEdgePx, barBottom + gapPx)
    }

  // Root-aligned LTR box so physical left/top positioning stays anchored inside screen bounds
  // in both English LTR and Persian RTL (while inner text/content respects appLayoutDirection).
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .onSizeChanged { size ->
            if (size.width > 0) containerWidthPx = size.width
            if (size.height > 0) containerHeightPx = size.height
          }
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
          Modifier.absoluteOffset { IntOffset(anchorX, anchorY) }
            .onGloballyPositioned { coords ->
              menuBoundsInRoot = coords.boundsInRoot()
              if (coords.size.width > 0) measuredMenuWidthPx = coords.size.width
            }
            .graphicsLayer {
              val p = panelProgress.coerceIn(-0.04f, 1.24f)
              transformOrigin = origin
              alpha = panelAlpha.coerceIn(0f, 1f)
              if (isLandscape) {
                translationX = (1f - p) * -slideOffsetPx
                scaleX = 0.70f + 0.30f * p
                scaleY = 0.80f + 0.20f * p
              } else {
                translationY = (1f - p) * -slideOffsetPx
                scaleX = 0.84f + 0.16f * p
                scaleY = 0.62f + 0.38f * p
              }
            }
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
          val maxMenuHeightDp =
            if (containerHeightPx > 0) {
              with(density) {
                (containerHeightPx - anchorY - minEdgePx).coerceAtLeast(160).toDp()
              }
            } else {
              520.dp
            }
          val scrollState = rememberScrollState()
          Surface(
            shape = menuShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            tonalElevation = if (blurEnabled) 0.dp else 6.dp,
            shadowElevation = if (blurEnabled) 0.dp else 10.dp,
            modifier =
              Modifier.widthIn(min = 164.dp, max = 204.dp)
                .heightIn(max = maxMenuHeightDp)
                .testTag("free_canvas_quick_actions_menu"),
          ) {
            Column(
              modifier =
                Modifier.liveBackdropBlur(
                  backdrop = backdrop,
                  enabled = blurEnabled,
                  shape = menuShape,
                  scrollOffsetProvider = { scrollOffsetProvider() + scrollState.value },
                )
                  .background(menuTint)
                  .verticalScroll(scrollState)
                  .padding(horizontal = 8.dp, vertical = 7.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              // Category 1: Save
              val showSaveCategory = !(isPdfViewMode && pdfViewOpenedFromInAppSave)
              if (showSaveCategory) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                  modifier =
                    Modifier.graphicsLayer {
                      val p = section0Progress.coerceIn(0f, 1.18f)
                      alpha = section0Progress.coerceIn(0f, 1f)
                      translationY = (1f - p) * -itemLiftPx
                      scaleX = 0.92f + 0.08f * p
                      scaleY = 0.92f + 0.08f * p
                    },
                ) {
                  QuickActionCategoryHeader(
                    icon = Icons.Rounded.Save,
                    title = stringResource(R.string.quick_actions_category_save),
                  )
                  if (isPdfViewMode) {
                    QuickActionMenuButton(
                      icon = Icons.Rounded.UploadFile,
                      label = stringResource(R.string.quick_actions_import_to_edit),
                      testTag = "quick_actions_import_to_edit_button",
                      isPrimary = true,
                      onClick = {
                        onDismiss()
                        onImportToEdit()
                      },
                    )
                  } else {
                    QuickActionMenuButton(
                      icon = Icons.Rounded.Save,
                      label = stringResource(R.string.free_canvas_save_now),
                      testTag = "quick_actions_save_now_button",
                      isPrimary = true,
                      onClick = {
                        onDismiss()
                        onSaveNow()
                      },
                    )
                  }
                }
              }

              // Category 2: Viewpoint (ONLY on Infinite Canvas)
              if (isInfiniteCanvas) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                  modifier =
                    Modifier.graphicsLayer {
                      val a = section1Progress.coerceIn(0f, 1f)
                      val b = sectionBounce1.coerceIn(0f, 1.18f)
                      alpha = a
                      translationY = (1f - b) * -itemLiftPx
                      scaleX = 0.92f + 0.08f * b
                      scaleY = 0.92f + 0.08f * b
                    },
                ) {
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
              }

              // Category 3: Insert (hidden completely in PDF view-only mode)
              val showAppendPage = (isPagedCanvas || isPdfEditMode) && !isPdfViewMode
              val showRemovePage = (isPagedCanvas || isPdfEditMode) && !isPdfViewMode
              val showInsertImage = !isPdfViewMode
              val showInsertCategory = showAppendPage || showRemovePage || showInsertImage
              if (showInsertCategory) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                  modifier =
                    Modifier.graphicsLayer {
                      val a = (if (isInfiniteCanvas) section2Progress else section1Progress).coerceIn(0f, 1f)
                      val b = sectionBounce1.coerceIn(0f, 1.18f)
                      alpha = a
                      translationY = (1f - b) * -itemLiftPx * 1.15f
                      scaleX = 0.91f + 0.09f * b
                      scaleY = 0.91f + 0.09f * b
                    },
                ) {
                  HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                  )
                  QuickActionCategoryHeader(
                    icon = Icons.Rounded.AddBox,
                    title = stringResource(R.string.quick_actions_category_insert),
                  )
                  if (showAppendPage || showRemovePage || showInsertImage) {
                    CompositionLocalProvider(
                      LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                    ) {
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        if (showAppendPage) {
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
                        if (showRemovePage) {
                          QuickActionMenuButton(
                            icon = Icons.Rounded.DeleteOutline,
                            label = stringResource(R.string.quick_actions_remove_page),
                            testTag = "quick_actions_remove_page_button",
                            enabled = canRemovePage,
                            onClick = {
                              onDismiss()
                              onRemovePage()
                            },
                          )
                        }
                        if (showInsertImage) {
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

              // Category 4: Bookmarks
              Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier =
                  Modifier.graphicsLayer {
                    val a =
                      when {
                        isInfiniteCanvas && showInsertCategory -> section3Progress
                        isInfiniteCanvas || showInsertCategory -> section2Progress
                        else -> section1Progress
                      }.coerceIn(0f, 1f)
                    val b = sectionBounce1.coerceIn(0f, 1.18f)
                    alpha = a
                    translationY = (1f - b) * -itemLiftPx * 1.2f
                    scaleX = 0.91f + 0.09f * b
                    scaleY = 0.91f + 0.09f * b
                  },
              ) {
                HorizontalDivider(
                  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                QuickActionCategoryHeader(
                  icon = Icons.Rounded.Bookmarks,
                  title = stringResource(R.string.free_canvas_save_info_bookmarks),
                )
                if (bookmarks.isNotEmpty()) {
                  CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                  ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                      ) {
                        bookmarks.forEach { bookmark ->
                          QuickActionBookmarkButton(
                            label = bookmark.name,
                            testTag = "quick_actions_bookmark_item_${bookmark.id}",
                            onClick = {
                              onDismiss()
                              onJumpToBookmark(bookmark)
                            },
                          )
                        }
                      }
                      Spacer(modifier = Modifier.height(6.dp))
                      QuickActionMenuButton(
                        icon =
                          if (isCurrentBookmarked) Icons.Rounded.BookmarkRemove
                          else Icons.Rounded.Add,
                        label =
                          stringResource(
                            if (isCurrentBookmarked) R.string.quick_actions_remove_bookmark
                            else R.string.quick_actions_add_bookmark
                          ),
                        testTag =
                          if (isCurrentBookmarked) "quick_actions_remove_bookmark_button"
                          else "quick_actions_add_bookmark_button",
                        onClick = {
                          onDismiss()
                          onAddBookmark()
                        },
                      )
                    }
                  }
                } else {
                  QuickActionMenuButton(
                    icon =
                      if (isCurrentBookmarked) Icons.Rounded.BookmarkRemove
                      else Icons.Rounded.Add,
                    label =
                      stringResource(
                        if (isCurrentBookmarked) R.string.quick_actions_remove_bookmark
                        else R.string.quick_actions_add_bookmark
                      ),
                    testTag =
                      if (isCurrentBookmarked) "quick_actions_remove_bookmark_button"
                      else "quick_actions_add_bookmark_button",
                    onClick = {
                      onDismiss()
                      onAddBookmark()
                    },
                  )
                }
              }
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
  val headerColor = MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    modifier = Modifier.padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
      color = headerColor,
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
  isPrimary: Boolean = false,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interaction, pressedScale = 0.95f)
  val containerColor =
    if (isPrimary) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.secondaryContainer
  val contentColor =
    if (isPrimary) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSecondaryContainer
  val resolvedContainer = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
  val resolvedContent = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
  val border =
    if (isPrimary) null
    else BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = if (enabled) 0.22f else 0.12f))
  Surface(
    enabled = enabled,
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interaction,
    shape = CircleShape,
    color = resolvedContainer,
    contentColor = resolvedContent,
    border = border,
    shadowElevation = if (!enabled) 0.dp else if (isPrimary) 2.dp else 3.dp,
    modifier =
      Modifier.fillMaxWidth()
        .tactileScale(tactile)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Start,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun QuickActionBookmarkButton(
  label: String,
  testTag: String,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val tactile = rememberTactileMotion(interaction, pressedScale = 0.95f)
  Surface(
    onClick = {
      tactile.triggerClickBounce()
      onClick()
    },
    interactionSource = interaction,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.80f),
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)),
    shadowElevation = 0.dp,
    modifier =
      Modifier.fillMaxWidth()
        .tactileScale(tactile)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Start,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
