package com.joont.loseweight.data.ai

import com.joont.loseweight.domain.ai.AiModelCatalog
import com.joont.loseweight.domain.ai.AiModelOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AiModelCatalogStore {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(catalog: AiModelCatalog): String =
        json.encodeToString(catalog.options.take(500).map { ModelDto(it.id, it.displayName, it.hidden) })

    fun decode(raw: String): AiModelCatalog {
        if (raw.isBlank()) return AiModelCatalog()
        val items = runCatching { json.decodeFromString<List<ModelDto>>(raw) }.getOrNull().orEmpty()
        val seen = mutableSetOf<String>()
        var options = items.take(500).mapNotNull { item ->
            val id = item.id.trim().take(200)
            if (id.isBlank() || !seen.add(id)) return@mapNotNull null
            AiModelOption(
                id = id,
                displayName = item.displayName.trim().take(80).ifBlank { id },
                hidden = item.hidden,
            )
        }
        if (options.isNotEmpty() && options.all { it.hidden }) {
            options = options.mapIndexed { index, option -> if (index == 0) option.copy(hidden = false) else option }
        }
        return AiModelCatalog(options)
    }

    @Serializable
    private data class ModelDto(
        val id: String,
        val displayName: String = "",
        val hidden: Boolean = false,
    )
}
