package com.boredbutter.vpn.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel

private const val CURRENT_VPS_BASE_URL = "http://204.168.239.162:8080"
private const val CURRENT_VPS_REGION = "helsinki"

@Composable
fun SettingsScreen() {
    val viewModel = koinViewModel<SettingsViewModel>()
    val state by viewModel.state.collectAsState()
    val settings = state.settings
    val draft = state.draft
    var baseUrl by remember { mutableStateOf(draft.baseUrl) }
    var userId by remember { mutableStateOf(draft.userId) }
    var deviceName by remember { mutableStateOf(draft.deviceName) }
    var preferredRegionId by remember { mutableStateOf(draft.preferredRegionId) }

    LaunchedEffect(draft) {
        baseUrl = draft.baseUrl
        userId = draft.userId
        deviceName = draft.deviceName
        preferredRegionId = draft.preferredRegionId
    }

    val editedDraft = SettingsDraft(
        baseUrl = baseUrl,
        userId = userId,
        deviceName = deviceName,
        preferredRegionId = preferredRegionId,
    )
    val hasUnsavedChanges = editedDraft != draft

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "App settings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Edit values here first. Nothing is auto-saved while typing. Save changes only when you want Refresh, Register, Provision, or Connect to use the new values.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        state.message?.let { message ->
                            Text(
                                text = message,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            item {
                Card {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Control plane URL") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("User id") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = deviceName,
                            onValueChange = { deviceName = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Device name") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = preferredRegionId,
                            onValueChange = { preferredRegionId = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Preferred region") },
                            singleLine = true,
                        )
                        Text(
                            text = "WireGuard public key",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = state.clientPublicKey.ifBlank { "Generating keypair..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Platform: ${settings?.platformLabel.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Platform type: ${settings?.devicePlatform ?: "-"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { viewModel.saveChanges(editedDraft) },
                            enabled = hasUnsavedChanges,
                        ) {
                            Text("Save changes")
                        }
                        Button(
                            onClick = {
                                baseUrl = CURRENT_VPS_BASE_URL
                                preferredRegionId = CURRENT_VPS_REGION
                            },
                        ) {
                            Text("Fill current VPS")
                        }
                        Button(onClick = viewModel::restoreDefaults) {
                            Text("Restore defaults")
                        }
                        Button(onClick = viewModel::regenerateKeyPair) {
                            Text("Regenerate keypair")
                        }
                    }
                }
            }
        }
    }
}
