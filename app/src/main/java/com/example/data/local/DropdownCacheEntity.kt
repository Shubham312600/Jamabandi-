package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.portal.SelectOption
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "dropdown_cache")
data class DropdownCacheEntity(
    @PrimaryKey val cacheKey: String,
    val sectionId: String,
    val fieldName: String,
    val fieldLabel: String,
    val parentSignature: String,
    val optionsJson: String,
    val selectedDefault: String,
    val triggersPostBack: Boolean,
    val cachedAtMillis: Long = System.currentTimeMillis()
)

object DropdownCacheSerializer {

    fun buildCacheKey(sectionId: String, fieldName: String, parentSignature: String): String =
        "${sectionId.lowercase()}::${fieldName.lowercase()}::$parentSignature"

    fun isPlaceholderValue(value: String, label: String = ""): Boolean {
        val v = value.trim().lowercase()
        val l = label.trim().lowercase()
        if (v.isBlank() || v == "-1" || v == "0" || v == "select") return true
        return l.startsWith("--select") || l.startsWith("select ") || l == "select"
    }

    fun serializeOptions(options: List<SelectOption>): String {
        val array = JSONArray()
        options.forEach { opt ->
            array.put(
                JSONObject().apply {
                    put("v", opt.value)
                    put("l", opt.label)
                    put("s", opt.selected)
                }
            )
        }
        return array.toString()
    }

    fun deserializeOptions(json: String): List<SelectOption> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        SelectOption(
                            value = obj.optString("v", ""),
                            label = obj.optString("l", ""),
                            selected = obj.optBoolean("s", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
