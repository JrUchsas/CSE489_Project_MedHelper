package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogHistoryScreen(
    navController: NavController,
    medicationViewModel: MedicationViewModel = hiltViewModel()
) {
    val motion = LocalMotionConfig.current
    val scope = rememberCoroutineScope()
    val logs by medicationViewModel.doseLogs.collectAsState()
    val formatter = remember { SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault()) }

    val filters = listOf("All", "Taken", "Skipped")
    val pagerState = rememberPagerState(pageCount = { filters.size })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "Log History",
                subtitle = "Swipe tabs or tap to filter",
                showBack = true,
                onBackClick = { navController.popBackStack() },
                extraActions = {
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = { medicationViewModel.clearDoseLogs() }) {
                            Text("Clear")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
        ) {
            // Pattern 3: Lateral Navigation Tabs + HorizontalPager
            TabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                filters.forEachIndexed { index, title ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch {
                                if (motion.reducedMotion) pagerState.scrollToPage(index)
                                else pagerState.animateScrollToPage(index)
                            }
                        },
                        text = { Text(title, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !motion.reducedMotion,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val filter = filters[page]
                val filteredLogs = remember(logs, filter) {
                    if (filter == "All") logs else logs.filter { it.status == filter }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredLogs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No ${if (filter == "All") "" else "${filter.lowercase()} "}dose logs yet",
                                description = "Use 'Take Dose' or 'Skip' on the Dashboard to record your adherence history.",
                                icon = Icons.AutoMirrored.Filled.List
                            )
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { log ->
                            val taken = log.status == "Taken"
                            val timeText = formatter.format(Date(log.timestampMillis))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = log.medicationName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${log.status} • $timeText • ${log.assigneeName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(
                                        text = log.status,
                                        containerColor = if (taken) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        contentColor = if (taken) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
