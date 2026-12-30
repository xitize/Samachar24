package com.kshitiz.samachar24.util

import android.text.Html
import android.text.Spanned

object TextUtils {
    fun parseHtml(html: String): Spanned {
        return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
    }
}
