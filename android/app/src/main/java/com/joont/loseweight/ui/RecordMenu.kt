package com.joont.loseweight.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Dimens
import com.joont.loseweight.ui.theme.DisplayFont
import com.joont.loseweight.ui.theme.Faint
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.Line
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.ai.AiMark

@Composable
internal fun RecordQuickMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    onFood: () -> Unit,
    onAi: () -> Unit,
    onWater: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    val dismiss by rememberUpdatedState(onDismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = .32f))
                    .pointerInput(Unit) { detectTapGestures { dismiss() } }
                    .clearAndSetSemantics {},
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = Dimens.FloatingNavQuickMenuBottom),
            enter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(170)) { it / 3 } + fadeOut(tween(120)),
        ) {
            RecordQuickPanel(onFood = onFood, onAi = onAi, onWater = onWater, onWeight = onWeight, onExercise = onExercise)
        }
    }
}

@Composable
private fun RecordQuickPanel(
    onFood: () -> Unit,
    onAi: () -> Unit,
    onWater: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth()
            .softShadow(shape, 22.dp)
            .clip(shape)
            .background(Paper)
            .border(1.dp, Line, shape)
            .padding(PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 12.dp)),
    ) {
        Text("想记点什么？", color = Ink, fontFamily = DisplayFont, fontSize = 24.sp, lineHeight = 30.sp)
        Spacer(Modifier.height(10.dp))
        RecordAiMenuRow(onAi)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        RecordMenuRow("饮食", "记一餐", AppGlyph.MEAL, onFood)
        RecordMenuRow("喝水", "记一杯", AppGlyph.DROP, onWater)
        RecordMenuRow("体重", "称一称", AppGlyph.SCALE, onWeight)
        RecordMenuRow("运动", "动一动", AppGlyph.EXERCISE, onExercise, last = true)
    }
}

@Composable
private fun RecordAiMenuRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp)).background(AccentSoft.copy(alpha = .58f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AiMark(size = 32.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text("AI 助手", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("聊聊或记一餐", color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.weight(1f))
        Text("›", color = Amber, fontSize = 20.sp)
    }
}

@Composable
private fun RecordMenuRow(
    title: String,
    hint: String,
    glyph: AppGlyph,
    onClick: () -> Unit,
    last: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(glyph, Amber, Modifier.size(22.dp), 1.8.dp)
        Spacer(Modifier.width(14.dp))
        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(hint, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.width(10.dp))
        Text("›", color = Faint, fontSize = 18.sp)
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
}
