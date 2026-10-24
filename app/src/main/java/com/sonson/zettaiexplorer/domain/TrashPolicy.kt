package com.sonson.zettaiexplorer.domain

/** Trashed items are deleted for good after this many days (see docs/DECISIONS.md). Not configurable yet. */
const val TrashRetentionDays = 30

private const val MillisPerDay = 24L * 60 * 60 * 1000

/** Items trashed before the returned instant are expired. */
fun trashCutoff(nowMillis: Long, retentionDays: Int = TrashRetentionDays): Long =
    nowMillis - retentionDays * MillisPerDay
