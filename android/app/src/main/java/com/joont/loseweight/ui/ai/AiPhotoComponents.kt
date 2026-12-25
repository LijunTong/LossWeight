package com.joont.loseweight.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.R
import com.joont.loseweight.domain.photo.AmountReading
import com.joont.loseweight.domain.photo.MeasureOrigin
import com.joont.loseweight.domain.photo.NumericRange
import com.joont.loseweight.domain.photo.PhotoIssueCode
import com.joont.loseweight.domain.photo.PhotoKind
import com.joont.loseweight.domain.photo.PhotoNutritionPayload
import com.joont.loseweight.domain.photo.PhotoStatus
import com.joont.loseweight.domain.photo.ReadingConfidence
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.AppIcon
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.ActionButton
import com.joont.loseweight.ui.IconActionButton
import com.joont.loseweight.ui.QingheField
import com.joont.loseweight.ui.theme.AccentSoft
import com.joont.loseweight.ui.theme.Amber
import com.joont.loseweight.ui.theme.AppShapes
import com.joont.loseweight.ui.theme.DisplayFont
import com.joont.loseweight.ui.theme.Hairline
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted
import com.joont.loseweight.ui.theme.Paper
import com.joont.loseweight.ui.theme.SurfaceSink
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** 一次拍照选择的界面状态；原图只在内存中用于预览和本次请求，不进入聊天记录。 */
internal data class AiPhotoSheetState(
    val kind: PhotoKind,
    val preview: ImageBitmap?,
    val base64: String? = null,
    val mimeType: String? = null,
    val note: String = "",
    val busy: Boolean = false,
    val rotating: Boolean = false,
    val error: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiPhotoTaskSheet(
    state: AiPhotoSheetState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onReselect: () -> Unit,
    onNoteChange: (String) -> Unit,
    onSend: () -> Unit,
    onRotate: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isLabel = state.kind == PhotoKind.NUTRITION_LABEL
    val kindTitle = stringResource(
        if (isLabel) R.string.ai_photo_label_title else R.string.ai_photo_dish_title,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = kindTitle,
                    modifier = Modifier.weight(1f),
                    color = Ink,
                    style = AppText.Emphasis,
                    fontWeight = FontWeight.SemiBold,
                )
                IconActionButton(
                    glyph = AppGlyph.CLOSE,
                    label = stringResource(R.string.ai_photo_close),
                    onClick = onDismiss,
                    tint = InkSoft,
                )
            }
            val ready = !state.busy && state.error == null && state.base64 != null && state.mimeType != null
            if (state.preview != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(218.dp).clip(RoundedCornerShape(18.dp))
                        .background(SurfaceSink),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = state.preview,
                        contentDescription = kindTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (state.rotating) {
                        Box(
                            modifier = Modifier.align(Alignment.Center).size(44.dp).clip(CircleShape).background(Paper),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Amber,
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            when {
                state.busy -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Amber,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(
                                if (isLabel) R.string.ai_photo_busy_label else R.string.ai_photo_busy_dish,
                            ),
                            color = Ink,
                            style = AppText.Emphasis,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ai_photo_busy_hint),
                        modifier = Modifier.fillMaxWidth(),
                        color = Muted,
                        style = AppText.Caption,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    ActionButton(
                        text = stringResource(R.string.ai_photo_close),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        filled = false,
                    )
                }
                ready -> {
                    Text(
                        text = stringResource(
                            if (isLabel) R.string.ai_photo_source_label_hint else R.string.ai_photo_source_dish_hint,
                        ),
                        color = InkSoft,
                        style = AppText.Body,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton(
                            text = stringResource(R.string.ai_photo_rotate),
                            onClick = onRotate,
                            modifier = Modifier.weight(1f),
                            enabled = !state.rotating,
                            filled = false,
                        )
                        ActionButton(
                            text = stringResource(R.string.ai_photo_reselect),
                            onClick = onReselect,
                            modifier = Modifier.weight(1f),
                            enabled = !state.rotating,
                            filled = false,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    QingheField(
                        value = state.note,
                        onValueChange = { onNoteChange(it.take(120)) },
                        label = stringResource(R.string.ai_photo_note_label),
                        placeholder = stringResource(R.string.ai_photo_note_hint),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.ai_photo_confirm_hint),
                        color = Muted,
                        style = AppText.Caption,
                    )
                    Spacer(Modifier.height(12.dp))
                    ActionButton(
                        text = stringResource(R.string.ai_photo_confirm_send),
                        onClick = onSend,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.rotating,
                        leadingGlyph = AppGlyph.SEND,
                    )
                }
                state.error != null -> {
                    Text(
                        text = stringResource(R.string.ai_photo_error_title),
                        modifier = Modifier.fillMaxWidth(),
                        color = Ink,
                        style = AppText.Emphasis,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.error,
                        modifier = Modifier.fillMaxWidth(),
                        color = InkSoft,
                        style = AppText.Body,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    ActionButton(
                        text = stringResource(R.string.ai_photo_retry),
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.base64 != null && state.mimeType != null,
                    )
                    Spacer(Modifier.height(6.dp))
                    ActionButton(
                        text = stringResource(R.string.ai_photo_reselect),
                        onClick = onReselect,
                        modifier = Modifier.fillMaxWidth(),
                        filled = false,
                    )
                    Spacer(Modifier.height(6.dp))
                    ActionButton(
                        text = stringResource(R.string.ai_photo_close),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        filled = false,
                    )
                }
            }
        }
    }
}

/** 对话里的照片结果卡。标签与实物共用同一套读取顺序，但每个数值各自标明来源。 */
@Composable
internal fun AiPhotoResultCard(payload: PhotoNutritionPayload) {
    val isLabelKind = payload.kind == PhotoKind.NUTRITION_LABEL
    val total = payload.total
    val names = (payload.names.map { it.text.trim() } + payload.candidateNames.map { it.text.trim() })
        .filter { it.isNotEmpty() }.distinct()
    val foodTitle = names.joinToString(" / ").ifEmpty { stringResource(R.string.ai_photo_unknown_food) }
    val primaryOrigin = listOfNotNull(
        total?.kcal, total?.proteinG, total?.fatG, total?.carbsG, total?.sodiumMg,
    ).firstOrNull()?.origin
    val statusNotice = when (payload.status) {
        PhotoStatus.NEEDS_REVIEW -> R.string.ai_photo_status_review
        PhotoStatus.NEEDS_CLARIFICATION -> R.string.ai_photo_status_clarify
        PhotoStatus.NEEDS_RETAKE -> R.string.ai_photo_status_retake
        PhotoStatus.ANALYZED -> null
    }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (isLabelKind) R.string.ai_photo_result_label_kind else R.string.ai_photo_result_dish_kind,
                    ),
                    color = Muted,
                    style = AppText.Caption,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = foodTitle,
                    color = Ink,
                    style = AppText.Emphasis,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = portionSummary(payload),
                    color = InkSoft,
                    style = AppText.Caption,
                )
            }
            Spacer(Modifier.width(8.dp))
            OriginTag(primaryOrigin)
        }

        if (statusNotice != null) {
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier.fillMaxWidth().clip(AppShapes.CardInset).background(SurfaceSink)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                Text(
                    text = stringResource(statusNotice),
                    color = Ink,
                    style = AppText.Label,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (total?.kcal != null) {
                    valueDisplay(total.kcal, "千卡")
                } else {
                    stringResource(
                        if (isLabelKind) R.string.ai_photo_value_missing_label else R.string.ai_photo_value_missing_dish,
                    )
                },
                modifier = Modifier.weight(1f),
                color = if (total?.kcal != null) Ink else Muted,
                fontFamily = DisplayFont,
                fontSize = 27.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            if (total?.kcal != null) {
                Spacer(Modifier.width(8.dp))
                OriginTag(total.kcal.origin)
            }
        }
        val printedEnergy = (payload.reading?.kcal as? AmountReading.Label)?.printedText?.trim().orEmpty()
        if (printedEnergy.isNotEmpty() && total?.kcal?.origin == MeasureOrigin.LABEL) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.ai_photo_label_original, printedEnergy),
                color = Muted,
                style = AppText.Micro,
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = Hairline)
        NutrientRow(R.string.ai_photo_nutrient_protein, total?.proteinG, "克", isLabelKind)
        NutrientRow(R.string.ai_photo_nutrient_fat, total?.fatG, "克", isLabelKind)
        NutrientRow(R.string.ai_photo_nutrient_carbs, total?.carbsG, "克", isLabelKind)
        NutrientRow(R.string.ai_photo_nutrient_sodium, total?.sodiumMg, "毫克", isLabelKind)

        Spacer(Modifier.height(10.dp))
        val confidenceText = stringResource(
            if (isLabelKind) R.string.ai_photo_confidence_label else R.string.ai_photo_confidence,
            stringResource(
                when (payload.confidence) {
                    ReadingConfidence.HIGH -> R.string.ai_photo_confidence_high
                    ReadingConfidence.MEDIUM -> R.string.ai_photo_confidence_medium
                    ReadingConfidence.LOW -> R.string.ai_photo_confidence_low
                },
            ),
        )
        Text(text = confidenceText, color = Muted, style = AppText.Caption)

        val issues = payload.issues.distinct()
        if (issues.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ai_photo_issues_title),
                color = Ink,
                style = AppText.Label,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            issues.forEach { issue ->
                Text(
                    text = "· ${stringResource(issueLabelRes(issue))}",
                    color = InkSoft,
                    style = AppText.Caption,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }

        val notes = payload.assumptions.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (isLabelKind) R.string.ai_photo_assumptions_label_title else R.string.ai_photo_assumptions_title,
                ),
                color = Ink,
                style = AppText.Label,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            notes.forEach { note ->
                Text(
                    text = "· $note",
                    color = InkSoft,
                    style = AppText.Caption,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isLabelKind) R.string.ai_photo_label_disclaimer else R.string.ai_photo_dish_disclaimer,
            ),
            color = Muted,
            style = AppText.Caption,
        )
    }
}

@Composable
private fun NutrientRow(
    @StringRes nameRes: Int,
    range: NumericRange?,
    unit: String,
    isLabelKind: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(nameRes),
            modifier = Modifier.weight(1f),
            color = InkSoft,
            style = AppText.Body,
        )
        if (range != null) {
            Text(
                text = valueDisplay(range, unit),
                color = Ink,
                style = AppText.Body,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(6.dp))
            OriginTag(range.origin)
        } else {
            Text(
                text = stringResource(
                    if (isLabelKind) R.string.ai_photo_value_missing_label else R.string.ai_photo_value_missing_dish,
                ),
                color = Muted,
                style = AppText.Body,
            )
        }
    }
}

@Composable
private fun OriginTag(origin: MeasureOrigin?) {
    val (textRes, background, foreground) = when (origin) {
        MeasureOrigin.LABEL -> Triple(R.string.ai_photo_origin_label, SurfaceSink, InkSoft)
        MeasureOrigin.ESTIMATE -> Triple(R.string.ai_photo_origin_estimate, AccentSoft, Amber)
        MeasureOrigin.USER_INPUT -> Triple(R.string.ai_photo_origin_user, SurfaceSink, InkSoft)
        null -> Triple(R.string.ai_photo_origin_missing, SurfaceSink, InkSoft)
    }
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = stringResource(textRes),
            color = foreground,
            style = AppText.Micro,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun valueDisplay(range: NumericRange, unit: String): String {
    val isEstimate = range.origin == MeasureOrigin.ESTIMATE
    val low = formatAmount(range.low, isEstimate)
    val high = formatAmount(range.high, isEstimate)
    return if (low == high) {
        if (isEstimate) {
            stringResource(R.string.ai_photo_value_estimate_about, low, unit)
        } else {
            stringResource(R.string.ai_photo_value_label, low, unit)
        }
    } else {
        stringResource(R.string.ai_photo_value_estimate_range, low, high, unit)
    }
}

private fun formatAmount(value: Double, estimate: Boolean): String {
    if (estimate) return value.roundToInt().toString()
    val rounded = value.roundToInt()
    return if (abs(value - rounded) < 0.05 || value >= 10) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

@Composable
private fun portionSummary(payload: PhotoNutritionPayload): String {
    val grams = payload.totalGrams
    val shown = payload.reading?.shownPortion?.description?.trim().orEmpty()
    val userGrams = payload.userGrams
    if (userGrams != null && grams != null) {
        return stringResource(R.string.ai_photo_portion_user, formatAmount(grams.low, true))
    }
    if (payload.kind == PhotoKind.NUTRITION_LABEL) {
        return when {
            shown.isNotEmpty() -> shown
            grams != null -> {
                val low = formatAmount(grams.low, false)
                val high = formatAmount(grams.high, false)
                if (low == high) {
                    stringResource(R.string.ai_photo_portion_label_single, low)
                } else {
                    stringResource(R.string.ai_photo_portion_label_range, low, high)
                }
            }
            else -> stringResource(R.string.ai_photo_portion_label)
        }
    }
    val gramsText = if (grams == null) {
        null
    } else {
        val low = formatAmount(grams.low, true)
        val high = formatAmount(grams.high, true)
        if (low == high) {
            stringResource(R.string.ai_photo_portion_estimate_single, low)
        } else {
            stringResource(R.string.ai_photo_portion_estimate_range, low, high)
        }
    }
    return when {
        shown.isNotEmpty() && gramsText != null -> "$shown · $gramsText"
        shown.isNotEmpty() -> shown
        gramsText != null -> "${stringResource(R.string.ai_photo_portion_dish)} · $gramsText"
        else -> stringResource(R.string.ai_photo_portion_dish)
    }
}

@StringRes
private fun issueLabelRes(code: PhotoIssueCode): Int = when (code) {
    PhotoIssueCode.IMAGE_BLUR -> R.string.ai_photo_issue_image_blur
    PhotoIssueCode.GLARE -> R.string.ai_photo_issue_glare
    PhotoIssueCode.TILT -> R.string.ai_photo_issue_tilt
    PhotoIssueCode.PARTIALLY_CROPPED -> R.string.ai_photo_issue_partially_cropped
    PhotoIssueCode.OCCLUDED -> R.string.ai_photo_issue_occluded
    PhotoIssueCode.LOW_CONTRAST -> R.string.ai_photo_issue_low_contrast
    PhotoIssueCode.BLURRY_TEXT -> R.string.ai_photo_issue_blurry_text
    PhotoIssueCode.LABEL_UNREADABLE -> R.string.ai_photo_issue_label_unreadable
    PhotoIssueCode.NOT_NUTRITION_LABEL -> R.string.ai_photo_issue_not_nutrition_label
    PhotoIssueCode.NOT_FOOD -> R.string.ai_photo_issue_not_food
    PhotoIssueCode.MULTIPLE_DISHES -> R.string.ai_photo_issue_multiple_dishes
    PhotoIssueCode.MIXED_DISH -> R.string.ai_photo_issue_mixed_dish
    PhotoIssueCode.MISSING_ENERGY -> R.string.ai_photo_issue_missing_energy
    PhotoIssueCode.MISSING_MACRO -> R.string.ai_photo_issue_missing_macro
    PhotoIssueCode.UNKNOWN_SERVING_GRAMS -> R.string.ai_photo_issue_unknown_serving
    PhotoIssueCode.SERVING_AMBIGUOUS -> R.string.ai_photo_issue_serving_ambiguous
    PhotoIssueCode.UNIT_AMBIGUOUS -> R.string.ai_photo_issue_unit_ambiguous
    PhotoIssueCode.IMPLAUSIBLE_VALUE -> R.string.ai_photo_issue_implausible_value
    PhotoIssueCode.INCONSISTENT_MACROS -> R.string.ai_photo_issue_inconsistent_macros
    PhotoIssueCode.MODEL_REFUSED -> R.string.ai_photo_issue_model_refused
    PhotoIssueCode.MODEL_UNSUPPORTED_IMAGE -> R.string.ai_photo_issue_model_unsupported_image
    PhotoIssueCode.UNRECOGNIZED_MODEL_ISSUE -> R.string.ai_photo_issue_unrecognized_model
    PhotoIssueCode.INVALID_GENERATED_RANGE -> R.string.ai_photo_issue_invalid_range
    PhotoIssueCode.USER_GRAMS_OUTSIDE_ESTIMATE -> R.string.ai_photo_issue_user_grams_outside
    PhotoIssueCode.MISSING_FIELDS -> R.string.ai_photo_issue_missing_fields
}
