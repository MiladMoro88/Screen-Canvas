package com.sc.ui

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.core.content.ContextCompat
import com.sc.R

/**
 * Lightweight cache for frequently used Main Menu drawables and Material vector definitions.
 * Pre-warming these off the main thread prevents XML inflation and ImageVector builder spikes
 * when the Main Menu renders on startup or resumes from background.
 */
object MainMenuUiCache {
  @Volatile private var launcherBgConstantState: Drawable.ConstantState? = null
  @Volatile private var launcherFgConstantState: Drawable.ConstantState? = null
  @Volatile private var vectorsWarmed: Boolean = false

  fun warmUp(context: Context) {
    val appCtx = context.applicationContext ?: context
    ensureLauncherDrawables(appCtx)
    if (!vectorsWarmed) {
      warmCoreVectors()
      vectorsWarmed = true
    }
  }

  private fun ensureLauncherDrawables(context: Context) {
    if (launcherBgConstantState == null) {
      runCatching {
        launcherBgConstantState =
          ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.constantState
      }
    }
    if (launcherFgConstantState == null) {
      runCatching {
        launcherFgConstantState =
          ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.constantState
      }
    }
  }

  fun getLauncherBackgroundDrawable(context: Context): Drawable? {
    val appCtx = context.applicationContext ?: context
    val cachedState = launcherBgConstantState
    if (cachedState != null) {
      return cachedState.newDrawable(appCtx.resources).mutate()
    }
    val loaded = ContextCompat.getDrawable(appCtx, R.drawable.ic_launcher_background)
    launcherBgConstantState = loaded?.constantState
    return loaded?.mutate()
  }

  private fun warmCoreVectors() {
    // Touching these lazy getters once on a background thread builds and caches their vector paths.
    listOf(
      Icons.Rounded.Add,
      Icons.Rounded.AddPhotoAlternate,
      Icons.Rounded.Bookmarks,
      Icons.Rounded.Brush,
      Icons.Rounded.Close,
      Icons.Rounded.Description,
      Icons.Rounded.Draw,
      Icons.Rounded.FilterCenterFocus,
      Icons.Rounded.FolderOpen,
      Icons.Rounded.Layers,
      Icons.Rounded.Menu,
      Icons.Rounded.MoreVert,
      Icons.Rounded.PictureAsPdf,
      Icons.Rounded.Save,
      Icons.Rounded.Search,
      Icons.Rounded.Settings,
      Icons.Rounded.Tune,
      Icons.Rounded.WaterDrop,
    )
  }

  fun clearDrawables() {
    launcherBgConstantState = null
    launcherFgConstantState = null
  }

  fun clearAll() {
    clearDrawables()
    vectorsWarmed = false
  }
}
