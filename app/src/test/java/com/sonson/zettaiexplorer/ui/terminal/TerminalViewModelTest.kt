package com.sonson.zettaiexplorer.ui.terminal

import com.sonson.zettaiexplorer.data.terminal.Shell
import com.sonson.zettaiexplorer.data.terminal.ShellEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private class FakeShell(private val events: (String) -> Flow<ShellEvent>) : Shell {
        val ran = mutableListOf<Pair<String, File>>()
        override fun run(line: String, dir: File): Flow<ShellEvent> {
            ran += line to dir
            return events(line)
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun texts(model: TerminalViewModel) = model.state.value.lines.map { it.text }

    @Test
    fun aCommandShowsItsLineAndItsOutput() {
        val shell = FakeShell { flow { emit(ShellEvent.Output(listOf("a", "b"))); emit(ShellEvent.Exit(0)) } }
        val start = temp.newFolder("start")
        val model = TerminalViewModel(shell, start)

        model.submit("ls")

        assertEquals(listOf("${start.path} $ ls", "a", "b"), texts(model))
        assertEquals(listOf("ls" to start), shell.ran)
        assertFalse(model.state.value.running)
    }

    @Test
    fun aFailingCommandReportsItsExitCode() {
        val model = TerminalViewModel(FakeShell { flow { emit(ShellEvent.Exit(2)) } }, temp.newFolder("s"))
        model.submit("false")
        assertEquals("[exit 2]", texts(model).last())
    }

    @Test
    fun cdMovesTheFolderWithoutRunningTheShell() {
        val start = temp.newFolder("start")
        val sub = File(start, "sub").apply { mkdirs() }
        val shell = FakeShell { flow { emit(ShellEvent.Exit(0)) } }
        val model = TerminalViewModel(shell, start)

        model.submit("cd sub")
        model.submit("ls")

        assertEquals(sub.canonicalPath, shell.ran.single().second.canonicalPath)
        assertEquals(sub.canonicalPath, File(model.state.value.dir).canonicalPath)
    }

    @Test
    fun cdToAMissingFolderSaysSoAndStaysPut() {
        val start = temp.newFolder("start")
        val model = TerminalViewModel(FakeShell { flow { } }, start)

        model.submit("cd nope")

        assertEquals(start.path, model.state.value.dir)
        assertTrue(texts(model).last().contains("No such directory"))
    }

    @Test
    fun aRunningCommandBlocksTheNextLineUntilItIsStopped() {
        val gate = CompletableDeferred<Unit>()
        val shell = FakeShell { flow { gate.await(); emit(ShellEvent.Exit(0)) } }
        val model = TerminalViewModel(shell, temp.newFolder("s"))

        model.submit("sleep 100")
        assertTrue(model.state.value.running)
        model.submit("ls")
        assertEquals(1, shell.ran.size)

        model.stop()
        assertFalse(model.state.value.running)
        assertEquals("[stopped]", texts(model).last())
    }

    @Test
    fun colourCodesAreStrippedAndTheLogIsCapped() {
        val lines = List(TerminalViewModel.MaxLines + 10) { "\u001B[32mline $it\u001B[0m" }
        val model = TerminalViewModel(FakeShell { flow { emit(ShellEvent.Output(lines)) } }, temp.newFolder("s"))

        model.submit("yes")

        val log = texts(model)
        assertEquals(TerminalViewModel.MaxLines, log.size)
        assertEquals("line ${TerminalViewModel.MaxLines + 9}", log.last())
    }

    @Test
    fun clearEmptiesTheLogButKeepsTheFolder() {
        val start = temp.newFolder("s")
        val model = TerminalViewModel(FakeShell { flow { emit(ShellEvent.Exit(0)) } }, start)
        model.submit("ls")
        model.clear()
        assertTrue(model.state.value.lines.isEmpty())
        assertEquals(start.path, model.state.value.dir)
    }

    @Test
    fun theCommandsRunCanBeRecalledNewestFirst() {
        val model = TerminalViewModel(FakeShell { flow { emit(ShellEvent.Exit(0)) } }, temp.newFolder("s"))
        model.submit("ls")
        model.submit("cd ..")

        assertEquals("cd ..", model.olderCommand())
        assertEquals("ls", model.olderCommand())
        assertEquals("cd ..", model.newerCommand())
    }
}
