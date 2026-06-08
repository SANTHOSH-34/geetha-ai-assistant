package com.geetha.geetha

import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary
import com.geetha.geetha.utils.ScenePromptBuilder
import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for ScenePromptBuilder
 */
class ScenePromptBuilderTest {
    
    @Test
    fun testBuildScenePrompt_IncludesLanguageDirective() {
        val vision = VisionSummary(
            objects = listOf(
                SceneObject("person", 0.5f, 0.5f, 0.1f, 0.9f),
                SceneObject("tree", 0.3f, 0.7f, 0.05f, 0.7f)
            ),
            ocrTexts = listOf("EXIT", "STOP")
        )
        
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = "Test Location",
            langTag = "te"
        )
        
        // Check that system prompt includes language directive
        assertTrue("System prompt should include Telugu language directive", 
            systemPrompt.contains("Telugu") || systemPrompt.contains("te"))
        assertTrue("System prompt should include language instruction",
            systemPrompt.contains("Answer in") || systemPrompt.contains("language"))
    }
    
    @Test
    fun testBuildScenePrompt_IncludesObjectList() {
        val vision = VisionSummary(
            objects = listOf(
                SceneObject("person", 0.5f, 0.5f, 0.1f, 0.9f),
                SceneObject("tree", 0.3f, 0.7f, 0.05f, 0.7f)
            ),
            ocrTexts = listOf("EXIT", "STOP")
        )
        
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = null,
            langTag = "en"
        )
        
        // Check that user prompt includes object information
        assertTrue("User prompt should include object labels",
            userPrompt.contains("person") || userPrompt.contains("tree"))
    }
    
    @Test
    fun testBuildScenePrompt_IncludesOCRTexs() {
        val vision = VisionSummary(
            objects = emptyList(),
            ocrTexts = listOf("EXIT", "STOP", "CAUTION")
        )
        
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = null,
            langTag = "hi"
        )
        
        // Check that user prompt includes OCR text
        assertTrue("User prompt should include OCR text",
            userPrompt.contains("EXIT") || userPrompt.contains("STOP"))
    }
    
    @Test
    fun testBuildScenePrompt_IncludesLocation() {
        val vision = VisionSummary(
            objects = emptyList(),
            ocrTexts = emptyList()
        )
        
        val locationDesc = "123 Main Street, City, Country"
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = locationDesc,
            langTag = "kn"
        )
        
        // Check that user prompt includes location
        assertTrue("User prompt should include location description",
            userPrompt.contains(locationDesc) || userPrompt.contains("Location"))
    }
    
    @Test
    fun testBuildScenePrompt_MultipleLanguages() {
        val vision = VisionSummary(
            objects = listOf(SceneObject("car", 0.5f, 0.5f, 0.2f, 0.8f)),
            ocrTexts = listOf("PARKING")
        )
        
        val languages = listOf("te", "hi", "kn", "ta", "ml", "en")
        
        languages.forEach { lang ->
            val (systemPrompt, _) = ScenePromptBuilder.buildScenePrompt(
                vision = vision,
                locationDesc = null,
                langTag = lang
            )
            
            assertTrue("System prompt for $lang should include language directive",
                systemPrompt.contains(lang) || systemPrompt.contains("Answer"))
        }
    }
}

