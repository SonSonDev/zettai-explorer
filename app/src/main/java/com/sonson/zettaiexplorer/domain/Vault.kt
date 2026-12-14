package com.sonson.zettaiexplorer.domain

import java.io.File

/** What to move where inside the vault: [moves] can go, [intoItself] says a folder was asked to go into itself. */
data class VaultMoves(val moves: Map<String, File>, val intoItself: Boolean)

/** Moving [paths] into [folder]: what is already there is left alone, and a folder never goes into itself. */
fun movesInto(paths: Collection<String>, folder: File): VaultMoves {
    val (itself, others) = paths.partition { folder.toPath().startsWith(File(it).toPath()) }
    return VaultMoves(others.filter { File(it).parentFile != folder }.associateWith { folder }, itself.isNotEmpty())
}
