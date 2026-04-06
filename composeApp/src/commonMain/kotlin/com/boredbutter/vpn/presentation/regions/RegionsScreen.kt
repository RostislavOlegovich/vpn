package com.boredbutter.vpn.presentation.regions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boredbutter.vpn.domain.VpnRegion
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RegionsScreen() {
    val viewModel = koinViewModel<RegionsViewModel>()
    val state by viewModel.state.collectAsState()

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
                            text = "Region catalog",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Pick the region you want to target before provisioning. The current selection also appears in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Selected region: ${state.selectedRegionId.ifBlank { "Not selected" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = viewModel::refresh) {
                            Text("Refresh regions")
                        }
                    }
                }
            }

            if (state.isLoading) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            state.errorMessage?.let { error ->
                item {
                    Card {
                        Text(
                            text = error,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (state.regions.isEmpty() && !state.isLoading && state.errorMessage == null) {
                item {
                    Card {
                        Text(
                            text = "No regions reported yet. Register at least one VPN node on the backend first.",
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            items(state.regions, key = { it.id }) { region ->
                RegionItem(
                    region = region,
                    selectedRegionId = state.selectedRegionId,
                    onSelect = viewModel::selectRegion,
                )
            }
        }
    }
}

@Composable
private fun RegionItem(
    region: VpnRegion,
    selectedRegionId: String,
    onSelect: (String) -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = region.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Region id: ${region.id}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Nodes: ${region.nodeCount}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Available: ${if (region.available) "Yes" else "No"}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { onSelect(region.id) },
            ) {
                Text(
                    if (selectedRegionId == region.id) {
                        "Selected"
                    } else {
                        "Use this region"
                    }
                )
            }
        }
    }
}
