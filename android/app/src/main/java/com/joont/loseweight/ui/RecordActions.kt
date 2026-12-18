package com.joont.loseweight.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.ui.theme.*

private enum class RevealPosition { Closed, Revealed }

data class SwipeRevealAction(
    val label: String,
    val onClick: () -> Unit,
    val danger: Boolean = true,
)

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

/**
 * 常态只展示记录本身；左滑露出低频操作。
 * 管理态（inlineActions）把同一组操作直接排在右侧，记录内容不位移。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SwipeRevealDeleteRow(
    onDelete: () -> Unit,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    containerColor: Color = Paper,
    elevated: Boolean = false,
    enabled: Boolean = true,
    forceRevealed: Boolean = false,
    inlineActions: Boolean = false,
    revealActions: List<SwipeRevealAction>? = null,
    content: @Composable () -> Unit,
) {
    val actions = revealActions ?: listOf(SwipeRevealAction("删除", onDelete))
    if (inlineActions) {
        val base = if (elevated) modifier.softShadow(shape, 10.dp) else modifier
        Row(
            base.clip(shape).background(containerColor)
                .then(if (elevated) Modifier.border(1.dp, Color.White.copy(alpha = .72f), shape) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { content() }
            Row(
                Modifier.padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                actions.forEach { action ->
                    InlineActionIcon(label = action.label, danger = action.danger, onClick = action.onClick)
                }
            }
        }
        return
    }
    val actionWidth = 64.dp * actions.size + 8.dp
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val state = remember(actionWidthPx) { AnchoredDraggableState(RevealPosition.Closed) }
    val anchors = remember(actionWidthPx) {
        DraggableAnchors {
            RevealPosition.Closed at 0f
            RevealPosition.Revealed at -actionWidthPx
        }
    }
    LaunchedEffect(anchors) {
        state.updateAnchors(anchors, RevealPosition.Closed)
    }
    val offset = state.offset.takeIf { it.isFinite() } ?: 0f
    val revealed = forceRevealed || (enabled && offset <= -actionWidthPx * 0.35f)
    val base = if (elevated) modifier.softShadow(shape, 10.dp) else modifier
    Box(
        base.clip(shape).background(containerColor)
            .then(if (elevated) Modifier.border(1.dp, Color.White.copy(alpha = .72f), shape) else Modifier),
    ) {
        if (revealed) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Row(
                    Modifier.padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actions.forEach { action ->
                        if (action.danger) DangerCompactButton(action.label, action.onClick)
                        else CompactButton(action.label, action.onClick)
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .graphicsLayer { translationX = if (enabled || forceRevealed) offset else 0f }
                .background(containerColor, shape)
                .anchoredDraggable(state = state, orientation = Orientation.Horizontal, enabled = enabled),
        ) {
            content()
        }
    }
    LaunchedEffect(enabled, forceRevealed) {
        if (forceRevealed) state.animateTo(RevealPosition.Revealed)
        else state.animateTo(RevealPosition.Closed)
    }
}

@Composable
private fun InlineActionIcon(label: String, danger: Boolean, onClick: () -> Unit) {
    val tint = if (danger) Danger else Green700
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(if (danger) DangerSoft else Green50),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(if (danger) AppGlyph.TRASH else AppGlyph.EDIT, tint, Modifier.size(16.dp), 1.9.dp)
        }
    }
}
