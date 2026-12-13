package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.ui.components.StockProgressBar
import com.example.medhelper.viewmodels.AuthViewModel
import com.example.medhelper.viewmodels.FamilyViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun LowStockReminderScreen(
    navController: NavController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    medicationViewModel: MedicationViewModel = hiltViewModel(),
    familyViewModel: FamilyViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val medications by medicationViewModel.medications.collectAsState()
    val familyMembers by familyViewModel.familyMembers.collectAsState()
    val lowStockThreshold by medicationViewModel.lowStockThreshold.collectAsState()
    val defaultRefillAmount by medicationViewModel.defaultRefillAmount.collectAsState()
    val lowStockMeds = remember(medications, lowStockThreshold) {
        medications.filter { it.stockCount <= lowStockThreshold }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MedHelperTopBar(
                title = "Low Stock Alerts",
                subtitle = "Medications needing refill soon",
                showBack = true,
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (lowStockMeds.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "All medications are well-stocked",
                        description = "No prescriptions currently need a refill. We'll alert you when stock drops to $lowStockThreshold pills or below.",
                        icon = Icons.Default.Check
                    )
                }
            } else {
                items(lowStockMeds, key = { it.id }) { med ->
                    val isCritical = med.stockCount <= 2
                    val assignee = familyMembers.find { it.id == med.familyMemberId }?.name ?: "Me"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isCritical) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(text = med.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Only ${med.stockCount} pill${if (med.stockCount == 1) "" else "s"} left • $assignee",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        medicationViewModel.refillMedicationStock(med.id, defaultRefillAmount)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Added +$defaultRefillAmount pills to ${med.name}")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("+$defaultRefillAmount Refill", maxLines = 1)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            StockProgressBar(
                                stockCount = med.stockCount,
                                lowStockThreshold = lowStockThreshold
                            )
                        }
                    }
                }
            }
        }
    }
}
