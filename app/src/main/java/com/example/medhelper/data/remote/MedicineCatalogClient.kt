package com.example.medhelper.data.remote

import android.content.Context
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class CatalogGenericSummary(
    val name: String,
    val brandCount: Int,
    val indication: String = "",
    val dose: String = "",
    val sideEffect: String = "",
    val contraIndication: String = "",
    val source: String = "DGDA BD"
)

data class CatalogMedicineItem(
    val brand: String,
    val generic: String,
    val strength: String = "",
    val dosageForm: String = "",
    val manufacturer: String = "",
    val price: String = "",
    val source: String = "DGDA BD",
    val substances: List<String> = emptyList()
)

data class CatalogSearchResult(
    val generics: List<CatalogGenericSummary>,
    val brands: List<CatalogMedicineItem>,
    val activeSources: List<String>
)

data class GenericDetailResult(
    val generic: CatalogGenericSummary,
    val brands: List<CatalogMedicineItem>,
    val activeSources: List<String>
)

object MedicineCatalogClient {
    private const val BACKEND_BASE_URL = "https://medhelper-virid.vercel.app"

    private val backendHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    private val externalHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    private data class IndexedBrand(
        val item: CatalogMedicineItem,
        val brandLower: String,
        val genericLower: String,
        val lowPriority: Boolean
    )

    private data class IndexedGeneric(
        val summary: CatalogGenericSummary,
        val nameLower: String
    )

    private data class BundledCatalog(
        val generics: List<CatalogGenericSummary>,
        val indexedGenerics: List<IndexedGeneric>,
        val indexedBrands: List<IndexedBrand>,
        val genericByLower: Map<String, CatalogGenericSummary>,
        val brandsByGenericLower: Map<String, List<CatalogMedicineItem>>
    )

    @Volatile
    private var cachedCatalog: BundledCatalog? = null
    private val cacheLock = Any()

    // Remember if deployed backend does not expose /api/catalog/* (e.g. HTTP 404) so searches never stall waiting on 404s.
    @Volatile
    private var cloudCatalogSupported: Boolean = true

    private fun openCatalogReader(context: Context): JsonReader? {
        runCatching {
            val stream = context.assets.open("bd_catalog.json")
            return JsonReader(InputStreamReader(stream, Charsets.UTF_8))
        }
        runCatching {
            val stream = GZIPInputStream(context.assets.open("bd_catalog.json.gz"))
            return JsonReader(InputStreamReader(stream, Charsets.UTF_8))
        }
        return null
    }

    private fun readStringSafe(reader: JsonReader): String =
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull()
            ""
        } else {
            reader.nextString()
        }

    private fun readIntSafe(reader: JsonReader): Int =
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull()
            0
        } else {
            runCatching { reader.nextInt() }.getOrElse {
                reader.skipValue()
                0
            }
        }

    private fun getOrLoadBundledCatalog(context: Context): BundledCatalog {
        cachedCatalog?.let { return it }
        synchronized(cacheLock) {
            cachedCatalog?.let { return it }
            val reader = openCatalogReader(context)
                ?: return BundledCatalog(emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap())

            val genericsList = ArrayList<CatalogGenericSummary>(1800)
            val indexedGenerics = ArrayList<IndexedGeneric>(1800)
            val genericByLower = HashMap<String, CatalogGenericSummary>(2400)
            val indexedBrands = ArrayList<IndexedBrand>(22000)
            val brandsByGenericLower = HashMap<String, MutableList<CatalogMedicineItem>>(2400)

            runCatching {
                reader.use { r ->
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "generics" -> {
                                r.beginArray()
                                while (r.hasNext()) {
                                    var name = ""
                                    var count = 0
                                    var ind = ""
                                    var dose = ""
                                    var se = ""
                                    var ci = ""
                                    r.beginObject()
                                    while (r.hasNext()) {
                                        when (r.nextName()) {
                                            "n" -> name = readStringSafe(r)
                                            "c" -> count = readIntSafe(r)
                                            "ind" -> ind = readStringSafe(r)
                                            "dose" -> dose = readStringSafe(r)
                                            "se" -> se = readStringSafe(r)
                                            "ci" -> ci = readStringSafe(r)
                                            else -> r.skipValue()
                                        }
                                    }
                                    r.endObject()
                                    if (name.isNotBlank()) {
                                        val lower = name.lowercase()
                                        val g = CatalogGenericSummary(
                                            name = name,
                                            brandCount = count,
                                            indication = ind,
                                            dose = dose,
                                            sideEffect = se,
                                            contraIndication = ci,
                                            source = "DGDA BD"
                                        )
                                        genericsList.add(g)
                                        indexedGenerics.add(IndexedGeneric(g, lower))
                                        genericByLower[lower] = g
                                    }
                                }
                                r.endArray()
                            }

                            "brands" -> {
                                r.beginArray()
                                while (r.hasNext()) {
                                    var brand = ""
                                    var generic = ""
                                    var strength = ""
                                    var dosageForm = ""
                                    var manufacturer = ""
                                    var price = ""
                                    r.beginObject()
                                    while (r.hasNext()) {
                                        when (r.nextName()) {
                                            "b" -> brand = readStringSafe(r)
                                            "g" -> generic = readStringSafe(r)
                                            "s" -> strength = readStringSafe(r)
                                            "d" -> dosageForm = readStringSafe(r)
                                            "m" -> manufacturer = readStringSafe(r)
                                            "p" -> price = readStringSafe(r)
                                            else -> r.skipValue()
                                        }
                                    }
                                    r.endObject()
                                    if (brand.isNotBlank() && generic.isNotBlank()) {
                                        val item = CatalogMedicineItem(
                                            brand = brand,
                                            generic = generic,
                                            strength = strength,
                                            dosageForm = dosageForm,
                                            manufacturer = manufacturer,
                                            price = price,
                                            source = "DGDA BD"
                                        )
                                        val gLower = generic.lowercase()
                                        val lowPri = strength.contains("100 %") ||
                                            dosageForm.contains("powder for", ignoreCase = true)
                                        indexedBrands.add(IndexedBrand(item, brand.lowercase(), gLower, lowPri))
                                        brandsByGenericLower.getOrPut(gLower) { ArrayList(8) }.add(item)
                                    }
                                }
                                r.endArray()
                            }

                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                }
            }

            return BundledCatalog(
                generics = genericsList,
                indexedGenerics = indexedGenerics,
                indexedBrands = indexedBrands,
                genericByLower = genericByLower,
                brandsByGenericLower = brandsByGenericLower
            ).also { cachedCatalog = it }
        }
    }

    suspend fun prewarmCatalog(context: Context) {
        withContext(Dispatchers.IO) {
            getOrLoadBundledCatalog(context)
        }
    }

    suspend fun getPopularGenerics(context: Context, limit: Int = 25): List<CatalogGenericSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Return bundled BD catalog immediately for instant UI startup
                val local = getOrLoadBundledCatalog(context).generics.take(limit)
                if (local.isNotEmpty()) return@runCatching local

                if (cloudCatalogSupported) {
                    val url = "$BACKEND_BASE_URL/api/catalog/generics?limit=$limit"
                    backendHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                        if (resp.code() == 404 || resp.code() == 410) {
                            cloudCatalogSupported = false
                        } else if (resp.isSuccessful) {
                            val obj = JSONObject(resp.body()?.string().orEmpty())
                            val parsed = parseGenericsArray(obj.optJSONArray("generics"), "Cloud Catalog")
                            if (parsed.isNotEmpty()) return@runCatching parsed
                        }
                    }
                }
                emptyList()
            }.getOrElse { emptyList() }
        }

    /** Fast offline search (~5-20ms once catalog is loaded) so results appear immediately while typing. */
    suspend fun searchLocalCatalog(context: Context, rawQuery: String): CatalogSearchResult =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.isEmpty()) return@withContext CatalogSearchResult(emptyList(), emptyList(), emptyList())
            val (generics, brands, source) = searchBundledLocal(context, query)
            val activeSources = if (generics.isNotEmpty() || brands.isNotEmpty()) listOf(source) else emptyList()
            CatalogSearchResult(generics = generics, brands = brands, activeSources = activeSources)
        }

    /** Parallel global enrichment (Cloud + OpenFDA + NIH RxNorm + NIH RxTerms all concurrent). */
    suspend fun searchGlobalEnrichment(rawQuery: String): CatalogSearchResult =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.isEmpty()) return@withContext CatalogSearchResult(emptyList(), emptyList(), emptyList())
            val encoded = URLEncoder.encode(query, "UTF-8")

            coroutineScope {
                val cloudDeferred = async { fetchCloudSearchIfSupported(encoded) }
                val globalDeferred = async { searchGlobalOfficialApis(encoded) }

                val (cloudGenerics, cloudBrands) = cloudDeferred.await()
                val (globalBrands, globalSources) = globalDeferred.await()

                val generics = linkedMapOf<String, CatalogGenericSummary>()
                cloudGenerics.forEach { generics[it.name.lowercase()] = it }
                globalBrands.forEach { item ->
                    val gKey = item.generic.lowercase()
                    if (item.generic.isNotBlank() &&
                        !item.generic.equals("Unspecified generic", ignoreCase = true) &&
                        !generics.containsKey(gKey)
                    ) {
                        generics[gKey] = CatalogGenericSummary(
                            name = item.generic,
                            brandCount = globalBrands.count { it.generic.equals(item.generic, ignoreCase = true) },
                            source = item.source
                        )
                    }
                }

                val mergedBrands = (cloudBrands + globalBrands).distinctBy {
                    "${it.brand}|${it.generic}|${it.strength}|${it.dosageForm}".lowercase()
                }
                val sources = buildList {
                    if (cloudGenerics.isNotEmpty() || cloudBrands.isNotEmpty()) add("Cloud Catalog")
                    addAll(globalSources)
                }.distinct()

                CatalogSearchResult(
                    generics = generics.values.take(12),
                    brands = mergedBrands.take(35),
                    activeSources = sources
                )
            }
        }

    fun mergeSearchResults(primary: CatalogSearchResult, extra: CatalogSearchResult): CatalogSearchResult {
        val mergedGenerics = linkedMapOf<String, CatalogGenericSummary>()
        primary.generics.forEach { mergedGenerics[it.name.lowercase()] = it }
        extra.generics.forEach { mergedGenerics.putIfAbsent(it.name.lowercase(), it) }

        val mergedBrands = ArrayList<CatalogMedicineItem>(primary.brands.size + extra.brands.size)
        val seen = HashSet<String>(primary.brands.size + extra.brands.size)
        for (item in primary.brands + extra.brands) {
            val key = "${item.brand}|${item.generic}|${item.strength}|${item.dosageForm}".lowercase()
            if (seen.add(key)) mergedBrands.add(item)
        }
        return CatalogSearchResult(
            generics = mergedGenerics.values.take(12),
            brands = mergedBrands.take(40),
            activeSources = (primary.activeSources + extra.activeSources).distinct()
        )
    }

    suspend fun searchMedicines(context: Context, rawQuery: String): Result<CatalogSearchResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                coroutineScope {
                    val localDeferred = async { searchLocalCatalog(context, rawQuery) }
                    val globalDeferred = async { searchGlobalEnrichment(rawQuery) }
                    mergeSearchResults(localDeferred.await(), globalDeferred.await())
                }
            }
        }

    suspend fun loadGenericDetail(context: Context, genericName: String): Result<GenericDetailResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = genericName.trim()
                val targetLower = cleanName.lowercase()

                // 1. Instant local index lookup (<5ms)
                val bundled = getOrLoadBundledCatalog(context)
                val summary = bundled.genericByLower[targetLower]
                    ?: bundled.indexedGenerics.firstOrNull { it.nameLower.contains(targetLower) }?.summary
                    ?: CatalogGenericSummary(name = cleanName, brandCount = 0)
                val exactLower = summary.name.lowercase()
                val bdBrands = bundled.brandsByGenericLower[exactLower].orEmpty()

                if (bdBrands.isNotEmpty()) {
                    return@runCatching GenericDetailResult(
                        generic = summary.copy(brandCount = bdBrands.size),
                        brands = bdBrands,
                        activeSources = listOf("DGDA BD")
                    )
                }

                // 2. Cloud Catalog API if supported
                val encoded = URLEncoder.encode(cleanName, "UTF-8")
                if (cloudCatalogSupported) {
                    try {
                        val url = "$BACKEND_BASE_URL/api/catalog/generic?name=$encoded&limit=350"
                        backendHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                            if (resp.code() == 404 || resp.code() == 410) {
                                cloudCatalogSupported = false
                            } else if (resp.isSuccessful) {
                                val obj = JSONObject(resp.body()?.string().orEmpty())
                                val genObj = obj.optJSONObject("generic")
                                val brandsArr = obj.optJSONArray("brands")
                                if (genObj != null && brandsArr != null) {
                                    val cloudSummary = parseGenericObj(genObj, "Cloud Catalog")
                                    val brands = parseBrandsArray(brandsArr, "DGDA BD")
                                    if (brands.isNotEmpty()) {
                                        return@runCatching GenericDetailResult(
                                            generic = cloudSummary,
                                            brands = brands,
                                            activeSources = listOf("Cloud Catalog")
                                        )
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {
                    }
                }

                // 3. Global OpenFDA + RxNorm + RxTerms in parallel for non-BD generics
                val (globalBrands, globalSources) = searchGlobalOfficialApis(encoded)
                GenericDetailResult(
                    generic = summary.copy(brandCount = globalBrands.size),
                    brands = globalBrands,
                    activeSources = globalSources.ifEmpty { listOf("OpenFDA", "NIH RxNorm") }
                )
            }
        }

    private fun fetchCloudSearchIfSupported(
        encodedQuery: String
    ): Pair<List<CatalogGenericSummary>, List<CatalogMedicineItem>> {
        if (!cloudCatalogSupported) return emptyList<CatalogGenericSummary>() to emptyList()
        try {
            val url = "$BACKEND_BASE_URL/api/catalog/search?q=$encodedQuery&limit=30"
            backendHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (resp.code() == 404 || resp.code() == 410) {
                    cloudCatalogSupported = false
                    return emptyList<CatalogGenericSummary>() to emptyList()
                }
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body()?.string().orEmpty())
                    val generics = parseGenericsArray(obj.optJSONArray("generics"), "Cloud Catalog")
                    val brands = parseBrandsArray(obj.optJSONArray("brands"), "DGDA BD")
                    return generics to brands
                }
            }
        } catch (_: Exception) {
        }
        return emptyList<CatalogGenericSummary>() to emptyList()
    }

    private fun searchBundledLocal(
        context: Context,
        query: String
    ): Triple<List<CatalogGenericSummary>, List<CatalogMedicineItem>, String> {
        val bundled = getOrLoadBundledCatalog(context)
        val qLower = query.lowercase()

        fun matchScore(lower: String): Int = when {
            lower == qLower -> 0
            lower.startsWith(qLower) -> 1
            lower.contains(qLower) -> 2
            else -> 99
        }

        val matchedBrands = ArrayList<Pair<Int, CatalogMedicineItem>>(64)
        for (entry in bundled.indexedBrands) {
            val bScore = if (entry.brandLower.contains(qLower)) matchScore(entry.brandLower) else 99
            val gScore = if (entry.genericLower.contains(qLower)) matchScore(entry.genericLower) + 3 else 99
            val best = minOf(bScore, gScore)
            if (best < 99) {
                val penalty = if (entry.lowPriority) 2 else 0
                matchedBrands.add((best + penalty) to entry.item)
            }
        }

        val scoredBrands = matchedBrands
            .sortedWith(compareBy({ it.first }, { it.second.brand }, { it.second.strength }))
            .take(30)
            .map { it.second }

        val matchedGenericsMap = linkedMapOf<String, Pair<Int, CatalogGenericSummary>>()
        for (entry in bundled.indexedGenerics) {
            if (entry.nameLower.contains(qLower)) {
                matchedGenericsMap[entry.nameLower] = matchScore(entry.nameLower) to entry.summary
            }
        }
        for (b in scoredBrands) {
            val gKey = b.generic.lowercase()
            if (!matchedGenericsMap.containsKey(gKey)) {
                bundled.genericByLower[gKey]?.let { g ->
                    matchedGenericsMap[gKey] = 10 to g
                }
            }
        }
        val topGenerics = matchedGenericsMap.values
            .sortedWith(compareBy({ it.first }, { -it.second.brandCount }, { it.second.name }))
            .take(12)
            .map { it.second }

        return Triple(topGenerics, scoredBrands, "DGDA BD")
    }

    private suspend fun searchGlobalOfficialApis(encodedQuery: String): Pair<List<CatalogMedicineItem>, List<String>> =
        coroutineScope {
            // Run OpenFDA, NIH RxNorm, and NIH RxTerms all in parallel so total wait is max(one) instead of sum
            val fdaDeferred = async { fetchOpenFda(encodedQuery) }
            val rxNormDeferred = async { fetchRxNorm(encodedQuery) }
            val rxTermsDeferred = async { fetchRxTerms(encodedQuery) }

            val fdaList = fdaDeferred.await()
            val rxNormList = rxNormDeferred.await()
            val rxTermsList = rxTermsDeferred.await()

            val combined = ArrayList<CatalogMedicineItem>(fdaList.size + rxNormList.size + rxTermsList.size)
            combined.addAll(fdaList)
            combined.addAll(rxNormList)
            if (fdaList.isEmpty() && rxNormList.isEmpty()) {
                combined.addAll(rxTermsList)
            } else if (rxTermsList.isNotEmpty() && combined.size < 8) {
                combined.addAll(rxTermsList.take(4))
            }

            val sources = buildList {
                if (fdaList.isNotEmpty()) add("OpenFDA")
                if (rxNormList.isNotEmpty()) add("NIH RxNorm")
                if (rxTermsList.isNotEmpty() && combined.any { it.source == "NIH RxTerms" }) add("NIH RxTerms")
            }
            combined to sources
        }

    private fun fetchOpenFda(encoded: String): List<CatalogMedicineItem> {
        val list = mutableListOf<CatalogMedicineItem>()
        try {
            val url = "https://api.fda.gov/drug/label.json?search=openfda.brand_name:$encoded+openfda.generic_name:$encoded&limit=8"
            externalHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONObject(resp.body()?.string().orEmpty()).optJSONArray("results") ?: return emptyList()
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
                                val s = subsJson.optString(j)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    }
                    list.add(
                        CatalogMedicineItem(
                            brand = brand.ifBlank { generic },
                            generic = generic.ifBlank { "Unspecified generic" },
                            strength = route,
                            dosageForm = form,
                            manufacturer = mfr.ifBlank { "FDA Registered" },
                            source = "OpenFDA",
                            substances = substances
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun fetchRxNorm(encoded: String): List<CatalogMedicineItem> {
        val list = mutableListOf<CatalogMedicineItem>()
        try {
            val url = "https://rxnav.nlm.nih.gov/REST/drugs.json?name=$encoded"
            externalHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val drugGroup = JSONObject(resp.body()?.string().orEmpty()).optJSONObject("drugGroup") ?: return emptyList()
                val groups = drugGroup.optJSONArray("conceptGroup") ?: return emptyList()
                for (i in 0 until groups.length()) {
                    val grp = groups.optJSONObject(i) ?: continue
                    val tty = grp.optString("tty")
                    if (tty != "SBD" && tty != "SCD") continue
                    val props = grp.optJSONArray("conceptProperties") ?: continue
                    for (j in 0 until minOf(props.length(), 6)) {
                        val prop = props.optJSONObject(j) ?: continue
                        val fullName = prop.optString("name").trim()
                        val synonym = prop.optString("synonym").trim()
                        if (fullName.isBlank()) continue
                        val brandMatch = Regex("\\[(.+?)]").find(fullName)?.groupValues?.getOrNull(1)
                        val cleanGeneric = fullName.replace(Regex("\\s*\\[.+?]"), "").trim()
                        list.add(
                            CatalogMedicineItem(
                                brand = brandMatch ?: synonym.ifBlank { fullName },
                                generic = cleanGeneric,
                                dosageForm = if (tty == "SBD") "Branded" else "Generic",
                                manufacturer = "NIH RxNorm",
                                source = "NIH RxNorm"
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun fetchRxTerms(encoded: String): List<CatalogMedicineItem> {
        val list = mutableListOf<CatalogMedicineItem>()
        try {
            val url = "https://clinicaltables.nlm.nih.gov/api/rxterms/v3/search?terms=$encoded&ef=STRENGTHS_AND_FORMS,DISPLAY_NAME_SYNONYM&maxList=8"
            externalHttpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONArray(resp.body()?.string().orEmpty())
                val names = arr.optJSONArray(1) ?: JSONArray()
                val extras = arr.optJSONObject(2)
                val strengthsArr = extras?.optJSONArray("STRENGTHS_AND_FORMS")
                for (i in 0 until names.length()) {
                    val name = names.optString(i)
                    val inner = strengthsArr?.optJSONArray(i)
                    val firstStrength = inner?.optString(0).orEmpty()
                    list.add(
                        CatalogMedicineItem(
                            brand = name,
                            generic = name.substringBefore(" (").trim(),
                            strength = firstStrength,
                            manufacturer = "NIH RxTerms",
                            source = "NIH RxTerms"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun parseGenericObj(obj: JSONObject, defaultSrc: String): CatalogGenericSummary =
        CatalogGenericSummary(
            name = obj.optString("n"),
            brandCount = obj.optInt("c", 0),
            indication = obj.optString("ind"),
            dose = obj.optString("dose"),
            sideEffect = obj.optString("se"),
            contraIndication = obj.optString("ci"),
            source = obj.optString("src").ifBlank { defaultSrc }
        )

    private fun parseGenericsArray(arr: JSONArray?, defaultSrc: String): List<CatalogGenericSummary> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val g = parseGenericObj(obj, defaultSrc)
                if (g.name.isNotBlank()) add(g)
            }
        }
    }

    private fun parseBrandsArray(arr: JSONArray?, defaultSrc: String): List<CatalogMedicineItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val b = obj.optString("b")
                val g = obj.optString("g")
                if (b.isBlank() || g.isBlank()) continue
                add(
                    CatalogMedicineItem(
                        brand = b,
                        generic = g,
                        strength = obj.optString("s"),
                        dosageForm = obj.optString("d"),
                        manufacturer = obj.optString("m"),
                        price = obj.optString("p"),
                        source = obj.optString("src").ifBlank { defaultSrc }
                    )
                )
            }
        }
    }
}
