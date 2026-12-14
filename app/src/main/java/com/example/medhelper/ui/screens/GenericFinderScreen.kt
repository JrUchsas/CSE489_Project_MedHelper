package com.example.medhelper.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.medhelper.data.remote.CatalogGenericSummary
import com.example.medhelper.data.remote.CatalogMedicineItem
import com.example.medhelper.data.remote.CatalogSearchResult
import com.example.medhelper.data.remote.GenericDetailResult
import com.example.medhelper.data.remote.MedicineCatalogClient
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.SkeletonCardPlaceholder
import com.example.medhelper.ui.components.StatusChip
import kotlinx.coroutines.delay

private enum class CatalogFilterTab(val label: String) {
    ALL("All"),
    GENERICS("Generics"),
    BRANDS("Brands")
}

@Composable
fun GenericFinderScreen(navController: NavController) {
    val context = LocalContext.current.applicationContext

    var selectedGenericName by remember { mutableStateOf<String?>(null) }

    if (selectedGenericName != null) {
        GenericDetailView(
            genericName = selectedGenericName.orEmpty(),
            onBack = { selectedGenericName = null },
            onAddMedication = { item -> navigateToAddMed(navController, item) }
        )
        return
    }

    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(CatalogFilterTab.ALL) }
    var popularGenerics by remember { mutableStateOf<List<CatalogGenericSummary>>(emptyList()) }
    var isLoadingPopular by remember { mutableStateOf(true) }

    var isSearching by remember { mutableStateOf(false) }
    var isEnrichingGlobal by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchResult by remember { mutableStateOf<CatalogSearchResult?>(null) }

    LaunchedEffect(Unit) {
        isLoadingPopular = true
        popularGenerics = MedicineCatalogClient.getPopularGenerics(context, limit = 25)
        isLoadingPopular = false
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            searchResult = null
            searchError = null
            isSearching = false
            isEnrichingGlobal = false
            return@LaunchedEffect
        }
        delay(120)
        searchError = null

        val localRes = runCatching { MedicineCatalogClient.searchLocalCatalog(context, trimmed) }
            .getOrNull()
        val hasLocalHits = localRes != null && (localRes.generics.isNotEmpty() || localRes.brands.isNotEmpty())
        if (hasLocalHits) {
            searchResult = localRes
            isSearching = false
            isEnrichingGlobal = true
        } else {
            isSearching = true
            isEnrichingGlobal = false
        }

        val globalRes = runCatching { MedicineCatalogClient.searchGlobalEnrichment(trimmed) }
        globalRes.onSuccess { extra ->
            searchResult = if (hasLocalHits && localRes != null) {
                MedicineCatalogClient.mergeSearchResults(localRes, extra)
            } else {
                extra
            }
        }.onFailure { err ->
            if (!hasLocalHits) {
                searchResult = null
                searchError = err.message ?: "Unable to search medicine catalog."
            }
        }
        isSearching = false
        isEnrichingGlobal = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "Generic Finder",
                subtitle = "BD DGDA Catalog + Live FDA & NIH RxNorm",
                showBack = true,
                onBackClick = { navController.popBackStack() }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search brand or generic (e.g. Napa, Paracetamol)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { }),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp)
            )

            val trimmed = query.trim()
            if (trimmed.length >= 2 && searchResult != null) {
                val res = searchResult!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogFilterTab.entries.forEach { tab ->
                        val countLabel = when (tab) {
                            CatalogFilterTab.ALL -> tab.label
                            CatalogFilterTab.GENERICS -> "${tab.label} (${res.generics.size})"
                            CatalogFilterTab.BRANDS -> "${tab.label} (${res.brands.size})"
                        }
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = RoundedCornerShape(50),
                            label = { Text(countLabel, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    trimmed.length < 2 -> {
                        item {
                            Text(
                                text = "Popular Generics in Bangladesh",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        if (isLoadingPopular) {
                            items(4) { SkeletonCardPlaceholder(height = 84.dp) }
                        } else if (popularGenerics.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Search any medicine above",
                                    description = "Enter a brand (e.g. Napa, Sergel) or generic ingredient (e.g. Paracetamol) to look up alternatives.",
                                    icon = Icons.Default.Search
                                )
                            }
                        } else {
                            itemsIndexed(popularGenerics, key = { idx, g -> "pop_${idx}_${g.name}" }) { _, generic ->
                                GenericSummaryCard(
                                    generic = generic,
                                    onClick = { selectedGenericName = generic.name }
                                )
                            }
                        }
                    }

                    isSearching -> {
                        items(3) { SkeletonCardPlaceholder(height = 96.dp) }
                    }

                    searchError != null -> {
                        item {
                            EmptyStateCard(
                                title = "Lookup unavailable",
                                description = searchError.orEmpty(),
                                icon = Icons.Default.Search
                            )
                        }
                    }

                    searchResult == null || (searchResult!!.generics.isEmpty() && searchResult!!.brands.isEmpty()) -> {
                        item {
                            EmptyStateCard(
                                title = "No matching medicine found",
                                description = "Try searching another brand (e.g. Napa, Sergel) or generic ingredient (e.g. Paracetamol, Azithromycin).",
                                icon = Icons.Default.Search
                            )
                        }
                    }

                    else -> {
                        val res = searchResult!!
                        val showGenerics = activeTab != CatalogFilterTab.BRANDS && res.generics.isNotEmpty()
                        val showBrands = activeTab != CatalogFilterTab.GENERICS && res.brands.isNotEmpty()

                        if (res.activeSources.isNotEmpty() || isEnrichingGlobal) {
                            item {
                                val srcText = buildString {
                                    if (res.activeSources.isNotEmpty()) {
                                        append("Sources: ")
                                        append(res.activeSources.joinToString(" • "))
                                    }
                                    if (isEnrichingGlobal) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Checking OpenFDA & RxNorm...")
                                    }
                                }
                                Text(
                                    text = srcText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (showGenerics) {
                            item {
                                Text(
                                    text = "Matching Generics (Tap to view all brands)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            itemsIndexed(res.generics, key = { idx, g -> "gen_${idx}_${g.name}" }) { _, generic ->
                                GenericSummaryCard(
                                    generic = generic,
                                    onClick = { selectedGenericName = generic.name }
                                )
                            }
                        }

                        if (showBrands) {
                            item {
                                Text(
                                    text = "Matching Brands",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = if (showGenerics) 6.dp else 0.dp)
                                )
                            }
                            items(res.brands) { item ->
                                BrandResultCard(
                                    item = item,
                                    onAddClick = { navigateToAddMed(navController, item) },
                                    onViewAllBrands = {
                                        if (item.generic.isNotBlank() &&
                                            !item.generic.equals("Unspecified generic", ignoreCase = true)
                                        ) {
                                            selectedGenericName = item.generic
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenericDetailView(
    genericName: String,
    onBack: () -> Unit,
    onAddMedication: (CatalogMedicineItem) -> Unit
) {
    val context = LocalContext.current.applicationContext
    BackHandler { onBack() }

    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<GenericDetailResult?>(null) }
    var brandFilter by remember { mutableStateOf("") }
    var showMonograph by remember { mutableStateOf(false) }

    LaunchedEffect(genericName) {
        isLoading = true
        errorMsg = null
        MedicineCatalogClient.loadGenericDetail(context, genericName)
            .onSuccess { detail = it }
            .onFailure { errorMsg = it.message ?: "Failed to load brands for $genericName" }
        isLoading = false
    }

    val filteredBrands = remember(detail, brandFilter) {
        val list = detail?.brands.orEmpty()
        val f = brandFilter.trim().lowercase()
        if (f.isEmpty()) list else list.filter {
            it.brand.lowercase().contains(f) ||
                it.manufacturer.lowercase().contains(f) ||
                it.strength.lowercase().contains(f) ||
                it.dosageForm.lowercase().contains(f)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = detail?.generic?.name ?: genericName,
                subtitle = if (isLoading) "Loading available brands..." else "${filteredBrands.size} brands available",
                showBack = true,
                onBackClick = onBack
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = brandFilter,
                onValueChange = { brandFilter = it },
                placeholder = { Text("Filter brands, company, strength, or form...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (brandFilter.isNotEmpty()) {
                        IconButton(onClick = { brandFilter = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear filter")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLoading) {
                    items(4) { SkeletonCardPlaceholder(height = 96.dp) }
                } else if (errorMsg != null) {
                    item {
                        EmptyStateCard(
                            title = "Could not load generic brands",
                            description = errorMsg.orEmpty(),
                            icon = Icons.Default.Info
                        )
                    }
                } else {
                    val g = detail?.generic
                    if (g != null && (g.indication.isNotBlank() || g.dose.isNotBlank() || g.sideEffect.isNotBlank() || g.contraIndication.isNotBlank())) {
                        item {
                            GenericMonographCard(
                                generic = g,
                                expanded = showMonograph,
                                onToggleExpand = { showMonograph = !showMonograph }
                            )
                        }
                    }

                    if (filteredBrands.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No matching brands",
                                description = "Try clearing the filter above to see all brands under $genericName.",
                                icon = Icons.Default.Search
                            )
                        }
                    } else {
                        items(filteredBrands) { item ->
                            BrandResultCard(
                                item = item,
                                onAddClick = { onAddMedication(item) },
                                onViewAllBrands = null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenericSummaryCard(
    generic: CatalogGenericSummary,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = generic.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusChip(
                    text = "${generic.brandCount} brands",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (generic.indication.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = generic.indication,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GenericMonographCard(
    generic: CatalogGenericSummary,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Generic Monograph & Clinical Info",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            if (generic.indication.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Indications: ${generic.indication}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (expanded) {
                if (generic.dose.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Dosage:\n${generic.dose}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (generic.sideEffect.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Side Effects: ${generic.sideEffect}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (generic.contraIndication.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Contraindications: ${generic.contraIndication}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandResultCard(
    item: CatalogMedicineItem,
    onAddClick: () -> Unit,
    onViewAllBrands: (() -> Unit)?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.brand,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusChip(
                    text = item.source,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Generic: ${item.generic}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            val meta = listOf(item.strength, item.dosageForm, item.manufacturer)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.price.isNotBlank() || item.substances.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.price.isNotBlank()) {
                        StatusChip(
                            text = "Unit: ${item.price}",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    item.substances.take(2).forEach { sub ->
                        StatusChip(
                            text = sub,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add to My Meds")
                }

                if (onViewAllBrands != null) {
                    TextButton(onClick = onViewAllBrands) {
                        Text("All Brands")
                    }
                }
            }
        }
    }
}

private fun navigateToAddMed(navController: NavController, item: CatalogMedicineItem) {
    val encodedName = Uri.encode(item.brand)
    val dosageDetail = listOf(item.strength, item.dosageForm)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { item.generic }
    val encodedDosage = Uri.encode(dosageDetail)
    navController.navigate("add_medication?name=$encodedName&dosage=$encodedDosage")
}
