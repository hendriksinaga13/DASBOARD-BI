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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ProductMasterEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.data.local.StockCardEntity
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyLocationHelper
import com.example.domain.DailyPhotoMeta
import com.example.domain.OutletMonitoringRow
import com.example.domain.SalesmanDivisionCoverage
import com.example.domain.StockCardEngine
import com.example.domain.StockCardItem
import com.example.domain.StockCardPrefill
import com.example.ui.theme.LocalBiColors
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

private val DEFAULT_OUTLET_TYPES = listOf("Grosir", "Semi Grosir", "Retail", "Minimarket", "Warung")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StockCardFormSheet(
    editingCard: StockCardEntity?,
    prefill: StockCardPrefill?,
    outletOptions: List<OutletMonitoringRow>,
    productMaster: List<ProductMasterEntity>,
    skuRecencyCatalog: List<SkuRecencySummaryEntity>,
    fallbackProductNames: List<String>,
    onResolveSalesmanCoverage: (salesmanName: String, outletKey: String, outletName: String) -> SalesmanDivisionCoverage,
    onComputeSuggestedItems: (outletKey: String, outletName: String, salesmanName: String) -> List<StockCardItem>,
    onEnrichManualSku: (outletKey: String, outletName: String, pcode: String, productName: String, divisi: String, unit: String) -> StockCardItem,
    onCreateCameraTarget: () -> Pair<File, Uri>,
    onFinalizeCameraPhoto: (File, (String) -> Unit) -> Unit,
    onImportGalleryPhotos: (List<Uri>, (List<String>) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    onSave: (card: StockCardEntity, exportToWaAfterSave: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bi = LocalBiColors.current

    var visitDate by remember(editingCard?.id) {
        mutableStateOf(editingCard?.visitDate?.ifBlank { StockCardEngine.todayIso() } ?: StockCardEngine.todayIso())
    }
    var visitTime by remember(editingCard?.id) {
        mutableStateOf(editingCard?.visitTime?.ifBlank { StockCardEngine.nowTimeHm() } ?: StockCardEngine.nowTimeHm())
    }
    var outletKey by remember(editingCard?.id, prefill?.outletKey) {
        mutableStateOf(editingCard?.outletKey ?: prefill?.outletKey.orEmpty())
    }
    var outletNo by remember(editingCard?.id, prefill?.outletNo) {
        mutableStateOf(editingCard?.outletNo ?: prefill?.outletNo.orEmpty())
    }
    var outletName by remember(editingCard?.id, prefill?.outletName) {
        mutableStateOf(editingCard?.outletName ?: prefill?.outletName.orEmpty())
    }
    var outletType by remember(editingCard?.id, prefill?.outletType) {
        mutableStateOf(editingCard?.outletType ?: prefill?.outletType.orEmpty().takeIf { it != "—" }.orEmpty())
    }
    var salesman by remember(editingCard?.id, prefill?.salesman) {
        mutableStateOf(editingCard?.salesman ?: prefill?.salesman.orEmpty().takeIf { it != "—" }.orEmpty())
    }
    var rayon by remember(editingCard?.id, prefill?.rayon) {
        mutableStateOf(editingCard?.rayon ?: prefill?.rayon.orEmpty().takeIf { it != "—" }.orEmpty())
    }
    var kabupaten by remember(editingCard?.id, prefill?.kabupaten) {
        mutableStateOf(editingCard?.kabupaten ?: prefill?.kabupaten.orEmpty().takeIf { it != "—" }.orEmpty())
    }
    var notes by remember(editingCard?.id) {
        mutableStateOf(editingCard?.notes.orEmpty())
    }

    var gpsLat by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsLat) }
    var gpsLng by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsLng) }
    var gpsAccuracyMeters by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsAccuracyMeters) }
    var gpsAltitudeMeters by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsAltitudeMeters) }
    var compassDegrees by remember(editingCard?.id) { mutableStateOf(editingCard?.compassDegrees) }
    var gpsAddress by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsAddress.orEmpty()) }
    var gpsCapturedAt by remember(editingCard?.id) { mutableStateOf(editingCard?.gpsCapturedAt ?: 0L) }
    var isCapturingGps by remember { mutableStateOf(false) }

    var photoMetas by remember(editingCard?.id) {
        mutableStateOf(
            if (editingCard != null) StockCardEngine.resolvePhotoMeta(editingCard)
            else emptyList()
        )
    }
    val activeCoverage = remember(salesman, outletKey, outletName) {
        onResolveSalesmanCoverage(salesman, outletKey, outletName)
    }

    var items by remember(editingCard?.id, prefill?.outletKey) {
        mutableStateOf(
            when {
                editingCard != null -> StockCardEngine.parseItems(editingCard.itemsJson)
                prefill != null && (prefill.outletKey.isNotBlank() || prefill.outletName.isNotBlank()) ->
                    onComputeSuggestedItems(prefill.outletKey, prefill.outletName, prefill.salesman)
                else -> onComputeSuggestedItems("", "", "")
            }
        )
    }

    LaunchedEffect(activeCoverage.salesmanName, activeCoverage.coveredMatchKeys, activeCoverage.source) {
        if (editingCard == null) {
            val hasAnyEditedQty = items.any { it.currentStock > 0.0 || it.actualOrder > 0.0 || it.manualSuggestionOverride }
            if (!hasAnyEditedQty) {
                val refreshed = onComputeSuggestedItems(outletKey, outletName, salesman)
                if (refreshed.isNotEmpty()) {
                    items = refreshed
                }
            }
        }
    }

    var showOutletPicker by remember { mutableStateOf(false) }
    var showSkuPicker by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun captureGpsNow(silentIfFail: Boolean = false) {
        scope.launch {
            isCapturingGps = true
            val fix = DailyLocationHelper.captureCurrentLocation(context)
            isCapturingGps = false
            if (fix != null) {
                gpsLat = fix.lat
                gpsLng = fix.lng
                gpsAccuracyMeters = fix.accuracyMeters
                gpsAltitudeMeters = fix.altitudeMeters
                compassDegrees = fix.compassDegrees
                gpsCapturedAt = fix.capturedAt
                if (fix.address.isNotBlank()) gpsAddress = fix.address
                if (!silentIfFail) onMessage("GPS Maps berhasil dikunci")
            } else if (!silentIfFail) {
                onMessage("Lokasi GPS belum terbaca. Pastikan GPS HP aktif.")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) captureGpsNow()
        else onMessage("Izin lokasi ditolak. Alamat stempel tetap bisa diketik manual.")
    }

    LaunchedEffect(editingCard?.id) {
        if (editingCard == null && gpsLat == null && DailyLocationHelper.hasLocationPermission(context)) {
            captureGpsNow(silentIfFail = true)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val raw = pendingCameraFile
        pendingCameraFile = null
        if (success && raw != null && raw.exists()) {
            onFinalizeCameraPhoto(raw) { savedPath ->
                if (savedPath.isNotBlank()) {
                    val meta = DailyPhotoMeta(
                        path = savedPath,
                        capturedAt = System.currentTimeMillis(),
                        lat = gpsLat,
                        lng = gpsLng,
                        accuracyMeters = gpsAccuracyMeters,
                        altitudeMeters = gpsAltitudeMeters,
                        compassDegrees = compassDegrees,
                        address = gpsAddress
                    )
                    photoMetas = (photoMetas + meta).take(4)
                }
            }
        }
    }

    fun launchCameraCapture() {
        if (photoMetas.size >= 4) {
            onMessage("Maksimal 4 Foto Confident per Kartu Stok")
            return
        }
        val (file, uri) = onCreateCameraTarget()
        pendingCameraFile = file
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else onMessage("Izin kamera diperlukan untuk mengambil Foto Confident")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val remain = (4 - photoMetas.size).coerceAtLeast(0)
        if (remain == 0) {
            onMessage("Maksimal 4 Foto Confident per Kartu Stok")
            return@rememberLauncherForActivityResult
        }
        onImportGalleryPhotos(uris.take(remain)) { paths ->
            val now = System.currentTimeMillis()
            val added = paths.map { p ->
                DailyPhotoMeta(
                    path = p,
                    capturedAt = now,
                    lat = gpsLat,
                    lng = gpsLng,
                    accuracyMeters = gpsAccuracyMeters,
                    altitudeMeters = gpsAltitudeMeters,
                    compassDegrees = compassDegrees,
                    address = gpsAddress
                )
            }
            photoMetas = (photoMetas + added).take(4)
        }
    }

    fun buildEntity(): StockCardEntity? {
        val cleanName = outletName.trim()
        if (cleanName.isEmpty()) {
            onMessage("Nama outlet wajib diisi")
            return null
        }
        val stampedPhotos = photoMetas.map { m ->
            m.copy(
                lat = m.lat ?: gpsLat,
                lng = m.lng ?: gpsLng,
                accuracyMeters = m.accuracyMeters ?: gpsAccuracyMeters,
                altitudeMeters = m.altitudeMeters ?: gpsAltitudeMeters,
                compassDegrees = m.compassDegrees ?: compassDegrees,
                address = m.address.ifBlank { gpsAddress }
            )
        }
        val now = System.currentTimeMillis()
        return StockCardEntity(
            id = editingCard?.id ?: 0L,
            visitDate = visitDate.trim().ifBlank { StockCardEngine.todayIso() },
            visitTime = visitTime.trim().ifBlank { StockCardEngine.nowTimeHm() },
            outletKey = outletKey.trim(),
            outletNo = outletNo.trim(),
            outletName = cleanName,
            outletType = outletType.trim(),
            salesman = salesman.trim(),
            rayon = rayon.trim(),
            kabupaten = kabupaten.trim(),
            itemsJson = StockCardEngine.encodeItems(items),
            gpsLat = gpsLat,
            gpsLng = gpsLng,
            gpsAccuracyMeters = gpsAccuracyMeters,
            gpsAltitudeMeters = gpsAltitudeMeters,
            compassDegrees = compassDegrees,
            gpsAddress = gpsAddress.trim(),
            gpsCapturedAt = gpsCapturedAt,
            photoPathsJson = DailyActivityAnalytics.encodePhotoPaths(stampedPhotos.map { it.path }),
            photoMetaJson = DailyActivityAnalytics.encodePhotoMeta(stampedPhotos),
            notes = notes.trim(),
            createdAt = editingCard?.createdAt ?: now,
            updatedAt = now
        )
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingCard == null) "Buat Kartu Stok Outlet" else "Edit Kartu Stok Outlet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Nama & tipe outlet · Foto Confident + GPS · Stok, Saran & Order",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stock_form_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                // Outlet Picker & Name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = outletName,
                        onValueChange = { outletName = it },
                        label = { Text("Nama Outlet *") },
                        placeholder = { Text("Contoh: Toko Samudra") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_form_outlet_name")
                    )
                    OutlinedButton(
                        onClick = { showOutletPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("stock_form_pick_outlet_button")
                    ) {
                        Icon(Icons.Default.Storefront, contentDescription = "Pilih Outlet", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pilih")
                    }
                }

                // Tipe Outlet Chips + Custom Input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tipe Outlet",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DEFAULT_OUTLET_TYPES.forEach { preset ->
                            FilterChip(
                                selected = outletType.equals(preset, ignoreCase = true),
                                onClick = { outletType = preset },
                                label = { Text(preset, fontSize = 12.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = outletType,
                        onValueChange = { outletType = it },
                        label = { Text("Tipe / Channel Outlet (bisa ketik manual)") },
                        placeholder = { Text("Mis. Grosir, Semi Grosir, Retail, Minimarket…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_form_outlet_type")
                    )
                }

                // Salesman + Rayon + Tanggal + Jam
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = salesman,
                        onValueChange = { salesman = it },
                        label = { Text("Salesman") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rayon,
                        onValueChange = { rayon = it },
                        label = { Text("Rayon") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { visitDate = it },
                        label = { Text("Tanggal (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = visitTime,
                        onValueChange = { visitTime = it },
                        label = { Text("Jam") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                // Keabsahan GPS Maps & Tanggal (Reusing DailyGpsProofCard)
                DailyGpsProofCard(
                    gpsLat = gpsLat,
                    gpsLng = gpsLng,
                    gpsAccuracyMeters = gpsAccuracyMeters,
                    gpsAltitudeMeters = gpsAltitudeMeters,
                    compassDegrees = compassDegrees,
                    gpsAddress = gpsAddress,
                    gpsCapturedAt = gpsCapturedAt,
                    isCapturingGps = isCapturingGps,
                    activityDate = visitDate,
                    activityTime = visitTime,
                    onAddressChange = { gpsAddress = it },
                    onCaptureGpsClick = {
                        if (DailyLocationHelper.hasLocationPermission(context)) {
                            captureGpsNow()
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

                // Foto Confident (Camera + Photo Picker, max 4)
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
                        Text(
                            text = "FOTO CONFIDENT & KEABSAHAN (${photoMetas.size}/4)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                                    if (granted) launchCameraCapture()
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                enabled = photoMetas.size < 4,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stock_form_camera_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kamera")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = photoMetas.size < 4,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stock_form_gallery_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri")
                            }
                        }

                        if (photoMetas.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(photoMetas, key = { idx, m -> "${idx}_${m.path}" }) { idx, meta ->
                                    val bmp by loadDailyActivityBitmapState(meta.path, maxDim = 256)
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        val img = bmp
                                        if (img != null) {
                                            Image(
                                                bitmap = img,
                                                contentDescription = "Foto confident ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                photoMetas = photoMetas.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(28.dp)
                                                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus foto",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        if (meta.hasGps || (gpsLat != null && gpsLng != null)) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp)
                                            ) {
                                                Text(
                                                    text = "GPS",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF6EE7B7),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // SKU Table Editor (Stok, Saran Order, Order / Realisasi)
                StockCardItemsTableEditor(
                    items = items,
                    coverage = activeCoverage,
                    onItemsChange = { items = it },
                    onAddSkuClick = { showSkuPicker = true },
                    onAutoFillSuggestedFromHistory = {
                        val suggested = onComputeSuggestedItems(outletKey, outletName, salesman)
                        if (suggested.isEmpty()) {
                            onMessage("Belum ada data SKU LBP yang tersedia")
                        } else {
                            val suggestedByName = suggested.associateBy { it.productName.trim().lowercase(Locale.ROOT) }
                            val refreshedExisting = items.map { existing ->
                                val fresh = suggestedByName[existing.productName.trim().lowercase(Locale.ROOT)]
                                if (fresh != null) {
                                    val updated = existing.copy(
                                        avgWeeklyQty = fresh.avgWeeklyQty,
                                        targetMonthlyQty = fresh.targetMonthlyQty,
                                        mtdNetQty = fresh.mtdNetQty
                                    )
                                    updated.copy(
                                        suggestedOrder = StockCardEngine.recomputeSuggestedOrderForStock(
                                            item = updated,
                                            newStock = updated.currentStock
                                        )
                                    )
                                } else {
                                    existing
                                }
                            }
                            val existingKeys = refreshedExisting.map { it.productName.trim().lowercase(Locale.ROOT) }.toSet()
                            val additions = suggested.filter {
                                !existingKeys.contains(it.productName.trim().lowercase(Locale.ROOT))
                            }
                            items = StockCardEngine.sortItemsByDivision(refreshedExisting + additions)
                            val covNote = if (activeCoverage.isFiltered) " (${activeCoverage.shortDivisionsLabel})" else ""
                            onMessage(
                                if (additions.isNotEmpty()) {
                                    "${additions.size} SKU ditambahkan & saran target disegarkan$covNote"
                                } else {
                                    "Saran target disegarkan untuk ${refreshedExisting.size} SKU$covNote"
                                }
                            )
                        }
                    }
                )

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Kunjungan / Display (Opsional)") },
                    placeholder = { Text("Contoh: Rak depan rapi, stok kopi menipis jelang akhir pekan…") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_form_notes_input")
                )

                // Save & Export CTAs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            buildEntity()?.let { onSave(it, false) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("stock_form_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            buildEntity()?.let { onSave(it, true) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 50.dp)
                            .testTag("stock_form_save_export_wa_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan & Foto WA", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showOutletPicker) {
        StockCardOutletPickerDialog(
            outlets = outletOptions,
            onSelect = { picked ->
                outletKey = picked.key
                outletNo = picked.outletNo
                outletName = picked.name
                outletType = picked.tipe.takeIf { it != "—" }.orEmpty()
                val resolvedPickedSalesman = picked.salesman.takeIf { it != "—" }.orEmpty()
                salesman = resolvedPickedSalesman
                rayon = picked.rayon.takeIf { it != "—" }.orEmpty()
                kabupaten = picked.kabupaten.takeIf { it != "—" }.orEmpty()
                val hasAnyEditedQty = items.any { it.currentStock > 0.0 || it.actualOrder > 0.0 || it.manualSuggestionOverride }
                if (items.isEmpty() || !hasAnyEditedQty) {
                    val autoItems = onComputeSuggestedItems(picked.key, picked.name, resolvedPickedSalesman)
                    if (autoItems.isNotEmpty()) {
                        items = autoItems
                        val cov = onResolveSalesmanCoverage(resolvedPickedSalesman, picked.key, picked.name)
                        val covSuffix = if (cov.isFiltered) " · ${cov.badgeText}" else ""
                        onMessage("${autoItems.size} SKU dimuat untuk ${picked.name}$covSuffix")
                    }
                }
                showOutletPicker = false
            },
            onDismiss = { showOutletPicker = false }
        )
    }

    if (showSkuPicker) {
        StockCardSkuPickerDialog(
            productMaster = productMaster,
            skuRecencyCatalog = skuRecencyCatalog,
            fallbackProductNames = fallbackProductNames,
            coverage = activeCoverage,
            onPick = { pcode, name, divisi, unit ->
                val dup = items.any { it.productName.equals(name, ignoreCase = true) }
                if (dup) {
                    onMessage("$name sudah ada di tabel")
                } else {
                    val enriched = onEnrichManualSku(outletKey, outletName, pcode, name, divisi, unit)
                    items = StockCardEngine.sortItemsByDivision(items + enriched)
                }
                showSkuPicker = false
            },
            onDismiss = { showSkuPicker = false }
        )
    }
}
