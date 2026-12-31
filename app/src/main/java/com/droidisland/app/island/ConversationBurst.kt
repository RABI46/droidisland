package com.droidisland.app.island

import com.droidisland.app.model.NotificationInfo

/** Latest Android notification for each conversation in a short burst. Never written to disk. */
internal class ConversationBurst {
    private var lastArrival = 0L
    var entries: List<NotificationInfo> = emptyList()
        private set

    fun post(
        item: NotificationInfo?,
        now: Long,
    ) {
        if (item?.conversationId == null) {
            entries = emptyList()
            return
        }
        val recent = if (now - lastArrival in 0L..12_000L) entries else emptyList()
        entries = listOf(item) + recent.filterNot { it.conversationId == item.conversationId || it.key == item.key }.take(7)
        lastArrival = now
    }

    fun remove(key: String) {
        entries = entries.filterNot { it.key == key }
    }
}
