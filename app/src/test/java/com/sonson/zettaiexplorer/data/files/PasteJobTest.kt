package com.sonson.zettaiexplorer.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PasteJobTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val job = PasteJob(
        id = "job-1",
        mode = ClipboardMode.Cut,
        destination = "/storage/emulated/0/Dest",
        paths = listOf("/a/one.txt", "/a/tab\there.txt", "/a/new\nline.txt", "/a/back\\slash.txt", "/a/é ü 日本.txt"),
        decisions = mapOf("one.txt" to ConflictChoice.Replace, "new\nline.txt" to ConflictChoice.Skip),
    )

    @Test
    fun encodeThenDecodeGivesTheSameJob() {
        assertEquals(job, decodePasteJob(job.encode()))
    }

    @Test
    fun unknownOrDamagedTextIsRejected() {
        assertNull(decodePasteJob(""))
        assertNull(decodePasteJob("v2\nid=x\n"))
        assertNull(decodePasteJob("v1\nid=x\nmode=Nope\ndestination=/d\n"))
        assertNull(decodePasteJob("v1\nid=x\nmode=Copy\n")) // no destination
        assertNull(decodePasteJob("v1\nid=x\nmode=Copy\ndestination=/d\nsurprise=1\n"))
    }

    @Test
    fun storeSavesAndLoadsWithZeroDone() {
        val store = PasteJobStore(File(tmp.root, "jobs"))
        store.save(job)

        assertEquals(job to 0, store.load("job-1"))
    }

    @Test
    fun storeRemembersHowManyItemsAreDone() {
        val store = PasteJobStore(File(tmp.root, "jobs"))
        store.save(job)
        store.saveDone("job-1", 3)

        assertEquals(3, store.load("job-1")?.second)
    }

    @Test
    fun doneIsClampedToTheNumberOfItems() {
        val store = PasteJobStore(File(tmp.root, "jobs"))
        store.save(job)
        store.saveDone("job-1", 99)

        assertEquals(job.paths.size, store.load("job-1")?.second)
    }

    @Test
    fun deletedOrUnknownJobsLoadAsNull() {
        val store = PasteJobStore(File(tmp.root, "jobs"))
        assertNull(store.load("ghost"))

        store.save(job)
        store.delete("job-1")
        assertNull(store.load("job-1"))
    }

    @Test
    fun itemsGoingElsewhereSurviveTheTrip() {
        val several = job.copy(into = mapOf("/a/one.txt" to "/x/One", "/a/tab\there.txt" to "/x/new\nline"))
        assertEquals(several, decodePasteJob(several.encode()))
    }
}
