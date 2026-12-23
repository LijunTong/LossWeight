package com.joont.loseweight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.joont.loseweight.domain.model.EnergySex
import com.joont.loseweight.ui.theme.LoseWeightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OnboardingIdentityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `性别选择器紧凑分段并支持切换`() {
        var selected = EnergySex.FEMALE
        compose.setContent {
            LoseWeightTheme {
                IdentitySexSelector(
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
        }
        compose.onNodeWithText("女").assertExists()
        compose.onNodeWithText("男").assertExists().performClick()
        compose.waitForIdle()
        assertEquals(EnergySex.MALE, selected)
    }

    @Test
    fun `年龄只保留输入框且不再显示加减按钮`() {
        var age by mutableStateOf("30")
        compose.setContent {
            LoseWeightTheme {
                AgeField(age = age, onAge = { age = it })
            }
        }
        compose.onNodeWithContentDescription("增加一岁").assertDoesNotExist()
        compose.onNodeWithContentDescription("减少一岁").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("3123")
        compose.waitForIdle()
        assertEquals("312", age)
    }
}
