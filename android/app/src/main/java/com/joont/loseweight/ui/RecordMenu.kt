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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.joont.loseweight.ui.theme.ApricotInk
import com.joont.loseweight.ui.theme.ApricotSoft
import com.joont.loseweight.ui.theme.Butter
import com.joont.loseweight.ui.theme.Dimens
import com.joont.loseweight.ui.theme.Green50
import com.joont.loseweight.ui.theme.Green700
import com.joont.loseweight.ui.theme.Green800
import com.joont.loseweight.ui.theme.Green950
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.Mist
import com.joont.loseweight.ui.theme.MistInk
import com.joont.loseweight.ui.theme.Paper

@Composable
internal fun RecordQuickMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    onFood: () -> Unit,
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
                    .background(Green950.copy(alpha = .42f))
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
            RecordQuickPanel(onFood = onFood, onWater = onWater, onWeight = onWeight, onExercise = onExercise)
        }
    }
}

@Composable
private fun RecordQuickPanel(
    onFood: () -> Unit,
    onWater: () -> Unit,
    onWeight: () -> Unit,
    onExercise: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth()
            .softShadow(shape, 18.dp)
            .clip(shape)
            .background(Paper)
            .border(1.dp, Color.White.copy(alpha = .78f), shape)
            .padding(PaddingValues(start = 18.dp, top = 17.dp, end = 18.dp, bottom = 18.dp)),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("想记点什么？", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            BrandWordmark(size = 30.dp, pale = true)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordChoiceTile("饮食", "记一餐", AppGlyph.MEAL, Green50, Green700, onFood, Modifier.weight(1f))
            RecordChoiceTile("喝水", "记一杯", AppGlyph.DROP, Mist.copy(alpha = .72f), MistInk, onWater, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecordChoiceTile("体重", "称一称", AppGlyph.SCALE, ApricotSoft.copy(alpha = .82f), ApricotInk, onWeight, Modifier.weight(1f))
            RecordChoiceTile("运动", "动一动", AppGlyph.EXERCISE, Butter.copy(alpha = .72f), Green800, onExercise, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecordChoiceTile(
    title: String,
    hint: String,
    glyph: AppGlyph,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.defaultMinSize(minHeight = 72.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, Color.White.copy(alpha = .58f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = .62f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(glyph, tint, Modifier.size(21.dp), 1.9.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(hint, color = tint, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
        }
    }
}
