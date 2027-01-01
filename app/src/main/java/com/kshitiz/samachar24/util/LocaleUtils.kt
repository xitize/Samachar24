package com.kshitiz.samachar24.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat

/**
 * Resolves a string in the app's chosen language. Activities already do this; application, service,
 * worker and widget contexts do not on Android 12 and older.
 */
fun Context.localized(@StringRes id: Int, vararg args: Any): String =
    ContextCompat.getContextForLanguage(this).getString(id, *args)
