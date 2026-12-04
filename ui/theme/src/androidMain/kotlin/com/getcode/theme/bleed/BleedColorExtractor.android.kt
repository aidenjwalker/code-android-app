package com.getcode.theme.bleed

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap

// A hardware bitmap (Coil's default) can't be read on the CPU, so it is copied to software first.
internal actual fun ImageBitmap.readable(): ImageBitmap {
    val bitmap = asAndroidBitmap()
    return if (bitmap.config == Bitmap.Config.HARDWARE) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false).asImageBitmap()
    } else {
        this
    }
}
