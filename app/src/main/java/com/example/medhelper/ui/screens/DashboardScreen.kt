package com.example.medhelper.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.local.Medication
import com.example.medhelper.ui.components.AdherenceHeroCard
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.M3DecelerateEasing
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.ui.components.StockProgressBar
import com.example.medhelper.viewmodels.AuthViewModel
import com.example.medhelper.viewmodels.FamilyViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    navController: NavController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    medicationViewModel: MedicationViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    familyViewModel: FamilyViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val medications by medicationViewModel.medications.collectAsState()
    val familyMembers by familyViewModel.familyMembers.collectAsState()
    val dosesTakenToday by medicationViewModel.dosesTakenToday.collectAsState()
    val lowStockThreshold by medicationViewModel.lowStockThreshold.collectAsState()
    val defaultRefillAmount by medicationViewModel.defaultRefillAmount.collectAsState()
    val medError by medicationViewModel.error.collectAsState()
    val authToken by authViewModel.authToken.collectAsState()
    val darkPref by authViewModel.isDarkTheme.collectAsState()
    val isDark = darkPref ?: isSystemInDarkTheme()

    var selectedFilterId by remember { mutableStateOf<Int?>(null) }
    var filterMode by remember { mutableStateOf("all") } // "all", "me", "member"
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        medicationViewModel.fetchMedications()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(medError) {
        medError?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            medicationViewModel.clearError()
        }
    }

    LaunchedEffect(authToken) {
        if (authToken == null) {
            navController.navigate("login") {
                popUpTo("dashboard") { inclusive = true }
            }
        }
    }

    val filteredMedications = remember(medications, filterMode, selectedFilterId) {
        when (filterMode) {
            "me" -> medications.filter { it.familyMemberId == null }
            "member" -> medications.filter { it.familyMemberId == selectedFilterId }
            else -> medications
        }
    }

    val lowStockMeds = remember(medications, lowStockThreshold) {
        medications.filter { it.stockCount <= lowStockThreshold }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MedHelperTopBar(
                title = "Med Help",
                subtitle = "Daily reminders & adherence",
                onMenuClick = { scope.launch { drawerState.open() } },
                extraActions = {
                    val toggleDesc = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode"
                    val iconTint = MaterialTheme.colorScheme.onSurface
                    val bgTint = MaterialTheme.colorScheme.background
                    IconButton(
                        onClick = { authViewModel.setDarkTheme(!isDark) },
                        modifier = Modifier.semantics { contentDescription = toggleDesc }
                    ) {
                        Canvas(modifier = Modifier.size(22.dp)) {
                            if (isDark) {
                                val r = size.minDimension * 0.23f
                                drawCircle(
                                    color = iconTint,
                                    radius = r,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                val inner = size.minDimension * 0.34f
                                val outer = size.minDimension * 0.48f
                                for (i in 0 until 8) {
                                    val angle = (i * 45.0) * (PI / 180.0)
                                    val sx = center.x + (inner * cos(angle)).toFloat()
                                    val sy = center.y + (inner * sin(angle)).toFloat()
                                    val ex = center.x + (outer * cos(angle)).toFloat()
                                    val ey = center.y + (outer * sin(angle)).toFloat()
                                    drawLine(
                                        color = iconTint,
                                        start = Offset(sx, sy),
                                        end = Offset(ex, ey),
                                        strokeWidth = 2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            } else {
                                val r = size.minDimension * 0.42f
                                drawCircle(color = iconTint, radius = r)
                                drawCircle(
                                    color = bgTint,
                                    radius = r * 0.82f,
                                    center = Offset(center.x + r * 0.42f, center.y - r * 0.28f)
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate("add_medication") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Med") }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AdherenceHeroCard(
                    takenCount = dosesTakenToday,
                    totalCount = medications.size
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "all",
                        onClick = {
                            filterMode = "all"
                            selectedFilterId = null
                        },
                        label = { Text("All Profiles") }
                    )
                    FilterChip(
                        selected = filterMode == "me",
                        onClick = {
                            filterMode = "me"
                            selectedFilterId = null
                        },
                        label = { Text("Me") }
                    )
                    familyMembers.forEach { member ->
                        FilterChip(
                            selected = filterMode == "member" && selectedFilterId == member.id,
                            onClick = {
                                filterMode = "member"
                                selectedFilterId = member.id
                            },
                            label = { Text("${member.name} (${member.relationship})") }
                        )
                    }
                }
            }

            if (lowStockMeds.isNotEmpty()) {
                item {
                    LowStockBannerCard(
                        lowStockMeds = lowStockMeds,
                        onClick = { navController.navigate("low_stock_reminder") }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upcoming Reminders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { navController.navigate("log_history") }) {
                        Text("View History →")
                    }
                }
            }

            if (filteredMedications.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No medications scheduled",
                        description = "Tap '+ Add Med' below to schedule your first reminder and stock counter.",
                        icon = Icons.Default.Notifications
                    )
                }
            } else {
                items(filteredMedications, key = { it.id }) { medication ->
                    val assignee = familyMembers.find { it.id == medication.familyMemberId }?.name ?: "Me"
                    val motion = LocalMotionConfig.current
                    AnimatedVisibility(
                        visible = true,
                        enter = if (motion.reducedMotion) fadeIn(tween(160))
                        else fadeIn(tween(motion.scaleMs(220), easing = M3DecelerateEasing)) + slideInVertically { 16 }
                    ) {
                        MedicationItem(
                            medication = medication,
                            assigneeLabel = assignee,
                            lowStockThreshold = lowStockThreshold,
                            defaultRefillAmount = defaultRefillAmount,
                            onTakeDose = {
                                medicationViewModel.takeDose(medication, assignee)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Logged ${medication.name} as taken")
                                }
                            },
                            onSkipDose = {
                                medicationViewModel.skipDose(medication, assignee)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Skipped ${medication.name}")
                                }
                            },
                            onRefill = {
                                medicationViewModel.refillMedicationStock(medication.id, defaultRefillAmount)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Added +$defaultRefillAmount pills to ${medication.name}")
                                }
                            },
                            onDeleteClick = {
                                medicationViewModel.deleteMedication(medication)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Removed ${medication.name}")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LowStockBannerCard(
    lowStockMeds: List<Medication>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${lowStockMeds.size} Medication${if (lowStockMeds.size > 1) "s" else ""} Running Low",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = lowStockMeds.joinToString(" • ") { "${it.name} (${it.stockCount} left)" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun MedicationItem(
    medication: Medication,
    assigneeLabel: String = "Me",
    lowStockThreshold: Int = 5,
    defaultRefillAmount: Int = 10,
    onTakeDose: () -> Unit,
    onSkipDose: () -> Unit,
    onRefill: () -> Unit,
    onDeleteClick: (Medication) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = medication.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        StatusChip(
                            text = assigneeLabel,
                            containerColor = if (assigneeLabel == "Me")
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (assigneeLabel == "Me")
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else
                                MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${medication.dosage} • ${medication.schedule}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = { onDeleteClick(medication) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Delete Medication",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            StockProgressBar(
                stockCount = medication.stockCount,
                lowStockThreshold = lowStockThreshold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTakeDose,
                    enabled = medication.stockCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(if (medication.stockCount > 0) "Take Dose" else "Out of Stock", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onSkipDose,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Skip", maxLines = 1)
                }
                if (medication.stockCount <= lowStockThreshold) {
                    FilledTonalButton(
                        onClick = onRefill,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+$defaultRefillAmount", color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }
    }
}
