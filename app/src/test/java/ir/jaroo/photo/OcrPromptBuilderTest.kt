package ir.jaroo.photo

import org.junit.Assert.assertTrue
import org.junit.Test

class OcrPromptBuilderTest {

    @Test
    fun autoPromptCoversBothLanguagesAndForbidsTranslation() {
        val prompt = OcrPromptBuilder.prompt(OcrLanguage.AUTO)
        assertTrue(prompt.contains("فارسی یا انگلیسی"))
        assertTrue(prompt.contains("بدون ترجمه"))
        assertTrue(prompt.contains("نامشخص"))
    }

    @Test
    fun englishModeAsksForEnglish() {
        assertTrue(OcrPromptBuilder.prompt(OcrLanguage.ENGLISH).contains("انگلیسی"))
    }

    @Test
    fun persianModeAsksForPersian() {
        assertTrue(OcrPromptBuilder.prompt(OcrLanguage.PERSIAN).contains("فارسی"))
    }

    @Test
    fun systemPromptIsNotBlank() {
        assertTrue(OcrPromptBuilder.systemPrompt().isNotBlank())
    }
}
