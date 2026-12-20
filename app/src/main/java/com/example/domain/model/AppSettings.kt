package com.example.domain.model

/**
 * Supported Gemini models exposed inside sifo AI.
 * Model IDs strictly match the Firebase AI Logic supported model catalog.
 */
enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val supportsMinimalThinking: Boolean,
    val isDefault: Boolean = false,
    val isFastest: Boolean = false,
) {
    GEMINI_4_HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        supportsMinimalThinking = false,
        isDefault = true,
    ),
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        supportsMinimalThinking = false,
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        supportsMinimalThinking = true,
        isFastest = true,
    );

    companion object {
        fun fromId(id: String?): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_4_HYDROGEN
    }
}

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val selectedModel: AiModelOption = AiModelOption.GEMINI_4_HYDROGEN,
    val customInstructions: String = "",
)
