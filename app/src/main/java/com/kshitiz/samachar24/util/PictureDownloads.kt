package com.kshitiz.samachar24.util

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.buffer
import okio.source
import java.io.IOException
import java.io.SequenceInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Keeps picture downloads small. Some outlets publish photos of several megabytes, so this asks for
 * the start of a file first. That is often the whole picture. If not, it uses the smaller copy that
 * WordPress sites keep, and only then the rest of the original, up to [maxBytes].
 *
 * @param maxBytes the largest file to download right now
 * @param readSize reads a picture's width and height from the start of its file
 */
internal class PictureDownloads(
    private val maxBytes: () -> Long,
    private val readSize: (ByteArray) -> Pair<Int, Int>?
) : Interceptor {

    private val tooLarge = ConcurrentHashMap<HttpUrl, Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // Scrolling back to a picture that was too large must not fetch its start again
        tooLarge[request.url]?.let { checkLength(it, request.url) }

        val start = chain.proceed(request.withRange("bytes=0-${START_BYTES - 1}"))
        if (start.code != HTTP_PARTIAL) return start.withinLimit(request.url)

        val length = start.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
        val type = start.body.contentType()
        val startBytes = start.use { it.body.bytes() }
        if (length == null) return chain.proceed(request).withinLimit(request.url)
        if (startBytes.size >= length) return start.complete().body(startBytes.toResponseBody(type)).build()

        readSize(startBytes)?.let { (width, height) -> smallerCopy(request.url, width, height) }?.let { url ->
            val copy = chain.proceed(request.newBuilder().url(url).build())
            if (copy.isSuccessful && copy.body.contentType()?.type == "image") return copy.withinLimit(request.url)
            copy.close()
        }

        checkLength(length, request.url)
        val rest = chain.proceed(request.withRange("bytes=${startBytes.size}-"))
        if (rest.code != HTTP_PARTIAL) return rest
        val whole = SequenceInputStream(startBytes.inputStream(), rest.body.byteStream())
        return start.complete().body(whole.source().buffer().asResponseBody(type, length)).build()
    }

    private fun Request.withRange(range: String) = newBuilder().header("Range", range).build()

    private fun Response.complete() = newBuilder().code(200).message("OK")
        .removeHeader("Content-Range").removeHeader("Content-Length")

    private fun Response.withinLimit(url: HttpUrl): Response {
        try {
            checkLength(body.contentLength(), url)
        } catch (e: IOException) {
            close()
            throw e
        }
        return this
    }

    private fun checkLength(length: Long, url: HttpUrl) {
        if (length <= maxBytes()) return
        tooLarge[url] = length
        throw IOException("Picture of ${length / 1024} KB is too large for this connection")
    }

    companion object {
        private const val START_BYTES = 64 * 1024
        private const val HTTP_PARTIAL = 206
        private const val COPY_WIDTH = 768
        private val sizeSuffix = Regex("(-\\d+x\\d+|-scaled)?(\\.\\w+)$")

        /** WordPress names its copies after their size, such as photo-768x512.jpg. */
        fun smallerCopy(url: HttpUrl, width: Int, height: Int): HttpUrl? {
            if ("/wp-content/uploads/" !in url.encodedPath || width <= COPY_WIDTH) return null
            val copyHeight = (height.toFloat() * COPY_WIDTH / width).roundToInt()
            val path = sizeSuffix.replace(url.encodedPath) { "-${COPY_WIDTH}x$copyHeight${it.groupValues[2]}" }
            return url.newBuilder().encodedPath(path).build().takeIf { it != url }
        }
    }
}
