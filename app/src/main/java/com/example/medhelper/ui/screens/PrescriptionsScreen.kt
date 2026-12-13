package com.example.medhelper.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.medhelper.data.local.Prescription
import com.example.medhelper.ui.components.EmptyStateCard
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.M3DecelerateEasing
import com.example.medhelper.ui.components.M3EmphasizedEasing
import com.example.medhelper.ui.components.MedHelperTopBar
import com.example.medhelper.ui.components.StatusChip
import com.example.medhelper.viewmodels.CareToolsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PrescriptionsScreen(
    navController: NavController,
    careToolsViewModel: CareToolsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val motion = LocalMotionConfig.current
    val prescriptions by careToolsViewModel.prescriptions.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var selectedRx by remember { mutableStateOf<Prescription?>(null) }

    BackHandler(enabled = selectedRx != null) {
        selectedRx = null
    }

    // Pattern 1: M3 Container Transform using SharedTransitionLayout
    SharedTransitionLayout {
        AnimatedContent(
            targetState = selectedRx,
            transitionSpec = {
                val dur = if (motion.reducedMotion) 180 else motion.scaleMs(360)
                fadeIn(tween(dur, easing = M3DecelerateEasing)) togetherWith
                    fadeOut(tween((dur * 0.75f).toInt(), easing = M3EmphasizedEasing))
            },
            label = "prescription_container_transform"
        ) { expandedRx ->
            if (expandedRx == null) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        MedHelperTopBar(
                            title = "Prescriptions",
                            subtitle = "Saved prescription records & photos",
                            showBack = true,
                            onBackClick = { navController.popBackStack() },
                            extraActions = {
                                Button(
                                    onClick = { showAddSheet = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.padding(end = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        )
                    }
                ) { paddingValues ->
                    if (prescriptions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(paddingValues)
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            EmptyStateCard(
                                title = "No prescriptions saved",
                                description = "Tap '+ Add' to attach a prescription photo and medicine notes.",
                                icon = Icons.Default.Info
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .padding(paddingValues)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(prescriptions, key = { it.id }) { rx ->
                                val boundsModifier = if (motion.reducedMotion) {
                                    Modifier
                                } else {
                                    Modifier.sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "rx-card-${rx.id}"),
                                        animatedVisibilityScope = this@AnimatedContent,
                                        boundsTransform = { _, _ ->
                                            tween(durationMillis = motion.scaleMs(400), easing = M3EmphasizedEasing)
                                        }
                                    )
                                }
                                Card(
                                    modifier = boundsModifier.clickable { selectedRx = rx },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (rx.imageUri != null) {
                                            UriThumbnail(
                                                uriString = rx.imageUri,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(84.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                        } else {
                                            StatusChip(
                                                text = "Rx",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = rx.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = rx.date,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val detailModifier = if (motion.reducedMotion) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxSize()
                        .sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "rx-card-${expandedRx.id}"),
                            animatedVisibilityScope = this@AnimatedContent,
                            boundsTransform = { _, _ ->
                                tween(durationMillis = motion.scaleMs(400), easing = M3EmphasizedEasing)
                            }
                        )
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = detailModifier,
                    topBar = {
                        MedHelperTopBar(
                            title = expandedRx.title,
                            subtitle = listOf(expandedRx.doctor, expandedRx.date).filter { it.isNotBlank() }.joinToString(" • "),
                            showBack = true,
                            onBackClick = { selectedRx = null },
                            extraActions = {
                                IconButton(
                                    onClick = {
                                        careToolsViewModel.deletePrescription(expandedRx)
                                        selectedRx = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Prescription",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        )
                    }
                ) { paddingValues ->
                    Column(
                        modifier = Modifier
                            .padding(paddingValues)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StatusChip(
                            text = "Saved Prescription",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        if (expandedRx.imageUri != null) {
                            UriThumbnail(
                                uriString = expandedRx.imageUri,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "PRESCRIBED MEDICINES & NOTES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = expandedRx.meds.ifBlank { "No notes added" },
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }

                        Button(
                            onClick = { selectedRx = null },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // Pattern 5: Enter & Exit ModalBottomSheet
    if (showAddSheet) {
        var title by remember { mutableStateOf("") }
        var doctor by remember { mutableStateOf("") }
        var meds by remember { mutableStateOf("") }
        var pickedUri by remember { mutableStateOf<String?>(null) }
        val today = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date()) }

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            uri?.let {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        it,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                pickedUri = it.toString()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Save Prescription", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = doctor,
                    onValueChange = { doctor = it },
                    label = { Text("Prescribed By (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = meds,
                    onValueChange = { meds = it },
                    label = { Text("Medicines / Notes") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { photoPicker.launch(arrayOf("image/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (pickedUri == null) "Attach Prescription Photo" else "Photo Selected ✓")
                }
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            careToolsViewModel.addPrescription(
                                title = title,
                                doctor = doctor,
                                date = today,
                                meds = meds,
                                imageUri = pickedUri
                            )
                            showAddSheet = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save Prescription")
                }
            }
        }
    }
}

@Composable
private fun UriThumbnail(uriString: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = uriString) {
        value = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Prescription image",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Rx Image",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
