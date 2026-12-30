package tachiyomi.domain.release.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

@Inject
class GetApplicationRelease(
    private val service: ReleaseService,
) {
    suspend fun await(arguments: Arguments): Result {
        val release = service.latest(arguments) ?: return Result.NoNewUpdate

        // Custom builds are compared by GitHub Actions run ID, with commit SHA as a fallback.
        val isNewVersion = if (arguments.repository == CUSTOM_BUILD_REPOSITORY) {
            // TEMPORARY: allow the About screen's forced check to exercise the in-app APK download/install flow.
            // Remove this override after the user completes the updater test.
            if (arguments.forceCheck) {
                true
            } else {
                val latestBuildId = release.buildId.toLongOrNull()
                val installedBuildId = arguments.buildRunId.toLongOrNull()
                if (latestBuildId != null && installedBuildId != null) {
                    latestBuildId > installedBuildId
                } else {
                    release.commitSha.isNotBlank() &&
                        (
                            arguments.commitSha.isBlank() ||
                                !release.commitSha.startsWith(arguments.commitSha, ignoreCase = true)
                            )
                        )
                }
            }
        } else {
            isNewVersion(
                arguments.isNightly,
                arguments.commitCount,
                arguments.versionName,
                release.version,
            )
        }
        return when {
            isNewVersion -> Result.NewUpdate(release)
            else -> Result.NoNewUpdate
        }
    }

    private fun isNewVersion(
        isNightly: Boolean,
        commitCount: Int,
        versionName: String,
        versionTag: String,
    ): Boolean {
        // Removes prefixes like "r" or "v"
        val newVersion = versionTag.replace("[^\\d.]".toRegex(), "")
        return if (isNightly) {
            // Nightly builds: based on releases in "mihonapp/mihon-preview" repo
            // tagged as something like "r1234"
            newVersion.toInt() > commitCount
        } else {
            // Release builds: based on releases in "mihonapp/mihon" repo
            // tagged as something like "v0.1.2"
            val oldVersion = versionName.replace("[^\\d.]".toRegex(), "")

            val newSemVer = newVersion.split(".").map { it.toInt() }
            val oldSemVer = oldVersion.split(".").map { it.toInt() }

            oldSemVer.forEachIndexed { index, i ->
                if (newSemVer[index] > i) {
                    return true
                }
            }

            false
        }
    }

    data class Arguments(
        val isFoss: Boolean,
        val isNightly: Boolean,
        val commitCount: Int,
        val versionName: String,
        val repository: String,
        val forceCheck: Boolean = false,
        val commitSha: String = "",
        val buildRunId: String = "",
    )

    companion object {
        const val CUSTOM_BUILD_REPOSITORY = "InLem/mihon"
    }

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
    }
}
