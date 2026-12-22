package com.example.data.model

import android.net.Uri

data class ConnectionConfig(
    val repoOwner: String = "",
    val repoName: String = "",
    val workflowFile: String = DEFAULT_WORKFLOW_FILE,
    val branch: String = DEFAULT_BRANCH,
    val tailscaleUrl: String = DEFAULT_TAILSCALE_URL,
    val sessionLimitMinutes: Int = DEFAULT_SESSION_LIMIT_MINUTES,
    val expiryAlertEnabled: Boolean = true,
    val githubToken: String = ""
) {
    val isConfigured: Boolean
        get() = repoOwner.isNotBlank() &&
            repoName.isNotBlank() &&
            workflowFile.isNotBlank() &&
            branch.isNotBlank() &&
            githubToken.isNotBlank() &&
            isValidTailscaleUrl(tailscaleUrl)

    val repoSlug: String
        get() = if (repoOwner.isNotBlank() && repoName.isNotBlank()) {
            "${repoOwner.trim()}/${repoName.trim()}"
        } else {
            ""
        }

    val configuredHost: String?
        get() = runCatching { Uri.parse(tailscaleUrl.trim()).host?.lowercase() }.getOrNull()

    fun validate(): String? {
        val ownerTrim = repoOwner.trim()
        val repoTrim = repoName.trim()
        val workflowTrim = workflowFile.trim()
        val branchTrim = branch.trim()
        val urlTrim = tailscaleUrl.trim()

        if (ownerTrim.isEmpty() || !SAFE_GITHUB_SEGMENT.matches(ownerTrim)) {
            return "Tên GitHub Owner không hợp lệ."
        }
        if (repoTrim.isEmpty() || !SAFE_GITHUB_SEGMENT.matches(repoTrim)) {
            return "Tên Repository không hợp lệ."
        }
        if (workflowTrim.isEmpty() || !SAFE_WORKFLOW_FILE.matches(workflowTrim)) {
            return "Tên tệp workflow không hợp lệ (ví dụ: desktop.yml)."
        }
        if (branchTrim.isEmpty() || branchTrim.contains(" ")) {
            return "Tên nhánh (branch) không hợp lệ."
        }
        if (githubToken.isBlank()) {
            return "Vui lòng nhập GitHub Personal Access Token."
        }
        if (!isValidTailscaleUrl(urlTrim)) {
            return "Địa chỉ Tailscale phải bắt đầu bằng https:// hoặc http:// và có tên máy chủ hợp lệ."
        }
        if (sessionLimitMinutes !in 30..360) {
            return "Thời lượng phiên phải nằm trong khoảng 30 đến 360 phút."
        }
        return null
    }

    companion object {
        const val DEFAULT_WORKFLOW_FILE = "desktop.yml"
        const val DEFAULT_BRANCH = "main"
        const val DEFAULT_TAILSCALE_URL = "https://github-ubuntu:3001"
        const val DEFAULT_SESSION_LIMIT_MINUTES = 350 // Matches sleep 21000 in desktop.yml
        const val WARNING_THRESHOLD_SECONDS = 15 * 60L

        private val SAFE_GITHUB_SEGMENT = Regex("^[A-Za-z0-9._-]+$")
        private val SAFE_WORKFLOW_FILE = Regex("^[A-Za-z0-9._-]+\\.(yml|yaml)$", RegexOption.IGNORE_CASE)

        fun isValidTailscaleUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
            val scheme = parsed.scheme?.lowercase()
            val host = parsed.host
            return (scheme == "https" || scheme == "http") && !host.isNullOrBlank()
        }
    }
}
