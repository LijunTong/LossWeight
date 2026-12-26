package com.joont.loseweight.ui

import com.joont.loseweight.domain.rules.PlanOutlookCalculator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanOutlookTextTest {
    @Test
    fun previewAndDetailsShowEstimatedWeightAndRemainingGapTogether() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 59.0, 302.5)!!
        val text = planOutlookText(outlook)

        assertTrue(text.trajectory.contains("每周约减 0.3 kg"))
        assertTrue(text.trajectory.contains("\n12 周约 61.7 kg"))
        assertTrue(text.trajectory.contains("12 周约 61.7 kg"))
        assertTrue(text.goalGap.contains("目标 59.0 kg"))
        assertTrue(text.goalGap.contains("12 周后约差 2.7 kg"))
        assertTrue(text.disclaimer.contains("不保证"))
        val compact = planOutlookCompact(outlook)
        assertTrue(compact.contains("61.7 kg"))
        assertTrue(compact.contains("距目标 2.7 kg"))
    }

    @Test
    fun reachableGoalDoesNotShowAZeroRemainingGap() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 63.5, 330.0)!!
        val text = planOutlookText(outlook)

        assertTrue(text.trajectory.contains("12 周约 61.4 kg"))
        assertTrue(text.goalGap.contains("目标 63.5 kg"))
        assertTrue(text.goalGap.contains("12 周可达"))
        assertFalse(text.goalGap.contains("还差约 0"))
        val compact = planOutlookCompact(outlook)
        assertTrue(compact.contains("目标 63.5 kg"))
        assertFalse(compact.contains("距目标"))
    }
}
