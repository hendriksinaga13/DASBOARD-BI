package com.example.data.repository

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.M245Dao
import com.example.data.local.M245Database
import com.example.data.local.M245RollupEngine
import com.example.data.local.OutletMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.TransactionEntity
import com.example.domain.M245AnalyticsEngine
import com.example.domain.M245Formatters
import com.example.domain.RayonAuditReport
import com.example.domain.RayonNormalizationEngine
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DatasetHydrationPhase {
    IDLE,
    LOADING_ACTIVE,
    PARTIAL_READY,
    FULL_READY
}

data class SharedDatasetSnapshot(
    val datasetVersion: Long = 0L,
    val hydrationPhase: DatasetHydrationPhase = DatasetHydrationPhase.IDLE,
    val hydrationProgress: Float = 0f,
    val loadedTxCount: Int = 0,
    val totalTxCount: Int = 0,
    val transactions: List<TransactionEntity> = emptyList(),
    val masterOutlets: List<OutletMasterEntity> = emptyList(),
    val allKnownMonths: List<String> = emptyList(),
    val rayonAliases: List<RayonAliasEntity> = emptyList(),
    val rayonAuditReport: RayonAuditReport = RayonAuditReport(),
    val canonicalRayonByKey: Map<String, String> = emptyMap(),
    val latestDay: String? = null
) {
    val isInitialLoading: Boolean
        get() = hydrationPhase == DatasetHydrationPhase.IDLE ||
            hydrationPhase == DatasetHydrationPhase.LOADING_ACTIVE

    val isHydratingHistory: Boolean
        get() = hydrationPhase == DatasetHydrationPhase.PARTIAL_READY
}

/**
 * Process-scoped shared normalized dataset cache.
 *
 * Eliminates duplicate Room full-table reads and duplicate RayonNormalizationEngine runs
 * across DashboardViewModel and SettingsViewModel, and loads large LBP datasets
 * progressively (Stage 1: active/latest period first -> Stage 2: historical chunks).
 */
object M245SharedDatasetCache {

    private const val PROGRESSIVE_THRESHOLD_ROWS = 5_000
    private const val TX_CHUNK_SIZE = 4_500
    private const val OUTLET_CHUNK_SIZE = 2_500

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val versionCounter = AtomicLong(0L)

    private val _snapshot = MutableStateFlow(SharedDatasetSnapshot())
    val snapshot: StateFlow<SharedDatasetSnapshot> = _snapshot.asStateFlow()

    fun ensureStarted(dao: M245Dao, database: M245Database? = null) {
        if (!started.compareAndSet(false, true)) return

        scope.launch {
            if (database != null) {
                runCatching {
                    M245RollupEngine.normalizeLegacyFiscalPeriodsIfNeeded(database, dao)
                }
            }
            combine(
                dao.observeTransactionsSignature().distinctUntilChanged(),
                dao.observeMasterOutletsSignature().distinctUntilChanged(),
                dao.observeRayonAliases().distinctUntilChanged()
            ) { txSig, outletSig, aliases ->
                Triple(txSig, outletSig, aliases)
            }.collectLatest { (_, _, aliases) ->
                if (database != null) {
                    runCatching {
                        M245RollupEngine.normalizeLegacyFiscalPeriodsIfNeeded(database, dao)
                    }
                }
                hydrateDataset(dao = dao, aliases = aliases)
            }
        }
    }

    private suspend fun hydrateDataset(
        dao: M245Dao,
        aliases: List<RayonAliasEntity>
    ) {
        val current = _snapshot.value
        val totalTx = dao.getTransactionCountOnce()
        val totalOutlets = dao.getMasterOutletCountOnce()

        if (totalTx == 0 && totalOutlets == 0) {
            _snapshot.value = SharedDatasetSnapshot(
                datasetVersion = versionCounter.incrementAndGet(),
                hydrationPhase = DatasetHydrationPhase.FULL_READY,
                hydrationProgress = 1f,
                loadedTxCount = 0,
                totalTxCount = 0,
                transactions = emptyList(),
                masterOutlets = emptyList(),
                allKnownMonths = emptyList(),
                rayonAliases = aliases,
                rayonAuditReport = RayonAuditReport(),
                canonicalRayonByKey = emptyMap(),
                latestDay = null
            )
            return
        }

        // Only show initial skeleton phase if no dataset has been hydrated yet
        if (current.transactions.isEmpty() && current.masterOutlets.isEmpty()) {
            _snapshot.value = current.copy(
                hydrationPhase = DatasetHydrationPhase.LOADING_ACTIVE,
                hydrationProgress = 0.08f,
                totalTxCount = totalTx
            )
        }

        // Per-hydration string interner collapses repetitive SQLite cursor strings (salesman, rayon,
        // outlet, product, divisi, subbrand, wilayah) into shared references — cuts JVM heap ~60%.
        val stringPool = HashMap<String, String>(8192)
        fun intern(value: String): String {
            if (value.isEmpty()) return ""
            val existing = stringPool[value]
            if (existing != null) return existing
            if (stringPool.size < 32_000) {
                stringPool[value] = value
            }
            return value
        }

        fun internTx(tx: TransactionEntity): TransactionEntity = tx.copy(
            fileName = intern(tx.fileName),
            day = intern(tx.day),
            periode = intern(M245Formatters.normalizeFiscalPeriod(tx.periode)),
            week = intern(tx.week),
            tt = intern(tx.tt),
            salesman = intern(tx.salesman),
            salesTeam = intern(tx.salesTeam),
            rayon = intern(tx.rayon),
            outletNo = intern(tx.outletNo),
            outlet = intern(tx.outlet),
            outletKey = intern(tx.outletKey),
            tipe = intern(tx.tipe),
            pcode = intern(tx.pcode),
            product = intern(tx.product),
            kemasan = intern(tx.kemasan),
            subbrand = intern(tx.subbrand),
            divisi = intern(tx.divisi),
            channel = intern(tx.channel),
            kabupaten = intern(tx.kabupaten),
            kecamatan = intern(tx.kecamatan),
            kelurahan = intern(tx.kelurahan)
        )

        fun internOutlet(o: OutletMasterEntity): OutletMasterEntity = o.copy(
            fileName = intern(o.fileName),
            rayon = intern(o.rayon),
            kabupaten = intern(o.kabupaten),
            kecamatan = intern(o.kecamatan),
            kelurahan = intern(o.kelurahan),
            tipe = intern(o.tipe),
            grup = intern(o.grup),
            channel = intern(o.channel),
            salesman = intern(o.salesman),
            salesTeam = intern(o.salesTeam)
        )

        // Load master outlets in safe cursor-friendly chunks with string interning
        val rawOutlets = ArrayList<OutletMasterEntity>(totalOutlets)
        var outletOffset = 0
        while (outletOffset < totalOutlets) {
            val chunk = dao.getMasterOutletsPaged(OUTLET_CHUNK_SIZE, outletOffset)
            if (chunk.isEmpty()) break
            for (o in chunk) rawOutlets.add(internOutlet(o))
            outletOffset += chunk.size
        }

        val rawPeriods = dao.getDistinctTransactionPeriodsOnce()
        val sortedPeriods = rawPeriods
            .asSequence()
            .map { M245Formatters.normalizeFiscalPeriod(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
            .toList()

        // Fast single-stage path for small/medium datasets (avoids unnecessary 2-stage flicker)
        if (totalTx <= PROGRESSIVE_THRESHOLD_ROWS || sortedPeriods.size <= 1) {
            val allRawTxs = ArrayList<TransactionEntity>(totalTx)
            var offset = 0
            while (offset < totalTx) {
                val chunk = dao.getTransactionsPaged(TX_CHUNK_SIZE, offset)
                if (chunk.isEmpty()) break
                for (tx in chunk) allRawTxs.add(internTx(tx))
                offset += chunk.size
            }
            val normalized = withContext(Dispatchers.Default) {
                RayonNormalizationEngine.normalizeAndAudit(
                    rawTransactions = allRawTxs,
                    rawMasterOutlets = rawOutlets,
                    rawSurveys = emptyList(),
                    aliases = aliases
                )
            }
            allRawTxs.clear()
            rawOutlets.clear()
            stringPool.clear()
            val latestDay = extractLatestDay(normalized.transactions)
            _snapshot.value = SharedDatasetSnapshot(
                datasetVersion = versionCounter.incrementAndGet(),
                hydrationPhase = DatasetHydrationPhase.FULL_READY,
                hydrationProgress = 1f,
                loadedTxCount = normalized.transactions.size,
                totalTxCount = normalized.transactions.size,
                transactions = normalized.transactions,
                masterOutlets = normalized.masterOutlets,
                allKnownMonths = sortedPeriods,
                rayonAliases = aliases,
                rayonAuditReport = normalized.auditReport,
                canonicalRayonByKey = normalized.canonicalByNormalizedKey,
                latestDay = latestDay
            )
            return
        }

        // Stage 1: Load latest active period first so Overview renders immediately
        val latestPeriod = sortedPeriods.last()
        val stage1RawTxs = dao.getTransactionsByPeriodOnce(latestPeriod).map(::internTx)
        val stage1Normalized = withContext(Dispatchers.Default) {
            RayonNormalizationEngine.normalizeAndAudit(
                rawTransactions = stage1RawTxs,
                rawMasterOutlets = rawOutlets,
                rawSurveys = emptyList(),
                aliases = aliases
            )
        }
        val stage1LatestDay = extractLatestDay(stage1Normalized.transactions)
        val stage1Progress = (stage1RawTxs.size.toFloat() / totalTx.coerceAtLeast(1))
            .coerceIn(0.15f, 0.85f)

        _snapshot.value = SharedDatasetSnapshot(
            datasetVersion = versionCounter.incrementAndGet(),
            hydrationPhase = DatasetHydrationPhase.PARTIAL_READY,
            hydrationProgress = stage1Progress,
            loadedTxCount = stage1RawTxs.size,
            totalTxCount = totalTx,
            transactions = stage1Normalized.transactions,
            masterOutlets = stage1Normalized.masterOutlets,
            allKnownMonths = sortedPeriods,
            rayonAliases = aliases,
            rayonAuditReport = stage1Normalized.auditReport,
            canonicalRayonByKey = stage1Normalized.canonicalByNormalizedKey,
            latestDay = stage1LatestDay
        )

        // Stage 2: Stream remaining historical periods in chunks on Dispatchers.IO with string interning
        val combinedRawTxs = ArrayList<TransactionEntity>(totalTx)
        combinedRawTxs.addAll(stage1RawTxs)
        var historyOffset = 0
        while (true) {
            val chunk = dao.getTransactionsExcludingPeriodPaged(
                excludePeriode = latestPeriod,
                limit = TX_CHUNK_SIZE,
                offset = historyOffset
            )
            if (chunk.isEmpty()) break
            for (tx in chunk) combinedRawTxs.add(internTx(tx))
            historyOffset += chunk.size

            // Update lightweight progress indicator without triggering full analytics recompute
            val progress = (combinedRawTxs.size.toFloat() / totalTx.coerceAtLeast(1))
                .coerceIn(stage1Progress, 0.96f)
            _snapshot.value = _snapshot.value.copy(
                hydrationProgress = progress,
                loadedTxCount = combinedRawTxs.size
            )
        }

        // Normalize full dataset once and release temporary raw list promptly to cap RAM peak
        val fullNormalized = withContext(Dispatchers.Default) {
            RayonNormalizationEngine.normalizeAndAudit(
                rawTransactions = combinedRawTxs,
                rawMasterOutlets = rawOutlets,
                rawSurveys = emptyList(),
                aliases = aliases
            )
        }
        combinedRawTxs.clear()
        rawOutlets.clear()
        stringPool.clear()
        val fullLatestDay = extractLatestDay(fullNormalized.transactions) ?: stage1LatestDay

        _snapshot.value = SharedDatasetSnapshot(
            datasetVersion = versionCounter.incrementAndGet(),
            hydrationPhase = DatasetHydrationPhase.FULL_READY,
            hydrationProgress = 1f,
            loadedTxCount = fullNormalized.transactions.size,
            totalTxCount = fullNormalized.transactions.size,
            transactions = fullNormalized.transactions,
            masterOutlets = fullNormalized.masterOutlets,
            allKnownMonths = sortedPeriods,
            rayonAliases = aliases,
            rayonAuditReport = fullNormalized.auditReport,
            canonicalRayonByKey = fullNormalized.canonicalByNormalizedKey,
            latestDay = fullLatestDay
        )
    }

    private fun extractLatestDay(txs: List<TransactionEntity>): String? {
        var best: String? = null
        for (r in txs) {
            val d = r.day.trim()
            if (d.length >= 10 && (best == null || d > best)) {
                best = d
            }
        }
        return best
    }

    /**
     * Fast <1ms survey Rayon normalization using the already-computed canonical Rayon map.
     * Avoids re-normalizing tens of thousands of transactions when a single survey is added/edited.
     */
    fun normalizeSurveysLightweight(
        rawSurveys: List<CompetitorSurveyEntity>,
        snapshot: SharedDatasetSnapshot
    ): List<CompetitorSurveyEntity> {
        if (rawSurveys.isEmpty()) return emptyList()
        val aliasMap = snapshot.rayonAliases.associate {
            RayonNormalizationEngine.normalizeKey(it.rawKey.ifBlank { it.rawLabel }) to
                RayonNormalizationEngine.cleanDisplay(it.canonicalRayon)
        }
        val canonicalMap = snapshot.canonicalRayonByKey
        return rawSurveys.map { s ->
            val key = RayonNormalizationEngine.normalizeKey(s.rayon)
            if (key.isEmpty()) {
                s
            } else {
                val resolved = aliasMap[key]?.takeIf { it.isNotEmpty() }
                    ?: canonicalMap[key]
                    ?: RayonNormalizationEngine.cleanDisplay(s.rayon)
                if (resolved.isNotEmpty() && resolved != s.rayon) {
                    s.copy(rayon = resolved)
                } else {
                    s
                }
            }
        }
    }
}
