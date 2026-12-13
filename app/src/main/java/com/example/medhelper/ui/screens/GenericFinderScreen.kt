package com.example.medhelper.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.SkeletonCardPlaceholder
import com.example.medhelper.ui.components.StatusChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private data class LiveMedicineResult(
    val brand: String,
    val generic: String,
    val strengthOrRoute: String,
    val manufacturer: String,
    val substances: List<String>
)

private val drugHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
}

private suspend fun searchMedicinesLive(rawQuery: String): Result<List<LiveMedicineResult>> = withContext(Dispatchers.IO) {
    runCatching {
        val term = rawQuery.trim()
        val encoded = URLEncoder.encode(term, "UTF-8")
        val results = mutableListOf<LiveMedicineResult>()

        // 1. Query OpenFDA Drug Label API
        val fdaUrl = "https://api.fda.gov/drug/label.json?search=openfda.brand_name:$encoded+openfda.generic_name:$encoded&limit=10"
        val fdaResp = drugHttpClient.newCall(Request.Builder().url(fdaUrl).build()).execute()
        fdaResp.use { resp ->
            if (resp.isSuccessful) {
                val bodyStr = resp.body()?.string().orEmpty()
                val arr = JSONObject(bodyStr).optJSONArray("results") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val openfda = arr.optJSONObject(i)?.optJSONObject("openfda") ?: continue
                    val brand = openfda.optJSONArray("brand_name")?.optString(0).orEmpty()
                    val generic = openfda.optJSONArray("generic_name")?.optString(0).orEmpty()
                    if (brand.isBlank() && generic.isBlank()) continue
                    val mfr = openfda.optJSONArray("manufacturer_name")?.optString(0).orEmpty()
                    val route = openfda.optJSONArray("route")?.optString(0).orEmpty()
                    val form = openfda.optJSONArray("dosage_form")?.optString(0).orEmpty()
                    val subsJson = openfda.optJSONArray("substance_name")
                    val substances = buildList {
                        if (subsJson != null) {
                            for (j in 0 until minOf(subsJson.length(), 4)) {
                                add(subsJson.optString(j))
                            }
                        }
                    }
                    results.add(
                        LiveMedicineResult(
                            brand = brand.ifBlank { generic },
                            generic = generic.ifBlank { "Unspecified generic" },
                            strengthOrRoute = listOf(form, route).filter { it.isNotBlank() }.joinToString(" • "),
                            manufacturer = mfr.ifBlank { "FDA Registered" },
                            substances = substances
                        )
                    )
                }
            }
        }

        // 2. Fallback / Supplement via NIH NLM ClinicalTables RxTerms API
        if (results.isEmpty()) {
            val rxUrl = "https://clinicaltables.nlm.nih.gov/api/rxterms/v3/search?terms=$encoded&ef=STRENGTHS_AND_FORMS,DISPLAY_NAME_SYNONYM&maxList=10"
            val rxResp = drugHttpClient.newCall(Request.Builder().url(rxUrl).build()).execute()
            rxResp.use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body()?.string().orEmpty())
                    val names = arr.optJSONArray(1) ?: JSONArray()
                    val extras = arr.optJSONObject(2)
                    val strengthsArr = extras?.optJSONArray("STRENGTHS_AND_FORMS")
                    for (i in 0 until names.length()) {
                        val name = names.optString(i)
                        val strengths = mutableListOf<String>()
                        val inner = strengthsArr?.optJSONArray(i)
                        if (inner != null) {
                            for (j in 0 until minOf(inner.length(), 3)) {
                                strengths.add(inner.optString(j))
                            }
                        }
                        results.add(
                            LiveMedicineResult(
                                brand = name,
                                generic = name.substringBefore(" (").trim(),
                                strengthOrRoute = strengths.firstOrNull().orEmpty(),
                                manufacturer = "NIH RxTerms",
                                substances = strengths.drop(1)
                            )
                        )
                    }
                }
            }
        }

        results.distinctBy { "${it.brand.lowercase()}|${it.generic.lowercase()}" }
    }
}

@Composable
fun GenericFinderScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<LiveMedicineResult>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            errorMsg = null
            hasSearched = false
            isLoading = false
            return@LaunchedEffect
        }
        delay(450)
        isLoading = true
        errorMsg = null
        val outcome = searchMedicinesLive(trimmed)
        isLoading = false
        hasSearched = true
        outcome.onSuccess { list ->
            results = list
        }.onFailure { err ->
            results = emptyList()
            errorMsg = err.message ?: "Unable to fetch medicine catalog. Check your internet connection."
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "Generic Finder",
                subtitle = "Live OpenFDA & NIH RxTerms lookup",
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
                placeholder = { Text("Type medicine name (min 2 chars)...") },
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isLoading -> {
                        items(3) {
                            SkeletonCardPlaceholder(height = 96.dp)
                        }
                    }
                    errorMsg != null -> {
                        item {
                            EmptyStateCard(
                                title = "Lookup unavailable",
                                description = errorMsg.orEmpty(),
                                icon = Icons.Default.Search
                            )
                        }
                    }
                    !hasSearched -> {
                        item {
                            EmptyStateCard(
                                title = "Search Generic & Brand Names",
                                description = "Enter a brand or generic medicine name above to query active ingredients, strengths, and manufacturers live.",
                                icon = Icons.Default.Search
                            )
                        }
                    }
                    results.isEmpty() -> {
                        item {
                            EmptyStateCard(
                                title = "No matching medicine found",
                                description = "Try searching by active generic ingredient (e.g., acetaminophen, omeprazole, amoxicillin).",
                                icon = Icons.Default.Search
                            )
                        }
                    }
                    else -> {
                        items(results) { item ->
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
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        StatusChip(
                                            text = item.manufacturer,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val detail = listOf(item.generic, item.strengthOrRoute)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    Text(
                                        text = "Generic: $detail",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (item.substances.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            item.substances.take(2).forEach { sub ->
                                                StatusChip(
                                                    text = sub,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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
        }
    }
}
