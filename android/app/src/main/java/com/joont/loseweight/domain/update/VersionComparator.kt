package com.joont.loseweight.domain.update

/** 比较形如 v1.2.0 / 1.2.0 的版本号；预发布与构建元数据后缀不参与比较。 */
object VersionComparator {
    fun isNewer(candidate: String, current: String): Boolean {
        val a = segments(candidate)
        val b = segments(current)
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun segments(raw: String): List<Int> {
        val trimmed = raw.trim()
        val withoutPrefix = if (trimmed.length > 1 && (trimmed[0] == 'v' || trimmed[0] == 'V')) trimmed.drop(1) else trimmed
        val core = withoutPrefix.substringBefore('-').substringBefore('+')
        if (core.isEmpty()) return emptyList()
        return core.split('.').map { it.toIntOrNull() ?: return emptyList() }
    }
}
