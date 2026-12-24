package com.example.ai

import android.content.Context

/**
 * Persistent Jamabandi AI character ("Jamabandi Mitra") mood/animation states,
 * mapped strictly to real app/assistant lifecycle state.
 */
enum class AiCharacterExpression(val label: String, val labelHi: String) {
    IDLE("Ready", "तैयार"),
    LISTENING("Listening", "सुन रहा है"),
    THINKING("Thinking", "सोच रहा है"),
    SPEAKING("Responding", "उत्तर दे रहा है"),
    EXPLAINING("Explaining", "समझा रहा है"),
    HAPPY("Happy to help", "खुशी हुई"),
    GENERATING("Creating", "बना रहा है"),
    SUCCESS("Done", "पूर्ण"),
    ERROR("Needs retry", "पुनः प्रयास करें")
}

/**
 * Persistent tone/persona modes for Jamabandi Mitra.
 * Modes change tone and presentation only—never factual standards or safety rules.
 */
enum class AiCharacterMode(val id: String, val label: String, val labelHi: String, val subtitle: String) {
    FRIENDLY("friendly", "Friendly", "मित्रवत", "Warm, natural everyday conversation"),
    PROFESSIONAL("professional", "Professional", "पेशेवर", "Formal & concise for revenue records"),
    TUTOR("tutor", "Tutor", "शिक्षक", "Step-by-step plain-language guidance"),
    CREATIVE("creative", "Creative", "रचनात्मक", "Brainstorming visuals, layouts & stories"),
    CONCISE("concise", "Concise", "संक्षिप्त", "Direct short answers")
}

class AiCharacterPrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMode(): AiCharacterMode {
        val raw = prefs.getString(KEY_MODE, null)
        return AiCharacterMode.values().firstOrNull { it.id == raw } ?: AiCharacterMode.FRIENDLY
    }

    fun saveMode(mode: AiCharacterMode) {
        prefs.edit().putString(KEY_MODE, mode.id).apply()
    }

    fun loadReducedMotion(): Boolean = prefs.getBoolean(KEY_REDUCED_MOTION, false)

    fun saveReducedMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
    }

    companion object {
        const val CHARACTER_NAME = "Jamabandi Mitra"
        const val CHARACTER_NAME_HI = "जमाबंदी मित्र"
        private const val PREFS_NAME = "jamabandi_character_prefs_v1"
        private const val KEY_MODE = "character_mode"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
    }
}
