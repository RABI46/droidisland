package com.droidisland.app.island.quicktools

internal data class QuickToolLayout(
    val order: List<QuickTool> = emptyList(),
    val hidden: Set<QuickTool> = emptySet(),
) {
    fun normalized(catalog: List<QuickTool>): QuickToolLayout {
        val known = catalog.toSet()
        return QuickToolLayout((order.filter { it in known } + catalog).distinct(), hidden.intersect(known))
    }

    fun visibleTools(
        catalog: List<QuickTool>,
        active: Set<QuickTool>,
    ): List<QuickTool> = normalized(catalog).let { layout -> layout.order.filter { it !in layout.hidden || it in active } }

    fun move(
        tool: QuickTool,
        delta: Int,
        catalog: List<QuickTool>,
    ): QuickToolLayout {
        val layout = normalized(catalog)
        val index = layout.order.indexOf(tool)
        if (index < 0 || delta !in listOf(-1, 1)) return layout
        val target = index + delta
        if (target !in layout.order.indices) return layout
        val ordered = layout.order.toMutableList()
        ordered.add(target, ordered.removeAt(index))
        return layout.copy(order = ordered)
    }

    fun setVisible(
        tool: QuickTool,
        visible: Boolean,
        catalog: List<QuickTool>,
    ): QuickToolLayout {
        val layout = normalized(catalog)
        if (tool !in catalog) return layout
        return layout.copy(hidden = if (visible) layout.hidden - tool else layout.hidden + tool)
    }
}

/** Legacy preference wire format: comma-separated enum names and a set of hidden names. */
internal object QuickToolLayoutCodec {
    fun decode(order: String, hidden: Set<String>): QuickToolLayout =
        QuickToolLayout(
            order = order.split(',').mapNotNull(QuickTool::fromStoredName),
            hidden = hidden.mapNotNull(QuickTool::fromStoredName).toSet(),
        )

    fun encodeOrder(layout: QuickToolLayout): String = layout.order.joinToString(",") { it.name }

    fun encodeHidden(layout: QuickToolLayout): Set<String> = layout.hidden.map { it.name }.toSet()
}
