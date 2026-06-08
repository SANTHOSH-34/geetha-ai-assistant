package com.geetha.geetha

import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {
    
    private lateinit var translationHelper: TranslationHelper
    private lateinit var chatGPTHelper: EnhancedChatGPTHelper
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        
        translationHelper = TranslationHelper(this)
        chatGPTHelper = EnhancedChatGPTHelper(this)
        
        setupUI()
        loadCurrentSettings()
    }
    
    private fun setupUI() {
        // Setup language spinner
        val languages = translationHelper.getSupportedLanguages()
        val languageNames = languages.keys.toList()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, languageNames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        findViewById<android.widget.Spinner>(R.id.language_spinner).adapter = adapter
        
        // Setup buttons
        findViewById<android.widget.Button>(R.id.reset_token_btn).setOnClickListener {
            resetTokenUsage()
        }
        
        findViewById<android.widget.Button>(R.id.save_settings_btn).setOnClickListener {
            saveSettings()
        }
    }
    
    private fun loadCurrentSettings() {
        val sharedPrefs = getSharedPreferences("GeethaSettings", Context.MODE_PRIVATE)
        
        // Load language
        val currentLanguage = sharedPrefs.getString("language", TranslationHelper.ENGLISH) ?: TranslationHelper.ENGLISH
        val languages = translationHelper.getSupportedLanguages()
        val languageNames = languages.keys.toList()
        val languageCodes = languages.values.toList()
        val languageIndex = languageCodes.indexOf(currentLanguage)
        if (languageIndex >= 0) {
            findViewById<android.widget.Spinner>(R.id.language_spinner).setSelection(languageIndex)
        }
        
        // Load emergency contact
        val emergencyContact = sharedPrefs.getString("emergency_contact", "8008968462") ?: "8008968462"
        findViewById<android.widget.EditText>(R.id.emergency_contact_edit).setText(emergencyContact)
        
        // Load API keys
        val openaiKey = sharedPrefs.getString("openai_api_key", "") ?: ""
        findViewById<android.widget.EditText>(R.id.openai_api_key_edit).setText(openaiKey)
        updateApiKeyStatus(R.id.openai_api_key_status, openaiKey.isNotBlank())
        
        val bingKey = sharedPrefs.getString("bing_search_key", "") ?: ""
        findViewById<android.widget.EditText>(R.id.bing_search_key_edit).setText(bingKey)
        updateApiKeyStatus(R.id.bing_search_key_status, bingKey.isNotBlank())
        
        val googleKey = sharedPrefs.getString("google_search_key", "") ?: ""
        findViewById<android.widget.EditText>(R.id.google_search_key_edit).setText(googleKey)
        val googleEngineId = sharedPrefs.getString("google_search_engine_id", "") ?: ""
        findViewById<android.widget.EditText>(R.id.google_search_engine_id_edit).setText(googleEngineId)
        updateApiKeyStatus(R.id.google_search_key_status, googleKey.isNotBlank() && googleEngineId.isNotBlank())
        
        // Load vibration setting
        val vibrationEnabled = sharedPrefs.getBoolean("vibration_enabled", true)
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.vibration_switch).isChecked = vibrationEnabled
        
        // Load token usage
        val tokenUsage = sharedPrefs.getInt("token_usage", 0)
        val tokenLimit = 100000
        val percentage = (tokenUsage * 100) / tokenLimit
        findViewById<android.widget.TextView>(R.id.token_usage_text).text = 
            "Token Usage: $tokenUsage/$tokenLimit ($percentage%)"
    }
    
    private fun saveSettings() {
        val sharedPrefs = getSharedPreferences("GeethaSettings", Context.MODE_PRIVATE)
        val editor = sharedPrefs.edit()
        
        // Save language
        val selectedLanguage = findViewById<android.widget.Spinner>(R.id.language_spinner).selectedItem.toString()
        val languages = translationHelper.getSupportedLanguages()
        val languageCode = languages[selectedLanguage] ?: TranslationHelper.ENGLISH
        editor.putString("language", languageCode)
        
        // Save emergency contact
        val emergencyContact = findViewById<android.widget.EditText>(R.id.emergency_contact_edit).text.toString()
        editor.putString("emergency_contact", emergencyContact)
        
        // Save API keys
        val openaiKey = findViewById<android.widget.EditText>(R.id.openai_api_key_edit).text.toString().trim()
        editor.putString("openai_api_key", openaiKey)
        
        val bingKey = findViewById<android.widget.EditText>(R.id.bing_search_key_edit).text.toString().trim()
        editor.putString("bing_search_key", bingKey)
        
        val googleKey = findViewById<android.widget.EditText>(R.id.google_search_key_edit).text.toString().trim()
        editor.putString("google_search_key", googleKey)
        
        val googleEngineId = findViewById<android.widget.EditText>(R.id.google_search_engine_id_edit).text.toString().trim()
        editor.putString("google_search_engine_id", googleEngineId)
        
        // Save vibration setting
        val vibrationEnabled = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.vibration_switch).isChecked
        editor.putBoolean("vibration_enabled", vibrationEnabled)
        
        editor.apply()
        
        // Update status indicators
        updateApiKeyStatus(R.id.openai_api_key_status, openaiKey.isNotBlank())
        updateApiKeyStatus(R.id.bing_search_key_status, bingKey.isNotBlank())
        val googleKeyValid = googleKey.isNotBlank() && googleEngineId.isNotBlank()
        updateApiKeyStatus(R.id.google_search_key_status, googleKeyValid)
        
        com.geetha.geetha.utils.ToastHelper.showToast(Toast.makeText(this, "Settings saved successfully", Toast.LENGTH_SHORT))
        finish()
    }
    
    private fun updateApiKeyStatus(statusViewId: Int, isConfigured: Boolean) {
        val statusView = findViewById<android.widget.TextView>(statusViewId)
        if (statusView != null) {
            statusView.text = if (isConfigured) "✓ Configured" else "✗ Not configured"
            statusView.setTextColor(if (isConfigured) 
                android.graphics.Color.parseColor("#4CAF50") 
            else 
                android.graphics.Color.parseColor("#F44336"))
        }
    }
    
    private fun resetTokenUsage() {
        val sharedPrefs = getSharedPreferences("GeethaSettings", Context.MODE_PRIVATE)
        sharedPrefs.edit().putInt("token_usage", 0).apply()
        
        // Update UI
        findViewById<android.widget.TextView>(R.id.token_usage_text).text = "Token Usage: 0/100000 (0%)"
        
        com.geetha.geetha.utils.ToastHelper.showToast(Toast.makeText(this, "Token usage reset successfully", Toast.LENGTH_SHORT))
    }
}
