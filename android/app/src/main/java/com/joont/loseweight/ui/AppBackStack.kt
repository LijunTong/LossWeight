package com.joont.loseweight.ui

/** 应用内页面返回栈：push 进入下一层，pop 只退一层，栈底保持不变。 */
internal data class AppBackStack<T : Any>(val entries: List<T>) {
    init {
        require(entries.isNotEmpty()) { "页面栈至少包含一个页面" }
    }

    val current: T get() = entries.last()
    val canGoBack: Boolean get() = entries.size > 1

    fun push(screen: T): AppBackStack<T> = AppBackStack(entries + screen)

    fun pop(): AppBackStack<T> = if (canGoBack) AppBackStack(entries.dropLast(1)) else this
}
