package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConfigRepository
import com.example.data.model.ApiResult
import com.example.data.model.ConnectionConfig
import com.example.data.model.RunConclusion
import com.example.data.model.RunStatus
import com.example.data.model.VmBootStage
import com.example.data.model.WorkflowRun
import com.example.data.model.WorkflowStep
import com.example.data.remote.GitHubActionsRepository
import com.example.notification.SessionAlertNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant

data class TailDeskUiState(
    val configLoaded: Boolean = false,
    val config: ConnectionConfig = ConnectionConfig(),
    val isRefreshing: Boolean = false,
    val isStartingVm: Boolean = false,
    val isStoppingVm: Boolean = false,
    val isVerifyingSettings: Boolean = false,
    val runs: List<WorkflowRun> = emptyList(),
    val activeRun: WorkflowRun? = null,
    val activeSteps: List<WorkflowStep> = emptyList(),
    val bootStage: VmBootStage = VmBootStage.OFFLINE,
    val remainingSeconds: Long = 0L,
    val progressFraction: Float = 0f,
    val isExpiringSoon: Boolean = false,
    val expandedRunId: Long? = null,
    val runStepsCache: Map<Long, List<WorkflowStep>> = emptyMap(),
    val loadingStepsRunId: Long? = null,
    val pendingStopRun: WorkflowRun? = null,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
)

class TailDeskViewModel(application: Application) : AndroidViewModel(application) {

    private val configRepository = ConfigRepository(application.applicationContext)
    private val actionsRepository = GitHubActionsRepository()
    private val notifier = SessionAlertNotifier(application.applicationContext)

    private val _uiState = MutableStateFlow(TailDeskUiState())
    val uiState: StateFlow<TailDeskUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var countdownJob: Job? = null
    private val notifiedRunIds = mutableSetOf<Long>()

    init {
        notifier.ensureChannel()
        observeConfig()
    }

    private fun observeConfig() {
        viewModelScope.launch {
            configRepository.configFlow.collect { config ->
                val wasConfigured = _uiState.value.config.isConfigured
                val changedEndpoint = _uiState.value.config.repoSlug != config.repoSlug ||
                    _uiState.value.config.workflowFile != config.workflowFile ||
                    _uiState.value.config.githubToken != config.githubToken

                _uiState.update { state ->
                    state.copy(
                        configLoaded = true,
                        config = config
                    )
                }

                if (config.isConfigured) {
                    if (!wasConfigured || changedEndpoint) {
                        refreshRuns(showLoading = true)
                        startPollingLoop()
                    } else {
                        recalculateCountdown()
                    }
                } else {
                    stopPollingAndCountdown()
                    _uiState.update {
                        it.copy(
                            runs = emptyList(),
                            activeRun = null,
                            activeSteps = emptyList(),
                            bootStage = VmBootStage.OFFLINE,
                            remainingSeconds = 0L,
                            progressFraction = 0f,
                            isExpiringSoon = false,
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                val intervalMs = when (_uiState.value.bootStage) {
                    VmBootStage.QUEUED,
                    VmBootStage.CONNECTING_VPN,
                    VmBootStage.STARTING_DESKTOP,
                    VmBootStage.CANCELLING -> 5_000L
                    VmBootStage.READY -> 15_000L
                    VmBootStage.OFFLINE -> 30_000L
                }
                delay(intervalMs)
                if (_uiState.value.config.isConfigured) {
                    refreshRuns(showLoading = false)
                }
            }
        }
    }

    private fun ensureCountdownRunning() {
        if (countdownJob?.isActive == true) return
        countdownJob = viewModelScope.launch {
            while (isActive) {
                recalculateCountdown()
                delay(1_000L)
            }
        }
    }

    private fun stopPollingAndCountdown() {
        pollingJob?.cancel()
        pollingJob = null
        countdownJob?.cancel()
        countdownJob = null
    }

    private fun recalculateCountdown() {
        val state = _uiState.value
        val active = state.activeRun
        if (active == null || !active.status.isActive) {
            if (state.remainingSeconds != 0L || state.isExpiringSoon) {
                _uiState.update {
                    it.copy(
                        remainingSeconds = 0L,
                        progressFraction = 0f,
                        isExpiringSoon = false
                    )
                }
            }
            return
        }

        val limitSeconds = state.config.sessionLimitMinutes.coerceIn(30, 360) * 60L
        val nowSec = Instant.now().epochSecond
        val elapsed = (nowSec - active.effectiveStartEpochSec).coerceAtLeast(0L)
        val remaining = (limitSeconds - elapsed).coerceAtLeast(0L)
        val fraction = if (limitSeconds > 0L) remaining.toFloat() / limitSeconds.toFloat() else 0f
        val expiringSoon = active.status == RunStatus.IN_PROGRESS &&
            remaining in 1L..ConnectionConfig.WARNING_THRESHOLD_SECONDS

        if (expiringSoon && state.config.expiryAlertEnabled && notifiedRunIds.add(active.id)) {
            val remainingMinutes = ((remaining + 59L) / 60L).toInt().coerceAtLeast(1)
            notifier.notifyExpiringSoon(active.runNumber, remainingMinutes)
        }

        _uiState.update {
            it.copy(
                remainingSeconds = remaining,
                progressFraction = fraction,
                isExpiringSoon = expiringSoon
            )
        }
    }

    fun refreshRuns(showLoading: Boolean = true) {
        val config = _uiState.value.config
        if (!config.isConfigured) return

        viewModelScope.launch {
            if (showLoading) {
                _uiState.update { it.copy(isRefreshing = true) }
            }
            when (val result = actionsRepository.fetchWorkflowRuns(config)) {
                is ApiResult.Success -> {
                    val runs = result.data
                    val active = runs.firstOrNull { it.status.isActive }
                    var activeSteps = _uiState.value.activeSteps

                    if (active != null) {
                        when (val stepsResult = actionsRepository.fetchRunSteps(config, active.id)) {
                            is ApiResult.Success -> activeSteps = stepsResult.data
                            is ApiResult.Error -> Unit
                        }
                    } else {
                        activeSteps = emptyList()
                    }

                    val stage = inferBootStage(
                        activeRun = active,
                        steps = activeSteps,
                        isStopping = _uiState.value.isStoppingVm
                    )

                    _uiState.update { state ->
                        val updatedCache = if (active != null && activeSteps.isNotEmpty()) {
                            state.runStepsCache + (active.id to activeSteps)
                        } else {
                            state.runStepsCache
                        }
                        state.copy(
                            isRefreshing = false,
                            isStoppingVm = if (active == null) false else state.isStoppingVm,
                            runs = runs,
                            activeRun = active,
                            activeSteps = activeSteps,
                            runStepsCache = updatedCache,
                            bootStage = stage,
                            errorMessage = null
                        )
                    }

                    if (active != null) {
                        recalculateCountdown()
                        ensureCountdownRunning()
                    } else {
                        countdownJob?.cancel()
                        countdownJob = null
                        recalculateCountdown()
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun inferBootStage(
        activeRun: WorkflowRun?,
        steps: List<WorkflowStep>,
        isStopping: Boolean
    ): VmBootStage {
        if (activeRun == null) return VmBootStage.OFFLINE
        if (isStopping) return VmBootStage.CANCELLING
        if (activeRun.status == RunStatus.QUEUED) return VmBootStage.QUEUED

        val keepAliveStep = steps.firstOrNull {
            it.name.contains("keep alive", ignoreCase = true) ||
                it.name.contains("san sang", ignoreCase = true)
        }
        val desktopStep = steps.firstOrNull {
            it.name.contains("desktop", ignoreCase = true) ||
                it.name.contains("ubuntu", ignoreCase = true)
        }
        val tailscaleStep = steps.firstOrNull {
            it.name.contains("tailscale", ignoreCase = true) ||
                it.name.contains("vpn", ignoreCase = true)
        }

        return when {
            keepAliveStep?.status == RunStatus.IN_PROGRESS -> VmBootStage.READY
            desktopStep?.status == RunStatus.COMPLETED &&
                desktopStep.conclusion == RunConclusion.SUCCESS -> VmBootStage.READY
            desktopStep?.status == RunStatus.IN_PROGRESS -> VmBootStage.STARTING_DESKTOP
            tailscaleStep?.status == RunStatus.IN_PROGRESS -> VmBootStage.CONNECTING_VPN
            tailscaleStep?.status == RunStatus.COMPLETED -> VmBootStage.STARTING_DESKTOP
            steps.isEmpty() -> VmBootStage.CONNECTING_VPN
            else -> VmBootStage.READY
        }
    }

    fun startDesktop() {
        val config = _uiState.value.config
        if (!config.isConfigured || _uiState.value.isStartingVm) return

        viewModelScope.launch {
            _uiState.update { it.copy(isStartingVm = true, errorMessage = null) }
            when (val result = actionsRepository.dispatchWorkflow(config)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isStartingVm = false,
                            bootStage = VmBootStage.QUEUED,
                            snackbarMessage = "Đã gửi lệnh khởi động Ubuntu Desktop!"
                        )
                    }
                    delay(2_200L)
                    refreshRuns(showLoading = false)
                    startPollingLoop()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isStartingVm = false,
                            snackbarMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun requestStopRun(run: WorkflowRun) {
        _uiState.update { it.copy(pendingStopRun = run) }
    }

    fun dismissStopDialog() {
        _uiState.update { it.copy(pendingStopRun = null) }
    }

    fun confirmStopRun() {
        val run = _uiState.value.pendingStopRun ?: return
        val config = _uiState.value.config
        _uiState.update {
            it.copy(
                pendingStopRun = null,
                isStoppingVm = true,
                bootStage = if (it.activeRun?.id == run.id) VmBootStage.CANCELLING else it.bootStage
            )
        }

        viewModelScope.launch {
            when (val result = actionsRepository.cancelRun(config, run.id)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(snackbarMessage = "Đã gửi lệnh dừng phiên #${run.runNumber}")
                    }
                    delay(1_800L)
                    refreshRuns(showLoading = false)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isStoppingVm = false,
                            snackbarMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun toggleRunStepsExpansion(runId: Long) {
        val currentExpanded = _uiState.value.expandedRunId
        if (currentExpanded == runId) {
            _uiState.update { it.copy(expandedRunId = null) }
            return
        }

        _uiState.update { it.copy(expandedRunId = runId) }
        val config = _uiState.value.config
        if (!config.isConfigured) return

        viewModelScope.launch {
            _uiState.update { it.copy(loadingStepsRunId = runId) }
            when (val result = actionsRepository.fetchRunSteps(config, runId)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            loadingStepsRunId = null,
                            runStepsCache = state.runStepsCache + (runId to result.data)
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            loadingStepsRunId = null,
                            snackbarMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveSettings(
        draft: ConnectionConfig,
        verifyFirst: Boolean,
        onSavedSuccess: () -> Unit = {}
    ) {
        val validationError = draft.validate()
        if (validationError != null) {
            _uiState.update { it.copy(snackbarMessage = validationError) }
            return
        }

        viewModelScope.launch {
            if (verifyFirst) {
                _uiState.update { it.copy(isVerifyingSettings = true) }
                when (val result = actionsRepository.verifyConnection(draft)) {
                    is ApiResult.Success -> {
                        configRepository.saveConfig(draft)
                        _uiState.update {
                            it.copy(
                                isVerifyingSettings = false,
                                snackbarMessage = "Kết nối GitHub hợp lệ (${result.data.name})! Đã lưu cấu hình."
                            )
                        }
                        onSavedSuccess()
                    }
                    is ApiResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isVerifyingSettings = false,
                                snackbarMessage = result.message
                            )
                        }
                    }
                }
            } else {
                configRepository.saveConfig(draft)
                _uiState.update {
                    it.copy(snackbarMessage = "Đã lưu cấu hình thành công.")
                }
                onSavedSuccess()
            }
        }
    }

    fun setExpiryAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            configRepository.updateExpiryAlert(enabled)
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        stopPollingAndCountdown()
        super.onCleared()
    }
}
