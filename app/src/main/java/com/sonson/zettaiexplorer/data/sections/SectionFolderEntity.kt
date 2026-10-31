package com.sonson.zettaiexplorer.data.sections

import androidx.room3.Entity

/**
 * A folder one section (a `FolderSection`'s name) reads from ([included]) or leaves out. A path is in one list of a section at a
 * time: choosing it again in the other list replaces the row.
 */
@Entity(tableName = "section_folder", primaryKeys = ["section", "path"])
data class SectionFolderEntity(val section: String, val path: String, val included: Boolean)
