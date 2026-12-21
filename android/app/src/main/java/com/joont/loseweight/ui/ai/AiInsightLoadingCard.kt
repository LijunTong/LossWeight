package com.joont.loseweight.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.theme.InkSoft

@Composable
fun AiInsightLoadingCard(createdAtMillis: Long) {
    AiAssistantMessageFrame(createdAtMillis) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AiTypingDots()
            Text(
                stringResource(R.string.ai_insight_loading),
                color = InkSoft,
                style = AppText.Body,
            )
        }
    }
}
