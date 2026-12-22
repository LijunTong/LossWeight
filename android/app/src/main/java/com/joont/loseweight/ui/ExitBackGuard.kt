package com.joont.loseweight.ui

/** 主 tab 页双击返回退出：窗口内第二次返回才退出，单次返回只由调用方提示。 */
internal class ExitBackGuard(private val windowMillis: Long = WindowMillis) {
    private var firstBackAtMillis: Long? = null

    /** 返回 true 表示应当退出应用；false 表示已记录这次返回。 */
    fun onBack(nowMillis: Long): Boolean {
        val firstBackAt = firstBackAtMillis
        if (firstBackAt != null && nowMillis - firstBackAt in 0..windowMillis) {
            firstBackAtMillis = null
            return true
        }
        firstBackAtMillis = nowMillis
        return false
    }

    /** 离开主 tab 或打开弹层时清除半程返回，避免把不同页面的返回拼成退出。 */
    fun reset() {
        firstBackAtMillis = null
    }

    companion object {
        const val WindowMillis = 2_000L
    }
}
