package com.joont.loseweight.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.CompactButton
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.Ink

@Composable
fun AiInsightLoadingCard(onCancel: () -> Unit) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Amber, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.ai_insight_loading),
                color = Ink,
                style = AppText.Body,
                modifier = Modifier.weight(1f),
            )
            CompactButton(stringResource(R.string.ai_stop), onCancel, compact = true)
        }
    }
}
