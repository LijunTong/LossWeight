package com.joont.loseweight.ui

import com.joont.loseweight.data.PRIVACY_VERSION
import com.joont.loseweight.data.USER_NOTICE_VERSION
import com.joont.loseweight.data.local.ConsentStateEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentVersionTest {
    @Test
    fun `只有政策与须知版本都匹配时才视为当前同意`() {
        org.junit.Assert.assertEquals("privacy-2026.12-ai-3", PRIVACY_VERSION)
        org.junit.Assert.assertEquals("notice-2026.12-ai-3", USER_NOTICE_VERSION)
        val current = ConsentStateEntity(
            privacyPolicyVersion = PRIVACY_VERSION,
            userNoticeVersion = USER_NOTICE_VERSION,
            acceptedAtMillis = 1,
        )
        assertTrue(AppUiState(consent = current).hasCurrentConsent)
        assertFalse(
            AppUiState(
                consent = current.copy(privacyPolicyVersion = "privacy-old"),
            ).hasCurrentConsent,
        )
        assertFalse(
            AppUiState(
                consent = current.copy(userNoticeVersion = "notice-old"),
            ).hasCurrentConsent,
        )
    }
}
