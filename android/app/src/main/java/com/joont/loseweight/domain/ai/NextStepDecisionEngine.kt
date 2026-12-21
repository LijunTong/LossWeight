package com.joont.loseweight.domain.ai

import com.joont.loseweight.domain.review.NutritionAssessment
import com.joont.loseweight.domain.review.ReviewAdvice
import com.joont.loseweight.domain.review.RuleCode

data class NextStepExerciseFacts(
    val recordedMinutes14: Int?,
    val hasEnoughData: Boolean,
)

data class NextStepDecision(
    val focus: NextStepFocus,
    val reasonCode: String,
    val assessment: NutritionAssessment,
    val reviewRuleCode: RuleCode?,
    val planProposalExists: Boolean,
)

object NextStepDecisionEngine {
    fun decide(
        assessment: NutritionAssessment,
        reviewAdvice: ReviewAdvice?,
        safetyBlocked: Boolean,
        exerciseFacts: NextStepExerciseFacts,
        reviewDue: Boolean = false,
    ): NextStepDecision {
        val reviewCode = reviewAdvice?.code
        val proposalExists = reviewAdvice?.proposal != null
        if (safetyBlocked || reviewCode == RuleCode.UNDERWEIGHT || reviewCode == RuleCode.NEEDS_PROFESSIONAL) {
            return NextStepDecision(
                focus = NextStepFocus.SAFETY,
                reasonCode = when {
                    safetyBlocked -> "SAFETY_BLOCKED"
                    reviewCode != null -> reviewCode.name
                    else -> "SAFETY_BOUNDARY"
                },
                assessment = assessment,
                reviewRuleCode = reviewCode,
                planProposalExists = proposalExists,
            )
        }
        if (!assessment.dataSufficient) {
            return NextStepDecision(
                focus = NextStepFocus.TRACKING,
                reasonCode = "INSUFFICIENT_DIET_DATA",
                assessment = assessment,
                reviewRuleCode = reviewCode,
                planProposalExists = proposalExists,
            )
        }
        if (reviewCode == RuleCode.INSUFFICIENT_DATA || reviewCode == RuleCode.TOO_EARLY) {
            return NextStepDecision(
                focus = NextStepFocus.TRACKING,
                reasonCode = reviewCode?.name ?: "INSUFFICIENT_DIET_DATA",
                assessment = assessment,
                reviewRuleCode = reviewCode,
                planProposalExists = proposalExists,
            )
        }
        if (reviewAdvice == null && reviewDue) {
            return NextStepDecision(
                focus = NextStepFocus.PLAN_REVIEW,
                reasonCode = "REVIEW_DUE",
                assessment = assessment,
                reviewRuleCode = null,
                planProposalExists = false,
            )
        }
        val focus = when (reviewCode) {
            RuleCode.PROTEIN_FIRST -> NextStepFocus.PROTEIN_FIRST
            RuleCode.INCREASE_ACTIVITY -> NextStepFocus.ACTIVITY
            RuleCode.TOO_FAST,
            RuleCode.PLATEAU_WATCH,
            RuleCode.PLATEAU_CONFIRMED,
            -> NextStepFocus.PLAN_REVIEW
            RuleCode.ON_TRACK -> NextStepFocus.KEEP_RHYTHM
            else -> NextStepFocus.KEEP_RHYTHM
        }
        return NextStepDecision(
            focus = focus,
            reasonCode = reviewCode?.name ?: "KEEP_RHYTHM",
            assessment = assessment,
            reviewRuleCode = reviewCode,
            planProposalExists = proposalExists,
        )
    }
}
