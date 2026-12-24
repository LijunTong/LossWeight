package com.joont.loseweight.ui.ai

import com.joont.loseweight.domain.ai.AiProvider

internal fun aiErrorMessageFor(kind: AiProvider.ErrorKind): String = when (kind) {
    AiProvider.ErrorKind.CONFIG -> "服务配置不完整，请检查服务地址和 API Key"
    AiProvider.ErrorKind.AUTH -> "API Key 未被服务商接受，请更新 Key"
    AiProvider.ErrorKind.RATE_LIMIT -> "服务商暂时限流，请稍后再试"
    AiProvider.ErrorKind.NOT_FOUND -> "没有找到当前模型或接口"
    AiProvider.ErrorKind.NETWORK -> "无法连接 AI 服务，请检查网络"
    AiProvider.ErrorKind.SERVER -> "AI 服务暂时不可用"
    AiProvider.ErrorKind.INVALID_RESPONSE -> "AI 返回格式无法识别"
    AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED -> "这个 Key 没有可用的 OpenCode Go 订阅，或当前模型不在订阅范围内"
    AiProvider.ErrorKind.MODEL_UNAVAILABLE -> "当前模型不可用，请换一个模型或稍后再试"
    AiProvider.ErrorKind.BAD_REQUEST -> "AI 服务拒绝了这次请求，请检查模型与服务设置后重试"
    AiProvider.ErrorKind.EMPTY_RESPONSE -> "AI 没有返回内容，请稍后重试或换一个模型"
    AiProvider.ErrorKind.RESPONSE_TOO_LONG -> "AI 返回内容过长，无法完整读取"
    AiProvider.ErrorKind.UNKNOWN -> "AI 请求没有成功，请稍后重试"
}

internal fun aiErrorCanRetry(kind: AiProvider.ErrorKind): Boolean = when (kind) {
    AiProvider.ErrorKind.RATE_LIMIT,
    AiProvider.ErrorKind.NETWORK,
    AiProvider.ErrorKind.SERVER,
    AiProvider.ErrorKind.INVALID_RESPONSE,
    AiProvider.ErrorKind.EMPTY_RESPONSE,
    AiProvider.ErrorKind.UNKNOWN,
    -> true
    AiProvider.ErrorKind.CONFIG,
    AiProvider.ErrorKind.AUTH,
    AiProvider.ErrorKind.NOT_FOUND,
    AiProvider.ErrorKind.SUBSCRIPTION_REQUIRED,
    AiProvider.ErrorKind.MODEL_UNAVAILABLE,
    AiProvider.ErrorKind.BAD_REQUEST,
    AiProvider.ErrorKind.RESPONSE_TOO_LONG,
    -> false
}
