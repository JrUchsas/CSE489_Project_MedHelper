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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.local.FamilyMember
import com.example.medhelper.data.local.Medication
import com.example.medhelper.ui.components.AdherenceHeroCard
import com.example.medhelper.ui.components.CelestialThemeButton
import com.example.medhelper.ui.components.DoseScheduleConfigurator
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.M3DecelerateEasing
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.SkeletonCardPlaceholder
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.ui.components.StockProgressBar
import com.example.medhelper.util.ScheduleHelper
import com.example.medhelper.viewmodels.AuthViewModel
import com.example.medhelper.viewmodels.FamilyViewModel
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    val motion = LocalMotionConfig.current
    val medications by medicationViewModel.medications.collectAsState()
    val doseLogs by medicationViewModel.doseLogs.collectAsState()
    val familyMembers by familyViewModel.familyMembers.collectAsState()
    val dosesTakenToday by medicationViewModel.dosesTakenToday.collectAsState()
    val lowStockThreshold by medicationViewModel.lowStockThreshold.collectAsState()
    val defaultRefillAmount by medicationViewModel.defaultRefillAmount.collectAsState()
    val isSyncing by medicationViewModel.isSyncing.collectAsState()
    val medError by medicationViewModel.error.collectAsState()
    val authToken by authViewModel.authToken.collectAsState()
    val darkPref by authViewModel.isDarkTheme.collectAsState()
    val isDark = darkPref ?: isSystemInDarkTheme()

    var selectedFilterId by remember { mutableStateOf<Int?>(null) }
    var filterMode by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var editingMedication by remember { mutableStateOf<Medication?>(null) }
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

    val filteredMedications = remember(medications, filterMode, selectedFilterId, searchQuery) {
        val byProfile = when (filterMode) {
            "me" -> medications.filter { it.familyMemberId == null }
            "member" -> medications.filter { it.familyMemberId == selectedFilterId }
            else -> medications
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byProfile
        else byProfile.filter {
            it.name.lowercase().contains(q) ||
                it.dosage.lowercase().contains(q) ||
                it.schedule.lowercase().contains(q)
        }
    }

    val startOfToday = remember(doseLogs.size) { ScheduleHelper.startOfTodayMillis() }
    val totalDailyDosesGoal = remember(medications) {
        medications.sumOf { ScheduleHelper.targetDosesPerDay(it.schedule) }.coerceAtLeast(medications.size)
    }

    val lowStockMeds = remember(medications, lowStockThreshold) {
        medications.filter { it.stockCount <= lowStockThreshold }
    }

    val activeProfileLabel = when (filterMode) {
        "me" -> "Me"
        "member" -> familyMembers.find { it.id == selectedFilterId }?.name ?: "Member"
        else -> "All Profiles"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MedHelperTopBar(
                title = "Med Help",
                subtitle = "$activeProfileLabel • ${filteredMedications.size} Med${if (filteredMedications.size == 1) "" else "s"}",
                showBrandEmblem = true,
                onMenuClick = { scope.launch { drawerState.open() } },
                extraActions = {
                    Surface(
                        onClick = { navController.navigate("low_stock_reminder") },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Low Stock & Refill Alerts",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                            if (lowStockMeds.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 7.dp, end = 7.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        }
                    }

                    CelestialThemeButton(
                        isDark = isDark,
                        onToggle = { authViewModel.setDarkTheme(!isDark) }
                    )
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate("add_medication") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Med", fontWeight = FontWeight.ExtraBold) }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AdherenceHeroCard(
                    takenCount = dosesTakenToday,
                    totalCount = totalDailyDosesGoal,
                    lowStockCount = lowStockMeds.size,
                    nextAlarmLabel = filteredMedications.firstOrNull()?.schedule,
                    onLowStockClick = { navController.navigate("low_stock_reminder") },
                    onCatalogClick = { navController.navigate("generic_finder") }
                )
            }

            if (lowStockMeds.isNotEmpty()) {
                item {
                    LowStockBannerCard(
                        lowStockMeds = lowStockMeds,
                        onClick = { navController.navigate("low_stock_reminder") }
                    )
                }
            }

            if (medications.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search medications or schedule...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "all",
                        onClick = {
                            filterMode = "all"
                            selectedFilterId = null
                        },
                        shape = RoundedCornerShape(50),
                        label = { Text("All", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = filterMode == "me",
                        onClick = {
                            filterMode = "me"
                            selectedFilterId = null
                        },
                        shape = RoundedCornerShape(50),
                        label = { Text("Self", fontWeight = FontWeight.Bold) }
                    )
                    familyMembers.forEach { member ->
                        FilterChip(
                            selected = filterMode == "member" && selectedFilterId == member.id,
                            onClick = {
                                filterMode = "member"
                                selectedFilterId = member.id
                            },
                            shape = RoundedCornerShape(50),
                            label = { Text(member.name, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE SCHEDULE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TextButton(onClick = { navController.navigate("log_history") }) {
                        Text("Dose History →", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            if (isSyncing && medications.isEmpty()) {
                items(3) {
                    SkeletonCardPlaceholder(height = 112.dp)
                }
            } else if (filteredMedications.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = if (searchQuery.isNotBlank()) "No matching medications" else "No medications scheduled",
                        description = if (searchQuery.isNotBlank()) "Try clearing the search query or switching profile filters."
                        else "Tap the + button to schedule your first reminder and stock counter.",
                        icon = Icons.Default.Notifications
                    )
                }
            } else {
                items(filteredMedications, key = { it.id }) { medication ->
                    val assignee = familyMembers.find { it.id == medication.familyMemberId }?.name ?: "Me"
                    val dailyTarget = remember(medication.schedule) {
                        ScheduleHelper.targetDosesPerDay(medication.schedule)
                    }
                    val takenTodayCount = remember(doseLogs, medication.name, assignee, startOfToday) {
                        doseLogs.count { log ->
                            log.status == "Taken" &&
                                log.timestampMillis >= startOfToday &&
                                log.medicationName.equals(medication.name, ignoreCase = true) &&
                                log.assigneeName.equals(assignee, ignoreCase = true)
                        }
                    }
                    AnimatedVisibility(
                        visible = true,
                        enter = if (motion.reducedMotion) fadeIn(tween(160))
                        else fadeIn(tween(motion.scaleMs(220), easing = M3DecelerateEasing)) + slideInVertically { 16 }
                    ) {
                        MedicationItem(
                            medication = medication,
                            assigneeLabel = assignee,
                            lowStockThreshold = lowStockThreshold,
                            refillAmount = defaultRefillAmount,
                            takenTodayCount = takenTodayCount,
                            dailyTargetCount = dailyTarget,
                            onCardClick = { editingMedication = medication },
                            onTakeDose = {
                                medicationViewModel.takeDose(medication, assignee)
                                val nextCount = (takenTodayCount + 1).coerceAtMost(dailyTarget)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = if (nextCount >= dailyTarget) "Completed ${medication.name} for today ($nextCount/$dailyTarget)"
                                        else "Logged ${medication.name} ($nextCount/$dailyTarget today)",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            onSkipDose = {
                                medicationViewModel.skipDose(medication, assignee)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar("Skipped ${medication.name}", duration = SnackbarDuration.Short)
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

    // Pattern 5: Edit Medication ModalBottomSheet
    editingMedication?.let { med ->
        EditMedicationSheet(
            medication = med,
            familyMembers = familyMembers,
            onDismiss = { editingMedication = null },
            onSave = { updated ->
                medicationViewModel.updateMedication(updated) {
                    editingMedication = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Updated ${updated.name}")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditMedicationSheet(
    medication: Medication,
    familyMembers: List<FamilyMember>,
    onDismiss: () -> Unit,
    onSave: (Medication) -> Unit
) {
    var name by remember(medication) { mutableStateOf(medication.name) }
    var dosage by remember(medication) { mutableStateOf(medication.dosage) }
    var schedule by remember(medication) { mutableStateOf(medication.schedule) }
    var stockText by remember(medication) { mutableStateOf(medication.stockCount.toString()) }
    var selectedFamilyId by remember(medication) { mutableStateOf(medication.familyMemberId) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Edit Medication", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Medication Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dosage,
                onValueChange = { dosage = it },
                label = { Text("Dosage") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            DoseScheduleConfigurator(
                schedule = schedule,
                onScheduleChange = { schedule = it },
                resetKey = medication.id
            )
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Pill Stock Count") },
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
                        value = familyMembers.find { it.id == selectedFamilyId }?.name ?: "Me (Primary Profile)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign to Profile") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Me (Primary Profile)") },
                            onClick = {
                                selectedFamilyId = null
                                expanded = false
                            }
                        )
                        familyMembers.forEach { member ->
                            DropdownMenuItem(
                                text = { Text("${member.name} (${member.relationship})") },
                                onClick = {
                                    selectedFamilyId = member.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
            val parsedStock = stockText.toIntOrNull()
            Button(
                onClick = {
                    if (name.isNotBlank() && parsedStock != null) {
                        onSave(
                            medication.copy(
                                name = name.trim(),
                                dosage = dosage.trim().ifBlank { "1 tablet" },
                                schedule = schedule.trim().ifBlank { "Daily" },
                                stockCount = parsedStock,
                                familyMemberId = selectedFamilyId
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && parsedStock != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Save Changes")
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
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${lowStockMeds.size} medication${if (lowStockMeds.size > 1) "s" else ""} need refill soon",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = lowStockMeds.joinToString(", ") { "${it.name} (${it.stockCount} left)" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Refill",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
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
    refillAmount: Int = 10,
    takenTodayCount: Int = 0,
    dailyTargetCount: Int = 1,
    onCardClick: () -> Unit,
    onTakeDose: () -> Unit,
    onSkipDose: () -> Unit,
    onRefill: () -> Unit,
    onDeleteClick: (Medication) -> Unit
) {
    val isLow = medication.stockCount <= lowStockThreshold
    val isDoneToday = takenTodayCount >= dailyTargetCount
    val canLogDose = medication.stockCount > 0 && !isDoneToday
    val stripeColor = when {
        medication.stockCount <= 2 -> MaterialTheme.colorScheme.error
        isLow -> MaterialTheme.colorScheme.tertiary
        isDoneToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(stripeColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = medication.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            StatusChip(
                                text = if (assigneeLabel == "Me") "Self" else assigneeLabel,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (isLow) {
                                StatusChip(
                                    text = "Low stock",
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (takenTodayCount > 0) {
                                StatusChip(
                                    text = if (dailyTargetCount > 1) "$takenTodayCount/$dailyTargetCount today" else "Taken",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${medication.dosage} • ${medication.schedule}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        onClick = { onDeleteClick(medication) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Delete Medication",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                StockProgressBar(
                    stockCount = medication.stockCount,
                    lowStockThreshold = lowStockThreshold
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSkipDose,
                        enabled = canLogDose,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Skip", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    if (isLow) {
                        FilledTonalButton(
                            onClick = onRefill,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("+$refillAmount", color = MaterialTheme.colorScheme.primary, maxLines = 1, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    val takeLabel = when {
                        medication.stockCount <= 0 -> "Out of Stock"
                        isDoneToday -> "Taken Today"
                        takenTodayCount > 0 -> "Take Again"
                        else -> "Log Taken"
                    }
                    Button(
                        onClick = onTakeDose,
                        enabled = canLogDose,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = if (isDoneToday) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = if (isDoneToday) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = takeLabel,
                            maxLines = 1,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
