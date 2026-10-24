package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.coroutines.coroutineContext

class PasteExecutorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var store: PasteJobStore
    private lateinit var tracker: OperationTracker
    private lateinit var executor: PasteExecutor

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        store = PasteJobStore(File(tmp.root, "jobs"))
        tracker = OperationTracker()
        executor = PasteExecutor(FileOperations(Dispatchers.Unconfined, TrashStore(File(root, ".trash"))), store, tracker)
    }

    private fun file(path: String, text: String = "x") = File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun job(mode: ClipboardMode, sources: List<File>, dest: File, id: String = "j") =
        PasteJob(id, mode, dest.path, sources.map { it.path }).also { store.save(it) }

    @Test
    fun aFinishedJobReportsItsOutcomeAndCleansUp() = runTest {
        val sources = listOf(file("a/one.txt", "1"), file("a/two.txt", "2"))
        val dest = File(root, "b").apply { mkdirs() }

        val outcome = executor.run(job(ClipboardMode.Copy, sources, dest))

        assertEquals(2, (outcome as PasteOutcome.Finished).result.done)
        assertEquals(outcome, tracker.outcomes.first())
        assertEquals(OperationStatus.Idle, tracker.status.value)
        assertNull(store.load("j"))
    }

    @Test
    fun progressIsReportedAsItemsComplete() = runTest {
        val sources = listOf(file("a/one.txt"), file("a/two.txt"), file("a/three.txt"))
        val dest = File(root, "b").apply { mkdirs() }
        val seen = mutableListOf<Progress>()

        executor.run(job(ClipboardMode.Copy, sources, dest)) { seen += it }

        // Each item reports its start and, once finished, its completion: that is what a cancel or a kill relies on.
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3), seen.map { it.done })
        assertEquals(3, seen.last().total)
    }

    @Test
    fun resumingSkipsTheItemsAlreadyDone() = runTest {
        val sources = listOf(file("a/one.txt"), file("a/two.txt"), file("a/three.txt"))
        val dest = File(root, "b").apply { mkdirs() }

        val outcome = executor.run(job(ClipboardMode.Copy, sources, dest), alreadyDone = 2)

        assertEquals(1, (outcome as PasteOutcome.Finished).result.done)
        assertEquals(listOf("three.txt"), dest.list()!!.toList())
    }

    @Test
    fun cancellingBetweenItemsKeepsWhatWasDoneAndLosesNothing() = runTest {
        val sources = listOf(file("a/one.txt", "1"), file("a/two.txt", "2"), file("a/three.txt", "3"))
        val dest = File(root, "b").apply { mkdirs() }
        val stored = job(ClipboardMode.Cut, sources, dest)
        val run: Deferred<PasteOutcome> = async(start = CoroutineStart.UNDISPATCHED) {
            val self = coroutineContext.job
            // Cancel when the second item is about to start: the first is already moved.
            executor.run(stored) { progress -> if (progress.done == 1) self.cancel() }
        }

        assertTrue(run.isCancelled)
        val outcome = tracker.outcomes.first()
        assertEquals(PasteOutcome.Cancelled(ClipboardMode.Cut, done = 1, total = 3), outcome)
        assertEquals(OperationStatus.Idle, tracker.status.value)
        assertNull(store.load("j"))
        assertTrue(File(dest, "one.txt").exists())
        assertTrue(sources[1].exists() && sources[2].exists())
        assertTrue(dest.listFiles()!!.none { it.name.endsWith(".part") })
    }

    @Test
    fun cancellingInTheMiddleOfAFileRemovesThePartialCopyAndKeepsTheSource() = runTest {
        val big = File(root, "a/big.bin").apply { parentFile!!.mkdirs(); writeBytes(ByteArray(3 * 1024 * 1024)) }
        val dest = File(root, "b").apply { mkdirs() }
        val stored = job(ClipboardMode.Copy, listOf(big), dest)
        val run: Deferred<PasteOutcome> = async(start = CoroutineStart.UNDISPATCHED) {
            val self = coroutineContext.job
            // The first callback comes right before the copy starts: cancel then, so the copy sees it at once.
            executor.run(stored) { progress -> if (progress.done == 0) self.cancel() }
        }

        assertTrue(run.isCancelled)
        assertTrue(tracker.outcomes.first() is PasteOutcome.Cancelled)
        assertTrue(big.exists())
        assertFalse(File(dest, "big.bin").exists())
        assertTrue(dest.listFiles()!!.isEmpty())
    }

    @Test
    fun aCancelledReplaceBringsTheOldFileBack() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = File(root, "b").apply { mkdirs() }
        File(dest, "photo.jpg").writeText("old")
        val stored = PasteJob("j", ClipboardMode.Copy, dest.path, listOf(source.path), mapOf("photo.jpg" to ConflictChoice.Replace))
        store.save(stored)
        val run: Deferred<PasteOutcome> = async(start = CoroutineStart.UNDISPATCHED) {
            val self = coroutineContext.job
            executor.run(stored) { progress -> if (progress.done == 0) self.cancel() }
        }

        assertTrue(run.isCancelled)
        assertEquals("old", File(dest, "photo.jpg").readText())
        assertEquals("new", source.readText())
    }

    @Test
    fun resumingDoesNotDuplicateAnItemThatWasCopiedButNotRecorded() = runTest {
        val sources = listOf(file("a/one.txt", "1"), file("a/two.txt", "2"), file("a/three.txt", "3"))
        val dest = File(root, "b").apply { mkdirs() }
        File(dest, "one.txt").writeText("1") // done and recorded
        File(dest, "two.txt").writeText("2") // copied, process killed before it was recorded

        val outcome = executor.run(job(ClipboardMode.Copy, sources, dest), alreadyDone = 1)

        assertEquals(2, (outcome as PasteOutcome.Finished).result.done)
        assertEquals(listOf("one.txt", "three.txt", "two.txt"), dest.list()!!.sorted())
    }
}
