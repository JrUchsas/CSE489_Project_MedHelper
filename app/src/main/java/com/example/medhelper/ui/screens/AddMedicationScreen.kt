package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.local.Medication
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.viewmodels.FamilyViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope
import java.util.Locale

private fun formatTime12h(hour24: Int, minute: Int): String {
    val amPm = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddMedicationScreen(
    navController: NavController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    initialName: String = "",
    initialDosage: String = "",
    medicationViewModel: MedicationViewModel = hiltViewModel(),
    familyViewModel: FamilyViewModel = hiltViewModel()
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var dosage by remember(initialDosage) { mutableStateOf(initialDosage) }
    var selectedHour by remember { mutableIntStateOf(8) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var selectedFrequency by remember { mutableStateOf("Daily") }
    var schedule by remember { mutableStateOf("${formatTime12h(8, 0)} Daily") }
    var stockCount by remember { mutableStateOf("") }
    var showTimePicker by remember { mutableStateOf(false) }

    val familyMembers by familyViewModel.familyMembers.collectAsState()
    val medError by medicationViewModel.error.collectAsState()
    var selectedFamilyMember by remember { mutableStateOf<Int?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val frequencies = listOf("Daily", "Twice Daily", "Every 8 Hours", "Weekly")
    val dosagePresets = listOf("1 tablet", "1 capsule", "5 ml", "2 drops")

    LaunchedEffect(medError) {
        medError?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            medicationViewModel.clearError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MedHelperTopBar(
                title = "Add Medication",
                subtitle = "Schedule alarm & stock alert",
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
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Medication Name") },
                        placeholder = { Text("Enter medicine name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text("Dosage") },
                        placeholder = { Text("e.g., 500mg • 1 tablet") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dosagePresets.forEach { preset ->
                            FilterChip(
                                selected = dosage == preset,
                                onClick = { dosage = preset },
                                label = { Text(preset) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = schedule,
                            onValueChange = { schedule = it },
                            label = { Text("Schedule & Alarm Time") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Pick Alarm Time",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Time", maxLines = 1)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        frequencies.forEach { freq ->
                            FilterChip(
                                selected = selectedFrequency == freq,
                                onClick = {
                                    selectedFrequency = freq
                                    schedule = "${formatTime12h(selectedHour, selectedMinute)} $freq"
                                },
                                label = { Text(freq) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = stockCount,
                        onValueChange = { stockCount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Total Pill Count") },
                        placeholder = { Text("Number of pills in stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (familyMembers.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = familyMembers.find { it.id == selectedFamilyMember }?.name
                                    ?: "Me (Primary Profile)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Assign to Profile") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Me (Primary Profile)") },
                                    onClick = {
                                        selectedFamilyMember = null
                                        expanded = false
                                    }
                                )
                                familyMembers.forEach { member ->
                                    DropdownMenuItem(
                                        text = { Text("${member.name} (${member.relationship})") },
                                        onClick = {
                                            selectedFamilyMember = member.id
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val parsedStock = stockCount.toIntOrNull()
                    Button(
                        onClick = {
                            if (name.isNotBlank() && parsedStock != null) {
                                val selectedMember = familyMembers.find { it.id == selectedFamilyMember }
                                val newMedication = Medication(
                                    name = name.trim(),
                                    dosage = dosage.trim().ifBlank { "1 tablet" },
                                    schedule = schedule.trim().ifBlank { "Daily" },
                                    stockCount = parsedStock,
                                    familyMemberId = selectedFamilyMember,
                                    familyMemberRemoteId = selectedMember?.remoteId
                                )
                                medicationViewModel.addMedication(newMedication) {
                                    navController.popBackStack()
                                }
                            }
                        },
                        enabled = name.isNotBlank() && parsedStock != null,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Save & Enable Alarm", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pick Alarm Time", fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedHour = timePickerState.hour
                        selectedMinute = timePickerState.minute
                        schedule = "${formatTime12h(selectedHour, selectedMinute)} $selectedFrequency"
                        showTimePicker = false
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}
