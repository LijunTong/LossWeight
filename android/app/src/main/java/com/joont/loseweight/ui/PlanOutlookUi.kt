package com.joont.loseweight.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.joont.loseweight.domain.rules.PlanOutlook
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted

@Composable
internal fun PlanOutlookDetails(outlook: PlanOutlook, modifier: Modifier = Modifier) {
    val text = remember(outlook) { planOutlookText(outlook) }
    Column(modifier) {
        Text(text.trajectory, color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(4.dp))
        Text(text.goalGap, color = InkSoft, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(4.dp))
        Text(text.disclaimer, color = Muted, style = AppText.Caption)
    }
}
