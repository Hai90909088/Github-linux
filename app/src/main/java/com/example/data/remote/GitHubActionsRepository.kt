package com.example.data.remote

import com.example.data.model.ApiResult
import com.example.data.model.ConnectionConfig
import com.example.data.model.DispatchRequestDto
import com.example.data.model.WorkflowInfoDto
import com.example.data.model.WorkflowJobsResponseDto
import com.example.data.model.WorkflowRun
import com.example.data.model.WorkflowRunsResponseDto
import com.example.data.model.WorkflowStep
import com.example.data.model.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubActionsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun buildApiUrl(vararg segments: String, query: Map<String, String> = emptyMap()): HttpUrl {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host("api.github.com")
        segments.forEach { builder.addPathSegment(it) }
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build()
    }

    private fun Request.Builder.withGitHubHeaders(token: String): Request.Builder = this
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer ${token.trim()}")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "TailDesk-Android/1.0")

    suspend fun verifyConnection(config: ConnectionConfig): ApiResult<WorkflowInfoDto> =
        withContext(Dispatchers.IO) {
            val url = buildApiUrl(
                "repos",
                config.repoOwner.trim(),
                config.repoName.trim(),
                "actions",
                "workflows",
                config.workflowFile.trim()
            )
            val request = Request.Builder()
                .url(url)
                .withGitHubHeaders(config.githubToken)
                .get()
                .build()
            executeRequest(request) { body ->
                json.decodeFromString<WorkflowInfoDto>(body)
            }
        }

    suspend fun fetchWorkflowRuns(config: ConnectionConfig): ApiResult<List<WorkflowRun>> =
        withContext(Dispatchers.IO) {
            val url = buildApiUrl(
                "repos",
                config.repoOwner.trim(),
                config.repoName.trim(),
                "actions",
                "workflows",
                config.workflowFile.trim(),
                "runs",
                query = mapOf("per_page" to "20")
            )
            val request = Request.Builder()
                .url(url)
                .withGitHubHeaders(config.githubToken)
                .get()
                .build()
            executeRequest(request) { body ->
                val dto = json.decodeFromString<WorkflowRunsResponseDto>(body)
                dto.workflowRuns.map { it.toDomain() }
            }
        }

    suspend fun fetchRunSteps(config: ConnectionConfig, runId: Long): ApiResult<List<WorkflowStep>> =
        withContext(Dispatchers.IO) {
            val url = buildApiUrl(
                "repos",
                config.repoOwner.trim(),
                config.repoName.trim(),
                "actions",
                "runs",
                runId.toString(),
                "jobs"
            )
            val request = Request.Builder()
                .url(url)
                .withGitHubHeaders(config.githubToken)
                .get()
                .build()
            executeRequest(request) { body ->
                val dto = json.decodeFromString<WorkflowJobsResponseDto>(body)
                dto.jobs.flatMap { job -> job.steps.map { it.toDomain() } }
            }
        }

    suspend fun dispatchWorkflow(config: ConnectionConfig): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val url = buildApiUrl(
                "repos",
                config.repoOwner.trim(),
                config.repoName.trim(),
                "actions",
                "workflows",
                config.workflowFile.trim(),
                "dispatches"
            )
            val payload = json.encodeToString(DispatchRequestDto(ref = config.branch.trim()))
            val request = Request.Builder()
                .url(url)
                .withGitHubHeaders(config.githubToken)
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            executeRequest(request) { Unit }
        }

    suspend fun cancelRun(config: ConnectionConfig, runId: Long): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val url = buildApiUrl(
                "repos",
                config.repoOwner.trim(),
                config.repoName.trim(),
                "actions",
                "runs",
                runId.toString(),
                "cancel"
            )
            val request = Request.Builder()
                .url(url)
                .withGitHubHeaders(config.githubToken)
                .post(ByteArray(0).toRequestBody(null))
                .build()
            executeRequest(request) { Unit }
        }

    private inline fun <T> executeRequest(
        request: Request,
        parser: (String) -> T
    ): ApiResult<T> {
        return try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    ApiResult.Success(parser(body))
                } else {
                    ApiResult.Error(mapHttpError(response.code), response.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error("Không thể kết nối GitHub. Hãy kiểm tra kết nối mạng.")
        } catch (e: Exception) {
            ApiResult.Error("Lỗi xử lý dữ liệu từ GitHub Actions.")
        }
    }

    private fun mapHttpError(code: Int): String = when (code) {
        401 -> "GitHub Token không hợp lệ hoặc đã hết hạn (401)."
        403 -> "Token thiếu quyền Actions (Write) hoặc bị giới hạn tốc độ API (403)."
        404 -> "Không tìm thấy Repository hoặc tệp workflow đã cấu hình (404)."
        409 -> "Phiên chạy đã kết thúc hoặc đang trong trạng thái xung đột (409)."
        422 -> "Nhánh (branch) không hợp lệ hoặc workflow chưa bật workflow_dispatch (422)."
        else -> "GitHub API trả về lỗi mã $code."
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
