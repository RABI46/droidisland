package com.droidisland.app.island.quicktools.library

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class LocalToolStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun labelNeverBecomesAPath() {
        val store = LocalToolStore(folder.root)
        val entry = store.save(LocalToolKind.DOCUMENT, "../../outside.pdf", "%PDF-1.4\n".toByteArray(), "pdf").getOrThrow()
        assertTrue(LocalToolPolicy.validId(entry.id))
        assertEquals("outside.pdf", entry.label)
        assertFalse(File(folder.root.parentFile, "outside.pdf").exists())
        assertArrayEquals("%PDF-1.4\n".toByteArray(), store.read(entry.id).getOrThrow())
        assertTrue(store.read("../outside").isFailure)
        assertTrue(store.delete("../outside").isFailure)
    }

    @Test fun trashRestoreAndPermanentDeleteRequireCorrectState() {
        val store = LocalToolStore(folder.root)
        val e = store.save(LocalToolKind.PIN, "Note", "Bonjour".toByteArray(), "txt").getOrThrow()
        assertTrue(store.delete(e.id).isFailure)
        assertTrue(store.setTrashed(e.id, true).isSuccess)
        assertTrue(store.list().getOrThrow().isEmpty())
        assertEquals(e.id, store.list(true).getOrThrow().single().id)
        assertTrue(store.setTrashed(e.id, false).isSuccess)
        assertEquals(e.id, store.list().getOrThrow().single().id)
        assertTrue(store.setTrashed(e.id, true).isSuccess)
        assertTrue(store.delete(e.id).isSuccess)
        assertTrue(store.list(true).getOrThrow().isEmpty())
    }

    @Test fun formatAndBoundsAreValidated() {
        assertNull(LocalToolPolicy.normalizeExtension("../png"))
        assertNull(LocalToolPolicy.normalizeExtension("apk"))
        assertEquals("jpg", LocalToolPolicy.normalizeExtension("JPEG"))
        assertTrue(LocalToolPolicy.matchesFormat("pdf", "%PDF-1.7".toByteArray()))
        assertFalse(LocalToolPolicy.matchesFormat("png", "not an image".toByteArray()))
        assertFalse(LocalToolPolicy.matchesFormat("pdf", byteArrayOf()))
        assertTrue(runCatching { LocalToolPolicy.readBounded(ByteArrayInputStream(ByteArray(9)), 8) }.isFailure)
        assertArrayEquals(ByteArray(8), LocalToolPolicy.readBounded(ByteArrayInputStream(ByteArray(8)), 8))
        val store = LocalToolStore(folder.root)
        assertTrue(store.save(LocalToolKind.DOCUMENT, "test", "fake image".toByteArray(), "pdf").isFailure)
        assertTrue(store.save(LocalToolKind.DOCUMENT, "test", byteArrayOf(1), "../txt").isFailure)
    }

    @Test fun linkMustBeExplicitWebAddress() {
        assertTrue(LocalToolPolicy.validLink("https://example.org/a"))
        assertTrue(LocalToolPolicy.validLink("http://example.org"))
        assertFalse(LocalToolPolicy.validLink("file:///data/private"))
        assertFalse(LocalToolPolicy.validLink("javascript:alert(1)"))
        assertFalse(LocalToolPolicy.validLink("https://user:pass@example.org"))
        assertFalse(LocalToolPolicy.validLink("https://"))
    }

    @Test fun metadataSurvivesFreshStoreInstance() {
        val first = LocalToolStore(folder.root)
        val entry = first.save(LocalToolKind.LINK, "Aperçu", "https://example.org".toByteArray(), "txt").getOrThrow()
        val second = LocalToolStore(folder.root)
        assertEquals(entry, second.list().getOrThrow().single())
        assertEquals("https://example.org", second.read(entry.id).getOrThrow().decodeToString())
    }

    @Test
    fun definitelyMissingLibraryIsEmptyButNonDirectoryIsNot() {
        val missing = File(folder.root, "new-library")
        assertTrue(LocalToolStore(missing).snapshot().getOrThrow().isEmpty())
        assertTrue(LocalToolStore(missing).save(LocalToolKind.PIN, "First", "data".toByteArray(), "txt").isSuccess)
        val unavailable = File(folder.root, "not-directory").apply { writeText("keep") }
        val store = LocalToolStore(unavailable)
        assertTrue(store.snapshot().isFailure)
        assertTrue(store.save(LocalToolKind.PIN, "Note", "data".toByteArray(), "txt").isFailure)
        assertEquals("keep", unavailable.readText())
    }

    @Test
    fun unexaminedEntryBlocksQuotaAndMutationsUntilCompleteListingReturns() {
        val store = LocalToolStore(folder.root)
        val entry = store.save(LocalToolKind.PIN, "Valid", "keep".toByteArray(), "txt").getOrThrow()
        assertTrue(store.setTrashed(entry.id, true).isSuccess)
        val corrupt = File(folder.root, "00000000-0000-0000-0000-000000000001").apply { mkdir() }
        val evidence = File(corrupt, "payload.txt").apply { writeText("unexamined") }
        assertTrue(store.snapshot().isFailure)
        assertTrue(store.save(LocalToolKind.PIN, "New", "data".toByteArray(), "txt").isFailure)
        assertTrue(store.setTrashed(entry.id, false).isFailure)
        assertTrue(store.delete(entry.id).isFailure)
        assertEquals("unexamined", evidence.readText())
        assertEquals("keep", store.read(entry.id).getOrThrow().decodeToString())
        assertTrue(evidence.delete())
        assertTrue(corrupt.delete())
        assertEquals(listOf(entry.copy(trashed = true)), store.snapshot().getOrThrow())
        assertTrue(store.setTrashed(entry.id, false).isSuccess)
    }

    @Test
    fun leftoverTransactionAndUnexpectedEntryFilesAreNotIgnored() {
        val store = LocalToolStore(folder.root)
        val entry = store.save(LocalToolKind.PIN, "Valid", "keep".toByteArray(), "txt").getOrThrow()
        val residue = File(folder.root, ".pending-incomplete").apply { mkdir() }
        assertTrue(store.snapshot().isFailure)
        assertTrue(store.save(LocalToolKind.PIN, "New", "data".toByteArray(), "txt").isFailure)
        assertTrue(residue.delete())
        val extra = File(File(folder.root, entry.id), "extra").apply { writeText("keep too") }
        assertTrue(store.snapshot().isFailure)
        assertEquals("keep too", extra.readText())
        assertTrue(extra.delete())
        assertEquals(listOf(entry), store.snapshot().getOrThrow())
    }
}
