package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TrashPolicyTest {
    @Test
    fun cutoffIsRetentionDaysBeforeNow() {
        val now = 100L * 24 * 60 * 60 * 1000
        assertEquals(70L * 24 * 60 * 60 * 1000, trashCutoff(now))
        assertEquals(now - 24L * 60 * 60 * 1000, trashCutoff(now, retentionDays = 1))
    }
}
