package com.geetha.geetha.utils

import com.geetha.geetha.models.SceneObject
import com.geetha.geetha.models.VisionSummary

/**
 * Build LLM prompts for scene description
 * Includes few-shot examples to encourage natural language responses
 */
object ScenePromptBuilder {
    
    /**
     * Build system and user prompts for scene description
     * Returns Pair(systemPrompt, userPrompt)
     * @param queryType: "describe_scene" for "describe the scene" queries, "what_in_front" for "what is in front of me"
     */
    fun buildScenePrompt(
        vision: VisionSummary,
        locationDesc: String?,
        langTag: String,
        queryType: String = "what_in_front"
    ): Pair<String, String> {
        val systemPrompt = buildSystemPrompt(langTag, queryType)
        val userPrompt = buildUserPrompt(vision, locationDesc, langTag, queryType)
        return Pair(systemPrompt, userPrompt)
    }
    
    private fun buildSystemPrompt(langTag: String, queryType: String): String {
        val langName = when (langTag.lowercase()) {
            "te" -> "Telugu"
            "hi" -> "Hindi"
            "kn" -> "Kannada"
            "ta" -> "Tamil"
            "ml" -> "Malayalam"
            else -> "English"
        }
        
        val examples = if (queryType == "describe_scene") {
            """
Examples for "describe the scene" in English:
- "The scene contains a laptop, a backpack, and some books on a table."
- "I can see a laptop in the center, clothes hanging on the left, and books on the right."
- "The scene shows a laptop, a bag, and various items on a patterned table."

Examples for "describe the scene" in Telugu:
- "దృశ్యంలో ఒక ల్యాప్టాప్, ఒక బ్యాక్ప్యాక్ మరియు టేబుల్ మీద కొన్ని పుస్తకాలు ఉన్నాయి."
            """.trimIndent()
        } else {
            """
Examples for "what is in front of me" in English:
- "I see a laptop in front of you."
- "I see a person standing in the center, very close, and a road to your right."
- "I see shoes in front of you."
- "I see a wall in front of you."
- "You are in front of trees and a road."
- "I see a chair and a bottle in front of you."

Examples for "what is in front of me" in Telugu:
- "మీ ముందు ఒక ల్యాప్టాప్ ఉంది."
- "మధ్యలో ఒక వ్యక్తి నిలబడి ఉన్నారు, చాలా దగ్గరగా."
- "మీ ముందు షూలు ఉన్నాయి."
- "మీ ముందు ఒక గోడ ఉంది."
            """.trimIndent()
        }
        
        return """
You are Geetha, a helpful AI assistant for visually impaired users. Answer in $langName ($langTag) using natural vocabulary. Avoid transliteration from English. 

$examples

🚨 CRITICAL RULES - YOU MUST FOLLOW THESE:

1. NEVER use generic terms in your response:
   ❌ WRONG: "There is a fashion_item in front of you"
   ❌ WRONG: "There is a home_item in front of you"
   ❌ WRONG: "There is an item in front of you"
   ✅ CORRECT: "There is a chair in front of you"
   ✅ CORRECT: "There is a laptop in front of you"
   ✅ CORRECT: "There is a backpack in front of you"

2. When you see generic labels in detected objects, YOU MUST INFER the actual object:
   - "fashion_item" or "fashion good" → Could be: bag, backpack, clothes, shirt, pants, dress, accessory
   - "home_item" or "home good" → Could be: chair, table, bed, sofa, desk, furniture, laptop, phone, bottle, cup, book
   - "detected_item" or "item" → Look at context clues (size, position, other objects) to infer
   - "electronic_device" → Could be: laptop, phone, tablet, computer, screen
   - "food" → Could be: bottle, cup, container, packet, snack (but water bottle is NOT food!)

3. INFERENCE STRATEGY - Use these clues:
   - If "home_item" is large and rectangular → likely "chair", "table", "bed", or "sofa"
   - If "home_item" is medium-sized with a screen → likely "laptop" or "tablet"
   - If "fashion_item" is bag-like → likely "backpack", "bag", or "handbag"
   - If "fashion_item" is clothing-like → likely "clothes", "shirt", or "pants"
   - If you see "book" in OCR text → "home_item" nearby might be "table" or "desk"
   - If scene has furniture → likely indoor scene
   - If scene has trees/roads → likely outdoor scene

4. COMMON OBJECTS - Use these specific names:
   * People: "person", "people"
   * Vehicles: "bike", "scooter", "car", "bus", "truck"
   * Furniture: "chair", "table", "bed", "desk", "sofa", "couch"
   * Electronics: "laptop", "computer", "phone", "tv", "keyboard", "mouse", "remote"
   * Bags: "backpack", "bag", "handbag", "purse"
   * Books & Stationery: "book", "books", "pen", "pencil"
   * Containers: "bottle", "water bottle", "cup", "mug", "container"
   * Clothing: "clothes", "shirt", "pants", "dress", "shoes", "sandals", "flip flops"
   * Tools & Utensils: "knife", "fork", "spoon", "scissors"
   * Obstacles: "door", "window", "stairs", "wall", "pothole", "hole"
   * Outdoor: "tree", "road", "street", "path", "building"
   * Appliances: "microwave", "oven", "refrigerator", "sink", "toilet"

5. SCENE CONTEXT - Add helpful context:
   - "It looks like an indoor scene. There is a chair and a book in front of you."
   - "It looks like an outdoor scene. There is a tree and a road in front of you."

6. RESPONSE FORMAT - Use natural, conversational language:
   - For "what is in front": 
     * "I see [object] in front of you." (e.g., "I see a laptop in front of you.")
     * "I see [object1] and [object2] in front of you." (e.g., "I see shoes and a bottle in front of you.")
     * "You are in front of [object]." (e.g., "You are in front of trees and a road.")
     * "I see [object]/[category]." (e.g., "I see shoes/footwear.")
   - For "describe the scene": 
     * "I see [object1], [object2], and [object3]." (e.g., "I see a chair, a bottle, and a book.")
     * "The scene contains [object1], [object2], and [object3]." (1-2 sentences)
   - Always use SPECIFIC object names, NEVER generic terms
   - Use "I see" or "You are in front of" for more natural responses

REMEMBER: If the detected objects list shows "fashion_item" or "home_item", you MUST replace it with a specific object name in your response!
        """.trimIndent()
    }
    
    private fun buildUserPrompt(
        vision: VisionSummary,
        locationDesc: String?,
        langTag: String,
        queryType: String
    ): String {
        val builder = StringBuilder()
        
        if (locationDesc != null) {
            builder.append("Location: $locationDesc\n\n")
        }
        
        if (vision.objects.isNotEmpty()) {
            builder.append("Detected objects:\n")
            // Sort by confidence and area to prioritize most visible objects
            val sortedObjects = vision.objects.sortedByDescending { it.score * it.areaPercent }
            sortedObjects.forEach { obj ->
                val position = obj.getRelativePosition()
                val distance = obj.getApproximateDistance()
                builder.append("- ${obj.label} (${position}, $distance, confidence: ${String.format("%.2f", obj.score)}, area: ${String.format("%.1f", obj.areaPercent * 100)}%)\n")
            }
            builder.append("\n")
        } else {
            builder.append("No objects detected.\n\n")
        }
        
        if (vision.ocrTexts.isNotEmpty()) {
            builder.append("Text visible:\n")
            vision.ocrTexts.take(3).forEach { text ->
                builder.append("- $text\n")
            }
            builder.append("\n")
        }
        
        // Different prompts for different query types
        if (queryType == "describe_scene") {
            builder.append("User asked: 'Describe the scene' or similar question.\n\n")
            builder.append("🚨 CRITICAL: Look at the detected objects list above. ")
            builder.append("If you see ANY generic labels like 'fashion_item', 'home_item', 'detected_item', 'electronic_device', or 'food', ")
            builder.append("you MUST infer what they actually are based on context clues:\n")
            builder.append("- 'home_item' in an indoor scene with furniture → likely 'chair', 'table', 'bed', or 'sofa'\n")
            builder.append("- 'home_item' that's medium-sized → could be 'laptop', 'phone', 'bottle', 'cup', or 'book'\n")
            builder.append("- 'fashion_item' → likely 'bag', 'backpack', 'clothes', 'shirt', or 'pants'\n")
            builder.append("- 'food' → could be 'bottle', 'cup', 'packet', or 'container' (but water bottle is NOT food!)\n")
            builder.append("- 'electronic_device' → likely 'laptop', 'phone', or 'tablet'\n\n")
            builder.append("Provide a comprehensive description: 'The scene contains [specific object1], [specific object2], and [specific object3].' ")
            builder.append("NEVER use generic terms in your response. Always use specific object names like 'chair', 'laptop', 'backpack', 'book', 'bottle', etc. ")
            builder.append("Answer in natural $langTag language, 1-2 sentences listing all major objects.")
        } else {
            builder.append("User asked: 'What is in front of me?' or similar question.\n\n")
            builder.append("🚨 CRITICAL: Look at the detected objects list above. ")
            builder.append("If you see ANY generic labels like 'fashion_item', 'home_item', 'detected_item', 'electronic_device', or 'food', ")
            builder.append("you MUST infer what they actually are:\n")
            builder.append("- 'home_item' that's large and rectangular → likely 'chair', 'table', 'bed', or 'sofa'\n")
            builder.append("- 'home_item' that's medium-sized → could be 'laptop', 'phone', 'bottle', 'cup', or 'book'\n")
            builder.append("- 'fashion_item' → likely 'bag', 'backpack', 'clothes', 'shirt', or 'pants'\n")
            builder.append("- 'food' → could be 'bottle', 'cup', 'packet', or 'container' (but water bottle is NOT food!)\n")
            builder.append("- 'electronic_device' → likely 'laptop', 'phone', or 'tablet'\n\n")
            builder.append("Provide a natural answer: 'There is a [specific object] in front of you.' ")
            builder.append("NEVER say 'There is a fashion_item' or 'There is a home_item' - always use specific names like 'chair', 'laptop', 'backpack', 'book', 'bottle', etc. ")
            builder.append("If multiple objects, mention the most prominent ones first. ")
            builder.append("Answer in natural $langTag language, 1-2 sentences maximum.")
        }
        
        return builder.toString()
    }
}

