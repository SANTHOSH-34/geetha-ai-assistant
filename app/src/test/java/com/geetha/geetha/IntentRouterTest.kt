package com.geetha.geetha

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.services.IntentRouter
import com.geetha.geetha.services.LLMService
import com.geetha.geetha.services.LocalQueryService
import com.geetha.geetha.services.WebSearchService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentRouterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val fakeWeb = object : WebSearchService(context) {
        override suspend fun search(query: String) = emptyList<com.geetha.geetha.services.SearchResult>()
    }
    private val fakeLlm = object : LLMService(context, fakeWeb) {
        override suspend fun askWithSearch(query: String, lang: String) =
            com.geetha.geetha.services.LLMAnswer("fallback", emptyList())
    }

    private val router = IntentRouter(context, LocalQueryService(), fakeLlm)

    @Test
    fun timeQueryRoutesToLocal() = runBlocking {
        val rr = RecognizedResult("What is the time?", "en")
        val resp = router.route(rr)
        assertTrue(resp.text.lowercase().contains("time"))
    }
    
    @Test
    fun batteryQueryRoutesToLocal() = runBlocking {
        val rr = RecognizedResult("What's my battery percentage?", "en")
        val resp = router.route(rr)
        assertTrue(resp.text.lowercase().contains("battery") || resp.text.lowercase().contains("percent"))
    }
    
    @Test
    fun wifiQueryRoutesToLocal() = runBlocking {
        val rr = RecognizedResult("What is my wifi status?", "en")
        val resp = router.route(rr)
        assertTrue(resp.text.lowercase().contains("wifi") || resp.text.lowercase().contains("connectivity"))
    }
    
    @Test
    fun generalQueryRoutesToLLM() = runBlocking {
        val rr = RecognizedResult("Who is the Prime Minister of India?", "en")
        val resp = router.route(rr)
        assertTrue(resp.text.isNotBlank())
    }
}

