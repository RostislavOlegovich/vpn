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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen() {
    val viewModel = koinViewModel<SettingsViewModel>()
    val state by viewModel.state.collectAsState()
    val settings = state.settings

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
                            text = "All client configuration now lives here. Changes are stored locally and reused after relaunch, then picked up by the next refresh, register, or provision action.",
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
                            value = settings?.baseUrl.orEmpty(),
                            onValueChange = viewModel::updateBaseUrl,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Control plane URL") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = settings?.userId.orEmpty(),
                            onValueChange = viewModel::updateUserId,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("User id") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = settings?.deviceName.orEmpty(),
                            onValueChange = viewModel::updateDeviceName,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Device name") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = settings?.preferredRegionId.orEmpty(),
                            onValueChange = viewModel::updatePreferredRegion,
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
