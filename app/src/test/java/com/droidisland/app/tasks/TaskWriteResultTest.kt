package com.droidisland.app.tasks

import org.junit.Assert.*
import org.junit.Test

class TaskWriteResultTest {
    @Test
    fun confirmationPrecedesPublication() {
        val events = mutableListOf<String>()
        val candidate = mutableListOf("new")
        var visible = listOf("old")
        val result =
            commitTaskSnapshot(
                false,
                { candidate },
                { events += "encode"; it.joinToString() },
                { events += "commit"; true },
                { events += "publish"; visible = it },
            )
        assertEquals(TaskWriteResult.SAVED, result)
        assertEquals(listOf("encode", "commit", "publish"), events)
        candidate += "later"
        assertEquals(listOf("new"), visible)
    }

    @Test
    fun readOnlyRejectsWithoutEncodingOrWriting() {
        assertEquals(
            TaskWriteResult.READ_ONLY,
            commitTaskSnapshot<String>(true, { error("candidate") }, { error("encode") }, { error("write") }, { error("publish") }),
        )
    }

    @Test
    fun rejectedOrThrownCommitNeverPublishesCandidate() {
        for (writer in listOf<(String) -> Boolean>({ false }, { throw IllegalStateException("write failed") })) {
            var visible = listOf("old")
            val result = commitTaskSnapshot(false, { listOf("new") }, { it.joinToString() }, writer, { visible = it })
            assertEquals(TaskWriteResult.FAILED, result)
            assertEquals(listOf("old"), visible)
        }
    }

    @Test
    fun failedEncodingNeverWritesOrPublishes() {
        assertEquals(
            TaskWriteResult.FAILED,
            commitTaskSnapshot(false, { listOf("new") }, { throw IllegalArgumentException("encode") }, { error("write") }, { error("publish") }),
        )
    }
}
