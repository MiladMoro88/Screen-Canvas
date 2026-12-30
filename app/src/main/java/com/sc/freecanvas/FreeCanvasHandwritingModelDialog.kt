package com.sc.freecanvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sc.R
import com.sc.ui.components.BackdropCaptureState
import com.sc.ui.components.POPUP_BLUR_ACTIVE_ALPHA
import com.sc.ui.components.SingleLineAutoSizeText
import com.sc.ui.components.liveBackdropBlur
import kotlin.math.roundToInt

/**
 * Popup-category blurred modal guiding the user through the one-time download and local
 * installation of the English ML Kit Digital Ink handwriting recognition model.
 */
@Composable
internal fun FreeCanvasHandwritingModelDownloadDialog(
  state: HandwritingModelDownloadState,
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onStartDownload: () -> Unit,
  onRetryDownload: () -> Unit,
  onDone: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val showing = visibleState.currentState || visibleState.targetState
  if (!showing || state is HandwritingModelDownloadState.Idle) {
    return
  }

  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val popupTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val borderColor =
    MaterialTheme.colorScheme.outlineVariant.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.72f
    )
  val dismissOnScrim =
    state is HandwritingModelDownloadState.Checking ||
      state is HandwritingModelDownloadState.ConfirmRequired ||
      state is HandwritingModelDownloadState.Failed

  Box(modifier = modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(170)),
      exit = fadeOut(tween(150)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .pointerInput(dismissOnScrim) {
              detectTapGestures {
                if (dismissOnScrim) onCancel()
              }
            }
      )
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 380f,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(190, easing = FastOutSlowInEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 380.dp)
              .fillMaxWidth()
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag("handwriting_model_download_dialog"),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = backdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                alwaysLive = false,
              )
                .background(popupTint)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            when (state) {
              HandwritingModelDownloadState.Checking -> {
                CheckingContent(onCancel = onCancel)
              }
              is HandwritingModelDownloadState.ConfirmRequired -> {
                ConfirmContent(
                  sourceLabel = state.sourceLabel,
                  estimatedSizeBytes = state.estimatedSizeBytes,
                  onCancel = onCancel,
                  onDownload = onStartDownload,
                )
              }
              is HandwritingModelDownloadState.Downloading -> {
                DownloadingContent(
                  state = state,
                  onCancel = onCancel,
                )
              }
              HandwritingModelDownloadState.Installing -> {
                InstallingContent(onCancel = onCancel)
              }
              HandwritingModelDownloadState.Complete -> {
                CompleteContent(onDone = onDone)
              }
              is HandwritingModelDownloadState.Failed -> {
                FailedContent(
                  kind = state.kind,
                  onCancel = onCancel,
                  onRetry = onRetryDownload,
                )
              }
              HandwritingModelDownloadState.Idle -> Unit
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CheckingContent(onCancel: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          modifier = Modifier.size(22.dp).testTag("handwriting_model_checking_progress"),
          strokeWidth = 2.4.dp,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }
    Text(
      text = stringResource(R.string.handwriting_model_checking_title),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
  }

  Text(
    text = stringResource(R.string.handwriting_model_checking_subtitle),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  OutlinedButton(
    onClick = onCancel,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .testTag("handwriting_model_cancel_button"),
  ) {
    SingleLineAutoSizeText(
      text = stringResource(R.string.action_cancel),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun ConfirmContent(
  sourceLabel: String,
  estimatedSizeBytes: Long,
  onCancel: () -> Unit,
  onDownload: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Download,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Text(
      text = stringResource(R.string.handwriting_model_dialog_title),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
  }

  Text(
    text = stringResource(R.string.handwriting_model_dialog_subtitle),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.56f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MetadataRow(
        label = stringResource(R.string.handwriting_model_source_label),
        value = sourceLabel,
        valueTestTag = "handwriting_model_source_text",
      )
      MetadataRow(
        label = stringResource(R.string.handwriting_model_size_label),
        value =
          stringResource(
            R.string.handwriting_model_size_estimate,
            HandwritingModelFormatter.formatBytes(estimatedSizeBytes),
          ),
        valueTestTag = "handwriting_model_size_text",
      )
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    OutlinedButton(
      onClick = onCancel,
      shape = RoundedCornerShape(14.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      modifier =
        Modifier.weight(1f)
          .height(48.dp)
          .testTag("handwriting_model_cancel_button"),
    ) {
      SingleLineAutoSizeText(
        text = stringResource(R.string.action_cancel),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
      )
    }
    Button(
      onClick = onDownload,
      shape = RoundedCornerShape(14.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      modifier =
        Modifier.weight(1f)
          .height(48.dp)
          .testTag("handwriting_model_download_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Download,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      SingleLineAutoSizeText(
        text = stringResource(R.string.handwriting_model_action_download),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun DownloadingContent(
  state: HandwritingModelDownloadState.Downloading,
  onCancel: () -> Unit,
) {
  val percentText =
    state.progressFraction?.let { "${(it * 100f).roundToInt().coerceIn(0, 100)}%" }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Download,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(R.string.handwriting_model_status_downloading),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (state.totalBytes > 0L) {
        Text(
          text =
            "${HandwritingModelFormatter.formatBytes(state.downloadedBytes)} / " +
              HandwritingModelFormatter.formatBytes(state.totalBytes),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (percentText != null) {
      Text(
        text = percentText,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }

  val fraction = state.progressFraction
  if (fraction != null) {
    LinearProgressIndicator(
      progress = { fraction },
      strokeCap = StrokeCap.Round,
      modifier =
        Modifier.fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .testTag("handwriting_model_progress_bar"),
    )
  } else {
    LinearProgressIndicator(
      strokeCap = StrokeCap.Round,
      modifier =
        Modifier.fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .testTag("handwriting_model_progress_bar"),
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Start,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val speedText =
      if (state.speedBytesPerSec != null && state.speedBytesPerSec > 0L) {
        stringResource(
          R.string.handwriting_model_speed_label,
          HandwritingModelFormatter.formatSpeed(state.speedBytesPerSec),
        )
      } else {
        stringResource(R.string.handwriting_model_speed_calculating)
      }

    Text(
      text = speedText,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.testTag("handwriting_model_speed_text"),
    )
  }

  OutlinedButton(
    onClick = onCancel,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .testTag("handwriting_model_cancel_button"),
  ) {
    SingleLineAutoSizeText(
      text = stringResource(R.string.action_cancel),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun InstallingContent(onCancel: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Storage,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Text(
      text = stringResource(R.string.handwriting_model_status_installing),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
  }

  LinearProgressIndicator(
    strokeCap = StrokeCap.Round,
    modifier =
      Modifier.fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(4.dp))
        .testTag("handwriting_model_progress_bar"),
  )

  OutlinedButton(
    onClick = onCancel,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .testTag("handwriting_model_cancel_button"),
  ) {
    SingleLineAutoSizeText(
      text = stringResource(R.string.action_cancel),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun CompleteContent(onDone: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          modifier = Modifier.size(24.dp),
        )
      }
    }
    Text(
      text = stringResource(R.string.handwriting_model_complete_title),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
  }

  Text(
    text = stringResource(R.string.handwriting_model_complete_subtitle),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  Button(
    onClick = onDone,
    shape = RoundedCornerShape(16.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .height(50.dp)
        .testTag("handwriting_model_done_button"),
  ) {
    SingleLineAutoSizeText(
      text = stringResource(R.string.handwriting_model_action_done),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
private fun FailedContent(
  kind: HandwritingDownloadFailureKind,
  onCancel: () -> Unit,
  onRetry: () -> Unit,
) {
  val icon =
    when (kind) {
      HandwritingDownloadFailureKind.REGION_BLOCKED_403 -> Icons.Rounded.PublicOff
      HandwritingDownloadFailureKind.NETWORK -> Icons.Rounded.CloudOff
      HandwritingDownloadFailureKind.OTHER -> Icons.Rounded.ErrorOutline
    }
  val titleRes =
    when (kind) {
      HandwritingDownloadFailureKind.REGION_BLOCKED_403 ->
        R.string.handwriting_model_region_blocked_title
      HandwritingDownloadFailureKind.NETWORK -> R.string.handwriting_model_failed_title
      HandwritingDownloadFailureKind.OTHER -> R.string.handwriting_model_failed_generic_title
    }
  val subtitleRes =
    when (kind) {
      HandwritingDownloadFailureKind.REGION_BLOCKED_403 ->
        R.string.handwriting_model_region_blocked_subtitle
      HandwritingDownloadFailureKind.NETWORK -> R.string.handwriting_model_failed_subtitle
      HandwritingDownloadFailureKind.OTHER -> R.string.handwriting_model_failed_generic_subtitle
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Text(
      text = stringResource(titleRes),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f).testTag("handwriting_model_failed_title"),
    )
  }

  Text(
    text = stringResource(subtitleRes),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.testTag("handwriting_model_failed_subtitle"),
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    OutlinedButton(
      onClick = onCancel,
      shape = RoundedCornerShape(14.dp),
      modifier =
        Modifier.weight(1f)
          .height(48.dp)
          .testTag("handwriting_model_cancel_button"),
    ) {
      SingleLineAutoSizeText(
        text = stringResource(R.string.action_cancel),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
      )
    }
    Button(
      onClick = onRetry,
      shape = RoundedCornerShape(14.dp),
      modifier =
        Modifier.weight(1f)
          .height(48.dp)
          .testTag("handwriting_model_retry_button"),
    ) {
      SingleLineAutoSizeText(
        text = stringResource(R.string.handwriting_model_action_retry),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun MetadataRow(
  label: String,
  value: String,
  valueTestTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.testTag(valueTestTag),
    )
  }
}

/**
 * Popup-category blurred confirmation dialog opened when the user long-presses the Handwrite
 * button while the local English ML Kit Digital Ink model is installed.
 */
@Composable
internal fun FreeCanvasHandwritingModelDeleteDialog(
  visibleState: MutableTransitionState<Boolean>,
  disableBlur: Boolean,
  backdrop: BackdropCaptureState?,
  onConfirmDelete: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val showing = visibleState.currentState || visibleState.targetState
  if (!showing) return

  val blurEnabled = !disableBlur && backdrop != null
  val dialogShape = RoundedCornerShape(28.dp)
  val popupTint =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 1f
    )
  val borderColor =
    MaterialTheme.colorScheme.outlineVariant.copy(
      alpha = if (blurEnabled) POPUP_BLUR_ACTIVE_ALPHA else 0.72f
    )

  Box(modifier = modifier.fillMaxSize()) {
    AnimatedVisibility(
      visibleState = visibleState,
      enter = fadeIn(tween(170)),
      exit = fadeOut(tween(150)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .pointerInput(Unit) { detectTapGestures { onCancel() } }
      )
    }

    AnimatedVisibility(
      visibleState = visibleState,
      enter =
        slideInVertically(
          initialOffsetY = { it },
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = 380f,
            ),
        ),
      exit =
        slideOutVertically(
          targetOffsetY = { it },
          animationSpec = tween(190, easing = FastOutSlowInEasing),
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = dialogShape,
          color = Color.Transparent,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, borderColor),
          tonalElevation = if (blurEnabled) 0.dp else 8.dp,
          shadowElevation = if (blurEnabled) 0.dp else 12.dp,
          modifier =
            Modifier.widthIn(max = 360.dp)
              .fillMaxWidth()
              .pointerInput(Unit) { detectTapGestures {} }
              .testTag("handwriting_model_delete_dialog"),
        ) {
          Column(
            modifier =
              Modifier.liveBackdropBlur(
                backdrop = backdrop,
                enabled = blurEnabled,
                shape = dialogShape,
                alwaysLive = false,
              )
                .background(popupTint)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Text(
                text = stringResource(R.string.handwriting_model_delete_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
            }

            Text(
              text = stringResource(R.string.handwriting_model_delete_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier =
                  Modifier.weight(1f)
                    .height(48.dp)
                    .testTag("handwriting_model_delete_cancel_button"),
              ) {
                SingleLineAutoSizeText(
                  text = stringResource(R.string.action_cancel),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Medium,
                )
              }
              Button(
                onClick = onConfirmDelete,
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                  ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier =
                  Modifier.weight(1f)
                    .height(48.dp)
                    .testTag("handwriting_model_delete_confirm_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                SingleLineAutoSizeText(
                  text = stringResource(R.string.free_canvas_action_delete),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }
  }
}
