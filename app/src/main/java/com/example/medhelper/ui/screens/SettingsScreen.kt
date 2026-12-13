package com.example.medhelper.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.util.NotificationHelper
import com.example.medhelper.viewmodels.AuthViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    authViewModel: AuthViewModel = hiltViewModel(),
    medicationViewModel: MedicationViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val darkPref by authViewModel.isDarkTheme.collectAsState()
    val reducedMotion by authViewModel.reducedMotion.collectAsState()
    val remindersEnabled by medicationViewModel.remindersEnabled.collectAsState()
    val lowStockThreshold by medicationViewModel.lowStockThreshold.collectAsState()
    val defaultRefillAmount by medicationViewModel.defaultRefillAmount.collectAsState()
    val doseLogs by medicationViewModel.doseLogs.collectAsState()

    val systemDark = isSystemInDarkTheme()
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var showClearLogsDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MedHelperTopBar(
                title = "Settings",
                subtitle = "Reminders, stock, appearance & sync",
                showBack = true,
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            SettingsSectionCard(title = "Appearance") {
                Text(
                    text = when (darkPref) {
                        true -> "Dark theme is active"
                        false -> "Light theme is active"
                        null -> "Following system theme (${if (systemDark) "Dark" else "Light"})"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = darkPref == null,
                        onClick = { authViewModel.clearDarkTheme() },
                        label = { Text("System") }
                    )
                    FilterChip(
                        selected = darkPref == false,
                        onClick = { authViewModel.setDarkTheme(false) },
                        label = { Text("Light") }
                    )
                    FilterChip(
                        selected = darkPref == true,
                        onClick = { authViewModel.setDarkTheme(true) },
                        label = { Text("Dark") }
                    )
                }
            }

            // Reminders & Alarms
            SettingsSectionCard(title = "Reminders & Alarms") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Medication Alarms", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (remindersEnabled) "Scheduled dose alarms are active" else "All medication alarms paused",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { enabled ->
                            medicationViewModel.setRemindersEnabled(enabled)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (enabled) "Medication alarms enabled" else "Medication alarms paused"
                                )
                            }
                        }
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Device Notification Permission", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (notificationsEnabled) "Allowed on this device" else "Disabled — tap Manage to allow",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notificationsEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Manage")
                    }
                }

                OutlinedButton(
                    onClick = {
                        val sent = NotificationHelper.showTestReminder(context)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (sent) "Test reminder notification sent"
                                else "Enable notifications first to receive reminders"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send Test Notification")
                }
            }

            // Stock & Refill Alerts
            SettingsSectionCard(title = "Stock & Refill Alerts") {
                Text(
                    text = "Low Stock Threshold ($lowStockThreshold pills or below)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Medications at or below this count appear in Low Stock Alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10, 15).forEach { count ->
                        FilterChip(
                            selected = lowStockThreshold == count,
                            onClick = { medicationViewModel.setLowStockThreshold(count) },
                            label = { Text("$count pills") }
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Quick Refill Amount (+$defaultRefillAmount pills)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Amount added when tapping the quick refill button",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 20, 30).forEach { amount ->
                        FilterChip(
                            selected = defaultRefillAmount == amount,
                            onClick = { medicationViewModel.setDefaultRefillAmount(amount) },
                            label = { Text("+$amount") }
                        )
                    }
                }
            }

            // Accessibility
            SettingsSectionCard(title = "Accessibility") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reduced Motion", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Use subtle cross-fades instead of slide animations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reducedMotion,
                        onCheckedChange = { authViewModel.setReducedMotion(it) }
                    )
                }
            }

            // Data & Sync
            SettingsSectionCard(title = "Data & Sync") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cloud Sync", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Refresh medications & family profiles from server",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            medicationViewModel.fetchMedications()
                            scope.launch {
                                snackbarHostState.showSnackbar("Synced with cloud backend")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Sync Now")
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dose Log History", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${doseLogs.size} saved adherence record${if (doseLogs.size == 1) "" else "s"} on device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { showClearLogsDialog = true },
                        enabled = doseLogs.isNotEmpty(),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Clear")
                    }
                }
            }

            // About
            SettingsSectionCard(title = "About Med Help") {
                Text(
                    text = "Version 1.0 • CSE489 Medication Companion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Backend: medhelper-virid.vercel.app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text("Clear Dose History?") },
            text = { Text("This will remove all locally recorded taken and skipped dose logs.") },
            confirmButton = {
                Button(
                    onClick = {
                        medicationViewModel.clearDoseLogs()
                        showClearLogsDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Dose history cleared")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear Logs")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}
