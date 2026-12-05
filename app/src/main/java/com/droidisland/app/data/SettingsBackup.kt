package com.droidisland.app.data

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandSettings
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
    val outlineColorArgb: Long,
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
) {
    init {
        require(widthDp in 50..260)
        require(heightDp in 12..56)
        require(cornerRadiusDp in 10..28)
        require(topOffsetDp in 0..60)
        require(horizontalOffsetDp in -50..50)
        require(expandedScale in 0.8f..1.3f)
        require(outlineColorArgb in 0L..0xFFFFFFFFL)
        require(outlineThicknessDp in 0.5f..4f)
        require(glassOpacity in 0..100)
        require(animationSpeed in 0.5f..2f)
        require(droidbarEdgeSide in setOf("LEFT", "RIGHT"))
        require(droidbarLayoutMode in setOf("LIST", "GRID_2", "GRID_3", "HORIZONTAL"))
        require(droidbarElementShape in setOf("CIRCLE", "SQUIRCLE", "CLOVER", "COOKIE6", "FLOWER", "COOKIE"))
        require(droidbarBackgroundOpacity in 0f..1f)
        require(droidbarCornerRadiusDp in 0..36)
        require(droidbarMaxHeightDp in 160..600)
        require(droidbarYOffsetDp in -250..250)
        require(listOf(isLeftCutout, isRightCutout, isTeardropCutout).count { it } <= 1)
        require(droidbarLayoutMode != "GRID_3" || droidbarThreeColumnGridEnabled)
    }

    fun applyTo(settings: IslandSettings): IslandSettings = settings.copy(
        widthDp = widthDp,
        heightDp = heightDp,
        cornerRadiusDp = cornerRadiusDp,
        topOffsetDp = topOffsetDp,
        horizontalOffsetDp = horizontalOffsetDp,
        expandedScale = expandedScale,
        isLeftCutout = isLeftCutout,
        isRightCutout = isRightCutout,
        isTeardropCutout = isTeardropCutout,
        showOutline = showOutline,
        outlineColorArgb = outlineColorArgb,
        outlineThicknessDp = outlineThicknessDp,
        designLanguage = designLanguage,
        glassEnabled = glassEnabled,
        glassOpacity = glassOpacity,
        hapticsEnabled = hapticsEnabled,
        bubbleEffectEnabled = bubbleEffectEnabled,
        liquidTouchEffect = liquidTouchEffect,
        animationSpeed = animationSpeed,
        droidbarEdgeSide = droidbarEdgeSide,
        droidbarLayoutMode = droidbarLayoutMode,
        droidbarThreeColumnGridEnabled = droidbarThreeColumnGridEnabled,
        droidbarElementShape = droidbarElementShape,
        droidbarBackgroundOpacity = droidbarBackgroundOpacity,
        droidbarCornerRadiusDp = droidbarCornerRadiusDp,
        droidbarMaxHeightDp = droidbarMaxHeightDp,
        droidbarYOffsetDp = droidbarYOffsetDp,
        droidbarHapticsEnabled = droidbarHapticsEnabled,
    )

    fun encode(): String = buildString {
        appendLine(FORMAT)
        appendLine(VERSION)
        appendLine("widthDp=$widthDp")
        appendLine("heightDp=$heightDp")
        appendLine("cornerRadiusDp=$cornerRadiusDp")
        appendLine("topOffsetDp=$topOffsetDp")
        appendLine("horizontalOffsetDp=$horizontalOffsetDp")
        appendLine("expandedScale=$expandedScale")
        appendLine("isLeftCutout=$isLeftCutout")
        appendLine("isRightCutout=$isRightCutout")
        appendLine("isTeardropCutout=$isTeardropCutout")
        appendLine("showOutline=$showOutline")
        appendLine("outlineColorArgb=$outlineColorArgb")
        appendLine("outlineThicknessDp=$outlineThicknessDp")
        appendLine("designLanguage=$designLanguage")
        appendLine("glassEnabled=$glassEnabled")
        appendLine("glassOpacity=$glassOpacity")
        appendLine("hapticsEnabled=$hapticsEnabled")
        appendLine("bubbleEffectEnabled=$bubbleEffectEnabled")
        appendLine("liquidTouchEffect=$liquidTouchEffect")
        appendLine("animationSpeed=$animationSpeed")
        appendLine("droidbarEdgeSide=$droidbarEdgeSide")
        appendLine("droidbarLayoutMode=$droidbarLayoutMode")
        appendLine("droidbarThreeColumnGridEnabled=$droidbarThreeColumnGridEnabled")
        appendLine("droidbarElementShape=$droidbarElementShape")
        appendLine("droidbarBackgroundOpacity=$droidbarBackgroundOpacity")
        appendLine("droidbarCornerRadiusDp=$droidbarCornerRadiusDp")
        appendLine("droidbarMaxHeightDp=$droidbarMaxHeightDp")
        appendLine("droidbarYOffsetDp=$droidbarYOffsetDp")
        appendLine("droidbarHapticsEnabled=$droidbarHapticsEnabled")
    }

    companion object {
        private const val FORMAT = "format=droidisland-settings"
        private const val VERSION = "version=1"
        internal const val MAX_BYTES = 16 * 1024

        fun capture(settings: IslandSettings): SettingsBackup = SettingsBackup(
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
            outlineColorArgb = settings.outlineColorArgb,
            outlineThicknessDp = settings.outlineThicknessDp,
            designLanguage = settings.designLanguage,
            glassEnabled = settings.glassEnabled,
            glassOpacity = settings.glassOpacity,
            hapticsEnabled = settings.hapticsEnabled,
            bubbleEffectEnabled = settings.bubbleEffectEnabled,
            liquidTouchEffect = settings.liquidTouchEffect,
            animationSpeed = settings.animationSpeed,
            droidbarEdgeSide = settings.droidbarEdgeSide,
            droidbarLayoutMode = settings.droidbarLayoutMode,
            droidbarThreeColumnGridEnabled = settings.droidbarThreeColumnGridEnabled,
            droidbarElementShape = settings.droidbarElementShape,
            droidbarBackgroundOpacity = settings.droidbarBackgroundOpacity,
            droidbarCornerRadiusDp = settings.droidbarCornerRadiusDp,
            droidbarMaxHeightDp = settings.droidbarMaxHeightDp,
            droidbarYOffsetDp = settings.droidbarYOffsetDp,
            droidbarHapticsEnabled = settings.droidbarHapticsEnabled,
        )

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
            val content = Charsets.UTF_8.newDecoder()
                .decode(java.nio.ByteBuffer.wrap(output.toByteArray()))
                .toString()
            return decode(content)
        }

        fun decode(content: String): SettingsBackup {
            require(content.length <= MAX_BYTES)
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
            fun field(key: String) = fields.remove(key) ?: invalid()
            val backup = SettingsBackup(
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
                outlineColorArgb = field("outlineColorArgb").toLongOrNull() ?: invalid(),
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
            )
            require(fields.isEmpty())
            return backup
        }

        private fun invalid(): Nothing = throw IllegalArgumentException("Invalid DroidIsland backup")
    }
}
