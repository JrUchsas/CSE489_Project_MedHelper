package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.viewmodels.MedicationViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
fun MoreScreen(
    navController: NavController,
    drawerState: DrawerState,
    scope: CoroutineScope,
    medicationViewModel: MedicationViewModel = hiltViewModel()
) {
    val medications by medicationViewModel.medications.collectAsState()
    val lowStockThreshold by medicationViewModel.lowStockThreshold.collectAsState()
    val lowCount = medications.count { it.stockCount <= lowStockThreshold }

    val menuItems = listOf(
        MoreMenuItem(
            title = "Generic vs. Brand Finder",
            subtitle = "Search live OpenFDA & RxTerms catalog",
            route = "generic_finder",
            icon = Icons.Default.Search,
            tint = MaterialTheme.colorScheme.primary
        ),
        MoreMenuItem(
            title = "Low Stock & Refill Reminders",
            subtitle = "$lowCount medication${if (lowCount == 1) "" else "s"} at $lowStockThreshold pills or below",
            route = "low_stock_reminder",
            icon = Icons.Default.Warning,
            tint = MaterialTheme.colorScheme.tertiary
        ),
        MoreMenuItem(
            title = "Emergency Info & Lock Card",
            subtitle = "Allergies, blood group & ICE contact",
            route = "emergency_info",
            icon = Icons.Default.Favorite,
            tint = MaterialTheme.colorScheme.error
        ),
        MoreMenuItem(
            title = "Quick Log History",
            subtitle = "Track taken & skipped dose adherence",
            route = "log_history",
            icon = Icons.AutoMirrored.Filled.List,
            tint = MaterialTheme.colorScheme.secondary
        ),
        MoreMenuItem(
            title = "Nearby Pharmacies",
            subtitle = "Locate 24/7 pharmacies around you",
            route = "nearby_pharmacies",
            icon = Icons.Default.Place,
            tint = MaterialTheme.colorScheme.primary
        ),
        MoreMenuItem(
            title = "Prescriptions",
            subtitle = "Saved prescription photos",
            route = "prescriptions",
            icon = Icons.Default.Info,
            tint = MaterialTheme.colorScheme.primary
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "More Tools",
                subtitle = "Catalog, prescriptions & safety",
                showBrandEmblem = true,
                onMenuClick = { scope.launch { drawerState.open() } }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(menuItems) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(item.route) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(item.tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = item.tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
