package tachiyomi.data.release

import android.os.Build
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.release.interactor.GetApplicationRelease
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService
import java.io.IOException

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ReleaseServiceImpl(
    private val networkService: NetworkHelper,
    private val json: Json,
) : ReleaseService {

    override suspend fun latest(arguments: GetApplicationRelease.Arguments): Release? {
        if (arguments.repository == GetApplicationRelease.CUSTOM_BUILD_REPOSITORY) {
            return latestCustomBuild()
        }

        val release = withContext(Dispatchers.IO) {
            with(json) {
                networkService.client
                    .newCall(GET("https://api.github.com/repos/${arguments.repository}/releases/latest"))
                    .awaitSuccess()
                    .parseAs<GithubRelease>()
            }
        }

        val downloadLink = getDownloadLink(release = release, isFoss = arguments.isFoss) ?: return null

        return Release(
            version = release.version,
            info = release.info.substringBeforeLast("<!-->").replace(gitHubUsernameMentionRegex) { mention ->
                "[${mention.value}](https://github.com/${mention.value.substring(1)})"
            },
            releaseLink = release.releaseLink,
            downloadLink = downloadLink,
        )
    }

    private suspend fun latestCustomBuild(): Release? = withContext(Dispatchers.IO) {
        val workflowRuns = with(json) {
            networkService.client
                .newCall(
                    GET(
                        "https://api.github.com/repos/${GetApplicationRelease.CUSTOM_BUILD_REPOSITORY}" +
                            "/actions/runs?branch=feature%2Fgif-memory-optimization&per_page=50",
                    ),
                )
                .awaitSuccess()
                .parseAs<GithubWorkflowRuns>()
        }

        val latestRun = workflowRuns.workflowRuns.firstOrNull { run ->
            run.path == BUILD_WORKFLOW_PATH &&
                run.headBranch == CUSTOM_BUILD_BRANCH &&
                run.event == "push" &&
                run.headRepository?.fullName == GetApplicationRelease.CUSTOM_BUILD_REPOSITORY &&
                run.status == "completed" &&
                run.conclusion == "success"
        } ?: throw IOException("No successful Mihon modified build was found.")

        val artifacts = with(json) {
            networkService.client
                .newCall(
                    GET(
                        "https://api.github.com/repos/${GetApplicationRelease.CUSTOM_BUILD_REPOSITORY}" +
                            "/actions/runs/${latestRun.id}/artifacts?per_page=100",
                    ),
                )
                .awaitSuccess()
                .parseAs<GithubWorkflowArtifacts>()
        }

        val artifact = artifacts.artifacts.firstOrNull { item ->
            item.name == "arm64-v8a-${latestRun.headSha}" && !item.expired
        } ?: throw IOException("The latest successful build APK is missing or has expired.")

        Release(
            version = "Actions #${latestRun.id}",
            info = "Modified Mihon build\nCommit: ${latestRun.headSha.take(7)}\nWorkflow run: #${latestRun.runNumber}",
            releaseLink = latestRun.htmlUrl,
            downloadLink = artifact.archiveDownloadUrl,
            buildId = latestRun.id.toString(),
            commitSha = latestRun.headSha,
        )
    }

    private fun getDownloadLink(release: GithubRelease, isFoss: Boolean): String? {
        val map = release.assets.associate { asset ->
            BUILD_TYPES.find { "-$it" in asset.name } to asset.downloadLink
        }

        return if (!isFoss) {
            map[Build.SUPPORTED_ABIS[0]] ?: map[null]
        } else {
            map[FOSS]
        }
    }

    @Serializable
    private data class GithubWorkflowRuns(
        @SerialName("workflow_runs")
        val workflowRuns: List<GithubWorkflowRun>,
    )

    @Serializable
    private data class GithubWorkflowRun(
        val id: Long,
        @SerialName("run_number")
        val runNumber: Int,
        val path: String,
        @SerialName("head_branch")
        val headBranch: String,
        @SerialName("head_sha")
        val headSha: String,
        val status: String,
        val conclusion: String?,
        val event: String,
        @SerialName("html_url")
        val htmlUrl: String,
        @SerialName("head_repository")
        val headRepository: GithubRepository?,
    )

    @Serializable
    private data class GithubRepository(
        @SerialName("full_name")
        val fullName: String,
    )

    @Serializable
    private data class GithubWorkflowArtifacts(
        val artifacts: List<GithubWorkflowArtifact>,
    )

    @Serializable
    private data class GithubWorkflowArtifact(
        val name: String,
        val expired: Boolean,
        @SerialName("archive_download_url")
        val archiveDownloadUrl: String,
    )

    companion object {
        private const val FOSS = "foss"
        private const val BUILD_WORKFLOW_PATH = ".github/workflows/build.yml"
        private const val CUSTOM_BUILD_BRANCH = "feature/gif-memory-optimization"
        private val BUILD_TYPES = listOf(FOSS, "arm64-v8a", "armeabi-v7a", "x86_64", "x86")

        /**
         * Regular expression that matches a mention to a valid GitHub username, like it's
         * done in GitHub Flavored Markdown. It follows these constraints:
         *
         * - Alphanumeric with single hyphens (no consecutive hyphens)
         * - Cannot begin or end with a hyphen
         * - Max length of 39 characters
         *
         * Reference: https://stackoverflow.com/a/30281147
         */
        private val gitHubUsernameMentionRegex = """\B@([a-z0-9](?:-(?=[a-z0-9])|[a-z0-9]){0,38}(?<=[a-z0-9]))"""
            .toRegex(RegexOption.IGNORE_CASE)
    }
}
