package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.local.Medication
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.viewmodels.AuthViewModel
import com.example.medhelper.viewmodels.FamilyViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicationScreen(
    navController: NavController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    medicationViewModel: MedicationViewModel = hiltViewModel(),
    familyViewModel: FamilyViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("8:00 AM Daily") }
    var stockCount by remember { mutableStateOf("14") }
    val familyMembers by familyViewModel.familyMembers.collectAsState()
    var selectedFamilyMember by remember { mutableStateOf<Int?>(null) }

    val schedulePresets = listOf("8:00 AM Daily", "9:00 PM Night", "Twice Daily", "Every 8 Hours")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                        placeholder = { Text("e.g., Napa 500mg or Amoxicillin") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text("Dosage") },
                        placeholder = { Text("e.g., 1 tablet after meal") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = schedule,
                        onValueChange = { schedule = it },
                        label = { Text("Schedule & Alarm Time") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(schedulePresets) { preset ->
                            FilterChip(
                                selected = schedule == preset,
                                onClick = { schedule = preset },
                                label = { Text(preset) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = stockCount,
                        onValueChange = { stockCount = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Total Pill Count") },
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

                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val selectedMember = familyMembers.find { it.id == selectedFamilyMember }
                                val newMedication = Medication(
                                    name = name.trim(),
                                    dosage = dosage.ifBlank { "1 tablet" },
                                    schedule = schedule.ifBlank { "Daily" },
                                    stockCount = stockCount.toIntOrNull() ?: 0,
                                    familyMemberId = selectedFamilyMember,
                                    familyMemberRemoteId = selectedMember?.remoteId
                                )
                                medicationViewModel.addMedication(newMedication)
                                navController.popBackStack()
                            }
                        },
                        enabled = name.isNotBlank(),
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
}
