package com.joont.loseweight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.ui.theme.*

@Composable
fun ManageToggle(
    managing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (managing) "完成" else "管理",
            color = if (managing) Green800 else Muted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun DangerCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = AppShapes.Compact
    Box(
        modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(Dimens.CompactHeight).clip(shape).background(DangerSoft).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text(text, color = Danger, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** 明细行里的小操作胶囊：编辑是描边，删除是淡色底。 */
@Composable
fun LedgerAction(text: String, color: Color, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.defaultMinSize(minWidth = Dimens.TouchMin, minHeight = Dimens.TouchMin)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(9.dp))
                .background(if (filled) color.copy(alpha = .10f) else Color.Transparent)
                .then(if (filled) Modifier else Modifier.border(1.dp, Line, RoundedCornerShape(9.dp)))
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = color, style = AppText.Micro, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
