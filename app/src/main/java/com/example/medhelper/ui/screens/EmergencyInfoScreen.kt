package com.example.medhelper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.EmergencyCardData
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.viewmodels.CareToolsViewModel

@Composable
fun EmergencyInfoScreen(
    navController: NavController,
    careToolsViewModel: CareToolsViewModel = hiltViewModel()
) {
    val savedCard by careToolsViewModel.emergencyCard.collectAsState()

    var bloodGroup by remember(savedCard) { mutableStateOf(savedCard.bloodGroup) }
    var conditions by remember(savedCard) { mutableStateOf(savedCard.conditions) }
    var allergies by remember(savedCard) { mutableStateOf(savedCard.allergies) }
    var contactName by remember(savedCard) { mutableStateOf(savedCard.contactName) }
    var contactPhone by remember(savedCard) { mutableStateOf(savedCard.contactPhone) }
    var lockScreenEnabled by remember(savedCard) { mutableStateOf(savedCard.lockScreenEnabled) }
    var savedToast by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "Emergency Info",
                subtitle = "Medical ID & ICE contact",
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
            // Live Lock-Screen Card preview matching preview UI
            Surface(
                color = Color(0xFF1B1316),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color(0x55FB7185)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MED HELP • LOCK-SCREEN CARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDA4AF),
                            fontWeight = FontWeight.ExtraBold
                        )
                        StatusChip(
                            text = if (lockScreenEnabled) "PINNED" else "PAUSED",
                            containerColor = Color(0xFF881337),
                            contentColor = Color(0xFFFFE4E6)
                        )
                    }
                    Text(
                        text = "Blood: ${bloodGroup.ifBlank { "—" }} • Allergies: ${allergies.ifBlank { "None listed" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Conditions: ${conditions.ifBlank { "None" }} • ICE: ${listOf(contactName, contactPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Not set" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }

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
                        value = bloodGroup,
                        onValueChange = { bloodGroup = it },
                        label = { Text("Blood Group") },
                        placeholder = { Text("e.g., O+") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = conditions,
                        onValueChange = { conditions = it },
                        label = { Text("Medical Conditions") },
                        placeholder = { Text("e.g., Asthma, Diabetes") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = allergies,
                        onValueChange = { allergies = it },
                        label = { Text("Allergies") },
                        placeholder = { Text("e.g., Penicillin, Peanuts") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Emergency Contact Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Emergency Contact Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Lock-Screen Notification", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Pins emergency info as a public notification",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lockScreenEnabled,
                            onCheckedChange = { lockScreenEnabled = it }
                        )
                    }

                    Button(
                        onClick = {
                            careToolsViewModel.saveEmergencyCard(
                                EmergencyCardData(
                                    bloodGroup = bloodGroup.trim(),
                                    conditions = conditions.trim(),
                                    allergies = allergies.trim(),
                                    contactName = contactName.trim(),
                                    contactPhone = contactPhone.trim(),
                                    lockScreenEnabled = lockScreenEnabled
                                )
                            )
                            savedToast = true
                        },
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Save Emergency Card")
                    }

                    AnimatedVisibility(visible = savedToast) {
                        Text(
                            text = "Emergency card saved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (bloodGroup.isNotBlank() || conditions.isNotBlank() || allergies.isNotBlank() || contactName.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { showPreviewDialog = true },
                            shape = RoundedCornerShape(15.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Preview Lock-Screen Card")
                        }
                    }
                }
            }
        }
    }

    if (showPreviewDialog) {
        Dialog(
            onDismissRequest = { showPreviewDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF061826), Color(0xFF0F2E3A), Color(0xFF091526))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 48.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Lock Screen Notification",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(24.dp))

                        Surface(
                            color = Color(0x47E11D48),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, Color(0x8CFB7185)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "MED HELP • EMERGENCY MEDICAL ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    if (bloodGroup.isNotBlank()) {
                                        StatusChip(
                                            text = bloodGroup,
                                            containerColor = Color(0xFFBE123C),
                                            contentColor = Color.White
                                        )
                                    }
                                }
                                if (conditions.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Conditions: $conditions", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                }
                                if (allergies.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Allergies: $allergies", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                }
                                if (contactName.isNotBlank() || contactPhone.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "ICE: ${listOf(contactName, contactPhone).filter { it.isNotBlank() }.joinToString(" • ")}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { showPreviewDialog = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Close Preview")
                    }
                }
            }
        }
    }
}
