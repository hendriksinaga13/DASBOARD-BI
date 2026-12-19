package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.CompetitorSurveyEntity
import com.example.domain.CompetitorSurveyAnalytics
import com.example.domain.CompetitorSurveyPrefill
import com.example.domain.CompetitorSurveyShareFormatter
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyLocationHelper
import com.example.domain.OutletMonitoringRow
import com.example.domain.SurveyPriceUnit
import com.example.domain.SurveyPromoType
import com.example.domain.SurveyShelfVisibility
import com.example.domain.SurveyStockStatus
import com.example.domain.SurveyThreatLevel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalBiColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompetitorSurveyFormSheet(
    editingSurvey: CompetitorSurveyEntity?,
    prefill: CompetitorSurveyPrefill?,
    outletOptions: List<OutletMonitoringRow>,
    ownProductOptions: List<String>,
    recentBrands: List<String>,
    onCreateCameraTarget: () -> Pair<File, Uri>,
    onImportGalleryPhoto: (Uri, (String) -> Unit) -> Unit,
    onFinalizeCameraPhoto: (File, (String) -> Unit) -> Unit,
    onPhotoMessage: (String) -> Unit,
    onSave: (CompetitorSurveyEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bi = LocalBiColors.current
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val formSeed = remember(editingSurvey?.id, prefill) { "${editingSurvey?.id ?: 0L}_${prefill?.hashCode() ?: 0}" }

    var surveyDate by remember(formSeed) { mutableStateOf(editingSurvey?.surveyDate ?: todayIso) }
    var outletKey by remember(formSeed) { mutableStateOf(editingSurvey?.outletKey ?: prefill?.outletKey.orEmpty()) }
    var outletNo by remember(formSeed) { mutableStateOf(editingSurvey?.outletNo ?: prefill?.outletNo.orEmpty()) }
    var outletName by remember(formSeed) { mutableStateOf(editingSurvey?.outletName ?: prefill?.outletName.orEmpty()) }
    var salesman by remember(formSeed) { mutableStateOf(editingSurvey?.salesman ?: prefill?.salesman ?: "—") }
    var rayon by remember(formSeed) { mutableStateOf(editingSurvey?.rayon ?: prefill?.rayon ?: "—") }
    var kabupaten by remember(formSeed) { mutableStateOf(editingSurvey?.kabupaten ?: prefill?.kabupaten ?: "—") }

    var competitorBrand by remember(formSeed) { mutableStateOf(editingSurvey?.competitorBrand.orEmpty()) }
    var competitorProduct by remember(formSeed) { mutableStateOf(editingSurvey?.competitorProduct.orEmpty()) }
    var ownProductRef by remember(formSeed) { mutableStateOf(editingSurvey?.ownProductRef.orEmpty()) }
    var competitorPriceText by remember(formSeed) {
        mutableStateOf(formatPriceInput(editingSurvey?.competitorPrice ?: 0.0))
    }
    var ownPriceText by remember(formSeed) {
        mutableStateOf(formatPriceInput(editingSurvey?.ownPrice ?: 0.0))
    }
    var priceUnit by remember(formSeed) {
        mutableStateOf(SurveyPriceUnit.fromCode(editingSurvey?.priceUnit ?: SurveyPriceUnit.KARTON.code))
    }
    var promoType by remember(formSeed) {
        mutableStateOf(SurveyPromoType.fromCode(editingSurvey?.promoType ?: SurveyPromoType.TIDAK_ADA.code))
    }
    var promoDetail by remember(formSeed) { mutableStateOf(editingSurvey?.promoDetail.orEmpty()) }
    var stockStatus by remember(formSeed) {
        mutableStateOf(SurveyStockStatus.fromCode(editingSurvey?.stockStatus ?: SurveyStockStatus.NORMAL.code))
    }
    var shelfVisibility by remember(formSeed) {
        mutableStateOf(SurveyShelfVisibility.fromCode(editingSurvey?.shelfVisibility ?: SurveyShelfVisibility.SEIMBANG.code))
    }
    var threatLevel by remember(formSeed) {
        mutableStateOf(SurveyThreatLevel.fromCode(editingSurvey?.threatLevel ?: SurveyThreatLevel.SEDANG.code))
    }
    var notes by remember(formSeed) { mutableStateOf(editingSurvey?.notes ?: prefill?.notes.orEmpty()) }
    var photoPath by remember(formSeed) { mutableStateOf(editingSurvey?.photoPath ?: prefill?.photoPath.orEmpty()) }

    var gpsLat by remember(formSeed) { mutableStateOf(editingSurvey?.gpsLat) }
    var gpsLng by remember(formSeed) { mutableStateOf(editingSurvey?.gpsLng) }
    var gpsAccuracyMeters by remember(formSeed) { mutableStateOf(editingSurvey?.gpsAccuracyMeters) }
    var gpsAltitudeMeters by remember(formSeed) { mutableStateOf(editingSurvey?.gpsAltitudeMeters) }
    var compassDegrees by remember(formSeed) { mutableStateOf(editingSurvey?.compassDegrees) }
    var gpsAddress by remember(formSeed) { mutableStateOf(editingSurvey?.gpsAddress.orEmpty()) }
    var gpsCapturedAt by remember(formSeed) { mutableStateOf(editingSurvey?.gpsCapturedAt ?: 0L) }
    var isCapturingGps by remember { mutableStateOf(false) }

    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showOutletPicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }

    fun captureGpsNow(silentIfFail: Boolean = false) {
        scope.launch {
            isCapturingGps = true
            val fallbackArea = listOf(outletName, rayon, kabupaten)
                .filter { it.isNotBlank() && it != "—" }
                .joinToString(", ")
            val fix = DailyLocationHelper.captureCurrentLocation(context, fallbackAreaLabel = fallbackArea)
            isCapturingGps = false
            if (fix != null) {
                gpsLat = fix.lat
                gpsLng = fix.lng
                gpsAccuracyMeters = fix.accuracyMeters
                gpsAltitudeMeters = fix.altitudeMeters
                compassDegrees = fix.compassDegrees
                gpsCapturedAt = fix.capturedAt
                if (fix.address.isNotBlank()) gpsAddress = fix.address
                if (!silentIfFail) onPhotoMessage("GPS Maps & Kompas berhasil dikunci untuk stempel foto survey")
            } else if (!silentIfFail) {
                onPhotoMessage("Lokasi GPS belum terbaca. Pastikan GPS HP aktif atau isi alamat manual.")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) captureGpsNow()
        else onPhotoMessage("Izin lokasi ditolak. Foto survey tetap memakai jam & alamat manual.")
    }

    LaunchedEffect(formSeed) {
        if (editingSurvey == null && gpsLat == null && DailyLocationHelper.hasLocationPermission(context)) {
            captureGpsNow(silentIfFail = true)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            onImportGalleryPhoto(uri) { savedPath ->
                isProcessingPhoto = false
                if (savedPath.isNotBlank()) {
                    photoPath = savedPath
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
                    photoPath = savedPath
                }
            }
        } else if (rawFile != null) {
            runCatching { rawFile.delete() }
        }
    }

    val launchCameraCapture = {
        runCatching {
            val (file, uri) = onCreateCameraTarget()
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraFile = null
            onPhotoMessage("Gagal membuka kamera perangkat.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onPhotoMessage("Izin kamera ditolak. Anda tetap bisa memilih foto dari Galeri.")
        }
    }

    val compPrice = parsePositivePrice(competitorPriceText)
    val ownPrice = parsePositivePrice(ownPriceText)
    val liveGapLabel = remember(compPrice, ownPrice) {
        CompetitorSurveyShareFormatter.formatGapLabel(compPrice, ownPrice)
    }
    val liveGapRp = remember(compPrice, ownPrice) {
        CompetitorSurveyAnalytics.priceGapRp(compPrice, ownPrice)
    }

    LockedModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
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
                            text = if (editingSurvey == null) {
                                stringResource(R.string.survey_form_title_new)
                            } else {
                                stringResource(R.string.survey_form_title_edit)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Catat harga, promo, stok & foto bukti kompetitor di lapangan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("survey_form_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1. Outlet & Tanggal
                FormSectionCard(title = "1. Lokasi Outlet & Tanggal") {
                    if (outletOptions.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showOutletPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("survey_pick_outlet_button")
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (outletName.isBlank()) "Pilih dari Master Outlet (${outletOptions.size})" else "Ganti Outlet dari Master",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedTextField(
                        value = outletName,
                        onValueChange = {
                            outletName = it
                            validationError = null
                        },
                        label = { Text("Nama Outlet *") },
                        placeholder = { Text("Contoh: Toko Sumber Rejeki") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("survey_outlet_name_input")
                    )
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
                            value = surveyDate,
                            onValueChange = { surveyDate = it },
                            label = { Text("Tanggal") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Brand & SKU Kompetitor
                FormSectionCard(title = "2. Brand & SKU Kompetitor") {
                    OutlinedTextField(
                        value = competitorBrand,
                        onValueChange = {
                            competitorBrand = it
                            validationError = null
                        },
                        label = { Text("Brand Kompetitor *") },
                        placeholder = { Text("Contoh: Indofood, Mayora, Wings…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("survey_brand_input")
                    )
                    if (recentBrands.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            recentBrands.take(6).forEach { brand ->
                                FilterChip(
                                    selected = competitorBrand.equals(brand, ignoreCase = true),
                                    onClick = {
                                        competitorBrand = brand
                                        validationError = null
                                    },
                                    label = { Text(brand, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = competitorProduct,
                        onValueChange = {
                            competitorProduct = it
                            validationError = null
                        },
                        label = { Text("Produk / SKU Kompetitor *") },
                        placeholder = { Text("Contoh: Mie Goreng 85g Karton isi 40") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("survey_product_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = ownProductRef,
                            onValueChange = { ownProductRef = it },
                            label = { Text("Produk Kita Pembanding (Opsional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (ownProductOptions.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showProductPicker = true },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("survey_pick_own_product_button")
                            ) {
                                Icon(Icons.Default.Inventory2, contentDescription = "Pilih SKU", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // 3. Perbandingan Harga
                FormSectionCard(title = "3. Harga & Satuan") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = competitorPriceText,
                            onValueChange = { competitorPriceText = filterNumericInput(it) },
                            label = { Text("Harga Kompetitor (Rp)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("survey_comp_price_input")
                        )
                        OutlinedTextField(
                            value = ownPriceText,
                            onValueChange = { ownPriceText = filterNumericInput(it) },
                            label = { Text("Harga Kita (Rp)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("survey_own_price_input")
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SurveyPriceUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = priceUnit == unit,
                                onClick = { priceUnit = unit },
                                label = { Text(unit.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                    if (liveGapLabel != null && liveGapRp != null) {
                        val (bg, fg) = when {
                            liveGapRp < -0.5 -> bi.negativeContainer to bi.negative
                            liveGapRp > 0.5 -> bi.positiveContainer to bi.positive
                            else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Selisih Harga Kompetitor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = fg
                                )
                                Text(
                                    text = liveGapLabel,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                    }
                }

                // 4. Promo, Stok & Ancaman
                FormSectionCard(title = "4. Promo, Stok & Penilaian Lapangan") {
                    Text(
                        text = "Jenis Promo Kompetitor",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SurveyPromoType.entries.forEach { p ->
                            FilterChip(
                                selected = promoType == p,
                                onClick = { promoType = p },
                                label = { Text(p.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                    if (promoType != SurveyPromoType.TIDAK_ADA) {
                        OutlinedTextField(
                            value = promoDetail,
                            onValueChange = { promoDetail = it },
                            label = { Text("Rincian Promo (Diskon / Bonus / Syarat)") },
                            placeholder = { Text("Contoh: Beli 10 karton gratis 1 karton, potongan Rp 5.000/ktn") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("survey_promo_detail_input")
                        )
                    }

                    Text(
                        text = "Ketersediaan Stok di Toko",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SurveyStockStatus.entries.forEach { st ->
                            FilterChip(
                                selected = stockStatus == st,
                                onClick = { stockStatus = st },
                                label = { Text(st.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    Text(
                        text = "Visibilitas Rak / Display",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SurveyShelfVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = shelfVisibility == vis,
                                onClick = { shelfVisibility = vis },
                                label = { Text(vis.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    Text(
                        text = "Tingkat Ancaman Kompetitor",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SurveyThreatLevel.entries.forEach { lvl ->
                            val selectedBg = when (lvl) {
                                SurveyThreatLevel.TINGGI -> bi.negative
                                SurveyThreatLevel.SEDANG -> bi.warning
                                SurveyThreatLevel.RENDAH -> bi.positive
                            }
                            FilterChip(
                                selected = threatLevel == lvl,
                                onClick = { threatLevel = lvl },
                                label = { Text(lvl.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = selectedBg,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan Lapangan") },
                        placeholder = { Text("Info tambahan dari pemilik toko, respon pembeli, rencana counter promo…") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("survey_notes_input")
                    )
                }

                // 5. Keabsahan GPS Maps & Kompas untuk Stempel Foto Survey
                DailyGpsProofCard(
                    gpsLat = gpsLat,
                    gpsLng = gpsLng,
                    gpsAccuracyMeters = gpsAccuracyMeters,
                    gpsAltitudeMeters = gpsAltitudeMeters,
                    compassDegrees = compassDegrees,
                    gpsAddress = gpsAddress,
                    gpsCapturedAt = gpsCapturedAt,
                    isCapturingGps = isCapturingGps,
                    activityDate = surveyDate,
                    activityTime = DailyActivityAnalytics.currentTimeHm(),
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

                // 6. Foto Bukti (Kamera & Photo Picker tanpa izin storage)
                FormSectionCard(title = "5. Foto Bukti Harga / Rak / Promo (Stempel GPS Otomatis)") {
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
                            enabled = !isProcessingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("survey_photo_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ambil Kamera", maxLines = 1, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("survey_photo_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Galeri", maxLines = 1, fontSize = 12.5.sp)
                        }
                    }

                    if (isProcessingPhoto) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Memproses & mengompres foto bukti…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (photoPath.isNotBlank()) {
                        val previewBitmap by loadSurveyBitmapState(photoPath, maxDim = 900)
                        if (previewBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Image(
                                    bitmap = previewBitmap!!,
                                    contentDescription = stringResource(R.string.survey_photo_preview_desc),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(180.dp)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { photoPath = "" },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("survey_photo_remove_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Hapus foto",
                                            tint = bi.negative
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Foto bukti tersimpan tetapi file tidak ditemukan di perangkat ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = bi.warning
                            )
                        }
                    } else {
                        Text(
                            text = "Opsional. Foto otomatis dikompres agar hemat penyimpanan offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (validationError != null) {
                    Surface(
                        color = bi.negativeContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = bi.negative,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        when {
                            outletName.isBlank() -> validationError = "Nama outlet wajib diisi."
                            competitorBrand.isBlank() -> validationError = "Brand kompetitor wajib diisi."
                            competitorProduct.isBlank() -> validationError = "Nama produk / SKU kompetitor wajib diisi."
                            else -> {
                                validationError = null
                                onSave(
                                    CompetitorSurveyEntity(
                                        id = editingSurvey?.id ?: 0L,
                                        surveyDate = surveyDate.trim().ifBlank { todayIso },
                                        outletKey = outletKey.trim(),
                                        outletNo = outletNo.trim(),
                                        outletName = outletName.trim(),
                                        salesman = salesman.trim().ifBlank { "—" },
                                        rayon = rayon.trim().ifBlank { "—" },
                                        kabupaten = kabupaten.trim().ifBlank { "—" },
                                        competitorBrand = competitorBrand.trim(),
                                        competitorProduct = competitorProduct.trim(),
                                        ownProductRef = ownProductRef.trim(),
                                        competitorPrice = compPrice,
                                        ownPrice = ownPrice,
                                        priceUnit = priceUnit.code,
                                        promoType = promoType.code,
                                        promoDetail = if (promoType == SurveyPromoType.TIDAK_ADA) "" else promoDetail.trim(),
                                        stockStatus = stockStatus.code,
                                        shelfVisibility = shelfVisibility.code,
                                        threatLevel = threatLevel.code,
                                        notes = notes.trim(),
                                        photoPath = photoPath.trim(),
                                        gpsLat = gpsLat,
                                        gpsLng = gpsLng,
                                        gpsAccuracyMeters = gpsAccuracyMeters,
                                        gpsAltitudeMeters = gpsAltitudeMeters,
                                        compassDegrees = compassDegrees,
                                        gpsAddress = gpsAddress.trim(),
                                        gpsCapturedAt = gpsCapturedAt,
                                        createdAt = editingSurvey?.createdAt ?: System.currentTimeMillis(),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    },
                    enabled = !isProcessingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("survey_form_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (editingSurvey == null) "Simpan Survey ke Database" else "Perbarui Data Survey",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showOutletPicker) {
        SearchableOutletPickerDialog(
            outlets = outletOptions,
            onSelect = { row ->
                outletKey = row.key
                outletNo = row.outletNo
                outletName = row.name
                salesman = row.salesman
                rayon = row.rayon
                kabupaten = row.kabupaten
                validationError = null
                showOutletPicker = false
            },
            onDismiss = { showOutletPicker = false }
        )
    }

    if (showProductPicker) {
        SearchableProductPickerDialog(
            products = ownProductOptions,
            onSelect = { sku ->
                ownProductRef = sku
                showProductPicker = false
            },
            onDismiss = { showProductPicker = false }
        )
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val bi = LocalBiColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, bi.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SearchableOutletPickerDialog(
    outlets: List<OutletMonitoringRow>,
    onSelect: (OutletMonitoringRow) -> Unit,
    onDismiss: () -> Unit
) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(outlets, q) {
        val term = q.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) outlets.take(60)
        else outlets.filter {
            it.name.lowercase(Locale.ROOT).contains(term) ||
                it.outletNo.lowercase(Locale.ROOT).contains(term) ||
                it.salesman.lowercase(Locale.ROOT).contains(term) ||
                it.rayon.lowercase(Locale.ROOT).contains(term)
        }.take(60)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Outlet", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Cari nama, kode, atau salesman…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.key }) { row ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(row) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = row.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${if (row.outletNo.isNotBlank()) "#${row.outletNo} · " else ""}${row.salesman} · ${row.rayon}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun SearchableProductPickerDialog(
    products: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(products, q) {
        val term = q.trim().lowercase(Locale.ROOT)
        if (term.isEmpty()) products.take(60)
        else products.filter { it.lowercase(Locale.ROOT).contains(term) }.take(60)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Produk Kita", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Cari SKU / produk kita…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it }) { sku ->
                        Text(
                            text = sku,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(sku) }
                                .padding(vertical = 11.dp, horizontal = 4.dp)
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun loadSurveyBitmapState(photoPath: String, maxDim: Int = 720) =
    produceState<ImageBitmap?>(
        initialValue = M245ThumbCache.getImageBitmap(photoPath, maxDim),
        key1 = photoPath,
        key2 = maxDim
    ) {
        if (value == null && photoPath.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                M245ThumbCache.loadOrDecode(photoPath, maxDim)?.asImageBitmap()
            }
        }
    }

private fun filterNumericInput(raw: String): String = raw.filter { it.isDigit() }

private fun parsePositivePrice(text: String): Double =
    text.filter { it.isDigit() }.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0

private fun formatPriceInput(value: Double): String =
    if (value > 0.0) value.toLong().toString() else ""
