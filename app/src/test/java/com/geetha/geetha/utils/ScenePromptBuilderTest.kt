package com.geetha.geetha.utils

import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary
import org.junit.Assert.*
import org.junit.Test

class ScenePromptBuilderTest {
    
    @Test
    fun `test buildScenePrompt contains language directive`() {
        val vision = VisionSummary(
            objects = listOf(
                SceneObject("tree", 0.3f, 0.5f, 0.15f, 0.8f),
                SceneObject("person", 0.7f, 0.5f, 0.25f, 0.9f)
            ),
            ocrTexts = listOf("Hello World")
        )
        
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = "123 Main Street",
            langTag = "te"
        )
        
        assertTrue("System prompt should contain language directive", 
            systemPrompt.contains("Telugu") || systemPrompt.contains("te"))
        assertTrue("System prompt should contain natural language instruction",
            systemPrompt.contains("natural") || systemPrompt.contains("avoid transliteration"))
    }
    
    @Test
    fun `test buildScenePrompt contains object listing`() {
        val vision = VisionSummary(
            objects = listOf(
                SceneObject("tree", 0.3f, 0.5f, 0.15f, 0.8f)
            ),
            ocrTexts = emptyList()
        )
        
        val (_, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = null,
            langTag = "en"
        )
        
        assertTrue("User prompt should contain object label", 
            userPrompt.contains("tree"))
        assertTrue("User prompt should contain position information",
            userPrompt.contains("left") || userPrompt.contains("center") || userPrompt.contains("right"))
    }
    
    @Test
    fun `test buildScenePrompt handles empty vision`() {
        val vision = VisionSummary(emptyList(), emptyList())
        
        val (systemPrompt, userPrompt) = ScenePromptBuilder.buildScenePrompt(
            vision = vision,
            locationDesc = null,
            langTag = "hi"
        )
        
        assertTrue("System prompt should be generated", systemPrompt.isNotBlank())
        assertTrue("User prompt should be generated", userPrompt.isNotBlank())
        assertTrue("System prompt should contain Hindi", 
            systemPrompt.contains("Hindi") || systemPrompt.contains("hi"))
    }
}

