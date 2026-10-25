package com.sonson.zettaiexplorer.data.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ExportStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private var now = 1_000L

    private fun file() = File(tmp.root, "exports.json")

    private fun store() = ExportStore(file()) { now++ }

    private fun ExportStore.byId(id: String) = items.value.single { it.id == id }

    @Test
    fun `a new export waits, then runs with its progress, then is done`() {
        val store = store()

        store.queued("a", ExportKind.Video, "/v/clip.mp4")
        assertEquals(ExportStatus.Waiting, store.byId("a").status)
        store.running("a", ExportKind.Video, "/v/clip.mp4")
        store.progress("a", 37)
        assertEquals(ExportStatus.Running, store.byId("a").status)
        assertEquals(37, store.byId("a").percent)
        store.done("a", "/v/clip (1).mp4", replaced = false)

        val done = store.byId("a")
        assertEquals(ExportStatus.Done, done.status)
        assertEquals(100, done.percent)
        assertEquals("/v/clip (1).mp4", done.output)
        assertTrue(done.finishedAt != null)
    }

    @Test
    fun `the newest is first and asking twice for the same id adds nothing`() {
        val store = store()

        store.queued("a", ExportKind.Video, "/v/a.mp4")
        store.queued("b", ExportKind.Gif, "/v/b.mp4")
        store.queued("b", ExportKind.Gif, "/v/b.mp4")

        assertEquals(listOf("b", "a"), store.items.value.map { it.id })
    }

    @Test
    fun `a work that restarts reports itself again without losing its start`() {
        val store = store()
        store.queued("a", ExportKind.Video, "/v/a.mp4")
        val started = store.byId("a").startedAt

        store.running("a", ExportKind.Video, "/v/a.mp4")

        assertEquals(started, store.byId("a").startedAt)
        assertEquals(1, store.items.value.size)
    }

    @Test
    fun `progress is ignored once it is over and clamped while it runs`() {
        val store = store()
        store.running("a", ExportKind.Video, "/v/a.mp4")
        store.progress("a", 250)
        assertEquals(100, store.byId("a").percent)
        store.failed("a", "no decoder")

        store.progress("a", 10)

        assertEquals(100, store.byId("a").percent)
        assertEquals(ExportStatus.Failed, store.byId("a").status)
        assertEquals("no decoder", store.byId("a").error)
    }

    @Test
    fun `the list survives a restart but a percentage does not need to`() {
        val first = store()
        first.running("a", ExportKind.Gif, "/v/a.mp4")
        first.done("a", "/v/a.gif", replaced = false)
        first.queued("b", ExportKind.Video, "/v/b.mp4")
        first.running("b", ExportKind.Video, "/v/b.mp4")
        first.progress("b", 60)

        val second = store()

        assertEquals(listOf("b", "a"), second.items.value.map { it.id })
        assertEquals("/v/a.gif", second.byId("a").output)
        assertEquals(ExportKind.Gif, second.byId("a").kind)
        assertEquals(ExportStatus.Running, second.byId("b").status)
        assertEquals(0, second.byId("b").percent)
    }

    @Test
    fun `clearing the finished ones keeps what waits or runs`() {
        val store = store()
        store.running("a", ExportKind.Video, "/v/a.mp4")
        store.done("a", "/v/a (1).mp4", replaced = false)
        store.running("b", ExportKind.Video, "/v/b.mp4")
        store.failed("b")
        store.queued("c", ExportKind.Video, "/v/c.mp4")
        store.running("d", ExportKind.Video, "/v/d.mp4")
        store.cancelled("d")
        store.queued("e", ExportKind.Video, "/v/e.mp4")
        store.running("e", ExportKind.Video, "/v/e.mp4")

        store.clearFinished()

        assertEquals(setOf("c", "e"), store.items.value.map { it.id }.toSet())
        assertEquals(setOf("c", "e"), store().items.value.map { it.id }.toSet())
    }

    @Test
    fun `only the newest fifty finished ones are kept`() {
        val store = store()
        repeat(55) { i ->
            store.running("t$i", ExportKind.Video, "/v/$i.mp4")
            store.done("t$i", "/v/$i (1).mp4", replaced = false)
        }
        store.queued("waiting", ExportKind.Video, "/v/w.mp4")

        assertEquals(ExportStore.MaxKept + 1, store.items.value.size)
        assertTrue(store.items.value.any { it.id == "t54" })
        assertTrue(store.items.value.none { it.id == "t0" })
        assertTrue(store.items.value.any { it.id == "waiting" })
    }

    @Test
    fun `a cancel that comes after the end changes nothing`() {
        val store = store()
        store.running("a", ExportKind.Video, "/v/a.mp4")
        store.done("a", "/v/a (1).mp4", replaced = false)

        store.cancelled("a")

        assertEquals(ExportStatus.Done, store.byId("a").status)
    }

    @Test
    fun `only the finished ones are in the set of done ids`() {
        val store = store()
        store.running("a", ExportKind.Video, "/v/a.mp4")
        store.done("a", "/v/a (1).mp4", replaced = false)
        store.running("b", ExportKind.Video, "/v/b.mp4")
        store.failed("b")
        store.queued("c", ExportKind.Video, "/v/c.mp4")
        store.running("d", ExportKind.Gif, "/v/d.mp4")

        assertEquals(setOf("a"), store.items.value.doneIds())
        assertTrue(emptyList<ExportEntry>().doneIds().isEmpty())
    }

    @Test
    fun `a damaged file gives an empty list and a later change repairs it`() {
        file().writeText("{ this is not json")

        val store = store()
        assertTrue(store.items.value.isEmpty())
        store.queued("a", ExportKind.Video, "/v/a.mp4")

        assertEquals(listOf("a"), store().items.value.map { it.id })
        assertNull(store().byId("a").output)
    }
}
