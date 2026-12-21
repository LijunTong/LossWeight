package com.joont.loseweight.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AmberInk

@Composable
internal fun AiMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    highlighted: Boolean = false,
    contentDescription: String? = null,
) {
    val background = if (highlighted) Amber else AccentSoft
    val tint = if (highlighted) AmberInk else Amber
    val described = if (contentDescription == null) {
        modifier
    } else {
        modifier.semantics { this.contentDescription = contentDescription }
    }
    Box(
        described.size(size).clip(CircleShape).background(background)
            .border(1.dp, if (highlighted) Amber else Amber.copy(alpha = .18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            AppGlyph.AI,
            tint,
            Modifier.size(size * .62f),
            strokeWidth = if (size <= 30.dp) 1.55.dp else 1.85.dp,
            isFilled = highlighted,
        )
    }
}
