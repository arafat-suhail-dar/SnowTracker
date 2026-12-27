package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.JournalEntry
import com.example.data.model.SnowIntensity
import com.example.ui.UiState
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.IntensityBadge
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LocalSnowGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SnowJournalScreen(
    selectedLocation: String,
    journalState: UiState<List<JournalEntry>>,
    onAddEntry: (
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ) -> Unit,
    onUpdateEntry: (
        entryId: String,
        locationName: String,
        dateLabel: String,
        timeLabel: String,
        accumulationCm: Double,
        intensity: SnowIntensity,
        notes: String?,
        photoUri: String?,
    ) -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalSnowGlass.current
    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<JournalEntry?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(bottom = 84.dp)
                    .testTag("add_journal_entry_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Log snow observation")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "SNOW JOURNAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = IceCyan,
                    )
                    Text(
                        text = "Winter Observation Log",
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.onGlassPrimary,
                    )
                }
            }

            when (journalState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = IceCyan)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        FrostedGlassCard(borderColor = AlertCoral.copy(alpha = 0.65f)) {
                            Text(
                                text = journalState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlertCoral,
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val entries = journalState.data
                    if (entries.isEmpty()) {
                        item {
                            FrostedGlassCard(modifier = Modifier.fillMaxWidth()) {
                                val previewPainter = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_journal_empty)
                                } else {
                                    null
                                }
                                AsyncImage(
                                    model = R.drawable.img_journal_empty,
                                    contentDescription = "Snow depth gauge illustration",
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(18.dp)),
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "No snow observations yet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.onGlassPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Record local snow accumulation, intensity, notes, and optional photos from your camera roll.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.onGlassSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        items(entries, key = { it.id }) { entry ->
                            FrostedGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("journal_entry_card"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "${"%.1f".format(entry.accumulationCm)} cm",
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = glass.onGlassPrimary,
                                            )
                                            IntensityBadge(intensity = entry.parsedIntensity)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = null,
                                                tint = IceCyan,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "${entry.locationName.substringBefore(",")} • ${entry.dateLabel} ${entry.timeLabel}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.onGlassSecondary,
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingEntry = entry
                                                showEditor = true
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit observation",
                                                tint = IceCyan,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete observation",
                                                tint = AlertCoral,
                                            )
                                        }
                                    }
                                }

                                if (!entry.notes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = entry.notes,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = glass.onGlassPrimary,
                                    )
                                }

                                if (!entry.photoUri.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    AsyncImage(
                                        model = entry.photoUri,
                                        contentDescription = "Snow observation photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 10f)
                                            .clip(RoundedCornerShape(16.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val context = LocalContext.current
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val existing = editingEntry
        val nowDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        val nowTime = remember { SimpleDateFormat("HH:mm", Locale.US).format(Date()) }

        var locationText by remember(existing) { mutableStateOf(existing?.locationName ?: selectedLocation) }
        var dateText by remember(existing) { mutableStateOf(existing?.dateLabel ?: nowDate) }
        var timeText by remember(existing) { mutableStateOf(existing?.timeLabel ?: nowTime) }
        var depthText by remember(existing) {
            mutableStateOf(existing?.let { "%.1f".format(it.accumulationCm) } ?: "")
        }
        var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
        var selectedIntensity by remember(existing) { mutableStateOf(existing?.parsedIntensity ?: SnowIntensity.MODERATE) }
        var selectedPhotoUri by remember(existing) { mutableStateOf(existing?.photoUri) }
        var formError by remember { mutableStateOf<String?>(null) }

        // Zero-permission Android Photo Picker
        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    // Picker grants temporary read access even if persistable isn't supported
                }
                selectedPhotoUri = uri.toString()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (existing == null) "New Snow Observation" else "Edit Observation",
                    style = MaterialTheme.typography.headlineMedium,
                )
                OutlinedTextField(
                    value = locationText,
                    onValueChange = { locationText = it },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = depthText,
                    onValueChange = { depthText = it; formError = null },
                    label = { Text("Snow Accumulation (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_depth_input"),
                )
                Text("Snowfall Intensity", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SnowIntensity.entries.forEach { level ->
                        FilterChip(
                            selected = selectedIntensity == level,
                            onClick = { selectedIntensity = level },
                            label = { Text(level.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Observation Notes") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_notes_input"),
                )

                // Optional photo picker row
                if (!selectedPhotoUri.isNullOrBlank()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = selectedPhotoUri,
                            contentDescription = "Selected observation photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        IconButton(
                            onClick = { selectedPhotoUri = null },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_photo_button"),
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (selectedPhotoUri == null) "Attach Optional Photo" else "Change Photo")
                }

                if (formError != null) {
                    Text(formError!!, color = AlertCoral, style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = {
                        val depth = depthText.toDoubleOrNull()
                        if (depth == null || depth !in 0.0..1000.0) {
                            formError = "Enter a valid snow depth between 0 and 1000 cm."
                            return@Button
                        }
                        if (existing == null) {
                            onAddEntry(
                                locationText.ifBlank { selectedLocation },
                                dateText.ifBlank { nowDate },
                                timeText.ifBlank { nowTime },
                                depth,
                                selectedIntensity,
                                notesText.ifBlank { null },
                                selectedPhotoUri,
                            )
                        } else {
                            onUpdateEntry(
                                existing.id,
                                locationText.ifBlank { selectedLocation },
                                dateText.ifBlank { nowDate },
                                timeText.ifBlank { nowTime },
                                depth,
                                selectedIntensity,
                                notesText.ifBlank { null },
                                selectedPhotoUri,
                            )
                        }
                        showEditor = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_journal_entry_button"),
                ) {
                    Text(if (existing == null) "Save Observation" else "Update Observation")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
