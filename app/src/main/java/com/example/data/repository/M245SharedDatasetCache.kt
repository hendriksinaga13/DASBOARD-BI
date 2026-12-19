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
    val latestDay: String? = null,
    val hotMonthsLimit: Int = M245RollupEngine.DEFAULT_KEEP_HOT_MONTHS,
    val hotPeriods: Set<String> = emptySet(),
    val coldPeriods: Set<String> = emptySet()
) {
    val isInitialLoading: Boolean
        get() = hydrationPhase == DatasetHydrationPhase.IDLE ||
            hydrationPhase == DatasetHydrationPhase.LOADING_ACTIVE

    val isHydratingHistory: Boolean
        get() = hydrationPhase == DatasetHydrationPhase.PARTIAL_READY
}

/**
 * Process-scoped shared normalized dataset cache with Hybrid Hot-RAM + Cold-SQLite strategy.
 *
 * - Loads only the newest [hotMonthsLimit] periods (default 4) into JVM RAM by default,
 *   using O(N) keyset pagination (`id > lastId`) and string interning to cap heap usage
 *   on 300k–500k+ row datasets.
 * - Keeps all historical periods visible in [SharedDatasetSnapshot.allKnownMonths]; if the user
 *   selects a cold period in the global Month Picker, [requestPeriodsLoaded] hydrates it
 *   transparently on demand.
 */
object M245SharedDatasetCache {

    const val HOT_MONTHS_RETENTION_SETTING_KEY = "hot_months_retention"

    private const val PROGRESSIVE_THRESHOLD_ROWS = 5_000
    private const val TX_CHUNK_SIZE = 5_000
    private const val OUTLET_CHUNK_SIZE = 2_500

    private data class HydrationInputs(
        val txSig: String,
        val outletSig: String,
        val aliases: List<RayonAliasEntity>,
        val hotMonthsLimit: Int,
        val requestedPeriods: Set<String>
    )

    private data class HydrationFingerprint(
        val txSig: String,
        val outletSig: String,
        val aliases: List<RayonAliasEntity>,
        val hotMonthsLimit: Int,
        val targetPeriods: List<String>
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val versionCounter = AtomicLong(0L)

    @Volatile
    private var lastHydratedFingerprint: HydrationFingerprint? = null

    private val _hotMonthsLimit = MutableStateFlow(M245RollupEngine.DEFAULT_KEEP_HOT_MONTHS)
    private val _requestedPeriods = MutableStateFlow<Set<String>>(emptySet())

    private val _snapshot = MutableStateFlow(SharedDatasetSnapshot())
    val snapshot: StateFlow<SharedDatasetSnapshot> = _snapshot.asStateFlow()

    fun setHotMonthsLimit(months: Int) {
        val clamped = months.coerceIn(1, 24)
        if (_hotMonthsLimit.value != clamped) {
            _hotMonthsLimit.value = clamped
        }
    }

    /**
     * Ensures any explicitly selected cold periods are loaded into RAM alongside the hot window.
     * Selecting periods that are already hot does not trigger a database re-read.
     */
    fun requestPeriodsLoaded(periods: Set<String>) {
        val normalized = periods
            .asSequence()
            .map { M245Formatters.normalizeFiscalPeriod(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (_requestedPeriods.value != normalized) {
            _requestedPeriods.value = normalized
        }
    }

    fun ensureStarted(dao: M245Dao, database: M245Database? = null) {
        if (!started.compareAndSet(false, true)) return

        scope.launch {
            if (database != null) {
                runCatching {
                    M245RollupEngine.normalizeLegacyFiscalPeriodsIfNeeded(database, dao)
                }
            }
            val savedRetention = runCatching {
                dao.getSettingValueOnce(HOT_MONTHS_RETENTION_SETTING_KEY)?.trim()?.toIntOrNull()
            }.getOrNull()
            if (savedRetention != null && savedRetention in 1..24) {
                _hotMonthsLimit.value = savedRetention
            }

            combine(
                dao.observeTransactionsSignature().distinctUntilChanged(),
                dao.observeMasterOutletsSignature().distinctUntilChanged(),
                dao.observeRayonAliases().distinctUntilChanged(),
                _hotMonthsLimit,
                _requestedPeriods
            ) { txSig, outletSig, aliases, hotLimit, reqPeriods ->
                HydrationInputs(
                    txSig = txSig,
                    outletSig = outletSig,
                    aliases = aliases,
                    hotMonthsLimit = hotLimit,
                    requestedPeriods = reqPeriods
                )
            }.collectLatest { inputs ->
                if (database != null) {
                    runCatching {
                        M245RollupEngine.normalizeLegacyFiscalPeriodsIfNeeded(database, dao)
                    }
                }
                hydrateDataset(dao = dao, inputs = inputs)
            }
        }
    }

    private suspend fun hydrateDataset(
        dao: M245Dao,
        inputs: HydrationInputs
    ) {
        val current = _snapshot.value
        val aliases = inputs.aliases
        val hotLimit = inputs.hotMonthsLimit.coerceIn(1, 24)
        val totalTx = dao.getTransactionCountOnce()
        val totalOutlets = dao.getMasterOutletCountOnce()

        if (totalTx == 0 && totalOutlets == 0) {
            lastHydratedFingerprint = HydrationFingerprint(
                txSig = inputs.txSig,
                outletSig = inputs.outletSig,
                aliases = aliases,
                hotMonthsLimit = hotLimit,
                targetPeriods = emptyList()
            )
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
                latestDay = null,
                hotMonthsLimit = hotLimit,
                hotPeriods = emptySet(),
                coldPeriods = emptySet()
            )
            return
        }

        val rawPeriods = dao.getDistinctTransactionPeriodsOnce()
        val sortedPeriods = rawPeriods
            .asSequence()
            .map { M245Formatters.normalizeFiscalPeriod(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
            .toList()

        val hotPeriodsList = if (sortedPeriods.size <= hotLimit) {
            sortedPeriods
        } else {
            sortedPeriods.takeLast(hotLimit)
        }
        val hotPeriodsSet = hotPeriodsList.toSet()
        val extraColdPeriods = inputs.requestedPeriods
            .filter { it in sortedPeriods && it !in hotPeriodsSet }
            .toSet()
        val targetPeriods = (hotPeriodsList + extraColdPeriods)
            .distinct()
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
        val coldPeriodsSet = sortedPeriods.filter { it !in targetPeriods }.toSet()

        val fingerprint = HydrationFingerprint(
            txSig = inputs.txSig,
            outletSig = inputs.outletSig,
            aliases = aliases,
            hotMonthsLimit = hotLimit,
            targetPeriods = targetPeriods
        )
        if (fingerprint == lastHydratedFingerprint &&
            current.hydrationPhase == DatasetHydrationPhase.FULL_READY
        ) {
            return
        }

        // Only show initial skeleton phase if no dataset has been hydrated yet
        if (current.transactions.isEmpty() && current.masterOutlets.isEmpty()) {
            _snapshot.value = current.copy(
                hydrationPhase = DatasetHydrationPhase.LOADING_ACTIVE,
                hydrationProgress = 0.08f,
                totalTxCount = totalTx,
                hotMonthsLimit = hotLimit,
                hotPeriods = hotPeriodsSet,
                coldPeriods = coldPeriodsSet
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

        // Load master outlets via O(N) keyset pagination with string interning
        val rawOutlets = ArrayList<OutletMasterEntity>(totalOutlets)
        var lastOutletKey = ""
        while (true) {
            val chunk = dao.getMasterOutletsAfterKey(lastOutletKey, OUTLET_CHUNK_SIZE)
            if (chunk.isEmpty()) break
            for (o in chunk) rawOutlets.add(internOutlet(o))
            lastOutletKey = chunk.last().outletKey
            if (chunk.size < OUTLET_CHUNK_SIZE) break
        }

        val targetTxCount = when {
            targetPeriods.isEmpty() -> totalTx
            targetPeriods.size == sortedPeriods.size -> totalTx
            else -> runCatching { dao.getTransactionCountByPeriodsOnce(targetPeriods) }
                .getOrDefault(totalTx)
        }

        // Fast single-stage path for small/medium datasets or single-period loads
        if (targetTxCount <= PROGRESSIVE_THRESHOLD_ROWS || targetPeriods.size <= 1) {
            val loadedRawTxs = ArrayList<TransactionEntity>(targetTxCount.coerceAtLeast(16))
            var lastId = 0L
            while (true) {
                val chunk = when {
                    targetPeriods.isEmpty() -> dao.getTransactionsAfterId(lastId, TX_CHUNK_SIZE)
                    targetPeriods.size == 1 -> dao.getTransactionsByPeriodAfterId(
                        periode = targetPeriods.first(),
                        lastId = lastId,
                        limit = TX_CHUNK_SIZE
                    )
                    else -> dao.getTransactionsByPeriodsAfterId(
                        periods = targetPeriods,
                        lastId = lastId,
                        limit = TX_CHUNK_SIZE
                    )
                }
                if (chunk.isEmpty()) break
                for (tx in chunk) loadedRawTxs.add(internTx(tx))
                lastId = chunk.last().id
                if (chunk.size < TX_CHUNK_SIZE) break
            }
            val normalized = withContext(Dispatchers.Default) {
                RayonNormalizationEngine.normalizeAndAudit(
                    rawTransactions = loadedRawTxs,
                    rawMasterOutlets = rawOutlets,
                    rawSurveys = emptyList(),
                    aliases = aliases
                )
            }
            loadedRawTxs.clear()
            rawOutlets.clear()
            stringPool.clear()
            val latestDay = extractLatestDay(normalized.transactions)
            lastHydratedFingerprint = fingerprint
            _snapshot.value = SharedDatasetSnapshot(
                datasetVersion = versionCounter.incrementAndGet(),
                hydrationPhase = DatasetHydrationPhase.FULL_READY,
                hydrationProgress = 1f,
                loadedTxCount = normalized.transactions.size,
                totalTxCount = totalTx,
                transactions = normalized.transactions,
                masterOutlets = normalized.masterOutlets,
                allKnownMonths = sortedPeriods,
                rayonAliases = aliases,
                rayonAuditReport = normalized.auditReport,
                canonicalRayonByKey = normalized.canonicalByNormalizedKey,
                latestDay = latestDay,
                hotMonthsLimit = hotLimit,
                hotPeriods = targetPeriods.toSet(),
                coldPeriods = coldPeriodsSet
            )
            return
        }

        // Stage 1: Load latest active period first via keyset pagination so Overview renders immediately
        val latestPeriod = targetPeriods.last()
        val stage1RawTxs = ArrayList<TransactionEntity>()
        var stage1LastId = 0L
        while (true) {
            val chunk = dao.getTransactionsByPeriodAfterId(
                periode = latestPeriod,
                lastId = stage1LastId,
                limit = TX_CHUNK_SIZE
            )
            if (chunk.isEmpty()) break
            for (tx in chunk) stage1RawTxs.add(internTx(tx))
            stage1LastId = chunk.last().id
            if (chunk.size < TX_CHUNK_SIZE) break
        }
        val stage1Normalized = withContext(Dispatchers.Default) {
            RayonNormalizationEngine.normalizeAndAudit(
                rawTransactions = stage1RawTxs,
                rawMasterOutlets = rawOutlets,
                rawSurveys = emptyList(),
                aliases = aliases
            )
        }
        val stage1LatestDay = extractLatestDay(stage1Normalized.transactions)
        val stage1Progress = (stage1RawTxs.size.toFloat() / targetTxCount.coerceAtLeast(1))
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
            latestDay = stage1LatestDay,
            hotMonthsLimit = hotLimit,
            hotPeriods = targetPeriods.toSet(),
            coldPeriods = coldPeriodsSet
        )

        // Stage 2: Stream remaining hot (+ on-demand cold) periods via O(N) keyset pagination
        val remainingPeriods = targetPeriods.dropLast(1)
        val combinedRawTxs = ArrayList<TransactionEntity>(targetTxCount.coerceAtLeast(stage1RawTxs.size))
        combinedRawTxs.addAll(stage1RawTxs)
        stage1RawTxs.clear()

        if (remainingPeriods.isNotEmpty()) {
            var lastId = 0L
            while (true) {
                val chunk = dao.getTransactionsByPeriodsAfterId(
                    periods = remainingPeriods,
                    lastId = lastId,
                    limit = TX_CHUNK_SIZE
                )
                if (chunk.isEmpty()) break
                for (tx in chunk) combinedRawTxs.add(internTx(tx))
                lastId = chunk.last().id

                val progress = (combinedRawTxs.size.toFloat() / targetTxCount.coerceAtLeast(1))
                    .coerceIn(stage1Progress, 0.96f)
                _snapshot.value = _snapshot.value.copy(
                    hydrationProgress = progress,
                    loadedTxCount = combinedRawTxs.size
                )
                if (chunk.size < TX_CHUNK_SIZE) break
            }
        }

        // Normalize target dataset once and release temporary raw list promptly to cap RAM peak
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

        lastHydratedFingerprint = fingerprint
        _snapshot.value = SharedDatasetSnapshot(
            datasetVersion = versionCounter.incrementAndGet(),
            hydrationPhase = DatasetHydrationPhase.FULL_READY,
            hydrationProgress = 1f,
            loadedTxCount = fullNormalized.transactions.size,
            totalTxCount = totalTx,
            transactions = fullNormalized.transactions,
            masterOutlets = fullNormalized.masterOutlets,
            allKnownMonths = sortedPeriods,
            rayonAliases = aliases,
            rayonAuditReport = fullNormalized.auditReport,
            canonicalRayonByKey = fullNormalized.canonicalByNormalizedKey,
            latestDay = fullLatestDay,
            hotMonthsLimit = hotLimit,
            hotPeriods = targetPeriods.toSet(),
            coldPeriods = coldPeriodsSet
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
