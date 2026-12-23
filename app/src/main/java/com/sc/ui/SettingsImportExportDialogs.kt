package com.sc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.PopupDragHandleBar
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.liveBackdropBlur
import com.sc.ui.components.rememberSwipeDownDismissState
import com.sc.ui.components.rememberSwipeDownNestedScrollConnection
import com.sc.ui.components.rememberTactileMotion
import com.sc.ui.components.swipeDownDismissHandle
import com.sc.ui.components.tactileScale

@Composable
internal fun ImportExportSettingsDialog(
  resetKey: Any?,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
  onImportSettings: () -> Unit,
  onExportAllSettings: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = resetKey, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState, enabled = true)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 370.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = swipeState.offsetPx
            val totalY = (if (backProgress > 0f) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("import_export_settings_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            alwaysLive = false,
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 2.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .nestedScroll(swipeNestedScroll)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(38.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.ImportExport,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.import_export_settings_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = stringResource(R.string.import_export_settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.size(48.dp).testTag("import_export_settings_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_dialog),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          val importInteraction = remember { MutableInteractionSource() }
          val importTactile = rememberTactileMotion(importInteraction, pressedScale = 0.95f)
          FilledTonalButton(
            onClick = {
              importTactile.triggerClickBounce()
              onImportSettings()
            },
            interactionSource = importInteraction,
            shape = RoundedCornerShape(18.dp),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .tactileScale(importTactile)
                .testTag("import_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.UploadFile,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              SingleLineAutoSizeText(
                text = stringResource(R.string.import_settings_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = stringResource(R.string.import_settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          val exportInteraction = remember { MutableInteractionSource() }
          val exportTactile = rememberTactileMotion(exportInteraction, pressedScale = 0.95f)
          FilledTonalButton(
            onClick = {
              exportTactile.triggerClickBounce()
              onExportAllSettings()
            },
            interactionSource = exportInteraction,
            shape = RoundedCornerShape(18.dp),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .tactileScale(exportTactile)
                .testTag("export_all_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              SingleLineAutoSizeText(
                text = stringResource(R.string.export_all_settings_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = stringResource(R.string.export_all_settings_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun SettingsImportErrorsDialog(
  resetKey: Any?,
  errors: List<SettingsImportError>,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = resetKey, onDismiss = onDismiss)
  val swipeNestedScroll = rememberSwipeDownNestedScrollConnection(swipeState, enabled = true)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 390.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = swipeState.offsetPx
            val totalY = (if (backProgress > 0f) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("settings_import_errors_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            alwaysLive = false,
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 2.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.settings_import_errors_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.settings_import_errors_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 260.dp)
              .nestedScroll(swipeNestedScroll)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          errors.forEach { err ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text =
                    if (err.rawValue.isNotBlank()) "${err.key} = \"${err.rawValue}\""
                    else err.key,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = err.reason,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }

        val okInteraction = remember { MutableInteractionSource() }
        val okTactile = rememberTactileMotion(okInteraction, pressedScale = 0.96f)
        Button(
          onClick = {
            okTactile.triggerClickBounce()
            onDismiss()
          },
          interactionSource = okInteraction,
          shape = RoundedCornerShape(18.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .tactileScale(okTactile)
              .testTag("settings_import_errors_ok_button"),
        ) {
          Text(
            text = stringResource(R.string.settings_import_errors_ok),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
internal fun AdaptiveTextColorInfoDialog(
  resetKey: Any?,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  backProgress: Float,
  onDismiss: () -> Unit,
) {
  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val dialogTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val swipeState = rememberSwipeDownDismissState(resetKey = resetKey, onDismiss = onDismiss)

  LaunchedEffect(blurEnabled, swipeState.isDragging, swipeState.offsetPx) {
    if (blurEnabled && (swipeState.isDragging || swipeState.offsetPx > 0.5f)) {
      while (true) {
        withFrameNanos { backdrop.invalidateConsumers() }
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = dialogShape,
      color = Color.Transparent,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
      tonalElevation = if (blurEnabled) 0.dp else 8.dp,
      shadowElevation = if (blurEnabled) 0.dp else 12.dp,
      modifier =
        Modifier.widthIn(max = 360.dp)
          .fillMaxWidth()
          .graphicsLayer {
            val dy = swipeState.offsetPx
            val totalY = (if (backProgress > 0f) backProgress * size.height * 0.45f else 0f) + dy
            if (totalY > 0.01f) translationY = totalY
            if (dy > 0.01f) {
              val fadeT = (dy / (swipeState.dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
              alpha = (1f - 0.16f * fadeT).coerceIn(0.6f, 1f)
            }
          }
          .pointerInput(Unit) { detectTapGestures {} }
          .testTag("adaptive_text_color_info_dialog"),
    ) {
      Column(
        modifier =
          Modifier.liveBackdropBlur(
            backdrop = backdrop,
            enabled = blurEnabled,
            shape = dialogShape,
            alwaysLive = false,
            scrollOffsetProvider = {
              (swipeState.offsetPx * 10f).toInt() + (backProgress * 1000f).toInt()
            },
          )
            .background(dialogTint)
            .swipeDownDismissHandle(swipeState)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PopupDragHandleBar(verticalPadding = 2.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.adaptive_text_color_info_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("adaptive_text_color_info_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_dialog),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Text(
          text = stringResource(R.string.adaptive_text_color_info_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val okInteraction = remember { MutableInteractionSource() }
        val okTactile = rememberTactileMotion(okInteraction, pressedScale = 0.96f)
        Button(
          onClick = {
            okTactile.triggerClickBounce()
            onDismiss()
          },
          interactionSource = okInteraction,
          shape = RoundedCornerShape(18.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .tactileScale(okTactile)
              .testTag("adaptive_text_color_info_ok_button"),
        ) {
          Text(
            text = stringResource(R.string.adaptive_text_color_info_ok),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}
