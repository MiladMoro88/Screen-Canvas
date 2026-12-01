package com.example

import android.app.Application

/**
 * Lightweight Application entry point so cold launch enters MainActivity immediately without
 * competing with heavy thread-pool, drawable, or synchronized theme initialization before Frame 1.
 */
class ScreenCanvasApplication : Application()
