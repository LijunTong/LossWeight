package com.joont.loseweight.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.joont.loseweight.ui.theme.LoseWeightTheme
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SnackbarMessageEffectTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `离开页面再返回时已消费的提示不会重播`() {
        var message by mutableStateOf<String?>(null)
        var onMain by mutableStateOf(true)

        compose.setContent {
            LoseWeightTheme {
                if (onMain) {
                    val snackbar = remember { SnackbarHostState() }
                    SnackbarMessageEffect(
                        snackbarHostState = snackbar,
                        message = message,
                        onConsume = { message = null },
                    ) { text ->
                        snackbar.showSnackbar(text, duration = SnackbarDuration.Indefinite)
                    }
                    SnackbarHost(snackbar)
                } else {
                    Text("其他页面")
                }
            }
        }

        compose.runOnIdle { message = "称呼已保存" }
        compose.waitForIdle()
        compose.onNodeWithText("称呼已保存").assertExists()
        compose.runOnIdle {
            assertNull(message)
            onMain = false
        }
        compose.waitForIdle()
        compose.onNodeWithText("其他页面").assertExists()

        compose.runOnIdle { onMain = true }
        compose.waitForIdle()
        compose.onNodeWithText("称呼已保存").assertDoesNotExist()
        assertNull(message)
    }
}
