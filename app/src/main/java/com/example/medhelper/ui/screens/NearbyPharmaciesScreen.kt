package com.example.medhelper.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.SkeletonCardPlaceholder
import com.example.medhelper.ui.components.StatusChip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class OsmPharmacy(
    val id: Long,
    val name: String,
    val address: String,
    val phone: String,
    val openingHours: String,
    val isOpen247: Boolean,
    val lat: Double,
    val lon: Double,
    val distanceKm: Double
)

private val osmHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private suspend fun resolveDeviceLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    val candidateProviders = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
    }.filter {
        try {
            lm.isProviderEnabled(it)
        } catch (_: Exception) {
            false
        }
    }

    val bestLastKnown = candidateProviders
        .mapNotNull { provider ->
            try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            }
        }
        .maxByOrNull { it.time }

    if (bestLastKnown != null && System.currentTimeMillis() - bestLastKnown.time < 600_000L) {
        return bestLastKnown
    }

    val activeProvider = candidateProviders.firstOrNull { it != LocationManager.PASSIVE_PROVIDER }
        ?: return bestLastKnown

    val timeoutMs = if (bestLastKnown != null) 2_500L else 5_000L
    val fresh = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine<Location?> { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    lm.getCurrentLocation(activeProvider, signal, context.mainExecutor) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                try {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(activeProvider, listener, Looper.getMainLooper())
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    return fresh ?: bestLastKnown
}

private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * earthRadiusKm * atan2(sqrt(a), sqrt(1 - a))
}

private suspend fun fetchOsmPharmacies(
    lat: Double,
    lon: Double,
    radiusMeters: Int
): Result<List<OsmPharmacy>> = withContext(Dispatchers.IO) {
    runCatching {
        val radiusKm = radiusMeters / 1000.0
        val results = mutableListOf<OsmPharmacy>()
        var lastError: Exception? = null

        val latDelta = radiusKm / 111.0
        val lonDelta = radiusKm / (111.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.2))
        val left = lon - lonDelta
        val right = lon + lonDelta
        val top = lat + latDelta
        val bottom = lat - latDelta

        // 1 & 2. Run Nominatim (bounded box with opening_hours) + Photon in parallel for <1s load
        coroutineScope {
            val nominatimJob = async {
                val list = mutableListOf<OsmPharmacy>()
                try {
                    val nominatimUrl = String.format(
                        Locale.US,
                        "https://nominatim.openstreetmap.org/search?format=jsonv2&q=pharmacy&viewbox=%.5f,%.5f,%.5f,%.5f&bounded=1&limit=35&extratags=1&addressdetails=1",
                        left, top, right, bottom
                    )
                    val req = Request.Builder()
                        .url(nominatimUrl)
                        .header("User-Agent", "MedHelperAndroidApp/1.0 (CSE489)")
                        .build()
                    osmHttpClient.newCall(req).execute().use { resp ->
                        val body = resp.body()?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("[")) {
                            val arr = JSONArray(body)
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val pLat = obj.optString("lat").toDoubleOrNull() ?: continue
                                val pLon = obj.optString("lon").toDoubleOrNull() ?: continue
                                val dist = haversineKm(lat, lon, pLat, pLon)
                                if (dist > radiusKm) continue

                                val extra = obj.optJSONObject("extratags") ?: JSONObject()
                                val addrObj = obj.optJSONObject("address") ?: JSONObject()
                                val rawName = obj.optString("name").ifBlank {
                                    obj.optString("display_name").substringBefore(",").trim()
                                }
                                val road = addrObj.optString("road")
                                val suburb = addrObj.optString("suburb").ifBlank {
                                    addrObj.optString("neighbourhood").ifBlank { addrObj.optString("city") }
                                }
                                val shortAddr = listOf(road, suburb).filter { it.isNotBlank() }.joinToString(", ")
                                    .ifBlank { obj.optString("display_name").split(",").take(2).joinToString(", ").trim() }

                                val hours = extra.optString("opening_hours")
                                val is247 = hours.contains("24/7", ignoreCase = true) ||
                                    rawName.contains("24", ignoreCase = true)
                                val phone = extra.optString("phone").ifBlank { extra.optString("contact:phone") }

                                list.add(
                                    OsmPharmacy(
                                        id = obj.optLong("place_id", i.toLong()),
                                        name = rawName.ifBlank { "Pharmacy" },
                                        address = shortAddr.ifBlank { String.format(Locale.US, "%.4f, %.4f", pLat, pLon) },
                                        phone = phone,
                                        openingHours = hours,
                                        isOpen247 = is247,
                                        lat = pLat,
                                        lon = pLon,
                                        distanceKm = dist
                                    )
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    lastError = e
                }
                list
            }

            val photonJob = async {
                val list = mutableListOf<OsmPharmacy>()
                try {
                    val photonUrl = String.format(
                        Locale.US,
                        "https://photon.komoot.io/api/?q=pharmacy&lat=%.5f&lon=%.5f&limit=25",
                        lat, lon
                    )
                    val req = Request.Builder()
                        .url(photonUrl)
                        .header("User-Agent", "MedHelperAndroidApp/1.0 (CSE489)")
                        .build()
                    osmHttpClient.newCall(req).execute().use { resp ->
                        val body = resp.body()?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("{")) {
                            val features = JSONObject(body).optJSONArray("features") ?: JSONArray()
                            for (i in 0 until features.length()) {
                                val f = features.optJSONObject(i) ?: continue
                                val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                                val pLon = coords.optDouble(0)
                                val pLat = coords.optDouble(1)
                                if (pLat.isNaN() || pLon.isNaN()) continue
                                val dist = haversineKm(lat, lon, pLat, pLon)
                                if (dist > radiusKm) continue

                                val props = f.optJSONObject("properties") ?: JSONObject()
                                val name = props.optString("name").ifBlank { "Pharmacy" }
                                val addr = listOf(props.optString("street"), props.optString("district"), props.optString("city"))
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                list.add(
                                    OsmPharmacy(
                                        id = props.optLong("osm_id", 100_000L + i),
                                        name = name,
                                        address = addr.ifBlank { String.format(Locale.US, "%.4f, %.4f", pLat, pLon) },
                                        phone = "",
                                        openingHours = "",
                                        isOpen247 = name.contains("24", ignoreCase = true),
                                        lat = pLat,
                                        lon = pLon,
                                        distanceKm = dist
                                    )
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (lastError == null) lastError = e
                }
                list
            }

            results.addAll(nominatimJob.await())
            results.addAll(photonJob.await())
        }

        // 3. Fallback via Overpass API (JSON-validated so XML errors never parse as JSON)
        if (results.isEmpty()) {
            val query = """
                [out:json][timeout:10];
                (
                  node["amenity"="pharmacy"](around:$radiusMeters,$lat,$lon);
                  way["amenity"="pharmacy"](around:$radiusMeters,$lat,$lon);
                );
                out center 35;
            """.trimIndent()
            val formBody = "data=" + URLEncoder.encode(query, "UTF-8")
            val mediaType = MediaType.parse("application/x-www-form-urlencoded")
            val endpoints = listOf(
                "https://overpass-api.de/api/interpreter",
                "https://overpass.kumi.systems/api/interpreter"
            )
            for (url in endpoints) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "MedHelperAndroidApp/1.0 (CSE489)")
                        .post(RequestBody.create(mediaType, formBody))
                        .build()
                    osmHttpClient.newCall(req).execute().use { resp ->
                        val body = resp.body()?.string()?.trim().orEmpty()
                        if (resp.isSuccessful && body.startsWith("{")) {
                            val elements = JSONObject(body).optJSONArray("elements") ?: JSONArray()
                            for (i in 0 until elements.length()) {
                                val el = elements.optJSONObject(i) ?: continue
                                val tags = el.optJSONObject("tags") ?: JSONObject()
                                val center = el.optJSONObject("center")
                                val pLat = if (el.has("lat")) el.optDouble("lat") else center?.optDouble("lat") ?: continue
                                val pLon = if (el.has("lon")) el.optDouble("lon") else center?.optDouble("lon") ?: continue
                                if (pLat.isNaN() || pLon.isNaN()) continue
                                val hours = tags.optString("opening_hours")
                                results.add(
                                    OsmPharmacy(
                                        id = el.optLong("id", i.toLong()),
                                        name = tags.optString("name").ifBlank { "Pharmacy" },
                                        address = tags.optString("addr:street").ifBlank { String.format(Locale.US, "%.4f, %.4f", pLat, pLon) },
                                        phone = tags.optString("phone"),
                                        openingHours = hours,
                                        isOpen247 = hours.contains("24/7", ignoreCase = true),
                                        lat = pLat,
                                        lon = pLon,
                                        distanceKm = haversineKm(lat, lon, pLat, pLon)
                                    )
                                )
                            }
                        }
                    }
                    if (results.isNotEmpty()) break
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }

        if (results.isEmpty() && lastError != null) {
            throw lastError!!
        }

        results
            .distinctBy { "${it.name.lowercase()}|${String.format(Locale.US, "%.4f,%.4f", it.lat, it.lon)}" }
            .sortedBy { it.distanceKm }
    }
}

private fun buildLeafletHtml(
    userLat: Double,
    userLon: Double,
    pharmacies: List<OsmPharmacy>,
    initialSelectedId: Long?
): String {
    val markersJson = JSONArray().apply {
        pharmacies.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("address", p.address)
                    put("hours", if (p.isOpen247) "Open 24/7" else p.openingHours.ifBlank { "Hours unlisted" })
                    put("dist", String.format(Locale.US, "%.2f km", p.distanceKm))
                    put("lat", p.lat)
                    put("lon", p.lon)
                    put("is247", p.isOpen247)
                    put("selected", p.id == initialSelectedId)
                }
            )
        }
    }.toString()

    return """
<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <link rel="stylesheet" href="leaflet/leaflet.css" />
  <script src="leaflet/leaflet.js"></script>
  <style>
    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #e8efed; font-family: sans-serif; }
    .popup-title { font-weight: 700; font-size: 13px; color: #0f172a; margin-bottom: 2px; }
    .popup-sub { font-size: 11px; color: #475569; }
    .leaflet-control-attribution {
      font-size: 9px !important;
      padding: 1px 8px 2px 6px !important;
      margin-right: 10px !important;
      margin-bottom: 4px !important;
      border-radius: 8px !important;
      background: rgba(255,255,255,0.85) !important;
    }
  </style>
</head>
<body>
  <div id="map"></div>
  <script>
    function esc(s) {
      return String(s || '').replace(/[&<>"']/g, function(c) {
        return ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[c];
      });
    }
    var map = L.map('map', { zoomControl: false }).setView([$userLat, $userLon], 15);
    L.control.zoom({ position: 'bottomleft' }).addTo(map);
    map.attributionControl.setPrefix(false);
    var osmLayer = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap'
    });
    var cartoFallback = L.tileLayer('https://a.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap &copy; CARTO'
    });
    var fallbackApplied = false;
    osmLayer.on('tileerror', function() {
      if (!fallbackApplied) {
        fallbackApplied = true;
        map.removeLayer(osmLayer);
        cartoFallback.addTo(map);
      }
    });
    osmLayer.addTo(map);

    L.circleMarker([$userLat, $userLon], {
      radius: 9,
      color: '#ffffff',
      weight: 3,
      fillColor: '#0369a1',
      fillOpacity: 1
    }).addTo(map).bindPopup('<div class="popup-title">Your Location</div>');

    L.circle([$userLat, $userLon], {
      radius: 120,
      color: '#0369a1',
      weight: 1,
      fillColor: '#0369a1',
      fillOpacity: 0.14
    }).addTo(map);

    var markers = {};
    var markerMeta = {};
    var currentSelectedId = null;
    var items = $markersJson;

    function applyMarkerStyle(id, selected) {
      var m = markers[id];
      var meta = markerMeta[id];
      if (!m || !meta) return;
      m.setStyle({
        radius: selected ? 11 : 8,
        fillColor: selected ? '#be123c' : (meta.is247 ? '#047857' : '#0f766e')
      });
    }

    items.forEach(function(p) {
      var fill = p.selected ? '#be123c' : (p.is247 ? '#047857' : '#0f766e');
      var m = L.circleMarker([p.lat, p.lon], {
        radius: p.selected ? 11 : 8,
        color: '#ffffff',
        weight: 2.5,
        fillColor: fill,
        fillOpacity: 0.95
      }).addTo(map);
      m.bindPopup(
        '<div class="popup-title">' + esc(p.name) + '</div>' +
        '<div class="popup-sub">' + esc(p.dist) + ' &bull; ' + esc(p.hours) + '</div>' +
        '<div class="popup-sub">' + esc(p.address) + '</div>'
      );
      m.on('click', function() {
        if (currentSelectedId !== null && currentSelectedId !== p.id) {
          applyMarkerStyle(currentSelectedId, false);
        }
        currentSelectedId = p.id;
        applyMarkerStyle(p.id, true);
        if (window.MedHelperMap && window.MedHelperMap.onSelectPharmacy) {
          window.MedHelperMap.onSelectPharmacy(String(p.id));
        }
      });
      markers[p.id] = m;
      markerMeta[p.id] = p;
      if (p.selected) {
        currentSelectedId = p.id;
        m.openPopup();
      }
    });

    function focusPharmacy(id, lat, lon) {
      if (currentSelectedId !== null && currentSelectedId !== id) {
        applyMarkerStyle(currentSelectedId, false);
      }
      currentSelectedId = id;
      applyMarkerStyle(id, true);
      map.flyTo([lat, lon], 16, { duration: 0.45 });
      if (markers[id]) {
        markers[id].openPopup();
      }
    }
  </script>
</body>
</html>
    """.trimIndent()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbyPharmaciesScreen(
    navController: NavController,
    drawerState: DrawerState? = null,
    scope: CoroutineScope? = null
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    var userLocation by remember { mutableStateOf<Location?>(null) }
    var pharmacies by remember { mutableStateOf<List<OsmPharmacy>>(emptyList()) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var only247 by remember { mutableStateOf(false) }
    var radiusMeters by remember { mutableIntStateOf(3000) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var mapWebView by remember { mutableStateOf<WebView?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.any { it } || hasLocationPermission(context)
        if (hasPermission) {
            refreshTrigger += 1
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(hasPermission, radiusMeters, refreshTrigger) {
        if (!hasPermission) return@LaunchedEffect
        isLoading = true
        statusMessage = null
        val loc = resolveDeviceLocation(context)
        if (loc == null) {
            isLoading = false
            statusMessage = "Turn on device Location (GPS) and tap Refresh to load nearby pharmacies on OpenStreetMap."
            return@LaunchedEffect
        }
        userLocation = loc
        val outcome = fetchOsmPharmacies(loc.latitude, loc.longitude, radiusMeters)
        isLoading = false
        outcome.onSuccess { list ->
            pharmacies = list
            if (list.isNotEmpty()) {
                selectedId = list.first().id
            }
        }.onFailure { err ->
            statusMessage = err.message ?: "Unable to fetch OpenStreetMap pharmacy data."
        }
    }

    val filteredPharmacies = remember(pharmacies, only247) {
        if (only247) pharmacies.filter { it.isOpen247 } else pharmacies
    }

    fun openExternalMapsSearch(query: String) {
        val loc = userLocation
        val geoUri = if (loc != null) {
            Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${Uri.encode(query)}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}")
            )
            try {
                context.startActivity(webIntent)
            } catch (_: Exception) {
                statusMessage = "No Maps or browser app available on this device."
            }
        }
    }

    fun openExternalDirections(pharmacy: OsmPharmacy) {
        val uri = Uri.parse("geo:${pharmacy.lat},${pharmacy.lon}?q=${pharmacy.lat},${pharmacy.lon}(${Uri.encode(pharmacy.name)})")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            openExternalMapsSearch("${pharmacy.lat},${pharmacy.lon}")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MedHelperTopBar(
                title = "Nearby Pharmacies",
                subtitle = "OpenStreetMap + External GPS Maps",
                showBack = drawerState == null,
                showBrandEmblem = drawerState != null,
                onBackClick = { navController.popBackStack() },
                onMenuClick = if (drawerState != null && scope != null) {
                    { scope.launch { drawerState.open() } }
                } else null,
                extraActions = {
                    Surface(
                        onClick = {
                            if (hasPermission) refreshTrigger += 1
                            else permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Location & Map",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val loc = userLocation
                if (!hasPermission) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Location Permission Needed for OpenStreetMap", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Allow location access to spot nearby pharmacies on the live OpenStreetMap view, or use the external Maps buttons below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Enable Location Access")
                            }
                        }
                    }
                } else if (loc == null && isLoading) {
                    SkeletonCardPlaceholder(height = 250.dp)
                } else if (loc != null) {
                    val mapHtml = remember(loc.latitude, loc.longitude, filteredPharmacies) {
                        buildLeafletHtml(loc.latitude, loc.longitude, filteredPharmacies, selectedId)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = true
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                    settings.userAgentString = "MedHelperAndroidApp/1.0 (CSE489)"
                                    webViewClient = WebViewClient()
                                    addJavascriptInterface(
                                        object {
                                            @JavascriptInterface
                                            fun onSelectPharmacy(idStr: String) {
                                                idStr.toLongOrNull()?.let { id ->
                                                    post { selectedId = id }
                                                }
                                            }
                                        },
                                        "MedHelperMap"
                                    )
                                    setOnTouchListener { v, event ->
                                        when (event.action) {
                                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                                v.parent?.requestDisallowInterceptTouchEvent(false)
                                        }
                                        false
                                    }
                                    mapWebView = this
                                }
                            },
                            update = { webView ->
                                if (webView.tag != mapHtml) {
                                    webView.tag = mapHtml
                                    webView.loadDataWithBaseURL(
                                        "file:///android_asset/",
                                        mapHtml,
                                        "text/html",
                                        "utf-8",
                                        null
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(22.dp))
                        )
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = only247,
                        onClick = { only247 = !only247 },
                        shape = RoundedCornerShape(50),
                        label = { Text("Open 24/7", fontWeight = FontWeight.Bold) }
                    )
                    listOf(1500 to "1.5 km", 3000 to "3 km", 5000 to "5 km").forEach { (meters, label) ->
                        FilterChip(
                            selected = radiusMeters == meters,
                            onClick = { radiusMeters = meters },
                            shape = RoundedCornerShape(50),
                            label = { Text(label, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("External GPS Maps Options", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { openExternalMapsSearch("pharmacy near me") },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nearest", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { openExternalMapsSearch("24 hour pharmacy near me") },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("24/7 Maps", maxLines = 1)
                            }
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (isLoading && filteredPharmacies.isEmpty()) {
                items(3) {
                    SkeletonCardPlaceholder(height = 88.dp)
                }
            } else if (hasPermission && userLocation != null && filteredPharmacies.isEmpty() && statusMessage == null) {
                item {
                    EmptyStateCard(
                        title = if (only247) "No 24/7 pharmacies tagged in radius" else "No pharmacies found in radius",
                        description = "Try expanding the search radius to 5 km, turning off 24/7 filter, or using External Maps above.",
                        icon = Icons.Default.Place
                    )
                }
            } else {
                items(filteredPharmacies, key = { it.id }) { pharmacy ->
                    val isSelected = pharmacy.id == selectedId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedId = pharmacy.id
                                mapWebView?.evaluateJavascript(
                                    "focusPharmacy(${pharmacy.id}, ${pharmacy.lat}, ${pharmacy.lon});",
                                    null
                                )
                            },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = pharmacy.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${pharmacy.address} • ${String.format(Locale.US, "%.2f km", pharmacy.distanceKm)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusChip(
                                    text = if (pharmacy.isOpen247) "Open 24/7" else pharmacy.openingHours.ifBlank { "OSM" },
                                    containerColor = if (pharmacy.isOpen247) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (pharmacy.isOpen247) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        selectedId = pharmacy.id
                                        mapWebView?.evaluateJavascript(
                                            "focusPharmacy(${pharmacy.id}, ${pharmacy.lat}, ${pharmacy.lon});",
                                            null
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Spot on Map", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { openExternalDirections(pharmacy) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Directions", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
