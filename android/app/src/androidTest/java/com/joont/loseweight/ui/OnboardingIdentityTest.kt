package com.joont.loseweight.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
    fun `年龄步进视觉缩小但两个点击区仍至少四十八dp`() {
        var age = "30"
        compose.setContent {
            LoseWeightTheme {
                AgeStepper(age = age, onAge = { age = it })
            }
        }
        compose.onNodeWithContentDescription("增加一岁").performClick()
        compose.waitForIdle()
        assertEquals("31", age)
        val minus = compose.onNodeWithContentDescription("减少一岁").getUnclippedBoundsInRoot()
        val plus = compose.onNodeWithContentDescription("增加一岁").getUnclippedBoundsInRoot()
        assertEquals(true, minus.right - minus.left >= 48.dp)
        assertEquals(true, plus.right - plus.left >= 48.dp)
    }
}
