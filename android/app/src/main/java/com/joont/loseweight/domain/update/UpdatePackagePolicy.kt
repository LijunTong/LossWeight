package com.joont.loseweight.domain.update

object UpdatePackagePolicy {
    fun shouldKeepPackage(downloadedVersion: String?, currentVersion: String): Boolean =
        !downloadedVersion.isNullOrBlank() && VersionComparator.isNewer(downloadedVersion, currentVersion)
}
