package com.joont.loseweight.domain.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

sealed interface AiReplyAction {
    data class Record(val draft: AiRecordDraft) : AiReplyAction
    data class Dish(val draft: DishEstimateDraft) : AiReplyAction
}

data class AiParsedReply(
    val text: String,
    val actions: List<AiReplyAction>,
    val localDataTask: AiInsightTask? = null,
    val legacyInsight: AiEnvelope? = null,
    val issues: List<String> = emptyList(),
)

sealed interface AiReplyParseResult {
    data class Success(val reply: AiParsedReply) : AiReplyParseResult
    data class Failure(val reason: String) : AiReplyParseResult
}

/**
 * 自由回答是正文；需要用户确认的记录或菜品只作为正文后的可选动作块。
 * 动作逐项校验、逐项失败，不与正文和彼此绑定。
 */
object AiReplyParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val fencePattern = Regex("^[ \\t]*`{3,}(.*)$")
    private val closingFencePattern = Regex("^[ \\t]*`{3,}[ \\t]*$")
    private val directRecordTypes = setOf(
        "FOOD", "MEAL", "FOOD_ITEM",
        "WEIGHT", "BODY_WEIGHT",
        "WATER", "WATER_INTAKE", "WATER_LOG", "WATER_RECORD", "DRINK", "HYDRATION", "饮水", "喝水", "水",
        "EXERCISE", "WORKOUT", "ACTIVITY",
    )

    private data class FenceBlock(
        val info: String,
        val body: String,
        val explicit: Boolean,
        val startLine: Int,
        val endLineExclusive: Int,
    )

    private data class BlockOutcome(
        val actions: List<AiReplyAction>,
        val localDataTask: AiInsightTask?,
        val issues: List<String>,
    ) {
        val hasActionable: Boolean get() = actions.isNotEmpty() || localDataTask != null
    }

    fun parse(raw: String, fallbackTask: AiInsightTask? = null): AiReplyParseResult {
        val rawTrim = raw.trim()
        if (rawTrim.isEmpty()) return AiReplyParseResult.Failure("AI 没有返回内容")
        legacyWholeReply(rawTrim, fallbackTask)?.let { return it }

        val lines = rawTrim.split("\n")
        val blocks = scanBlocks(lines)
        val outcomes = blocks.map { it to parseBlock(it.body) }
        val strippedLines = BooleanArray(lines.size)
        outcomes.forEach { (block, outcome) ->
            val shouldStrip = block.explicit || (isGenericInfo(block.info) && outcome.hasActionable)
            if (shouldStrip) {
                for (index in block.startLine until block.endLineExclusive) strippedLines[index] = true
            }
        }
        val text = lines.filterIndexed { index, _ -> !strippedLines[index] }.joinToString("\n").trim()
        val actions = mutableListOf<AiReplyAction>()
        val issues = mutableListOf<String>()
        var localDataTask: AiInsightTask? = null
        outcomes.forEach { (_, outcome) ->
            actions += outcome.actions
            if (localDataTask == null) localDataTask = outcome.localDataTask
            issues += outcome.issues
        }
        if (text.isEmpty() && actions.isEmpty() && localDataTask == null) {
            return AiReplyParseResult.Failure(issues.firstOrNull() ?: "AI 没有返回可展示的内容")
        }
        return AiReplyParseResult.Success(
            AiParsedReply(
                text = text,
                actions = actions,
                localDataTask = localDataTask,
                issues = issues,
            ),
        )
    }

    /**
     * 流式展示正文，隐藏已开始或已闭合的动作围栏；未闭合的普通代码块待回复完成后再显示。
     */
    fun streamingVisible(rawText: String): String {
        val lines = rawText.trimStart().split("\n")
        val kept = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val info = fenceInfo(line)
            if (info != null) {
                var closing = index + 1
                while (closing < lines.size && !isClosingFence(lines[closing])) closing++
                if (closing >= lines.size) break
                val body = lines.subList(index + 1, closing).joinToString("\n")
                val hide = isExplicitInfo(info) || (isGenericInfo(info) && payloadContainsAction(body))
                if (!hide) kept += lines.subList(index, closing + 1)
                index = closing + 1
                continue
            }
            val trimmed = line.trimStart()
            if (index == lines.lastIndex) {
                val backticks = trimmed.takeWhile { it == '`' }.length
                if (backticks in 1..2 && trimmed.length == backticks) break
            }
            kept += line
            index++
        }
        return kept.joinToString("\n")
    }

    private fun legacyWholeReply(rawTrim: String, fallbackTask: AiInsightTask?): AiReplyParseResult? {
        val looksLegacy = rawTrim.startsWith("{") ||
            rawTrim.startsWith("[") ||
            isLegacyFencedJson(rawTrim)
        if (!looksLegacy) return null
        val payload = if (rawTrim.startsWith("```")) {
            rawTrim.substringAfter('\n', "").substringBefore("```").trim()
        } else {
            rawTrim
        }
        val rootObj = runCatching { json.parseToJsonElement(payload) as? JsonObject }.getOrNull()
        if (rootObj != null) {
            val rawKind = (rootObj.stringValue("kind") ?: rootObj.stringValue("type"))
                ?.trim()?.uppercase()?.replace('-', '_')
            val legacyText = (rootObj.stringValue("text") ?: rootObj.stringValue("content")).orEmpty().trim()
            val hasDish = rootObj["dish"] is JsonObject
            val hasDrafts = DRAFT_CONTAINER_KEYS.any { rootObj.containsKey(it) }
            if (rawKind in setOf("RECORD_DRAFTS", "RECORD", "RECORDS", "RECORD_DRAFT", "LOG_DRAFTS") || hasDrafts) {
                val array = draftArray(rootObj)
                if (array != null) {
                    when (val parsed = AiEnvelopeParser.parseDrafts(array, legacyText)) {
                        is AiParseResult.Success -> return AiReplyParseResult.Success(parsed.envelope.toParsedReply())
                        is AiParseResult.Failure -> Unit
                    }
                }
            }
            if (rawKind in setOf("DISH_ESTIMATE", "DISH", "DISH_ESTIMATE_DRAFT", "MEAL_ESTIMATE") || hasDish) {
                when (val parsed = AiEnvelopeParser.parseDish(rootObj, legacyText)) {
                    is AiParseResult.Success -> return AiReplyParseResult.Success(parsed.envelope.toParsedReply())
                    is AiParseResult.Failure -> Unit
                }
            }
        }
        when (val parsed = AiEnvelopeParser.parse(rawTrim, fallbackTask)) {
            is AiParseResult.Success -> return AiReplyParseResult.Success(parsed.envelope.toParsedReply())
            is AiParseResult.Failure -> {
                val legacyFields = listOf("\"kind\"", "\"drafts\"", "\"insight\"", "\"dish\"")
                    .any { rawTrim.contains(it) }
                if (!legacyFields) return null
                val visible = AiStreamingTextExtractor.legacyJsonVisible(rawTrim).trim()
                if (visible.isNotEmpty()) {
                    return AiReplyParseResult.Success(
                        AiParsedReply(
                            text = visible,
                            actions = emptyList(),
                            issues = listOf("旧卡片结构未完整识别"),
                        ),
                    )
                }
                return AiReplyParseResult.Failure("这次回答的结构无法读取，请再问一次。")
            }
        }
    }

    private fun AiEnvelope.toParsedReply(): AiParsedReply {
        val actions = when (kind) {
            AiResponseKind.RECORD_DRAFTS -> drafts.map { AiReplyAction.Record(it) }
            AiResponseKind.DISH_ESTIMATE -> listOfNotNull(dish?.let { AiReplyAction.Dish(it) })
            else -> emptyList()
        }
        val localTask = envLocalDataTask()
        val display = when (kind) {
            AiResponseKind.CLARIFICATION -> clarification ?: text
            else -> text
        }.trim().ifEmpty {
            if (localTask != null) "需要先结合你的本机记录，才能把这件事说清楚。" else ""
        }
        return AiParsedReply(
            text = display,
            actions = actions,
            localDataTask = localTask,
            legacyInsight = takeIf { kind == AiResponseKind.INSIGHT },
        )
    }

    private fun AiEnvelope.envLocalDataTask(): AiInsightTask? =
        if (clarificationKey == AiEnvelopeParser.LOCAL_DATA_REQUIRED_KEY) clarificationTask else null

    private fun isLegacyFencedJson(rawTrim: String): Boolean {
        if (!rawTrim.startsWith("```")) return false
        val afterOpening = rawTrim.removePrefix("```")
        if (!afterOpening.contains('\n')) return false
        val info = afterOpening.substringBefore('\n').trim().lowercase()
        if (info.isNotEmpty() && info != "json") return false
        val body = afterOpening.substringAfter('\n').trimStart()
        return body.startsWith("{") || body.startsWith("[")
    }

    private fun scanBlocks(lines: List<String>): List<FenceBlock> {
        val blocks = mutableListOf<FenceBlock>()
        var index = 0
        while (index < lines.size) {
            val info = fenceInfo(lines[index])
            if (info == null) {
                index++
                continue
            }
            var closing = index + 1
            while (closing < lines.size && !isClosingFence(lines[closing])) closing++
            val closed = closing < lines.size
            val endExclusive = if (closed) closing + 1 else lines.size
            val bodyEnd = if (closed) closing else lines.size
            blocks += FenceBlock(
                info = info,
                body = lines.subList(index + 1, bodyEnd).joinToString("\n"),
                explicit = isExplicitInfo(info),
                startLine = index,
                endLineExclusive = endExclusive,
            )
            index = endExclusive
        }
        return blocks
    }

    private fun parseBlock(body: String): BlockOutcome {
        if (body.isBlank()) return BlockOutcome(emptyList(), null, listOf("动作块没有内容"))
        val root = runCatching { json.parseToJsonElement(body.trim()) }.getOrNull()
            ?: return BlockOutcome(emptyList(), null, listOf("动作块不是有效的 JSON"))
        val items = flattenActionItems(root)
        if (items.isEmpty()) return BlockOutcome(emptyList(), null, listOf("动作块没有可读取的条目"))
        val actions = mutableListOf<AiReplyAction>()
        val issues = mutableListOf<String>()
        var localTask: AiInsightTask? = null
        items.forEach { element ->
            val obj = element as? JsonObject
            if (obj == null) {
                issues += "动作项格式不正确"
                return@forEach
            }
            parseActionItem(obj, actions, issues)?.let { task ->
                if (localTask == null) localTask = task
            }
        }
        return BlockOutcome(actions, localTask, issues)
    }

    private fun flattenActionItems(root: JsonElement): List<JsonElement> = when (root) {
        is JsonArray -> root.toList()
        is JsonObject -> when (val nested = root["actions"]) {
            is JsonArray -> nested.toList()
            is JsonObject -> listOf(nested)
            else -> listOf(root)
        }
        else -> emptyList()
    }

    private fun parseActionItem(
        obj: JsonObject,
        actions: MutableList<AiReplyAction>,
        issues: MutableList<String>,
    ): AiInsightTask? {
        val typeField = obj.stringValue("type")?.trim()?.uppercase()?.replace('-', '_')
        val kindField = obj.stringValue("kind")?.trim()?.uppercase()?.replace('-', '_')
        if (typeField == REQUEST_LOCAL_DATA || kindField == REQUEST_LOCAL_DATA) {
            val task = obj.stringValue("task")?.trim()?.uppercase()?.let { raw ->
                AiInsightTask.entries.firstOrNull { it.name == raw }
            }
            if (task == null) issues += "本机数据请求缺少可识别的任务"
            return task
        }
        val hasDish = obj["dish"] is JsonObject
        val hasDrafts = DRAFT_CONTAINER_KEYS.any { obj.containsKey(it) }
        val kind = kindField ?: typeField ?: when {
            hasDish -> "DISH_ESTIMATE"
            hasDrafts -> "RECORD_DRAFTS"
            else -> null
        }
        when {
            kind in setOf("RECORD_DRAFTS", "RECORD", "RECORDS", "RECORD_DRAFT", "LOG_DRAFTS") || hasDrafts -> {
                val array = draftArray(obj)
                if (array == null) {
                    issues += "缺少记录草稿"
                    return null
                }
                when (val parsed = AiEnvelopeParser.parseDrafts(array, "")) {
                    is AiParseResult.Success -> parsed.envelope.drafts.forEach { actions += AiReplyAction.Record(it) }
                    is AiParseResult.Failure -> issues += parsed.reason
                }
            }
            kind in setOf("DISH_ESTIMATE", "DISH", "DISH_ESTIMATE_DRAFT", "MEAL_ESTIMATE") || hasDish -> {
                if (!hasDish) {
                    issues += "缺少菜品草稿"
                    return null
                }
                when (val parsed = AiEnvelopeParser.parseDish(obj, "")) {
                    is AiParseResult.Success -> parsed.envelope.dish?.let { actions += AiReplyAction.Dish(it) }
                    is AiParseResult.Failure -> issues += parsed.reason
                }
            }
            typeField in directRecordTypes -> {
                when (val parsed = AiEnvelopeParser.parseDrafts(JsonArray(listOf(obj)), "")) {
                    is AiParseResult.Success -> parsed.envelope.drafts.forEach { actions += AiReplyAction.Record(it) }
                    is AiParseResult.Failure -> issues += parsed.reason
                }
            }
            else -> issues += "无法识别的动作类型"
        }
        return null
    }

    private fun draftArray(obj: JsonObject): JsonArray? =
        when (val value = DRAFT_CONTAINER_KEYS.firstNotNullOfOrNull { obj[it] }) {
            is JsonArray -> value
            is JsonObject -> JsonArray(listOf(value))
            else -> null
        }

    private fun JsonObject.stringValue(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun payloadContainsAction(body: String): Boolean {
        val root = runCatching { json.parseToJsonElement(body.trim()) }.getOrNull() ?: return false
        return flattenActionItems(root).any { element ->
            val obj = element as? JsonObject ?: return@any false
            val typeField = obj.stringValue("type")?.trim()?.uppercase()?.replace('-', '_')
            val kindField = obj.stringValue("kind")?.trim()?.uppercase()?.replace('-', '_')
            typeField == REQUEST_LOCAL_DATA ||
                kindField == REQUEST_LOCAL_DATA ||
                typeField in directRecordTypes ||
                typeField in setOf("DISH_ESTIMATE", "DISH", "RECORD_DRAFTS", "RECORD") ||
                kindField in setOf("DISH_ESTIMATE", "DISH", "RECORD_DRAFTS", "RECORD", "INSIGHT") ||
                obj["dish"] is JsonObject ||
                DRAFT_CONTAINER_KEYS.any { obj.containsKey(it) }
        }
    }

    private fun fenceInfo(line: String): String? {
        val match = fencePattern.matchEntire(line) ?: return null
        val rest = match.groupValues[1].trim()
        if (rest.isEmpty()) return ""
        return rest.substringBefore(' ').lowercase()
    }

    private fun isClosingFence(line: String): Boolean = closingFencePattern.matches(line)

    private fun isExplicitInfo(info: String): Boolean =
        info.lowercase().replace('_', '-') in setOf("diet-actions", "dietactions", "actions")

    private fun isGenericInfo(info: String): Boolean = info.isEmpty() || info == "json"

    private val DRAFT_CONTAINER_KEYS = listOf("drafts", "records", "entries", "draft", "record")
    private const val REQUEST_LOCAL_DATA = "REQUEST_LOCAL_DATA"
}
