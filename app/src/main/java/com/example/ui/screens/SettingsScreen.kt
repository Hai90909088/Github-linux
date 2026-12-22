package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ConnectionConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.TailDeskUiState

@Composable
fun SettingsScreen(
    uiState: TailDeskUiState,
    onSaveConfig: (ConnectionConfig, Boolean) -> Unit,
    onExpiryAlertToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var owner by rememberSaveable { mutableStateOf(uiState.config.repoOwner) }
    var repo by rememberSaveable { mutableStateOf(uiState.config.repoName) }
    var workflowFile by rememberSaveable { mutableStateOf(uiState.config.workflowFile) }
    var branch by rememberSaveable { mutableStateOf(uiState.config.branch) }
    var token by rememberSaveable { mutableStateOf(uiState.config.githubToken) }
    var tailscaleUrl by rememberSaveable { mutableStateOf(uiState.config.tailscaleUrl) }
    var limitMinutesText by rememberSaveable {
        mutableStateOf(uiState.config.sessionLimitMinutes.toString())
    }
    var alertEnabled by rememberSaveable { mutableStateOf(uiState.config.expiryAlertEnabled) }
    var showToken by rememberSaveable { mutableStateOf(false) }
    var initializedFromStore by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.configLoaded) {
        if (uiState.configLoaded && !initializedFromStore) {
            owner = uiState.config.repoOwner
            repo = uiState.config.repoName
            workflowFile = uiState.config.workflowFile
            branch = uiState.config.branch
            token = uiState.config.githubToken
            tailscaleUrl = uiState.config.tailscaleUrl
            limitMinutesText = uiState.config.sessionLimitMinutes.toString()
            alertEnabled = uiState.config.expiryAlertEnabled
            initializedFromStore = true
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        alertEnabled = granted
        onExpiryAlertToggled(granted)
    }

    fun buildDraft(): ConnectionConfig {
        val parsedMinutes = limitMinutesText.trim().toIntOrNull()
            ?: ConnectionConfig.DEFAULT_SESSION_LIMIT_MINUTES
        return ConnectionConfig(
            repoOwner = owner.trim(),
            repoName = repo.trim(),
            workflowFile = workflowFile.trim(),
            branch = branch.trim(),
            tailscaleUrl = tailscaleUrl.trim(),
            sessionLimitMinutes = parsedMinutes,
            expiryAlertEnabled = alertEnabled,
            githubToken = token.trim()
        )
    }

    val scrollState = rememberScrollState()
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_github_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = owner,
                        onValueChange = { owner = it },
                        label = { Text(stringResource(R.string.settings_owner_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_owner_input")
                    )

                    OutlinedTextField(
                        value = repo,
                        onValueChange = { repo = it },
                        label = { Text(stringResource(R.string.settings_repo_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_repo_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = workflowFile,
                            onValueChange = { workflowFile = it },
                            label = { Text(stringResource(R.string.settings_workflow_label)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("settings_workflow_input")
                        )

                        OutlinedTextField(
                            value = branch,
                            onValueChange = { branch = it },
                            label = { Text(stringResource(R.string.settings_branch_label)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            modifier = Modifier
                                .weight(0.8f)
                                .testTag("settings_branch_input")
                        )
                    }

                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text(stringResource(R.string.settings_token_label)) },
                        supportingText = {
                            Text(stringResource(R.string.settings_token_helper))
                        },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showToken = !showToken },
                                modifier = Modifier.testTag("settings_toggle_token_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showToken) Icons.Filled.VisibilityOff
                                    else Icons.Filled.Visibility,
                                    contentDescription = stringResource(
                                        if (showToken) R.string.settings_hide_token
                                        else R.string.settings_show_token
                                    )
                                )
                            }
                        },
                        visualTransformation = if (showToken) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_token_input")
                    )
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_tailscale_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    OutlinedTextField(
                        value = tailscaleUrl,
                        onValueChange = { tailscaleUrl = it },
                        label = { Text(stringResource(R.string.settings_url_label)) },
                        supportingText = {
                            Text(stringResource(R.string.settings_url_helper))
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_url_input")
                    )

                    OutlinedTextField(
                        value = limitMinutesText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 3) {
                                limitMinutesText = input
                            }
                        },
                        label = { Text(stringResource(R.string.settings_limit_label)) },
                        supportingText = {
                            Text(stringResource(R.string.settings_limit_helper))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_limit_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_alert_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.settings_alert_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = alertEnabled,
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                } else {
                                    alertEnabled = checked
                                    onExpiryAlertToggled(checked)
                                }
                            },
                            modifier = Modifier.testTag("settings_alert_switch")
                        )
                    }
                }
            }

            Button(
                onClick = { onSaveConfig(buildDraft(), true) },
                enabled = !uiState.isVerifyingSettings,
                contentPadding = PaddingValues(vertical = 15.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_verify_save_button")
            ) {
                if (uiState.isVerifyingSettings) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (uiState.isVerifyingSettings) R.string.settings_verifying
                        else R.string.settings_verify_save
                    )
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onSaveConfig(buildDraft(), false) },
                    enabled = !uiState.isVerifyingSettings,
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_save_only_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_save_only))
                }

                TextButton(
                    onClick = {
                        workflowFile = ConnectionConfig.DEFAULT_WORKFLOW_FILE
                        branch = ConnectionConfig.DEFAULT_BRANCH
                        tailscaleUrl = ConnectionConfig.DEFAULT_TAILSCALE_URL
                        limitMinutesText = ConnectionConfig.DEFAULT_SESSION_LIMIT_MINUTES.toString()
                    },
                    modifier = Modifier.testTag("settings_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.settings_reset_defaults))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
