package com.kshitiz.samachar24

import android.content.Context
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.data.repository.NewsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class NewsRepositoryTest {

    private lateinit var mockDao: NewsDao
    private lateinit var mockOkHttp: OkHttpClient
    private lateinit var mockContext: Context
    private lateinit var repository: NewsRepository

    @Before
    fun setup() {
        mockDao = mock()
        mockOkHttp = mock()
        mockContext = mock()
        repository = NewsRepository(mockDao, mockOkHttp, mockContext)
    }

    @Test
    fun fetchFullArticleTextReturnsCachedTextWhenAvailable() = runTest {
        val cachedItem = NewsItem(
            id = "article123",
            title = "Test Title",
            fullContent = "Previously extracted cached article content."
        )
        mockDao = mock {
            onBlocking { getNewsItemById("article123") } doReturn cachedItem
        }
        repository = NewsRepository(mockDao, mockOkHttp, mockContext)

        val result = repository.fetchFullArticleText("https://example.com/article", "article123")
        assertEquals(true, result.isSuccess)
        assertEquals("Previously extracted cached article content.", result.getOrNull())
    }

    @Test
    fun getNewsItemByIdDelegatesToDao() = runTest {
        val expected = NewsItem(id = "99", title = "Headline")
        mockDao = mock {
            onBlocking { getNewsItemById("99") } doReturn expected
        }
        repository = NewsRepository(mockDao, mockOkHttp, mockContext)

        val item = repository.getNewsItemById("99")
        assertEquals("Headline", item?.title)
    }
}
