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

        assertTrue(text.trajectory.contains("按当前计划"))
        assertTrue(text.trajectory.contains("每周约减 0.3 kg"))
        assertTrue(text.trajectory.contains("12 周预计到约 61.7 kg"))
        assertTrue(text.goalGap.contains("目标是 59.0 kg"))
        assertTrue(text.goalGap.contains("还差约 2.7 kg"))
        assertTrue(text.goalGap.contains("不必现在把目标定得更低"))
        assertTrue(text.disclaimer.contains("不保证"))
        val compact = planOutlookCompact(outlook)
        assertTrue(compact.contains("61.7 kg"))
        assertTrue(compact.contains("还差约 2.7 kg"))
    }

    @Test
    fun reachableGoalDoesNotShowAZeroRemainingGap() {
        val outlook = PlanOutlookCalculator.forDeficit(65.0, 63.5, 330.0)!!
        val text = planOutlookText(outlook)

        assertTrue(text.trajectory.contains("12 周预计到约 61.4 kg"))
        assertTrue(text.goalGap.contains("目标是 63.5 kg"))
        assertTrue(text.goalGap.contains("12 周内可以达到"))
        assertTrue(text.goalGap.contains("重新评估维持"))
        assertFalse(text.goalGap.contains("还差约 0"))
        val compact = planOutlookCompact(outlook)
        assertTrue(compact.contains("估算可达目标 63.5 kg"))
        assertFalse(compact.contains("还差约 0"))
    }
}
