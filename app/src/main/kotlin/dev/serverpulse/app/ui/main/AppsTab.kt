package dev.serverpulse.app.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.serverpulse.app.data.ServerApp
import dev.serverpulse.app.ui.theme.AccentCyan
import dev.serverpulse.app.ui.theme.BorderSubtle
import dev.serverpulse.app.ui.theme.StatusAmber
import dev.serverpulse.app.ui.theme.StatusGreen
import dev.serverpulse.app.ui.theme.StatusRed
import dev.serverpulse.app.ui.theme.StatusSlate
import dev.serverpulse.app.ui.theme.SurfaceCard
import dev.serverpulse.app.ui.theme.TextPrimary
import dev.serverpulse.app.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsTab(
    state: MainUiState,
    onRefresh: () -> Unit,
    onStart: (ServerApp) -> Unit,
    onConfirmAction: (ServerApp, String) -> Unit,
    onRequestUninstall: (ServerApp) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Running, 2=Services, 3=Packages

    val filtered = remember(state.apps, query, filter) {
        val q = query.trim().lowercase(Locale.US)
        state.apps.filter { a ->
            if (a.isSystem) return@filter false
            val matchesQuery = q.isEmpty() ||
                a.displayName.lowercase(Locale.US).contains(q) ||
                a.name.lowercase(Locale.US).contains(q) ||
                a.description.lowercase(Locale.US).contains(q)
            val matchesFilter = when (filter) {
                1 -> a.state.equals("active", true)
                2 -> a.type == "service"
                3 -> a.type == "apt" || a.type == "snap"
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search apps & services…", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Running", "Services", "Packages").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = filter == idx,
                            onClick = { filter = idx },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }
            if (!state.appsAllowUninstall) {
                item {
                    Text(
                        "Uninstall is disabled by default on the server. Set \"allow_app_uninstall\": true in config.json to enable.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    AppCardSurface {
                        Text(
                            if (state.apps.isEmpty()) "No apps or services reported yet." else "No items match your filter.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                item {
                    Text(
                        "${filtered.size} ITEM(S)",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(filtered, key = { it.id }) { app ->
                    ServerAppCard(
                        app = app,
                        isActionRunning = state.isActionRunning,
                        onStart = { onStart(app) },
                        onStop = { onConfirmAction(app, "stop") },
                        onRestart = { onConfirmAction(app, "restart") },
                        onUninstall = { onRequestUninstall(app) }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ServerAppCard(
    app: ServerApp,
    isActionRunning: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onUninstall: () -> Unit
) {
    val isRunning = app.state.equals("active", ignoreCase = true)
    val isFailed = app.state.equals("failed", ignoreCase = true)

    AppCardSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        app.displayName,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    MiniBadge(app.type.uppercase(Locale.US), AccentCyan)
                    if (app.isSystem) {
                        MiniBadge("SYSTEM", StatusAmber)
                    }
                }
                if (app.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        app.description,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (app.subState.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        app.subState,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            val stateLabel = when {
                isRunning -> "RUNNING"
                isFailed -> "FAILED"
                app.state.equals("installed", true) -> "INSTALLED"
                else -> app.state.uppercase(Locale.US)
            }
            val stateColor = when {
                isRunning -> StatusGreen
                isFailed -> StatusRed
                app.state.equals("installed", true) -> AccentCyan
                else -> StatusSlate
            }
            MiniBadge(stateLabel, stateColor)
        }

        if (app.canStartStop || app.canUninstall) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (app.canStartStop) {
                    if (app.type == "service") {
                        if (isRunning) {
                            OutlinedButton(
                                onClick = onRestart,
                                enabled = !isActionRunning,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Text("Restart", color = AccentCyan, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onStop,
                                enabled = !isActionRunning,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f))
                            ) {
                                Text("Stop", color = StatusRed, fontSize = 12.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onStart,
                                enabled = !isActionRunning,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.5f))
                            ) {
                                Text("Start", color = StatusGreen, fontSize = 12.sp)
                            }
                        }
                    } else if (app.type == "snap") {
                        OutlinedButton(
                            onClick = onStart,
                            enabled = !isActionRunning,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.5f))
                        ) {
                            Text("Start", color = StatusGreen, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onStop,
                            enabled = !isActionRunning,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f))
                        ) {
                            Text("Stop", color = StatusRed, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (app.canUninstall) {
                    TextButton(
                        onClick = onUninstall,
                        enabled = !isActionRunning
                    ) {
                        Text(
                            if (app.type == "service") "Disable" else "Uninstall",
                            color = StatusRed,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppCardSurface(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    FilterChip(
        selected = false,
        onClick = {},
        enabled = false,
        label = { Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color) },
        colors = FilterChipDefaults.filterChipColors(
            disabledContainerColor = color.copy(alpha = 0.14f),
            disabledLabelColor = color
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = false,
            selected = false,
            disabledBorderColor = color.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(50)
    )
}
