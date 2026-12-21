package com.joont.loseweight.domain.update

/** 自动检查更新的节流规则；手动或进入版本页时始终允许强制检查。 */
object UpdateCheckPolicy {
    const val AUTO_CHECK_INTERVAL_MS = 10 * 60 * 1000L

    fun shouldCheck(lastStartedAtMillis: Long?, nowMillis: Long, force: Boolean): Boolean {
        if (force || lastStartedAtMillis == null) return true
        return nowMillis - lastStartedAtMillis >= AUTO_CHECK_INTERVAL_MS
    }
}
