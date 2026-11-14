package com.sonson.zettaiexplorer.data.terminal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/** What a running command reports: batches of output lines (standard error merged in), then once its exit code. */
sealed interface ShellEvent {
    data class Output(val lines: List<String>) : ShellEvent
    data class Exit(val code: Int) : ShellEvent
}

/** Runs one command line in a folder. Cancelling the collector stops the command. */
interface Shell {
    fun run(line: String, dir: File): Flow<ShellEvent>
}

/** The Android shell (`/system/bin/sh -c`), with no terminal: no colours, no full-screen programs, no input once started. */
class AndroidShell(
    private val dispatcher: CoroutineDispatcher,
    private val environment: Map<String, String>,
) : Shell {
    override fun run(line: String, dir: File): Flow<ShellEvent> = channelFlow {
        val process = try {
            ProcessBuilder("/system/bin/sh", "-c", line)
                .directory(dir)
                .redirectErrorStream(true)
                .apply { environment().putAll(this@AndroidShell.environment) }
                .start()
        } catch (e: IOException) {
            send(ShellEvent.Output(listOf(e.message ?: "Cannot start the shell")))
            send(ShellEvent.Exit(StartFailed))
            return@channelFlow
        }
        // A command that reads its input would wait for ever: it gets the end of the input at once.
        runCatching { process.outputStream.close() }
        launch {
            try {
                val reader = process.inputStream.bufferedReader()
                val batch = ArrayList<String>()
                while (true) {
                    val text = reader.readLine() ?: break
                    batch += text
                    // Sent when nothing more is waiting, so a slow command shows its lines at once and a fast one is not sent line by line.
                    if (batch.size >= BatchSize || !reader.ready()) {
                        trySendBlocking(ShellEvent.Output(batch.toList()))
                        batch.clear()
                    }
                }
                if (batch.isNotEmpty()) trySendBlocking(ShellEvent.Output(batch.toList()))
                trySendBlocking(ShellEvent.Exit(process.waitFor()))
            } catch (_: IOException) {
                // The collector stopped the command: the pipe closed under the reader.
            } finally {
                close()
            }
        }
        awaitClose { process.destroyForcibly() }
    }.flowOn(dispatcher)

    companion object {
        const val StartFailed = 127
        private const val BatchSize = 200
    }
}
