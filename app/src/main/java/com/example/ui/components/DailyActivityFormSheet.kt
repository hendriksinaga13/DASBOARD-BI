package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.domain.BuiltInDailyActivityCategory
import com.example.domain.DAILY_ACTIVITY_MAX_PHOTOS
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyActivityAutoGridRenderer
import com.example.domain.DailyActivityBillingStatus
import com.example.domain.DailyActivityPrefill
import com.example.domain.DailyActivityResultStatus
import com.example.domain.DailyActivityShareConfig
import com.example.domain.DailyActivityTone
import com.example.domain.DailyLocationHelper
import com.example.domain.DailyOrderItem
import com.example.domain.DailyPhotoMeta
import com.example.domain.OutletMonitoringRow
import com.example.ui.screens.AddCustomCategoryDialog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyActivityFormSheet(
    editingActivity: DailyActivityEntity?,
    prefillCategoryCode: String?,
    prefill: DailyActivityPrefill? = null,
    customCategories: List<DailyActivityCategoryEntity>,
    salesmanOptions: List<String>,
    outletOptions: List<OutletMonitoringRow>,
    rayonOptions: List<String>,
    productOptions: List<String> = emptyList(),
    onCreateCameraTarget: () -> Pair<File, Uri>,
    onImportGalleryPhotos: (List<Uri>, (List<String>) -> Unit) -> Unit,
    onFinalizeCameraPhoto: (File, (String) -> Unit) -> Unit,
    onAddCustomCategory: (label: String, tone: DailyActivityTone, onCreated: (String) -> Unit) -> Unit,
    onPhotoMessage: (String) -> Unit,
    onSave: (DailyActivityEntity, removedPhotoPaths: List<String>) -> Unit,
    onSaveAndShare: (DailyActivityEntity, removedPhotoPaths: List<String>) -> Unit = onSave,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bi = LocalBiColors.current
    val allCategories = remember(customCategories) {
        DailyActivityAnalytics.mergeCategories(customCategories)
    }

    val formSeed = remember(editingActivity?.id, prefillCategoryCode, prefill) {
        "${editingActivity?.id ?: 0L}_${prefillCategoryCode.orEmpty()}_${prefill?.hashCode() ?: 0}"
    }

    val initialCatCode = remember(formSeed, allCategories) {
        val wanted = editingActivity?.categoryCode ?: prefillCategoryCode ?: prefill?.categoryCode
        allCategories.firstOrNull { it.code.equals(wanted, ignoreCase = true) }?.code
            ?: BuiltInDailyActivityCategory.DATA.code
    }

    var categoryCode by remember(formSeed) { mutableStateOf(initialCatCode) }
    var activityDate by remember(formSeed) {
        mutableStateOf(editingActivity?.activityDate?.ifBlank { DailyActivityAnalytics.todayIso() } ?: DailyActivityAnalytics.todayIso())
    }
    var activityTime by remember(formSeed) {
        mutableStateOf(editingActivity?.activityTime?.ifBlank { DailyActivityAnalytics.currentTimeHm() } ?: DailyActivityAnalytics.currentTimeHm())
    }
    var title by remember(formSeed) { mutableStateOf(editingActivity?.title ?: prefill?.title.orEmpty()) }
    var details by remember(formSeed) { mutableStateOf(editingActivity?.details ?: prefill?.details.orEmpty()) }
    var resultOutcome by remember(formSeed) { mutableStateOf(editingActivity?.resultOutcome.orEmpty()) }
    var orderItems by remember(formSeed) {
        mutableStateOf<List<DailyOrderItem>>(DailyActivityAnalytics.parseOrderItems(editingActivity?.orderItemsJson))
    }
    var resultText by remember(formSeed) { mutableStateOf(editingActivity?.resultText.orEmpty()) }
    var resultStatus by remember(formSeed) {
        mutableStateOf(DailyActivityResultStatus.fromCode(editingActivity?.resultStatus))
    }

    var salesman by remember(formSeed) { mutableStateOf(editingActivity?.salesman.orEmpty()) }
    var outletKey by remember(formSeed) { mutableStateOf(editingActivity?.outletKey.orEmpty()) }
    var outletName by remember(formSeed) { mutableStateOf(editingActivity?.outletName.orEmpty()) }
    var outletChannel by remember(formSeed) { mutableStateOf(editingActivity?.outletChannel.orEmpty()) }
    var rayon by remember(formSeed) { mutableStateOf(editingActivity?.rayon.orEmpty()) }

    var gpsLat by remember(formSeed) { mutableStateOf(editingActivity?.gpsLat) }
    var gpsLng by remember(formSeed) { mutableStateOf(editingActivity?.gpsLng) }
    var gpsAccuracyMeters by remember(formSeed) { mutableStateOf(editingActivity?.gpsAccuracyMeters) }
    var gpsAltitudeMeters by remember(formSeed) { mutableStateOf(editingActivity?.gpsAltitudeMeters) }
    var compassDegrees by remember(formSeed) { mutableStateOf(editingActivity?.compassDegrees) }
    var gpsAddress by remember(formSeed) { mutableStateOf(editingActivity?.gpsAddress.orEmpty()) }
    var gpsCapturedAt by remember(formSeed) { mutableStateOf(editingActivity?.gpsCapturedAt ?: 0L) }
    var isCapturingGps by remember { mutableStateOf(false) }

    var billingTargetText by remember(formSeed) {
        mutableStateOf(formatAmountInput(editingActivity?.billingTargetAmount ?: 0.0))
    }
    var billingCollectedText by remember(formSeed) {
        mutableStateOf(formatAmountInput(editingActivity?.billingCollectedAmount ?: 0.0))
    }
    var billingStatus by remember(formSeed) {
        mutableStateOf(DailyActivityBillingStatus.fromCode(editingActivity?.billingStatus))
    }

    val initialPhotos = remember(formSeed) {
        editingActivity?.let { DailyActivityAnalytics.existingPhotoPaths(it) }
            ?: prefill?.photoPaths.orEmpty()
    }
    var photoPaths by remember(formSeed) { mutableStateOf(initialPhotos) }
    var photoMetaMap by remember(formSeed) {
        mutableStateOf(
            DailyActivityAnalytics.parsePhotoMeta(editingActivity?.photoMetaJson).associateBy { it.path }
        )
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showSalesmanPicker by remember { mutableStateOf(false) }
    var showOutletPicker by remember { mutableStateOf(false) }
    var showRayonPicker by remember { mutableStateOf(false) }

    val selectedCategoryOption = allCategories.firstOrNull { it.code.equals(categoryCode, ignoreCase = true) }
        ?: allCategories.first()
    val builtInCategory = BuiltInDailyActivityCategory.fromCode(categoryCode)

    fun performGpsCapture(silentIfMissing: Boolean = false, onDone: ((DailyPhotoMeta?) -> Unit)? = null) {
        if (!DailyLocationHelper.hasLocationPermission(context)) {
            onDone?.invoke(null)
            return
        }
        isCapturingGps = true
        val fallbackArea = listOf(outletName.trim(), rayon.trim()).filter { it.isNotBlank() }.joinToString(", ")
        scope.launch {
            val fix = DailyLocationHelper.captureCurrentLocation(
                context = context,
                fallbackAreaLabel = fallbackArea
            )
            isCapturingGps = false
            if (fix != null) {
                gpsLat = fix.lat
                gpsLng = fix.lng
                gpsAccuracyMeters = fix.accuracyMeters
                gpsAltitudeMeters = fix.altitudeMeters
                compassDegrees = fix.compassDegrees
                if (fix.address.isNotBlank()) {
                    gpsAddress = fix.address
                }
                gpsCapturedAt = fix.capturedAt
                if (!silentIfMissing) {
                    val acc = DailyLocationHelper.formatAccuracy(fix.accuracyMeters)
                    onPhotoMessage("GPS terkunci ${DailyLocationHelper.formatCoordinates(fix.lat, fix.lng)} $acc".trim())
                }
                onDone?.invoke(
                    DailyPhotoMeta(
                        path = "",
                        capturedAt = fix.capturedAt,
                        lat = fix.lat,
                        lng = fix.lng,
                        accuracyMeters = fix.accuracyMeters,
                        altitudeMeters = fix.altitudeMeters,
                        compassDegrees = fix.compassDegrees,
                        address = fix.address.ifBlank { gpsAddress }
                    )
                )
            } else {
                if (!silentIfMissing) {
                    onPhotoMessage("Sinyal GPS belum tersedia. Pastikan GPS/Lokasi HP aktif atau isi alamat manual.")
                }
                onDone?.invoke(null)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            performGpsCapture(silentIfMissing = false)
        } else {
            onPhotoMessage("Izin lokasi ditolak. Foto grid tetap memakai tanggal/jam perangkat dan alamat manual.")
        }
    }

    val multiGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = DAILY_ACTIVITY_MAX_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val remainingSlots = (DAILY_ACTIVITY_MAX_PHOTOS - photoPaths.size).coerceAtLeast(0)
            if (remainingSlots <= 0) {
                onPhotoMessage("Maksimal $DAILY_ACTIVITY_MAX_PHOTOS foto per aktivitas.")
                return@rememberLauncherForActivityResult
            }
            val picked = uris.take(remainingSlots)
            isProcessingPhoto = true
            onImportGalleryPhotos(picked) { savedPaths ->
                isProcessingPhoto = false
                if (savedPaths.isNotEmpty()) {
                    val nowMs = System.currentTimeMillis()
                    photoPaths = (photoPaths + savedPaths).distinct().take(DAILY_ACTIVITY_MAX_PHOTOS)
                    val updatedMeta = photoMetaMap.toMutableMap()
                    savedPaths.forEach { p ->
                        updatedMeta[p] = DailyPhotoMeta(
                            path = p,
                            capturedAt = nowMs,
                            lat = gpsLat,
                            lng = gpsLng,
                            accuracyMeters = gpsAccuracyMeters,
                            altitudeMeters = gpsAltitudeMeters,
                            compassDegrees = compassDegrees,
                            address = gpsAddress.trim()
                        )
                    }
                    photoMetaMap = updatedMeta
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val rawFile = pendingCameraFile
        pendingCameraFile = null
        if (success && rawFile != null) {
            isProcessingPhoto = true
            onFinalizeCameraPhoto(rawFile) { savedPath ->
                isProcessingPhoto = false
                if (savedPath.isNotBlank()) {
                    val nowMs = System.currentTimeMillis()
                    photoPaths = (photoPaths + savedPath).distinct().take(DAILY_ACTIVITY_MAX_PHOTOS)
                    val initialPhotoMeta = DailyPhotoMeta(
                        path = savedPath,
                        capturedAt = nowMs,
                        lat = gpsLat,
                        lng = gpsLng,
                        accuracyMeters = gpsAccuracyMeters,
                        altitudeMeters = gpsAltitudeMeters,
                        compassDegrees = compassDegrees,
                        address = gpsAddress.trim()
                    )
                    photoMetaMap = photoMetaMap + (savedPath to initialPhotoMeta)
                    // Auto-stamp fresh GPS fix onto this photo when location permission is active
                    if (DailyLocationHelper.hasLocationPermission(context)) {
                        performGpsCapture(silentIfMissing = true) { freshMeta ->
                            if (freshMeta != null) {
                                photoMetaMap = photoMetaMap + (savedPath to freshMeta.copy(path = savedPath))
                            }
                        }
                    }
                }
            }
        } else {
            runCatching { rawFile?.delete() }
        }
    }

    fun launchCameraCapture() {
        if (photoPaths.size >= DAILY_ACTIVITY_MAX_PHOTOS) {
            onPhotoMessage("Maksimal $DAILY_ACTIVITY_MAX_PHOTOS foto per aktivitas.")
            return
        }
        runCatching {
            val (file, uri) = onCreateCameraTarget()
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            onPhotoMessage("Gagal membuka kamera: ${err.message ?: "error"}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onPhotoMessage("Izin kamera ditolak. Anda tetap bisa memilih bukti foto dari Galeri.")
        }
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("daily_activity_form_sheet")
        ) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingActivity == null) "Catat Daily Activity" else "Edit Daily Activity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedCategoryOption.shortHint.ifBlank { "Dokumentasi aktivitas supervisor" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup form")
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            // Scrollable Form Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        color = bi.negativeContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, bi.negative.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = bi.negative,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // 1. Category Selector (+ Custom)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "JENIS AKTIVITAS SUPERVISOR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allCategories.forEach { cat ->
                            val selected = cat.code.equals(categoryCode, ignoreCase = true)
                            val (fg, bg) = dailyActivityToneColors(cat.tone)
                            FilterChip(
                                selected = selected,
                                onClick = { categoryCode = cat.code },
                                leadingIcon = {
                                    Icon(
                                        imageVector = dailyActivityCategoryIcon(cat.code),
                                        contentDescription = null,
                                        tint = if (selected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                ),
                                modifier = Modifier.testTag("daily_form_cat_${cat.code.lowercase()}")
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showAddCategoryDialog = true }
                                .testTag("daily_form_add_category")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Kategori Baru",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // 2. Date & Time Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, bi.borderSubtle),
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .testTag("daily_form_date_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Tanggal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DailyActivityAnalytics.formatDateIndo(activityDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = activityTime,
                        onValueChange = { if (it.length <= 5) activityTime = it },
                        label = { Text("Jam") },
                        placeholder = { Text("09:30") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.7f)
                            .testTag("daily_form_time_input")
                    )
                }

                // 3. Nama Aktivitas (Otomatis terisi dari kategori & toko bila dikosongkan)
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Nama Aktivitas / Agenda (Opsional)") },
                    placeholder = {
                        Text(
                            builtInCategory?.titlePlaceholder ?: "Kosongkan untuk pakai nama kategori & toko",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_form_title_input")
                )

                // 4. Adaptive Context Section
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val sectionHeader = when (builtInCategory) {
                            BuiltInDailyActivityCategory.DATA -> "KONTEKS DATA & AREA (OPSIONAL)"
                            BuiltInDailyActivityCategory.TRAINING_CALL -> "DETAIL TRAINING CALL (SALESMAN & RUTE)"
                            BuiltInDailyActivityCategory.SUPERVISOR_CALL -> "DETAIL SUPERVISOR CALL (OUTLET & TIM)"
                            BuiltInDailyActivityCategory.TAGIH_TAGIHAN -> "DETAIL TAGIH TAGIHAN (OUTLET & NOMINAL)"
                            null -> "KONTEKS LAPANGAN (OPSIONAL)"
                        }
                        Text(
                            text = sectionHeader,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Salesman field (shown for Training Call, Supervisor Call, Tagih Tagihan, Custom, and optionally Data)
                        if (builtInCategory != BuiltInDailyActivityCategory.DATA) {
                            AdaptivePickerField(
                                label = if (builtInCategory == BuiltInDailyActivityCategory.TRAINING_CALL) "Salesman Didampingi" else "Salesman Terkait",
                                value = salesman,
                                onValueChange = { salesman = it },
                                icon = Icons.Default.Person,
                                hasOptions = salesmanOptions.isNotEmpty(),
                                onPickClick = { showSalesmanPicker = true },
                                testTag = "daily_form_salesman_input"
                            )
                        }

                        // Outlet field + Channel/Tipe (Grosir, Retail, dll)
                        if (builtInCategory != BuiltInDailyActivityCategory.DATA) {
                            AdaptivePickerField(
                                label = when (builtInCategory) {
                                    BuiltInDailyActivityCategory.TAGIH_TAGIHAN -> "Toko / Outlet Ditagih"
                                    BuiltInDailyActivityCategory.SUPERVISOR_CALL -> "Toko / Outlet Dikunjungi"
                                    else -> "Toko / Outlet"
                                },
                                value = outletName,
                                onValueChange = {
                                    outletName = it
                                    if (it.isBlank()) outletKey = ""
                                },
                                icon = Icons.Default.Storefront,
                                hasOptions = outletOptions.isNotEmpty(),
                                onPickClick = { showOutletPicker = true },
                                testTag = "daily_form_outlet_input"
                            )

                            OutlinedTextField(
                                value = outletChannel,
                                onValueChange = { outletChannel = it },
                                label = { Text("Tipe / Channel Toko (mis. Grosir)") },
                                placeholder = { Text("Otomatis terisi saat pilih Toko, mis. Grosir / Retail") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_form_outlet_channel_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Grosir", "Semi Grosir", "Retail", "MT").forEach { ch ->
                                    FilterChip(
                                        selected = outletChannel.equals(ch, ignoreCase = true),
                                        onClick = { outletChannel = if (outletChannel.equals(ch, ignoreCase = true)) "" else ch },
                                        label = { Text(ch, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        // Rayon field
                        AdaptivePickerField(
                            label = if (builtInCategory == BuiltInDailyActivityCategory.DATA) "Rayon / Area Analisa" else "Rayon",
                            value = rayon,
                            onValueChange = { rayon = it },
                            icon = Icons.Default.Place,
                            hasOptions = rayonOptions.isNotEmpty(),
                            onPickClick = { showRayonPicker = true },
                            testTag = "daily_form_rayon_input"
                        )

                        // Billing fields specifically for Tagih Tagihan
                        if (builtInCategory == BuiltInDailyActivityCategory.TAGIH_TAGIHAN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = billingTargetText,
                                    onValueChange = { raw ->
                                        billingTargetText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    },
                                    label = { Text("Target Tagih (Rp)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("daily_form_billing_target")
                                )
                                OutlinedTextField(
                                    value = billingCollectedText,
                                    onValueChange = { raw ->
                                        billingCollectedText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    },
                                    label = { Text("Tertagih (Rp)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("daily_form_billing_collected")
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Status Penagihan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DailyActivityBillingStatus.entries.forEach { st ->
                                        val selected = billingStatus == st
                                        FilterChip(
                                            selected = selected,
                                            onClick = { billingStatus = if (selected) null else st },
                                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = if (st == DailyActivityBillingStatus.LUNAS) bi.positiveContainer else bi.warningContainer,
                                                selectedLabelColor = if (st == DailyActivityBillingStatus.LUNAS) bi.positive else bi.warning
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Hasil Kunjungan & Rincian Order SKU (LBP/DMP + Manual)
                DailyOrderItemsSection(
                    resultOutcome = resultOutcome,
                    onResultOutcomeChange = {
                        resultOutcome = it
                        validationError = null
                    },
                    orderItems = orderItems,
                    onOrderItemsChange = {
                        orderItems = it
                        validationError = null
                    },
                    productOptions = productOptions
                )

                // 6. Rincian & Catatan Hasil Tambahan
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "STATUS & CATATAN AKTIVITAS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DailyActivityResultStatus.entries.forEach { st ->
                            val selected = resultStatus == st
                            val (fg, bg) = when (st) {
                                DailyActivityResultStatus.SELESAI -> bi.positive to bi.positiveContainer
                                DailyActivityResultStatus.TINDAK_LANJUT -> bi.warning to bi.warningContainer
                                DailyActivityResultStatus.TERTUNDA -> bi.negative to bi.negativeContainer
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { resultStatus = st },
                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = resultText,
                        onValueChange = {
                            resultText = it
                            validationError = null
                        },
                        label = {
                            Text(if (orderItems.isNotEmpty()) "Catatan Hasil Tambahan (Opsional)" else "Hasil Aktivitas")
                        },
                        placeholder = {
                            Text(
                                "Contoh: Order kirim besok pagi, piutang lunas Rp 4,5 jt, atau follow-up minggu depan…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_form_result_input")
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = {
                            details = it
                            validationError = null
                        },
                        label = { Text("Rincian Aktivitas (Opsional)") },
                        placeholder = {
                            Text(
                                "Catatan coaching, negosiasi display, atau analisa data lapangan…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_form_details_input")
                    )
                }

                // 7. Keabsahan GPS Maps & Tanggal (Foreground-only)
                DailyGpsProofCard(
                    gpsLat = gpsLat,
                    gpsLng = gpsLng,
                    gpsAccuracyMeters = gpsAccuracyMeters,
                    gpsAltitudeMeters = gpsAltitudeMeters,
                    compassDegrees = compassDegrees,
                    gpsAddress = gpsAddress,
                    gpsCapturedAt = gpsCapturedAt,
                    isCapturingGps = isCapturingGps,
                    activityDate = activityDate,
                    activityTime = activityTime,
                    onAddressChange = { gpsAddress = it },
                    onCaptureGpsClick = {
                        if (DailyLocationHelper.hasLocationPermission(context)) {
                            performGpsCapture(silentIfMissing = false)
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }
                )

                // 7. Multi-Photo Evidence (Kamera + Galeri, max 6 photos)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BUKTI FOTO (${photoPaths.size}/$DAILY_ACTIVITY_MAX_PHOTOS)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isProcessingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        launchCameraCapture()
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                enabled = !isProcessingPhoto && photoPaths.size < DAILY_ACTIVITY_MAX_PHOTOS,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("daily_form_camera_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kamera")
                            }
                            OutlinedButton(
                                onClick = {
                                    multiGalleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isProcessingPhoto && photoPaths.size < DAILY_ACTIVITY_MAX_PHOTOS,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("daily_form_gallery_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri")
                            }
                        }

                        if (photoPaths.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                photoPaths.forEachIndexed { idx, path ->
                                    val bmp by loadDailyActivityBitmapState(path, maxDim = 256)
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp!!,
                                                contentDescription = "Foto bukti ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        val pMeta = photoMetaMap[path]
                                        val hasPhotoGps = pMeta?.hasGps == true || (gpsLat != null && gpsLng != null)
                                        if (hasPhotoGps) {
                                            Surface(
                                                color = bi.positive.copy(alpha = 0.88f),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp)
                                            ) {
                                                Text(
                                                    text = "GPS",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .clickable {
                                                    photoPaths = photoPaths.filterNot { it == path }
                                                    photoMetaMap = photoMetaMap - path
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus foto ${idx + 1}",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Ambil foto dengan Kamera untuk otomatis menyematkan stempel GPS Maps, atau pilih dari Galeri (otomatis dirakit menjadi Foto Grid saat Share).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 8. Live Preview Automatic Format Share
                val previewDraftEntity = remember(
                    categoryCode, selectedCategoryOption, title, salesman, outletName, outletChannel,
                    rayon, resultOutcome, orderItems, resultText, details, gpsLat, gpsLng, gpsAddress,
                    activityDate, activityTime
                ) {
                    DailyActivityEntity(
                        activityDate = activityDate.ifBlank { DailyActivityAnalytics.todayIso() },
                        activityTime = activityTime.trim().ifBlank { DailyActivityAnalytics.currentTimeHm() },
                        categoryCode = selectedCategoryOption.code,
                        categoryLabel = selectedCategoryOption.label,
                        title = title.trim().ifBlank { selectedCategoryOption.label },
                        details = details.trim(),
                        resultText = resultText.trim(),
                        resultStatus = resultStatus.code,
                        salesman = salesman.trim(),
                        outletName = outletName.trim(),
                        outletChannel = outletChannel.trim(),
                        rayon = rayon.trim(),
                        resultOutcome = resultOutcome.trim(),
                        orderItemsJson = DailyActivityAnalytics.encodeOrderItems(orderItems),
                        gpsLat = gpsLat,
                        gpsLng = gpsLng,
                        gpsAccuracyMeters = gpsAccuracyMeters,
                        gpsAddress = gpsAddress.trim(),
                        gpsCapturedAt = gpsCapturedAt
                    )
                }
                val previewShareText = remember(previewDraftEntity) {
                    DailyActivityAutoGridRenderer.buildAutomaticShareText(
                        activities = listOf(previewDraftEntity),
                        config = DailyActivityShareConfig(includeGpsMapsLink = gpsLat != null && gpsLng != null)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, bi.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PRATINJAU FORMAT SHARE OTOMATIS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = previewShareText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider(color = bi.borderSubtle)

            fun buildValidatedEntity(): Pair<DailyActivityEntity, List<String>>? {
                val autoTitle = title.trim().ifBlank {
                    buildString {
                        append(selectedCategoryOption.label)
                        if (outletName.isNotBlank()) append(" — ${outletName.trim()}")
                    }
                }
                val cleanDetails = details.trim()
                val cleanResult = resultText.trim()
                val cleanOutcome = resultOutcome.trim().ifBlank {
                    if (orderItems.isNotEmpty()) "Order" else ""
                }
                if (cleanResult.isEmpty() && cleanOutcome.isEmpty() && orderItems.isEmpty() && cleanDetails.isEmpty()) {
                    validationError = "Isi Hasil Aktivitas, Outcome, atau minimal 1 item Order."
                    return null
                }

                val billTarget = parseAmountInput(billingTargetText)
                val billCollected = parseAmountInput(billingCollectedText)
                val removedPhotos = initialPhotos.filterNot { it in photoPaths }
                val finalMetaList = photoPaths.map { p ->
                    val existing = photoMetaMap[p]
                    DailyPhotoMeta(
                        path = p,
                        capturedAt = existing?.capturedAt?.takeIf { it > 0L } ?: gpsCapturedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        lat = existing?.lat ?: gpsLat,
                        lng = existing?.lng ?: gpsLng,
                        accuracyMeters = existing?.accuracyMeters ?: gpsAccuracyMeters,
                        altitudeMeters = existing?.altitudeMeters ?: gpsAltitudeMeters,
                        compassDegrees = existing?.compassDegrees ?: compassDegrees,
                        address = existing?.address?.ifBlank { gpsAddress.trim() } ?: gpsAddress.trim(),
                        caption = existing?.caption.orEmpty()
                    )
                }

                val entity = DailyActivityEntity(
                    id = editingActivity?.id ?: 0L,
                    activityDate = activityDate.ifBlank { DailyActivityAnalytics.todayIso() },
                    activityTime = activityTime.trim().ifBlank { DailyActivityAnalytics.currentTimeHm() },
                    categoryCode = selectedCategoryOption.code,
                    categoryLabel = selectedCategoryOption.label,
                    title = autoTitle,
                    details = cleanDetails,
                    resultText = cleanResult,
                    resultStatus = resultStatus.code,
                    salesman = salesman.trim(),
                    outletKey = outletKey.trim(),
                    outletName = outletName.trim(),
                    outletChannel = outletChannel.trim(),
                    rayon = rayon.trim(),
                    resultOutcome = cleanOutcome,
                    orderItemsJson = DailyActivityAnalytics.encodeOrderItems(orderItems),
                    billingTargetAmount = if (builtInCategory == BuiltInDailyActivityCategory.TAGIH_TAGIHAN) billTarget else 0.0,
                    billingCollectedAmount = if (builtInCategory == BuiltInDailyActivityCategory.TAGIH_TAGIHAN) billCollected else 0.0,
                    billingStatus = if (builtInCategory == BuiltInDailyActivityCategory.TAGIH_TAGIHAN) billingStatus?.code.orEmpty() else "",
                    gpsLat = gpsLat,
                    gpsLng = gpsLng,
                    gpsAccuracyMeters = gpsAccuracyMeters,
                    gpsAltitudeMeters = gpsAltitudeMeters,
                    compassDegrees = compassDegrees,
                    gpsAddress = gpsAddress.trim(),
                    gpsCapturedAt = gpsCapturedAt,
                    photoPathsJson = DailyActivityAnalytics.encodePhotoPaths(photoPaths),
                    photoMetaJson = DailyActivityAnalytics.encodePhotoMeta(finalMetaList),
                    createdAt = editingActivity?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                return entity to removedPhotos
            }

            // Sticky Footer (Simpan + Simpan & Share WA)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val built = buildValidatedEntity() ?: return@OutlinedButton
                        onSave(built.first, built.second)
                    },
                    enabled = !isProcessingPhoto,
                    modifier = Modifier
                        .weight(0.45f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_form_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Simpan")
                }
                Button(
                    onClick = {
                        val built = buildValidatedEntity() ?: return@Button
                        onSaveAndShare(built.first, built.second)
                    },
                    enabled = !isProcessingPhoto,
                    modifier = Modifier
                        .weight(0.55f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_form_save_and_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Simpan & Share WA")
                }
            }
        }
    }

    // Date Picker Dialog
    if (showDatePicker) {
        val initialMillis = remember(activityDate) {
            runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(activityDate)?.time
            }.getOrNull()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { ms ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        activityDate = fmt.format(Date(ms))
                    }
                    showDatePicker = false
                }) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Add Custom Category Dialog
    if (showAddCategoryDialog) {
        AddCustomCategoryDialog(
            onConfirm = { label, tone ->
                onAddCustomCategory(label, tone) { createdCode ->
                    categoryCode = createdCode
                }
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }

    // Salesman Picker Dialog
    if (showSalesmanPicker) {
        SimpleStringPickerDialog(
            title = "Pilih Salesman",
            options = salesmanOptions,
            onSelect = { picked ->
                salesman = picked
                showSalesmanPicker = false
            },
            onDismiss = { showSalesmanPicker = false }
        )
    }

    // Rayon Picker Dialog
    if (showRayonPicker) {
        SimpleStringPickerDialog(
            title = "Pilih Rayon",
            options = rayonOptions,
            onSelect = { picked ->
                rayon = picked
                showRayonPicker = false
            },
            onDismiss = { showRayonPicker = false }
        )
    }

    // Outlet Picker Dialog (auto-fills Channel/Tipe, Salesman, Rayon & fallback GPS area!)
    if (showOutletPicker) {
        OutletQuickPickerDialog(
            outlets = outletOptions,
            onSelect = { picked ->
                outletKey = picked.key
                outletName = picked.name
                val resolvedCh = picked.tipe.takeIf { it.isNotBlank() && it != "—" }
                    ?: picked.channel.takeIf { it.isNotBlank() && it != "—" }
                    ?: ""
                if (resolvedCh.isNotBlank()) {
                    outletChannel = resolvedCh
                }
                if (salesman.isBlank() && picked.salesman.isNotBlank() && picked.salesman != "—") {
                    salesman = picked.salesman
                }
                if (rayon.isBlank() && picked.rayon.isNotBlank() && picked.rayon != "—") {
                    rayon = picked.rayon
                }
                if (gpsAddress.isBlank()) {
                    val area = listOf(picked.kecamatan, picked.kabupaten)
                        .filter { it.isNotBlank() && it != "—" }
                        .joinToString(", ")
                    if (area.isNotBlank()) gpsAddress = area
                }
                showOutletPicker = false
            },
            onDismiss = { showOutletPicker = false }
        )
    }
}

@Composable
private fun AdaptivePickerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    hasOptions: Boolean,
    onPickClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            leadingIcon = {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag(testTag)
        )
        if (hasOptions) {
            OutlinedButton(
                onClick = onPickClick,
                modifier = Modifier.heightIn(min = 52.dp)
            ) {
                Text("Pilih", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SimpleStringPickerDialog(
    title: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val term = query.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) options else options.filter { it.lowercase(Locale.ROOT).contains(term) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(filtered.take(100)) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) }
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun OutletQuickPickerDialog(
    outlets: List<OutletMonitoringRow>,
    onSelect: (OutletMonitoringRow) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(outlets, query) {
        val term = query.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) outlets.take(80)
        else outlets.filter {
            it.name.lowercase(Locale.ROOT).contains(term) ||
                it.outletNo.lowercase(Locale.ROOT).contains(term) ||
                it.salesman.lowercase(Locale.ROOT).contains(term) ||
                it.rayon.lowercase(Locale.ROOT).contains(term)
        }.take(80)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Outlet Master") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama outlet, salesman, rayon…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    items(filtered, key = { it.key }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.salesman} · ${item.rayon}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

private fun formatAmountInput(amount: Double): String {
    if (amount <= 0.0) return ""
    return amount.toLong().toString()
}

private fun parseAmountInput(raw: String): Double {
    val digits = raw.replace(".", "").replace(",", "").trim()
    return digits.toDoubleOrNull() ?: 0.0
}
