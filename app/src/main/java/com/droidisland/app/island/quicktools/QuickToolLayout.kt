package com.droidisland.app.island.quicktools

internal data class QuickToolLayout(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet()
) {
    fun normalized(catalog: List<String>): QuickToolLayout {
        val known = catalog.toSet()
        return QuickToolLayout((order.filter { it in known } + catalog).distinct(), hidden.intersect(known))
    }

    fun visibleNames(catalog: List<String>, active: Set<String>): List<String> =
        normalized(catalog).let { layout -> layout.order.filter { it !in layout.hidden || it in active } }

    fun move(name: String, delta: Int, catalog: List<String>): QuickToolLayout {
        val layout = normalized(catalog)
        val index = layout.order.indexOf(name)
        if (index < 0 || delta !in listOf(-1, 1)) return layout
        val target = index + delta
        if (target !in layout.order.indices) return layout
        val ordered = layout.order.toMutableList()
        ordered.add(target, ordered.removeAt(index))
        return layout.copy(order = ordered)
    }

    fun setVisible(name: String, visible: Boolean, catalog: List<String>): QuickToolLayout {
        val layout = normalized(catalog)
        if (name !in catalog) return layout
        return layout.copy(hidden = if (visible) layout.hidden - name else layout.hidden + name)
    }
}
