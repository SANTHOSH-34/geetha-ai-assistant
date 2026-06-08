package com.geetha.geetha

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TranslationHelper(private val context: Context) {
    
    companion object {
        const val ENGLISH = "en"
        const val HINDI = "hi"
        const val TELUGU = "te"
        const val KANNADA = "kn"
        const val TAMIL = "ta"
        const val MALAYALAM = "ml"
        
        private val SUPPORTED_LANGUAGES = mapOf(
            "English" to ENGLISH,
            "Hindi" to HINDI,
            "Telugu" to TELUGU,
            "Kannada" to KANNADA,
            "Tamil" to TAMIL,
            "Malayalam" to MALAYALAM
        )
        
        // Comprehensive translation mappings for common phrases, objects, and scenes
        private val TRANSLATIONS = mapOf(
            "hi" to mapOf(
                // Common objects
                "person" to "व्यक्ति",
                "car" to "कार",
                "chair" to "कुर्सी",
                "table" to "मेज़",
                "book" to "किताब",
                "phone" to "फ़ोन",
                "laptop" to "लैपटॉप",
                "tv" to "टीवी",
                "cup" to "कप",
                "bottle" to "बोतल",
                "dog" to "कुत्ता",
                "cat" to "बिल्ली",
                "bird" to "पक्षी",
                "tree" to "पेड़",
                "building" to "इमारत",
                "door" to "दरवाज़ा",
                "window" to "खिड़की",
                "clock" to "घड़ी",
                "keyboard" to "कीबोर्ड",
                "mouse" to "माउस",
                
                // Common scenes
                "room" to "कमरा",
                "kitchen" to "रसोई",
                "bedroom" to "शयनकक्ष",
                "bathroom" to "बाथरूम",
                "office" to "कार्यालय",
                "street" to "सड़क",
                "park" to "पार्क",
                "beach" to "समुद्र तट",
                "forest" to "जंगल",
                "mountain" to "पहाड़",
                "garden" to "बगीचा",
                "playground" to "खेल का मैदान",
                "highway" to "हाईवे",
                "bridge" to "पुल",
                "stairs" to "सीढ़ियां",
                "road" to "सड़क",
                "path" to "रास्ता",
                "hole" to "गड्ढा",
                
                // Common phrases
                "i can see" to "मैं देख सकता हूं",
                "i see" to "मैं देख रहा हूं",
                "text" to "पाठ",
                "objects" to "वस्तुएं",
                "scene" to "दृश्य",
                "obstacle" to "बाधा",
                "detected" to "पता चला",
                "no" to "नहीं",
                "you are in a" to "आप एक में हैं",
                "you are on a" to "आप एक पर हैं",
                "you are at a" to "आप एक पर हैं",
                "you are near" to "आप के पास हैं",
                "you are in an area with" to "आप एक क्षेत्र में हैं जहां",
                "area with" to "क्षेत्र जहां",
                
                // Additional common words
                "person" to "व्यक्ति",
                "car" to "कार",
                "chair" to "कुर्सी",
                "table" to "मेज़",
                "door" to "दरवाज़ा",
                "window" to "खिड़की",
                "stairs" to "सीढ़ियां",
                "room" to "कमरा",
                "kitchen" to "रसोई",
                "office" to "कार्यालय",
                "building" to "इमारत",
                "tree" to "पेड़",
                "road" to "सड़क",
                "path" to "रास्ता",
                "hole" to "गड्ढा",
                "exit" to "बाहर निकलें",
                "stop" to "रुकें",
                "enter" to "प्रवेश करें",
                "open" to "खोलें",
                "close" to "बंद करें",
                "emergency" to "आपातकाल",
                "help" to "मदद",
                "danger" to "खतरा",
                "warning" to "चेतावनी",
                "caution" to "सावधानी",
                "safe" to "सुरक्षित",
                "unsafe" to "असुरक्षित"
            ),
            "te" to mapOf(
                // Common objects
                "person" to "వ్యక్తి",
                "car" to "కార్",
                "chair" to "కుర్చీ",
                "table" to "మేజ్",
                "book" to "పుస్తకం",
                "phone" to "ఫోన్",
                "laptop" to "ల్యాప్టాప్",
                "tv" to "టీవీ",
                "cup" to "కప్",
                "bottle" to "బాటిల్",
                "dog" to "కుక్క",
                "cat" to "పిల్లి",
                "bird" to "పక్షి",
                "tree" to "చెట్టు",
                "building" to "భవనం",
                "door" to "తలుపు",
                "window" to "కిటికీ",
                "clock" to "గడియారం",
                "keyboard" to "కీబోర్డ్",
                "mouse" to "మౌస్",
                
                // Common scenes
                "room" to "గది",
                "kitchen" to "వంటగది",
                "bedroom" to "నిద్రగది",
                "bathroom" to "స్నానగది",
                "office" to "కార్యాలయం",
                "street" to "వీధి",
                "park" to "పార్క్",
                "beach" to "సముద్రతీరం",
                "forest" to "అడవి",
                "mountain" to "పర్వతం",
                "garden" to "గార్డెన్",
                "playground" to "ఆటస్థలం",
                "highway" to "హైవే",
                "bridge" to "వంతెన",
                "stairs" to "మెట్లు",
                "road" to "రోడ్",
                "path" to "మార్గం",
                "hole" to "గుంట",
                
                // Common phrases
                "i can see" to "నేను చూడగలను",
                "i see" to "నేను చూస్తున్నాను",
                "text" to "టెక్స్ట్",
                "objects" to "వస్తువులు",
                "scene" to "దృశ్యం",
                "obstacle" to "అడ్డంకి",
                "detected" to "గుర్తించబడింది",
                "no" to "లేదు",
                "you are in a" to "మీరు ఒక లో ఉన్నారు",
                "you are on a" to "మీరు ఒక మీద ఉన్నారు",
                "you are at a" to "మీరు ఒక వద్ద ఉన్నారు",
                "you are near" to "మీరు దగ్గర ఉన్నారు",
                "you are in an area with" to "మీరు ఒక ప్రాంతంలో ఉన్నారు ఇక్కడ",
                "area with" to "ప్రాంతంలో ఇక్కడ",
                
                // Additional common words
                "person" to "వ్యక్తి",
                "car" to "కార్",
                "chair" to "కుర్చీ",
                "table" to "మేజ్",
                "door" to "తలుపు",
                "window" to "కిటికీ",
                "stairs" to "మెట్లు",
                "room" to "గది",
                "kitchen" to "వంటగది",
                "office" to "కార్యాలయం",
                "building" to "భవనం",
                "tree" to "చెట్టు",
                "road" to "రోడ్",
                "path" to "మార్గం",
                "hole" to "గుంట",
                "exit" to "నిష్క్రమించండి",
                "stop" to "ఆపండి",
                "enter" to "ప్రవేశించండి",
                "open" to "తెరవండి",
                "close" to "మూసివేయండి",
                "emergency" to "తక్షణ",
                "help" to "సహాయం",
                "danger" to "ప్రమాదం",
                "warning" to "హెచ్చరిక",
                "caution" to "జాగ్రత్త",
                "safe" to "సురక్షితం",
                "unsafe" to "అసురక్షితం"
            ),
            "kn" to mapOf(
                // Common objects
                "person" to "ವ್ಯಕ್ತಿ",
                "car" to "ಕಾರ್",
                "chair" to "ಕುರ್ಚಿ",
                "table" to "ಮೇಜು",
                "book" to "ಪುಸ್ತಕ",
                "phone" to "ಫೋನ್",
                "laptop" to "ಲ್ಯಾಪ್ಟಾಪ್",
                "tv" to "ಟಿವಿ",
                "cup" to "ಕಪ್",
                "bottle" to "ಬಾಟಲಿ",
                "dog" to "ನಾಯಿ",
                "cat" to "ಬೆಕ್ಕು",
                "bird" to "ಹಕ್ಕಿ",
                "tree" to "ಮರ",
                "building" to "ಕಟ್ಟಡ",
                "door" to "ಬಾಗಿಲು",
                "window" to "ಕಿಟಕಿ",
                "clock" to "ಗಡಿಯಾರ",
                "keyboard" to "ಕೀಬೋರ್ಡ್",
                "mouse" to "ಮೌಸ್",
                
                // Common scenes
                "room" to "ಕೋಣೆ",
                "kitchen" to "ಅಡುಗೆಮನೆ",
                "bedroom" to "ಮಲಗುವ ಕೋಣೆ",
                "bathroom" to "ಸ್ನಾನಗೃಹ",
                "office" to "ಕಚೇರಿ",
                "street" to "ರಸ್ತೆ",
                "park" to "ಉದ್ಯಾನ",
                "beach" to "ಕಡಲತೀರ",
                "forest" to "ಅರಣ್ಯ",
                "mountain" to "ಪರ್ವತ",
                "garden" to "ತೋಟ",
                "playground" to "ಆಟದ ಮೈದಾನ",
                "highway" to "ಹೆದ್ದಾರಿ",
                "bridge" to "ಸೇತುವೆ",
                "stairs" to "ಮೆಟ್ಟಿಲುಗಳು",
                "road" to "ರಸ್ತೆ",
                "path" to "ಮಾರ್ಗ",
                "hole" to "ಗುಳಿ",
                
                // Common phrases
                "i can see" to "ನಾನು ನೋಡಬಹುದು",
                "i see" to "ನಾನು ನೋಡುತ್ತಿದ್ದೇನೆ",
                "text" to "ಪಠ್ಯ",
                "objects" to "ವಸ್ತುಗಳು",
                "scene" to "ದೃಶ್ಯ",
                "obstacle" to "ಅಡಚಣೆ",
                "detected" to "ಪತ್ತೆಯಾಯಿತು",
                "no" to "ಇಲ್ಲ",
                "you are in a" to "ನೀವು ಒಂದರಲ್ಲಿ ಇದ್ದೀರಿ",
                "you are on a" to "ನೀವು ಒಂದರ ಮೇಲೆ ಇದ್ದೀರಿ",
                "you are at a" to "ನೀವು ಒಂದರ ಬಳಿ ಇದ್ದೀರಿ",
                "you are near" to "ನೀವು ಹತ್ತಿರ ಇದ್ದೀರಿ",
                "you are in an area with" to "ನೀವು ಒಂದು ಪ್ರದೇಶದಲ್ಲಿ ಇದ್ದೀರಿ ಅಲ್ಲಿ",
                "area with" to "ಪ್ರದೇಶದಲ್ಲಿ ಅಲ್ಲಿ",
                
                // Additional common words
                "person" to "ವ್ಯಕ್ತಿ",
                "car" to "ಕಾರ್",
                "chair" to "ಕುರ್ಚಿ",
                "table" to "ಮೇಜು",
                "door" to "ಬಾಗಿಲು",
                "window" to "ಕಿಟಕಿ",
                "stairs" to "ಮೆಟ್ಟಿಲುಗಳು",
                "room" to "ಕೋಣೆ",
                "kitchen" to "ಅಡುಗೆಮನೆ",
                "office" to "ಕಚೇರಿ",
                "building" to "ಕಟ್ಟಡ",
                "tree" to "ಮರ",
                "road" to "ರಸ್ತೆ",
                "path" to "ಮಾರ್ಗ",
                "hole" to "ಗುಳಿ",
                "exit" to "ನಿರ್ಗಮಿಸಿ",
                "stop" to "ನಿಲ್ಲಿಸಿ",
                "enter" to "ಪ್ರವೇಶಿಸಿ",
                "open" to "ತೆರೆಯಿರಿ",
                "close" to "ಮುಚ್ಚಿ",
                "emergency" to "ತುರ್ತು",
                "help" to "ಸಹಾಯ",
                "danger" to "ಅಪಾಯ",
                "warning" to "ಎಚ್ಚರಿಕೆ",
                "caution" to "ಜಾಗರೂಕತೆ",
                "safe" to "ಸುರಕ್ಷಿತ",
                "unsafe" to "ಅಸುರಕ್ಷಿತ"
            ),
            "ta" to mapOf(
                // Common objects
                "person" to "நபர்",
                "car" to "கார்",
                "chair" to "நாற்காலி",
                "table" to "மேசை",
                "book" to "புத்தகம்",
                "phone" to "தொலைபேசி",
                "laptop" to "லேப்டாப்",
                "tv" to "டிவி",
                "cup" to "கோப்பை",
                "bottle" to "பாட்டில்",
                "dog" to "நாய்",
                "cat" to "பூனை",
                "bird" to "பறவை",
                "tree" to "மரம்",
                "building" to "கட்டடம்",
                "door" to "கதவு",
                "window" to "ஜன்னல்",
                "clock" to "கடிகாரம்",
                "keyboard" to "விசைப்பலகை",
                "mouse" to "சுட்டி",
                
                // Common scenes
                "room" to "அறை",
                "kitchen" to "சமையலறை",
                "bedroom" to "படுக்கையறை",
                "bathroom" to "குளியலறை",
                "office" to "அலுவலகம்",
                "street" to "தெரு",
                "park" to "பூங்கா",
                "beach" to "கடற்கரை",
                "forest" to "காடு",
                "mountain" to "மலை",
                "garden" to "தோட்டம்",
                "playground" to "விளையாட்டு மைதானம்",
                "highway" to "நெடுஞ்சாலை",
                "bridge" to "பாலம்",
                "stairs" to "படிக்கட்டுகள்",
                "road" to "சாலை",
                "path" to "பாதை",
                "hole" to "துளை",
                
                // Common phrases
                "i can see" to "நான் பார்க்க முடியும்",
                "i see" to "நான் பார்க்கிறேன்",
                "text" to "உரை",
                "objects" to "பொருள்கள்",
                "scene" to "காட்சி",
                "obstacle" to "தடை",
                "detected" to "கண்டறியப்பட்டது",
                "no" to "இல்லை",
                "you are in a" to "நீங்கள் ஒரு இல் இருக்கிறீர்கள்",
                "you are on a" to "நீங்கள் ஒரு மீது இருக்கிறீர்கள்",
                "you are at a" to "நீங்கள் ஒரு அருகே இருக்கிறீர்கள்",
                "you are near" to "நீங்கள் அருகே இருக்கிறீர்கள்",
                "you are in an area with" to "நீங்கள் ஒரு பகுதியில் இருக்கிறீர்கள் அங்கு",
                "area with" to "பகுதியில் அங்கு",
                
                // Additional common words
                "person" to "நபர்",
                "car" to "கார்",
                "chair" to "நாற்காலி",
                "table" to "மேசை",
                "door" to "கதவு",
                "window" to "ஜன்னல்",
                "stairs" to "படிக்கட்டுகள்",
                "room" to "அறை",
                "kitchen" to "சமையலறை",
                "office" to "அலுவலகம்",
                "building" to "கட்டடம்",
                "tree" to "மரம்",
                "road" to "சாலை",
                "path" to "பாதை",
                "hole" to "துளை",
                "exit" to "வெளியேறு",
                "stop" to "நிறுத்து",
                "enter" to "நுழைய",
                "open" to "திற",
                "close" to "மூடு",
                "emergency" to "அவசர",
                "help" to "உதவி",
                "danger" to "ஆபத்து",
                "warning" to "எச்சரிக்கை",
                "caution" to "எச்சரிக்கை",
                "safe" to "பாதுகாப்பான",
                "unsafe" to "பாதுகாப்பற்ற"
            ),
            "ml" to mapOf(
                // Common objects
                "person" to "വ്യക്തി",
                "car" to "കാർ",
                "chair" to "കസേര",
                "table" to "മേശ",
                "book" to "പുസ്തകം",
                "phone" to "ഫോൺ",
                "laptop" to "ലാപ്റ്റോപ്പ്",
                "tv" to "ടിവി",
                "cup" to "കപ്പ്",
                "bottle" to "ബോട്ടിൽ",
                "dog" to "നായ",
                "cat" to "പൂച്ച",
                "bird" to "പക്ഷി",
                "tree" to "മരം",
                "building" to "കെട്ടിടം",
                "door" to "വാതിൽ",
                "window" to "ജനൽ",
                "clock" to "ഘടികാരം",
                "keyboard" to "കീബോർഡ്",
                "mouse" to "മൗസ്",
                
                // Common scenes
                "room" to "മുറി",
                "kitchen" to "അടുക്കള",
                "bedroom" to "കിടപ്പുമുറി",
                "bathroom" to "കുളിമുറി",
                "office" to "ഓഫീസ്",
                "street" to "വീഥി",
                "park" to "പാർക്ക്",
                "beach" to "കടൽത്തീരം",
                "forest" to "വനം",
                "mountain" to "പർവ്വതം",
                "garden" to "ഗാർഡൻ",
                "playground" to "കളിസ്ഥലം",
                "highway" to "പാത",
                "bridge" to "പാലം",
                "stairs" to "കോവണികൾ",
                "road" to "റോഡ്",
                "path" to "പാത",
                "hole" to "തുള",
                
                // Common phrases
                "i can see" to "എനിക്ക് കാണാം",
                "i see" to "ഞാൻ കാണുന്നു",
                "text" to "എഴുത്ത്",
                "objects" to "വസ്തുക്കൾ",
                "scene" to "ദൃശ്യം",
                "obstacle" to "തടസ്സം",
                "detected" to "കണ്ടെത്തി",
                "no" to "ഇല്ല",
                "you are in a" to "നിങ്ങൾ ഒരു ലെ ആണ്",
                "you are on a" to "നിങ്ങൾ ഒരു ലെ ആണ്",
                "you are at a" to "നിങ്ങൾ ഒരു ലെ ആണ്",
                "you are near" to "നിങ്ങൾ അടുത്ത് ആണ്",
                "you are in an area with" to "നിങ്ങൾ ഒരു മേഖലയിൽ ആണ് അവിടെ",
                "area with" to "മേഖലയിൽ അവിടെ",
                
                // Additional common words
                "person" to "വ്യക്തി",
                "car" to "കാർ",
                "chair" to "കസേര",
                "table" to "മേശ",
                "door" to "വാതിൽ",
                "window" to "ജനൽ",
                "stairs" to "കോവണികൾ",
                "room" to "മുറി",
                "kitchen" to "അടുക്കള",
                "office" to "ഓഫീസ്",
                "building" to "കെട്ടിടം",
                "tree" to "മരം",
                "road" to "റോഡ്",
                "path" to "പാത",
                "hole" to "തുള",
                "exit" to "പുറത്ത്",
                "stop" to "നിർത്തുക",
                "enter" to "കടക്കുക",
                "open" to "തുറക്കുക",
                "close" to "അടയ്ക്കുക",
                "emergency" to "അടിയന്തിര",
                "help" to "സഹായം",
                "danger" to "അപകടം",
                "warning" to "മുന്നറിയിപ്പ്",
                "caution" to "ശ്രദ്ധ",
                "safe" to "സുരക്ഷിതം",
                "unsafe" to "അസുരക്ഷിതം"
            )
        )
    }
    
    fun getSupportedLanguages(): Map<String, String> = SUPPORTED_LANGUAGES
    
    suspend fun translateText(text: String, targetLanguage: String): String {
        return withContext(Dispatchers.IO) {
            if (targetLanguage == ENGLISH) {
                return@withContext text
            }
            
            val translations = TRANSLATIONS[targetLanguage] ?: return@withContext text
            
            // Try to find exact phrase matches first
            var translatedText = text
            for ((english, translation) in translations) {
                translatedText = translatedText.replace(english, translation, ignoreCase = true)
            }
            
            // If no translation found, try word-by-word
            if (translatedText == text) {
                val words = text.split(" ")
                val translatedWords = words.map { word ->
                    translations[word.lowercase()] ?: word
                }
                translatedText = translatedWords.joinToString(" ")
            }
            
            translatedText
        }
    }
    
    suspend fun isLanguageDownloaded(languageCode: String): Boolean {
        return true // Simplified version always returns true
    }
    
    suspend fun downloadLanguageModel(languageCode: String): Boolean {
        return true // Simplified version always returns true
    }
    
    fun close() {
        // No cleanup needed for simplified version
    }
}
