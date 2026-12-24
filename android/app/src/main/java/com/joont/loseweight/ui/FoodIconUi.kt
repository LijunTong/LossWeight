package com.joont.loseweight.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.R
import com.joont.loseweight.domain.model.FoodIcon
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.Butter
import com.joont.loseweight.ui.theme.ButterInk
import com.joont.loseweight.ui.theme.InfoInk
import com.joont.loseweight.ui.theme.InfoSoft
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.SageDeep
import com.joont.loseweight.ui.theme.SuccessSoft
import com.joont.loseweight.ui.theme.SurfaceSoft
import com.joont.loseweight.ui.theme.WarmInk
import com.joont.loseweight.ui.theme.WarmSoft

private data class FoodIconColors(val background: Color, val foreground: Color)

@Composable
private fun foodIconColors(icon: FoodIcon): FoodIconColors = when (icon) {
    FoodIcon.RICE, FoodIcon.NOODLES, FoodIcon.SET_MEAL, FoodIcon.DIMSUM, FoodIcon.BREAD ->
        FoodIconColors(AccentSoft, Amber)
    FoodIcon.SOUP, FoodIcon.DRINK -> FoodIconColors(InfoSoft, InfoInk)
    FoodIcon.FAST_FOOD, FoodIcon.DISH -> FoodIconColors(WarmSoft, WarmInk)
    FoodIcon.VEGETABLE, FoodIcon.FRUIT -> FoodIconColors(SuccessSoft, SageDeep)
    FoodIcon.DESSERT -> FoodIconColors(Butter, ButterInk)
    FoodIcon.OTHER -> FoodIconColors(SurfaceSoft, Muted)
}

private fun foodIconDrawable(icon: FoodIcon): Int = when (icon) {
    FoodIcon.RICE -> R.drawable.food_icon_rice
    FoodIcon.NOODLES -> R.drawable.food_icon_noodles
    FoodIcon.SOUP -> R.drawable.food_icon_soup
    FoodIcon.SET_MEAL -> R.drawable.food_icon_set_meal
    FoodIcon.DIMSUM -> R.drawable.food_icon_dimsum
    FoodIcon.BREAD -> R.drawable.food_icon_bread
    FoodIcon.FAST_FOOD -> R.drawable.food_icon_burger
    FoodIcon.DISH -> R.drawable.food_icon_dish
    FoodIcon.VEGETABLE -> R.drawable.food_icon_veg
    FoodIcon.FRUIT -> R.drawable.food_icon_fruit
    FoodIcon.DESSERT -> R.drawable.food_icon_dessert
    FoodIcon.DRINK -> R.drawable.food_icon_drink
    FoodIcon.OTHER -> R.drawable.food_icon_other
}

/** 食物记录里的统一图标块；无文字也可由相邻食物名称识别。 */
@Composable
internal fun FoodIconTile(
    icon: FoodIcon,
    modifier: Modifier = Modifier,
    tileSize: Dp = 30.dp,
    glyphSize: Dp = tileSize * 0.64f,
    selected: Boolean = false,
) {
    val colors = foodIconColors(icon)
    val shape = RoundedCornerShape(tileSize * 0.31f)
    Box(
        modifier.size(tileSize).clip(shape).background(colors.background)
            .then(if (selected) Modifier.border(BorderStroke(2.dp, colors.foreground), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(foodIconDrawable(icon)),
            contentDescription = null,
            modifier = Modifier.size(glyphSize),
            tint = colors.foreground,
        )
    }
}

/**
 * 自定义食物里的图标选择：默认只占一行，点「更改」才展开 13 个类型。
 * 点选后立即收起，保存时随自定义食物一起写入本机。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodIconSelector(
    selected: FoodIcon,
    onSelect: (FoodIcon) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { expanded = !expanded }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FoodIconTile(selected, tileSize = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("图标", color = Muted, style = AppText.Caption)
                Text(
                    if (selected == FoodIcon.DEFAULT) "其他 · 默认公共图标" else selected.label,
                    color = Ink,
                    style = AppText.Subtitle,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                if (expanded) "收起" else "更改",
                color = Amber,
                style = AppText.Label,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
                Text("选一个最接近的类型，只用于显示，不影响营养估算。", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxItemsInEachRow = 5,
                ) {
                    FoodIcon.entries.forEach { icon ->
                        val isSelected = icon == selected
                        Column(
                            Modifier.width(50.dp).clip(RoundedCornerShape(12.dp))
                                .selectable(selected = isSelected, role = Role.RadioButton, onClick = {
                                    onSelect(icon)
                                    expanded = false
                                })
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            FoodIconTile(icon, tileSize = 38.dp, selected = isSelected)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                icon.label,
                                color = if (isSelected) Ink else Muted,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
