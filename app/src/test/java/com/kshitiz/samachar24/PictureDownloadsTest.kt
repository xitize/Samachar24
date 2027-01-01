package com.kshitiz.samachar24

import com.kshitiz.samachar24.util.PictureDownloads
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class PictureDownloadsTest {

    private val photo = "https://example.com/wp-content/uploads/2027/01/photo.jpg"
    private val copy = "https://example.com/wp-content/uploads/2027/01/photo-768x512.jpg"
    private val requests = mutableListOf<String>()

    /** A server with these files. */
    private fun client(files: Map<String, ByteArray>, maxBytes: Long = Long.MAX_VALUE, ranges: Boolean = true) =
        OkHttpClient.Builder()
            .addInterceptor(PictureDownloads({ maxBytes }, { 1536 to 1024 }))
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val range = chain.request().header("Range")?.takeIf { ranges }
                requests += url.substringAfterLast('/') + (range?.let { " $it" } ?: "")
                val file = files[url]
                val response = Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("")
                if (file == null) {
                    response.code(404).body("".toResponseBody()).build()
                } else if (range == null) {
                    response.code(200).body(file.toResponseBody("image/jpeg".toMediaType())).build()
                } else {
                    val (from, to) = range.removePrefix("bytes=").split('-')
                    val end = minOf(to.toIntOrNull() ?: file.lastIndex, file.lastIndex)
                    response.code(206).header("Content-Range", "bytes $from-$end/${file.size}")
                        .body(file.copyOfRange(from.toInt(), end + 1).toResponseBody("image/jpeg".toMediaType())).build()
                }
            }.build()

    private fun OkHttpClient.load(url: String = photo) =
        newCall(Request.Builder().url(url).build()).execute().use { it.code to it.body.bytes() }

    private fun file(size: Int) = ByteArray(size) { (it % 251).toByte() }

    @Test
    fun loadsASmallPictureInOneRequest() {
        val (code, bytes) = client(mapOf(photo to file(40_000))).load()
        assertEquals(200, code)
        assertArrayEquals(file(40_000), bytes)
        assertEquals(1, requests.size)
    }

    @Test
    fun usesTheSmallerCopyOfALargePicture() {
        assertArrayEquals(file(50_000), client(mapOf(photo to file(900_000), copy to file(50_000))).load().second)
        assertEquals(listOf("photo.jpg bytes=0-65535", "photo-768x512.jpg"), requests)
    }

    @Test
    fun loadsTheRestWhenThereIsNoCopy() {
        val (code, bytes) = client(mapOf(photo to file(300_000)), maxBytes = 500_000).load()
        assertEquals(200, code)
        assertArrayEquals(file(300_000), bytes)
    }

    @Test
    fun skipsAPictureOverTheLimitAndRemembersIt() {
        val client = client(mapOf(photo to file(900_000)), maxBytes = 500_000)
        assertThrows(IOException::class.java) { client.load() }
        val before = requests.size
        assertThrows(IOException::class.java) { client.load() }
        assertEquals(before, requests.size)
    }

    @Test
    fun worksWithServersThatIgnoreRanges() {
        val files = mapOf(photo to file(300_000))
        assertArrayEquals(file(300_000), client(files, ranges = false).load().second)
        assertThrows(IOException::class.java) { client(files, maxBytes = 200_000, ranges = false).load() }
    }

    @Test
    fun namesCopiesLikeWordPressDoes() {
        fun name(url: String, width: Int = 1536, height: Int = 1024) =
            PictureDownloads.smallerCopy(url.toHttpUrl(), width, height)?.toString()
        assertEquals(copy, name(photo))
        assertEquals(copy, name(photo.replace("photo", "photo-scaled")))
        assertEquals(copy, name(photo.replace("photo", "photo-1536x1024")))
        assertEquals(null, name(photo, width = 700, height = 400))
        assertEquals(null, name("https://example.com/uploads/photo.jpg"))
    }
}
