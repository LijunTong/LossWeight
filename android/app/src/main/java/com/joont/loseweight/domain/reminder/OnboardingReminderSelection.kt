package com.joont.loseweight.domain.reminder

/** 首次引导里的提醒选择：只代表界面勾选，未点开启并授权前不会写入或调度。 */
object OnboardingReminderSelection {
    val allKinds = setOf("BREAKFAST", "LUNCH", "DINNER", "WEIGHT", "WAIST", "WATER", "WEEKLY")
    val recommended = setOf("BREAKFAST", "LUNCH", "DINNER", "WATER")

    fun toggle(selected: Set<String>, kind: String): Set<String> =
        if (kind in allKinds) (if (kind in selected) selected - kind else selected + kind) else selected

    /** 系统拒绝通知权限时不把任何一项标为已开启。 */
    fun enabledAfterPermission(selected: Set<String>, notificationGranted: Boolean): Set<String> =
        if (notificationGranted) selected intersect allKinds else emptySet()
}
