package com.joont.loseweight.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joont.loseweight.R
import com.joont.loseweight.domain.ai.AiEvidenceFact
import com.joont.loseweight.domain.ai.AiFoodCandidate
import com.joont.loseweight.domain.ai.AiInsight
import com.joont.loseweight.domain.ai.AiInsightTask
import com.joont.loseweight.domain.ai.AiMarkdownBlock
import com.joont.loseweight.domain.ai.AiMarkdownParseResult
import com.joont.loseweight.domain.ai.AiMarkdownSubset
import com.joont.loseweight.domain.ai.AiMarkdownStyle
import com.joont.loseweight.domain.ai.AiMarkdownText
import com.joont.loseweight.ui.AppText
import com.joont.loseweight.ui.AppGlyph
import com.joont.loseweight.ui.CompactButton
import com.joont.loseweight.ui.SoftCard
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted

@Composable
fun AiInsightCard(
    insight: AiInsight,
    evidence: List<AiEvidenceFact>,
    candidates: List<AiFoodCandidate> = emptyList(),
    onPrepareDraft: ((String) -> Unit)? = null,
    rating: String? = null,
    onHelpful: (() -> Unit)? = null,
    onNotSuitable: (() -> Unit)? = null,
    onAvoidFood: ((String) -> Unit)? = null,
) {
    val body = remember(insight.primary.bodyMarkdown) {
        AiMarkdownSubset.parse(insight.primary.bodyMarkdown)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (insight.task == AiInsightTask.NEXT_STEP) {
            AiInsightPresentation.assessmentFromEvidence(evidence)?.let {
                AiNutritionAssessmentCard(it)
            }
        }
        if (evidence.isEmpty()) {
            Text(
                stringResource(R.string.ai_general_advice),
                color = InkSoft,
                style = AppText.Caption,
            )
        }
        Text(
            insight.primary.title,
            color = Ink,
            style = AppText.Subtitle,
            fontWeight = FontWeight.SemiBold,
        )
        if (body is AiMarkdownParseResult.Success) {
            InsightMarkdownBlocks(body.blocks)
        }
        if (insight.alternatives.isNotEmpty()) {
            Text(
                stringResource(R.string.ai_alternatives),
                color = Muted,
                style = AppText.Caption,
            )
            insight.alternatives.forEach { alternative ->
                Text(
                    alternative.title,
                    color = InkSoft,
                    style = AppText.Body,
                    fontWeight = FontWeight.SemiBold,
                )
                val alternativeBody = remember(alternative.bodyMarkdown) {
                    AiMarkdownSubset.parse(alternative.bodyMarkdown)
                }
                if (alternativeBody is AiMarkdownParseResult.Success) {
                    InsightMarkdownBlocks(alternativeBody.blocks)
                }
            }
        }
        insight.primary.foodCandidateId?.let { candidateId ->
            candidates.firstOrNull { it.candidateId == candidateId }?.let { candidate ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${candidate.name} · ${candidate.portionLabel} · ${candidate.grams.toInt()} g",
                            color = Ink,
                            style = AppText.Body,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "蛋白质 ${candidate.proteinG} g · ${candidate.kcal} kcal",
                            color = InkSoft,
                            style = AppText.Caption,
                        )
                        onPrepareDraft?.let { prepare ->
                            CompactButton(
                                stringResource(R.string.ai_candidate_prepare),
                                { prepare(candidate.candidateId) },
                                filled = true,
                                enabled = true,
                            )
                        }
                        onAvoidFood?.let { avoid ->
                            CompactButton(
                                stringResource(R.string.ai_food_avoid),
                                { avoid(candidate.candidateId) },
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
        val visibleEvidence = if (insight.task == AiInsightTask.NEXT_STEP) {
            evidence.filterNot { it.id.startsWith("nutrition.") }
        } else {
            evidence
        }
        if (visibleEvidence.any { AiInsightPresentation.evidenceView(it) != null }) {
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(R.string.ai_evidence_title),
                color = Muted,
                style = AppText.Caption,
            )
            visibleEvidence.forEach { fact ->
                AiInsightPresentation.evidenceView(fact)?.let { view ->
                    aiEvidenceText(view)?.let { text ->
                        Text(text, color = InkSoft, style = AppText.Body)
                    }
                }
            }
        }
        if (onHelpful != null || onNotSuitable != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onHelpful?.let {
                    CompactButton(
                        stringResource(
                            if (rating == "HELPFUL") R.string.ai_feedback_helpful_selected else R.string.ai_feedback_helpful,
                        ),
                        it,
                        compact = true,
                        leadingGlyph = if (rating == "HELPFUL") AppGlyph.CHECK else null,
                    )
                }
                onNotSuitable?.let {
                    CompactButton(
                        stringResource(
                            if (rating == "NOT_SUITABLE") R.string.ai_feedback_not_suitable_selected
                            else R.string.ai_feedback_not_suitable,
                        ),
                        it,
                        compact = true,
                        leadingGlyph = if (rating == "NOT_SUITABLE") AppGlyph.CHECK else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMarkdownBlocks(blocks: List<AiMarkdownBlock>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is AiMarkdownBlock.Paragraph -> FormattedMarkdown(
                    block.text,
                    style = AppText.Body.copy(fontSize = 14.sp, lineHeight = 21.sp),
                )
                is AiMarkdownBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEach { item ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("•", color = Muted, style = AppText.Body)
                            Spacer(Modifier.width(7.dp))
                            FormattedMarkdown(
                                item,
                                style = AppText.Body.copy(fontSize = 14.sp, lineHeight = 21.sp),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormattedMarkdown(
    text: AiMarkdownText,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(text) {
        buildAnnotatedString {
            append(text.text)
            text.spans.forEach { span ->
                addStyle(
                    SpanStyle(
                        fontWeight = if (AiMarkdownStyle.BOLD in span.styles) FontWeight.Bold else null,
                        fontStyle = if (AiMarkdownStyle.ITALIC in span.styles) FontStyle.Italic else null,
                    ),
                    span.start.coerceIn(0, text.text.length),
                    span.end.coerceIn(0, text.text.length),
                )
            }
        }
    }
    Text(annotated, color = Ink, style = style, modifier = modifier)
}
