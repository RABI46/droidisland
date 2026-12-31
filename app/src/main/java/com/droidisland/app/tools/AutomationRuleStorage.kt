package com.droidisland.app.tools

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Null means the complete collection has not been observed; empty means a valid empty collection. */
internal class AutomationRuleStorage<T>(
    private val read: () -> List<T>,
    private val write: (List<T>) -> Unit,
) {
    private val _rules = MutableStateFlow<List<T>?>(null)
    val rules = _rules.asStateFlow()

    @Synchronized
    fun retryRead(): Boolean {
        _rules.value = runCatching { read().toList() }.getOrNull()
        return _rules.value != null
    }

    /** Reject edits from an unverified or stale snapshot before touching persisted rules. */
    @Synchronized
    fun update(transform: (List<T>) -> List<T>): Boolean {
        val before = _rules.value ?: return false
        if (runCatching { read() }.getOrNull() != before) {
            _rules.value = null
            return false
        }
        val next = transform(before).toList()
        if (next == before) return true
        // Retains SharedPreferences.apply semantics: acceptance is not a disk-durability claim.
        return try {
            write(next)
            _rules.value = next
            true
        } catch (_: Exception) {
            _rules.value = null
            false
        }
    }
}

private fun completeArray(raw: String): JSONArray {
    val tokener = JSONTokener(raw)
    val array = tokener.nextValue() as? JSONArray ?: error("Invalid rule array")
    require(tokener.nextClean() == '\u0000')
    return array
}

private fun JSONObject.text(key: String): String = get(key) as? String ?: error("Invalid rule text")
private fun JSONObject.flag(key: String): Boolean = get(key) as? Boolean ?: error("Invalid rule flag")
private fun JSONObject.number(key: String, allowed: IntRange): Int {
    val raw = get(key)
    require(raw is Int || raw is Long)
    val number = (raw as Number).toLong()
    require(number in allowed.first.toLong()..allowed.last.toLong())
    return number.toInt()
}

internal fun decodeBrightnessRoutines(raw: String): List<BrightnessThemeRoutine> {
    val array = completeArray(raw)
    val ids = mutableSetOf<String>()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val id = item.text("id")
        require(id.isNotBlank() && ids.add(id))
        BrightnessThemeRoutine(
            id = id,
            name = item.text("name"),
            enabled = item.flag("enabled"),
            startHour = item.number("startHour", 0..23),
            startMinute = item.number("startMinute", 0..59),
            endHour = item.number("endHour", 0..23),
            endMinute = item.number("endMinute", 0..59),
            brightnessPercent = item.number("brightnessPercent", 0..100),
            themeAction = RoutineThemeAction.valueOf(item.text("themeAction")),
            restoreBrightnessPercent = item.number("restoreBrightnessPercent", 0..100),
            restoreThemeAction = RoutineThemeAction.valueOf(item.text("restoreThemeAction")),
        )
    }
}

internal fun decodePerAppVolumeRules(raw: String): List<PerAppVolumeRule> {
    val array = completeArray(raw)
    val packages = mutableSetOf<String>()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val packageName = item.text("packageName")
        require(packageName.isNotBlank() && packages.add(packageName))
        PerAppVolumeRule(
            packageName = packageName,
            appLabel = item.text("appLabel"),
            volumePercent = item.number("volumePercent", 0..100),
            enabled = item.flag("enabled"),
        )
    }
}


internal fun decodeSpamKeywords(raw: String): List<String> {
    val array = completeArray(raw)
    return List(array.length()) { index ->
        val keyword = array.get(index) as? String ?: error("Invalid keyword")
        require(keyword.isNotBlank())
        keyword
    }
}

internal fun decodePerAppLighting(raw: String): List<PerAppLightingConfig> {
    val array = completeArray(raw)
    val packages = mutableSetOf<String>()
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val packageName = item.text("packageName")
        require(packageName.isNotBlank() && packages.add(packageName))
        val color = item.get("colorArgb")
        require(color is Int || color is Long)
        val colorArgb = (color as Number).toLong()
        // Accept both signed Android ARGB integers and their unsigned Long equivalent.
        require(colorArgb in Int.MIN_VALUE.toLong()..0xFFFFFFFFL)
        val duration = if (item.has("durationSeconds")) item.number("durationSeconds", 2..12) else null
        val speed = if (item.has("animationSpeed")) {
            val value = item.get("animationSpeed") as? Number ?: error("Invalid lighting speed")
            val number = value.toDouble()
            require(number.isFinite() && number in 0.5..2.0)
            number.toFloat()
        } else null
        PerAppLightingConfig(
            packageName = packageName,
            appLabel = item.text("appLabel"),
            enabled = item.flag("enabled"),
            colorArgb = colorArgb,
            style = item.text("style").takeIf { it.isNotEmpty() }?.let(NotificationLightingStyle::valueOf),
            durationSeconds = duration,
            animationSpeed = speed,
            vibration = LightingVibration.valueOf(item.text("vibration")),
        )
    }
}
