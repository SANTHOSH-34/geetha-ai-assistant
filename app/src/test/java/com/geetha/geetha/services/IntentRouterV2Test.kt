package com.geetha.geetha.services

import com.geetha.geetha.models.RecognizedResult
import com.geetha.geetha.models.ResponseResult
import com.geetha.geetha.models.VisionSummary
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import android.content.Context

class IntentRouterV2Test {

    @Mock
    private lateinit var context: Context

    @Mock
    private lateinit var localQueryService: LocalQueryService

    @Mock
    private lateinit var llmService: LLMServiceV2

    @Mock
    private lateinit var visionService: VisionService

    @Mock
    private lateinit var contactService: ContactService

    @Mock
    private lateinit var phoneService: PhoneService

    @Mock
    private lateinit var appLaunchService: AppLaunchService

    @Mock
    private lateinit var youtubeService: YouTubeService

    @Mock
    private lateinit var weatherService: WeatherService

    @Mock
    private lateinit var locationService: LocationService

    private lateinit var intentRouter: IntentRouterV2

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        intentRouter = IntentRouterV2(
            context = context,
            localQueryService = localQueryService,
            llmService = llmService,
            visionService = visionService,
            contactService = contactService,
            phoneService = phoneService,
            appLaunchService = appLaunchService,
            youtubeService = youtubeService,
            weatherService = weatherService,
            locationService = locationService
        )
    }

    @Test
    fun `test time query routing`() = runTest {
        // Given
        val query = RecognizedResult("What time is it?", "en", 0.9f)
        `when`(localQueryService.getTime()).thenReturn("14:30")

        // When
        val result = intentRouter.route(query, null, null)

        // Then
        assertTrue(result.text.contains("14:30") || result.text.contains("time"))
        assertEquals("en", result.langCode)
        assertTrue(result.success)
    }

    @Test
    fun `test battery query routing`() = runTest {
        // Given
        val query = RecognizedResult("What's my battery percentage?", "en", 0.9f)
        `when`(localQueryService.getBattery(context)).thenReturn(75)

        // When
        val result = intentRouter.route(query, null, null)

        // Then
        assertTrue(result.text.contains("75") || result.text.contains("battery"))
        assertEquals("en", result.langCode)
    }

    @Test
    fun `test vision query routing`() = runTest {
        // Given
        val query = RecognizedResult("What do you see?", "en", 0.9f)
        val visionSummary = VisionSummary(
            objects = emptyList(),
            ocrTexts = listOf("Hello World"),
            timestamp = System.currentTimeMillis(),
            imagePath = null
        )
        `when`(llmService.askWithSearch(any(), any(), any())).thenReturn(
            ResponseResult("I see text: Hello World", "en")
        )

        // When
        val result = intentRouter.route(query, visionSummary, null)

        // Then
        assertTrue(result.text.isNotBlank())
        assertEquals("en", result.langCode)
    }

    @Test
    fun `test web query routing`() = runTest {
        // Given
        val query = RecognizedResult("Who is the Prime Minister of India?", "en", 0.9f)
        `when`(llmService.askWithSearch(any(), any(), any(), any())).thenReturn(
            ResponseResult("The Prime Minister of India is Narendra Modi", "en", listOf("https://example.com"))
        )

        // When
        val result = intentRouter.route(query, null, null)

        // Then
        assertTrue(result.text.contains("Prime Minister") || result.text.contains("Narendra Modi"))
        assertEquals("en", result.langCode)
    }

    @Test
    fun `test empty query handling`() = runTest {
        // Given
        val query = RecognizedResult("", "en", 0.1f)

        // When
        val result = intentRouter.route(query, null, null)

        // Then
        assertFalse(result.success || result.text.isNotBlank())
    }
}

