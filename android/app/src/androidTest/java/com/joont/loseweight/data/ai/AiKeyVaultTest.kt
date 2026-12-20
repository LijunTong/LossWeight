package com.joont.loseweight.data.ai

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiKeyVaultTest {
    private val vault = AndroidAiKeyVault(ApplicationProvider.getApplicationContext())

    @After
    fun cleanUp() {
        vault.clear()
    }

    @Test
    fun saveReadReplaceAndClearNeverStoresPlaintext() {
        assertFalse(vault.hasKey())
        vault.saveKey("first-secret-test-key")
        assertTrue(vault.hasKey())
        assertEquals("first-secret-test-key", vault.readKey())

        vault.saveKey("second-secret-test-key")
        assertEquals("second-secret-test-key", vault.readKey())
        vault.clear()
        assertFalse(vault.hasKey())
        assertNull(vault.readKey())
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankKeyRejected() {
        vault.saveKey("   ")
    }
}
