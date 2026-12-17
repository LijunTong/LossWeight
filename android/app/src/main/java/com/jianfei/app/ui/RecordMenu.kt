package com.jianfei.app.ui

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
import com.jianfei.app.ui.theme.Green700
import com.jianfei.app.ui.theme.Green950
import com.jianfei.app.ui.theme.Ink
import com.jianfei.app.ui.theme.Line
import com.jianfei.app.ui.theme.Muted
import com.jianfei.app.ui.theme.Paper
import com.jianfei.app.ui.theme.SurfaceSoft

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
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 20.dp),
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
            .softShadow(shape, 10.dp)
            .clip(shape)
            .background(Paper)
            .border(1.dp, Line.copy(alpha = .7f), shape)
            .padding(PaddingValues(horizontal = 20.dp, vertical = 18.dp)),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("记录", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            Text("选择一项", color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordChoiceTile("饮食", AppGlyph.MEAL, onFood, Modifier.weight(1f))
            RecordChoiceTile("运动", AppGlyph.EXERCISE, onExercise, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecordChoiceTile("喝水", AppGlyph.DROP, onWater, Modifier.weight(1f))
            RecordChoiceTile("体重", AppGlyph.SCALE, onWeight, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecordChoiceTile(
    title: String,
    glyph: AppGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.defaultMinSize(minHeight = 60.dp)
            .clip(shape)
            .background(SurfaceSoft)
            .border(1.dp, Line.copy(alpha = .62f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(glyph, Green700, Modifier.size(22.dp), 1.8.dp)
        Spacer(Modifier.width(10.dp))
        Text(title, color = Ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
    }
}
