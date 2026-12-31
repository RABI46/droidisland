package com.droidisland.app.data

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarElementShape
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.IslandSettings
import com.droidisland.app.model.resolveDroidbarLayoutMode
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Portable appearance settings only. Never serialize IslandSettings itself:
 * it also holds user app selections, weather location and device-specific switches.
 */
internal data class SettingsBackup(
    val widthDp: Int,
    val heightDp: Int,
    val cornerRadiusDp: Int,
    val topOffsetDp: Int,
    val horizontalOffsetDp: Int,
    val expandedScale: Float,
    val isLeftCutout: Boolean,
    val isRightCutout: Boolean,
    val isTeardropCutout: Boolean,
    val showOutline: Boolean,
    val outlineThicknessDp: Float,
    val designLanguage: DesignLanguage,
    val glassEnabled: Boolean,
    val glassOpacity: Int,
    val hapticsEnabled: Boolean,
    val bubbleEffectEnabled: Boolean,
    val liquidTouchEffect: Boolean,
    val animationSpeed: Float,
    val droidbarEdgeSide: String,
    val droidbarLayoutMode: String,
    val droidbarThreeColumnGridEnabled: Boolean,
    val droidbarElementShape: String,
    val droidbarBackgroundOpacity: Float,
    val droidbarCornerRadiusDp: Int,
    val droidbarMaxHeightDp: Int,
    val droidbarYOffsetDp: Int,
    val droidbarHapticsEnabled: Boolean,
    val curves: BackupAnimationCurves? = null,
) {
    init {
        require(widthDp in 50..260)
        require(heightDp in 12..56)
        require(cornerRadiusDp in 10..28)
        require(topOffsetDp in 0..60)
        require(horizontalOffsetDp in -50..50)
        require(expandedScale in 0.8f..1.3f)
        require(outlineThicknessDp in 0.5f..4f)
        require(glassOpacity in 0..100)
        require(animationSpeed in 0.5f..2f)
        require(DroidbarEdgeSide.entries.any { it.name == droidbarEdgeSide })
        require(DroidbarLayoutMode.entries.any { it.name == droidbarLayoutMode })
        require(DroidbarElementShape.entries.any { it.name == droidbarElementShape })
        require(droidbarBackgroundOpacity in 0f..1f)
        require(droidbarCornerRadiusDp in 0..36)
        require(droidbarMaxHeightDp in 160..600)
        require(droidbarYOffsetDp in -250..250)
        require(listOf(isLeftCutout, isRightCutout, isTeardropCutout).count { it } <= 1)
        require(droidbarLayoutMode != DroidbarLayoutMode.GRID_3.name || droidbarThreeColumnGridEnabled)
    }

    fun applyTo(settings: IslandSettings): IslandSettings =
        settings.copy(
            widthDp = widthDp,
            heightDp = heightDp,
            cornerRadiusDp = cornerRadiusDp,
            topOffsetDp = topOffsetDp,
            horizontalOffsetDp = horizontalOffsetDp,
            expandedScale = expandedScale,
            cutoutMode = CutoutMode.fromLegacyFlags(isLeftCutout, isRightCutout, isTeardropCutout),
            showOutline = showOutline,
            outlineThicknessDp = outlineThicknessDp,
            designLanguage = designLanguage,
            glassOpacity = glassOpacity,
            hapticsEnabled = hapticsEnabled,
            bubbleEffectEnabled = bubbleEffectEnabled,
            liquidTouchEffect = liquidTouchEffect,
            animationSpeed = animationSpeed,
            droidbarEdgeSide = DroidbarEdgeSide.valueOf(droidbarEdgeSide),
            droidbarLayoutMode = DroidbarLayoutMode.valueOf(droidbarLayoutMode),
            droidbarThreeColumnGridEnabled = droidbarThreeColumnGridEnabled,
            droidbarElementShape = DroidbarElementShape.valueOf(droidbarElementShape),
            droidbarBackgroundOpacity = droidbarBackgroundOpacity,
            droidbarCornerRadiusDp = droidbarCornerRadiusDp,
            droidbarMaxHeightDp = droidbarMaxHeightDp,
            droidbarYOffsetDp = droidbarYOffsetDp,
            droidbarHapticsEnabled = droidbarHapticsEnabled,
            expandDamping = curves?.expandDamping ?: settings.expandDamping,
            expandStiffness = curves?.expandStiffness ?: settings.expandStiffness,
            appearDamping = curves?.appearDamping ?: settings.appearDamping,
            appearStiffness = curves?.appearStiffness ?: settings.appearStiffness,
            splitDamping = curves?.splitDamping ?: settings.splitDamping,
            splitStiffness = curves?.splitStiffness ?: settings.splitStiffness,
        )

    /** Ordered v1/v2 portable fields, independent of either wire encoding. */
    private fun portableFields(): Map<String, String> =
        linkedMapOf(
            "widthDp" to widthDp.toString(),
            "heightDp" to heightDp.toString(),
            "cornerRadiusDp" to cornerRadiusDp.toString(),
            "topOffsetDp" to topOffsetDp.toString(),
            "horizontalOffsetDp" to horizontalOffsetDp.toString(),
            "expandedScale" to expandedScale.toString(),
            "isLeftCutout" to isLeftCutout.toString(),
            "isRightCutout" to isRightCutout.toString(),
            "isTeardropCutout" to isTeardropCutout.toString(),
            "showOutline" to showOutline.toString(),
            // Required wire-only compatibility field; no custom outline color is restored.
            "outlineColorArgb" to LEGACY_OUTLINE_COLOR_ARGB.toString(),
            "outlineThicknessDp" to outlineThicknessDp.toString(),
            "designLanguage" to designLanguage.toString(),
            "glassEnabled" to glassEnabled.toString(),
            "glassOpacity" to glassOpacity.toString(),
            "hapticsEnabled" to hapticsEnabled.toString(),
            "bubbleEffectEnabled" to bubbleEffectEnabled.toString(),
            "liquidTouchEffect" to liquidTouchEffect.toString(),
            "animationSpeed" to animationSpeed.toString(),
            "droidbarEdgeSide" to droidbarEdgeSide.toString(),
            "droidbarLayoutMode" to droidbarLayoutMode.toString(),
            "droidbarThreeColumnGridEnabled" to droidbarThreeColumnGridEnabled.toString(),
            "droidbarElementShape" to droidbarElementShape.toString(),
            "droidbarBackgroundOpacity" to droidbarBackgroundOpacity.toString(),
            "droidbarCornerRadiusDp" to droidbarCornerRadiusDp.toString(),
            "droidbarMaxHeightDp" to droidbarMaxHeightDp.toString(),
            "droidbarYOffsetDp" to droidbarYOffsetDp.toString(),
            "droidbarHapticsEnabled" to droidbarHapticsEnabled.toString(),
        )

    fun encode(): String =
        buildString {
            appendLine(FORMAT)
            appendLine(VERSION)
            portableFields().forEach { (key, value) -> appendLine("$key=$value") }
        }

    /** A flat typed JSON object; portable enum values are ASCII identifiers. */
    fun encodeJson(): String {
        val fields = linkedMapOf("format" to "\"droidisland-settings\"", "version" to "2")
        portableFields().forEach { (key, value) ->
            fields[key] = if (key in strings) "\"$value\"" else value
        }
        fields.putAll(requireNotNull(curves).fields())
        return fields.entries.joinToString(",\n", "{\n", "\n}\n") { (key, value) ->
            "  \"$key\": $value"
        }
    }

    companion object {
        private const val FORMAT = "format=droidisland-settings"
        private const val VERSION = "version=1"
        // Wire compatibility only: older readers still validate the required ARGB field.
        private const val LEGACY_OUTLINE_COLOR_ARGB = 0x33FFFFFFL
        internal const val MAX_BYTES = 16 * 1024

        fun capture(settings: IslandSettings): SettingsBackup =
            SettingsBackup(
                widthDp = settings.widthDp,
                heightDp = settings.heightDp,
                cornerRadiusDp = settings.cornerRadiusDp,
                topOffsetDp = settings.topOffsetDp,
                horizontalOffsetDp = settings.horizontalOffsetDp,
                expandedScale = settings.expandedScale,
                isLeftCutout = settings.isLeftCutout,
                isRightCutout = settings.isRightCutout,
                isTeardropCutout = settings.isTeardropCutout,
                showOutline = settings.showOutline,
                outlineThicknessDp = settings.outlineThicknessDp,
                designLanguage = settings.designLanguage,
                glassEnabled = settings.isGlass,
                glassOpacity = settings.glassOpacity,
                hapticsEnabled = settings.hapticsEnabled,
                bubbleEffectEnabled = settings.bubbleEffectEnabled,
                liquidTouchEffect = settings.liquidTouchEffect,
                animationSpeed = settings.animationSpeed,
                droidbarEdgeSide = settings.droidbarEdgeSide.name,
                droidbarLayoutMode = resolveDroidbarLayoutMode(settings.droidbarLayoutMode, settings.droidbarThreeColumnGridEnabled).name,
                droidbarThreeColumnGridEnabled = settings.droidbarThreeColumnGridEnabled,
                droidbarElementShape = settings.droidbarElementShape.name,
                droidbarBackgroundOpacity = settings.droidbarBackgroundOpacity,
                droidbarCornerRadiusDp = settings.droidbarCornerRadiusDp,
                droidbarMaxHeightDp = settings.droidbarMaxHeightDp,
                droidbarYOffsetDp = settings.droidbarYOffsetDp,
                droidbarHapticsEnabled = settings.droidbarHapticsEnabled,
            )

        private val strings = setOf("designLanguage", "droidbarEdgeSide", "droidbarLayoutMode", "droidbarElementShape")
        private val bools =
            setOf(
                "isLeftCutout",
                "isRightCutout",
                "isTeardropCutout",
                "showOutline",
                "glassEnabled",
                "hapticsEnabled",
                "bubbleEffectEnabled",
                "liquidTouchEffect",
                "droidbarThreeColumnGridEnabled",
                "droidbarHapticsEnabled",
            )
        private val keyPattern = Regex("\"[A-Za-z][A-Za-z0-9_]*\"")
        private val stringPattern = Regex("\"[A-Za-z0-9_-]+\"")
        private val numberPattern = Regex("-?(0|[1-9][0-9]*)([.][0-9]+)?([eE][+-]?[0-9]+)?")
        private val booleanPattern = Regex("true|false")

        fun captureJson(settings: IslandSettings): SettingsBackup =
            capture(settings).copy(
                curves =
                    BackupAnimationCurves(
                        settings.expandDamping,
                        settings.expandStiffness,
                        settings.appearDamping,
                        settings.appearStiffness,
                        settings.splitDamping,
                        settings.splitStiffness,
                    ),
            )

        /**
         * This intentionally accepts only the schema's simple ASCII keys/enums and
         * JSON primitive values. No coercion, nested objects, duplicate keys, escapes,
         * or permissive Android JSONObject parsing. All values are checked again by
         * the shared portable field validator before constructing a snapshot.
         */
        private fun decodeJson(text: String): SettingsBackup {
            var pos = 0

            fun spaces() {
                while (pos < text.length && text[pos] in " \t\r\n") pos++
            }

            fun consume(char: Char): Boolean {
                spaces()
                return if (pos < text.length && text[pos] == char) {
                    pos++
                    true
                } else {
                    false
                }
            }

            fun expect(char: Char) {
                require(consume(char))
            }

            fun token(regex: Regex): String {
                spaces()
                val match = regex.matchAt(text, pos) ?: invalid()
                pos = match.range.last + 1
                return match.value
            }
            val fields = linkedMapOf<String, String>()
            expect('{')
            do {
                val key = token(keyPattern).trim('"')
                expect(':')
                val value =
                    when {
                        key == "format" || key in strings -> token(stringPattern).trim('"')
                        key in bools -> token(booleanPattern)
                        else -> token(numberPattern)
                    }
                require(fields.put(key, value) == null)
            } while (consume(','))
            expect('}')
            spaces()
            require(pos == text.length)
            require(fields.remove("format") == "droidisland-settings" && fields.remove("version") == "2")

            fun curve(key: String) = fields.remove(key)?.toFloatOrNull() ?: invalid()
            val curves =
                BackupAnimationCurves(
                    curve("expandDamping"),
                    curve("expandStiffness"),
                    curve("appearDamping"),
                    curve("appearStiffness"),
                    curve("splitDamping"),
                    curve("splitStiffness"),
                )
            return decodeFields(fields, curves)
        }

        // Read at most MAX_BYTES + 1, even when a document provider does not know the length.
        fun read(input: InputStream): SettingsBackup {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val read = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - output.size()))
                if (read < 0) break
                if (read == 0) {
                    val byte = input.read()
                    if (byte < 0) break
                    output.write(byte)
                } else {
                    output.write(buffer, 0, read)
                }
                require(output.size() <= MAX_BYTES)
            }
            val content =
                Charsets.UTF_8
                    .newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(output.toByteArray()))
                    .toString()
            return decode(content)
        }

        fun decode(content: String): SettingsBackup {
            require(content.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
            return if (content.trimStart().startsWith("{")) decodeJson(content) else decodeLegacy(content)
        }

        private fun decodeLegacy(content: String): SettingsBackup {
            val lines = content.lineSequence().iterator()
            require(lines.hasNext() && lines.next() == FORMAT)
            require(lines.hasNext() && lines.next() == VERSION)
            val fields = mutableMapOf<String, String>()
            while (lines.hasNext()) {
                val line = lines.next()
                if (line.isEmpty() && !lines.hasNext()) break
                val split = line.indexOf('=')
                require(split > 0 && split < line.lastIndex && line.indexOf('=', split + 1) == -1)
                require(fields.put(line.substring(0, split), line.substring(split + 1)) == null)
            }

            return decodeFields(fields)
        }

        /** Each wire parser validates its framing/types, then consumes exactly the portable allowlist. */
        private fun decodeFields(
            fields: MutableMap<String, String>,
            curves: BackupAnimationCurves? = null,
        ): SettingsBackup {
            fun field(key: String) = fields.remove(key) ?: invalid()
            // Require and validate the old wire field exactly as v1/v2 did, then discard it.
            // A historical color is not part of the current backup or IslandSettings model.
            require((field("outlineColorArgb").toLongOrNull() ?: invalid()) in 0L..0xFFFFFFFFL)
            val backup =
                SettingsBackup(
                    widthDp = field("widthDp").toIntOrNull() ?: invalid(),
                    heightDp = field("heightDp").toIntOrNull() ?: invalid(),
                    cornerRadiusDp = field("cornerRadiusDp").toIntOrNull() ?: invalid(),
                    topOffsetDp = field("topOffsetDp").toIntOrNull() ?: invalid(),
                    horizontalOffsetDp = field("horizontalOffsetDp").toIntOrNull() ?: invalid(),
                    expandedScale = field("expandedScale").toFloatOrNull() ?: invalid(),
                    isLeftCutout = field("isLeftCutout").toBooleanStrictOrNull() ?: invalid(),
                    isRightCutout = field("isRightCutout").toBooleanStrictOrNull() ?: invalid(),
                    isTeardropCutout = field("isTeardropCutout").toBooleanStrictOrNull() ?: invalid(),
                    showOutline = field("showOutline").toBooleanStrictOrNull() ?: invalid(),
                    outlineThicknessDp = field("outlineThicknessDp").toFloatOrNull() ?: invalid(),
                    designLanguage = DesignLanguage.valueOf(field("designLanguage")),
                    glassEnabled = field("glassEnabled").toBooleanStrictOrNull() ?: invalid(),
                    glassOpacity = field("glassOpacity").toIntOrNull() ?: invalid(),
                    hapticsEnabled = field("hapticsEnabled").toBooleanStrictOrNull() ?: invalid(),
                    bubbleEffectEnabled = field("bubbleEffectEnabled").toBooleanStrictOrNull() ?: invalid(),
                    liquidTouchEffect = field("liquidTouchEffect").toBooleanStrictOrNull() ?: invalid(),
                    animationSpeed = field("animationSpeed").toFloatOrNull() ?: invalid(),
                    droidbarEdgeSide = field("droidbarEdgeSide"),
                    droidbarLayoutMode = field("droidbarLayoutMode"),
                    droidbarThreeColumnGridEnabled = field("droidbarThreeColumnGridEnabled").toBooleanStrictOrNull() ?: invalid(),
                    droidbarElementShape = field("droidbarElementShape"),
                    droidbarBackgroundOpacity = field("droidbarBackgroundOpacity").toFloatOrNull() ?: invalid(),
                    droidbarCornerRadiusDp = field("droidbarCornerRadiusDp").toIntOrNull() ?: invalid(),
                    droidbarMaxHeightDp = field("droidbarMaxHeightDp").toIntOrNull() ?: invalid(),
                    droidbarYOffsetDp = field("droidbarYOffsetDp").toIntOrNull() ?: invalid(),
                    droidbarHapticsEnabled = field("droidbarHapticsEnabled").toBooleanStrictOrNull() ?: invalid(),
                    curves = curves,
                )
            require(fields.isEmpty())
            return backup
        }

        private fun invalid(): Nothing = throw IllegalArgumentException("Invalid DroidIsland backup")
    }
}

internal data class BackupAnimationCurves(
    val expandDamping: Float,
    val expandStiffness: Float,
    val appearDamping: Float,
    val appearStiffness: Float,
    val splitDamping: Float,
    val splitStiffness: Float,
) {
    init {
        // Match the existing animation sliders, including their floating-point endpoint.
        require(listOf(expandDamping, appearDamping, splitDamping).all { it in 0.3f..1f })
        require(listOf(expandStiffness, appearStiffness, splitStiffness).all { it in 150f..700f })
    }

    fun fields(): Map<String, String> =
        linkedMapOf(
            "expandDamping" to expandDamping.toString(),
            "expandStiffness" to expandStiffness.toString(),
            "appearDamping" to appearDamping.toString(),
            "appearStiffness" to appearStiffness.toString(),
            "splitDamping" to splitDamping.toString(),
            "splitStiffness" to splitStiffness.toString(),
        )
}
