package com.joont.loseweight.domain.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun `higher patch version is newer`() {
        assertTrue(VersionComparator.isNewer("v0.1.1", "0.1.0"))
    }

    @Test
    fun `same version is not newer`() {
        assertFalse(VersionComparator.isNewer("0.1.0", "v0.1.0"))
    }

    @Test
    fun `lower version is not newer`() {
        assertFalse(VersionComparator.isNewer("v0.0.9", "0.1.0"))
    }

    @Test
    fun `missing segment counts as zero`() {
        assertTrue(VersionComparator.isNewer("0.2", "0.1.9"))
        assertFalse(VersionComparator.isNewer("0.1", "v0.1.0"))
    }

    @Test
    fun `prerelease and build metadata are ignored`() {
        assertTrue(VersionComparator.isNewer("v0.2.0-beta+1", "0.1.0"))
        assertFalse(VersionComparator.isNewer("v0.1.0-beta", "0.1.0"))
    }

    @Test
    fun `unparsable version is never newer`() {
        assertFalse(VersionComparator.isNewer("latest", "0.1.0"))
        assertFalse(VersionComparator.isNewer("v0.2.0", "unknown"))
    }
}
