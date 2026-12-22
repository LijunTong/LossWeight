package com.joont.loseweight.domain.review

import com.joont.loseweight.domain.model.Phase

/**
 * 只决定这一周值得优先做的一件小事，不改变每日预算，也不替代阶段回顾。
 * 记录是否算“有效饮食日”沿用 [WeeklyReviewEvaluator]，这里只设定“记录够不够连续”的引导阈值。
 */
enum class WeeklyFocusKind {
    BUILD_RECORD,
    REBUILD_RECORD,
    KEEP_STEADY,
    CONSOLIDATE_HABIT,
    AFTER_PLAN,
}

data class WeeklyFocus(
    val kind: WeeklyFocusKind,
    val title: String,
    val action: String,
    val reason: String,
)

object WeeklyFocusRules {
    const val RULE_VERSION = "focus-v1"

    /** 最近 7 天至少 4 天达到有效饮食日，才给“保持节奏”；低于它只先帮用户把记录补稳。 */
    const val MIN_EFFECTIVE_DIET_DAYS = 4

    fun evaluate(
        phase: Phase?,
        finished: Boolean,
        summary: WeeklyBehaviorSummary?,
    ): WeeklyFocus {
        val effectiveDays = summary?.effectiveDietDays ?: 0
        return when {
            finished -> WeeklyFocus(
                kind = WeeklyFocusKind.AFTER_PLAN,
                title = "把习惯留在生活里",
                action = "12 周已经走完。接下来按你愿意继续的方式吃饭、活动和记录，不必再追一个更低的数字。",
                reason = "计划已经满 12 周。记录还会保留，之后怎么吃由你决定；想重新定一个目标时，可以从「我的」重新开始计划。",
            )
            phase == Phase.ADAPT -> WeeklyFocus(
                kind = WeeklyFocusKind.BUILD_RECORD,
                title = "先把三餐记稳",
                action = "不用急着改预算。这周先记下每天吃了什么、几分饱，慢慢熟悉份量。",
                reason = "计划的前两周先熟悉节奏，不是把每个数字记得完美。能记下一餐就算一步。",
            )
            effectiveDays < MIN_EFFECTIVE_DIET_DAYS -> WeeklyFocus(
                kind = WeeklyFocusKind.REBUILD_RECORD,
                title = "这周先把三餐记全",
                action = "不用补记以前的，从下一餐开始就好。记不全也没关系，尽量记下每天的正餐。",
                reason = if (effectiveDays == 0) {
                    "最近 7 天还没有记全过的日子。先不评价吃得怎么样，这周只把记录补稳。"
                } else {
                    "最近 7 天里有 $effectiveDays 天记全了两顿正餐和大部分热量。记录还不够连续，这周先不评价摄入，把记录补稳。"
                },
            )
            phase == Phase.CONSOLIDATE -> WeeklyFocus(
                kind = WeeklyFocusKind.CONSOLIDATE_HABIT,
                title = "把吃法练成习惯",
                action = "不用再加更严的规则。试着把现在的份量和搭配用在常吃的饭里，找到之后也能继续的方式。",
                reason = "最近 7 天里有 $effectiveDays 天记全了两顿正餐和大部分热量。已经走到第 9–12 周，接下来更重要的是把吃法延续下去。",
            )
            else -> WeeklyFocus(
                kind = WeeklyFocusKind.KEEP_STEADY,
                title = "照现在的节奏继续",
                action = "不用额外加码，也不用改每日预算。照现在能坚持的吃法继续，偶尔吃得不一样也很正常。",
                reason = "最近 7 天里有 $effectiveDays 天记全了两顿正餐和大部分热量。记录够看清节奏，现在的方向可以先保持。",
            )
        }
    }
}
