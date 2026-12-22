package com.example.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
data class WorkflowRunsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("workflow_runs") val workflowRuns: List<WorkflowRunDto> = emptyList()
)

@Serializable
data class WorkflowRunDto(
    val id: Long,
    @SerialName("run_number") val runNumber: Int = 0,
    val name: String? = null,
    @SerialName("display_title") val displayTitle: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("head_branch") val headBranch: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("run_started_at") val runStartedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null
)

@Serializable
data class WorkflowJobsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val jobs: List<WorkflowJobDto> = emptyList()
)

@Serializable
data class WorkflowJobDto(
    val id: Long,
    val name: String = "",
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val steps: List<WorkflowStepDto> = emptyList()
)

@Serializable
data class WorkflowStepDto(
    val name: String = "",
    val status: String? = null,
    val conclusion: String? = null,
    val number: Int = 0,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null
)

@Serializable
data class WorkflowInfoDto(
    val id: Long = 0,
    val name: String = "",
    val path: String = "",
    val state: String = ""
)

@Serializable
data class DispatchRequestDto(
    val ref: String
)

enum class RunStatus {
    QUEUED,
    IN_PROGRESS,
    COMPLETED,
    UNKNOWN;

    val isActive: Boolean
        get() = this == QUEUED || this == IN_PROGRESS

    companion object {
        fun fromApi(value: String?): RunStatus = when (value?.lowercase()) {
            "queued", "waiting", "requested", "pending" -> QUEUED
            "in_progress" -> IN_PROGRESS
            "completed" -> COMPLETED
            else -> UNKNOWN
        }
    }
}

enum class RunConclusion {
    SUCCESS,
    FAILURE,
    CANCELLED,
    TIMED_OUT,
    NONE;

    companion object {
        fun fromApi(value: String?): RunConclusion = when (value?.lowercase()) {
            "success" -> SUCCESS
            "failure", "startup_failure" -> FAILURE
            "cancelled", "skipped" -> CANCELLED
            "timed_out" -> TIMED_OUT
            else -> NONE
        }
    }
}

enum class VmBootStage {
    OFFLINE,
    QUEUED,
    CONNECTING_VPN,
    STARTING_DESKTOP,
    READY,
    CANCELLING
}

data class WorkflowStep(
    val number: Int,
    val name: String,
    val status: RunStatus,
    val conclusion: RunConclusion
)

data class WorkflowRun(
    val id: Long,
    val runNumber: Int,
    val title: String,
    val branch: String,
    val status: RunStatus,
    val conclusion: RunConclusion,
    val createdAtEpochSec: Long,
    val startedAtEpochSec: Long?,
    val updatedAtEpochSec: Long,
    val htmlUrl: String
) {
    val effectiveStartEpochSec: Long
        get() = startedAtEpochSec ?: createdAtEpochSec
}

fun WorkflowRunDto.toDomain(): WorkflowRun {
    fun parseEpoch(iso: String?): Long? = iso?.let {
        runCatching { Instant.parse(it).epochSecond }.getOrNull()
    }
    val created = parseEpoch(createdAt) ?: Instant.now().epochSecond
    val started = parseEpoch(runStartedAt)
    val updated = parseEpoch(updatedAt) ?: created
    return WorkflowRun(
        id = id,
        runNumber = runNumber,
        title = displayTitle?.takeIf { it.isNotBlank() } ?: name ?: "Ubuntu GUI via Tailscale",
        branch = headBranch ?: "main",
        status = RunStatus.fromApi(status),
        conclusion = RunConclusion.fromApi(conclusion),
        createdAtEpochSec = created,
        startedAtEpochSec = started,
        updatedAtEpochSec = updated,
        htmlUrl = htmlUrl.orEmpty()
    )
}

fun WorkflowStepDto.toDomain(): WorkflowStep = WorkflowStep(
    number = number,
    name = name,
    status = RunStatus.fromApi(status),
    conclusion = RunConclusion.fromApi(conclusion)
)

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>
}
