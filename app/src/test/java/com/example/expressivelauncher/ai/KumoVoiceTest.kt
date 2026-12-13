package com.example.expressivelauncher.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KumoVoiceTest {
    @Test
    fun recognizesKumoInRussianAndEnglish() {
        assertEquals("", WakeWordDetector.extractKumoWake("Кумо!"))
        assertEquals("", WakeWordDetector.extractKumoWake("Эй, Кумо!"))
        assertEquals("открой настройки", WakeWordDetector.extractKumoWake("Кумо, открой настройки"))
        assertEquals("open settings", WakeWordDetector.extractKumoWake("Hey Kumo, open settings"))
        assertNull(WakeWordDetector.extractKumoWake("открой сервис"))
        assertNull(WakeWordDetector.extractKumoWake("покажи Кумо"))
        assertNull(WakeWordDetector.extractKumoWake("Джарвис"))
    }

    @Test
    fun cleanForSpeechStripsFormatting() {
        assertEquals(
            "Сетка 4 на 6, готово!",
            VoiceController.cleanForSpeech("""[MOOD:{"emotion":"happy"}] **Сетка 4×6** · готово!"""),
        )
    }
}
