package com.example.domain

import com.example.data.local.InsightActionEntity

enum class InsightCategory(val code: String, val label: String) {
    PENJUALAN("PENJUALAN", "Penjualan"),
    OUTLET("OUTLET", "Outlet"),
    SALESMAN("SALESMAN", "Salesman"),
    PRODUK("PRODUK", "Produk"),
    KOMPETITOR("KOMPETITOR", "Kompetitor");

    companion object {
        fun fromCode(code: String?): InsightCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PENJUALAN
    }
}

enum class InsightSeverity(val code: String, val label: String, val sortRank: Int) {
    KRITIS("KRITIS", "Kritis", 0),
    PERHATIAN("PERHATIAN", "Perhatian", 1),
    PELUANG("PELUANG", "Peluang", 2);

    companion object {
        fun fromCode(code: String?): InsightSeverity =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PERHATIAN
    }
}

enum class InsightActionStatus(val code: String, val label: String) {
    OPEN("OPEN", "Baru"),
    IN_PROGRESS("IN_PROGRESS", "Diproses"),
    DONE("DONE", "Selesai"),
    DISMISSED("DISMISSED", "Abaikan");

    companion object {
        fun fromCode(code: String?): InsightActionStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: OPEN
    }
}

enum class InsightStatusFilter(val label: String) {
    ACTIVE("Aktif"),
    CRITICAL("Kritis"),
    IN_PROGRESS("Diproses"),
    DONE("Selesai"),
    ALL("Semua")
}

sealed interface InsightTarget {
    val actionLabel: String

    data class OutletProfile(val outletKeyOrName: String) : InsightTarget {
        override val actionLabel: String = "Buka Profil Outlet"
    }

    data object OutletNotYetTab : InsightTarget {
        override val actionLabel: String = "Buka Outlet Belum Beli"
    }

    data class SalesmanDetail(val salesman: String) : InsightTarget {
        override val actionLabel: String = "Lihat Detail Salesman"
    }

    data class ProductDetail(val product: String) : InsightTarget {
        override val actionLabel: String = "Lihat Detail Produk"
    }

    data object CompetitorSurveyTab : InsightTarget {
        override val actionLabel: String = "Buka Survey Kompetitor"
    }

    data object ExecutiveTargetSettings : InsightTarget {
        override val actionLabel: String = "Buka Pengaturan Target"
    }

    data object OverviewTab : InsightTarget {
        override val actionLabel: String = "Buka Overview Penjualan"
    }
}

data class BusinessInsightItem(
    val key: String,
    val category: InsightCategory,
    val severity: InsightSeverity,
    val title: String,
    val description: String,
    val metricBadge: String,
    val recommendation: String,
    val target: InsightTarget,
    val impactScore: Double = 0.0,
    val status: InsightActionStatus = InsightActionStatus.OPEN,
    val note: String = "",
    val updatedAt: Long = 0L
) {
    val isActive: Boolean
        get() = status == InsightActionStatus.OPEN || status == InsightActionStatus.IN_PROGRESS
}

data class InsightSummary(
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val criticalCount: Int = 0,
    val warningCount: Int = 0,
    val opportunityCount: Int = 0,
    val inProgressCount: Int = 0,
    val doneCount: Int = 0,
    val categoryCounts: Map<InsightCategory, Int> = emptyMap()
)

object InsightShareFormatter {

    fun formatSingleForWhatsApp(item: BusinessInsightItem): String = buildString {
        appendLine("*INSIGHT M245 — [${item.severity.label.uppercase()}] ${item.category.label}*")
        appendLine("*${item.title}*")
        appendLine("Dampak: ${item.metricBadge}")
        appendLine("Analisa: ${item.description}")
        appendLine("Rekomendasi: ${item.recommendation}")
        appendLine("Status: ${item.status.label}")
        if (item.note.isNotBlank()) {
            appendLine("Catatan Tindak Lanjut: ${item.note}")
        }
    }.trim()

    fun formatBriefingForWhatsApp(
        items: List<BusinessInsightItem>,
        summary: InsightSummary,
        periodLabel: String
    ): String {
        val activeItems = items.filter { it.isActive }
        val critical = activeItems.filter { it.severity == InsightSeverity.KRITIS }
        val warning = activeItems.filter { it.severity == InsightSeverity.PERHATIAN }
        val opportunity = activeItems.filter { it.severity == InsightSeverity.PELUANG }

        return buildString {
            appendLine("*EXECUTIVE INSIGHT BRIEFING — M245*")
            if (periodLabel.isNotBlank()) {
                appendLine("Periode Aktif: $periodLabel")
            }
            appendLine("Ringkasan: ${summary.activeCount} aktif (${summary.criticalCount} Kritis • ${summary.warningCount} Perhatian • ${summary.opportunityCount} Peluang) | ${summary.doneCount} Selesai")

            if (critical.isNotEmpty()) {
                appendLine()
                appendLine("*PRIORITAS KRITIS:*")
                critical.take(6).forEachIndexed { idx, it ->
                    appendLine("${idx + 1}. [${it.category.label}] *${it.title}* (${it.metricBadge})")
                    appendLine("   Aksi: ${it.recommendation}")
                    if (it.note.isNotBlank()) appendLine("   Catatan: ${it.note}")
                }
            }

            if (warning.isNotEmpty()) {
                appendLine()
                appendLine("*PERLU PERHATIAN:*")
                warning.take(5).forEachIndexed { idx, it ->
                    appendLine("${idx + 1}. [${it.category.label}] *${it.title}* (${it.metricBadge})")
                    appendLine("   Aksi: ${it.recommendation}")
                }
            }

            if (opportunity.isNotEmpty()) {
                appendLine()
                appendLine("*PELUANG PERTUMBUHAN:*")
                opportunity.take(4).forEachIndexed { idx, it ->
                    appendLine("${idx + 1}. [${it.category.label}] *${it.title}* (${it.metricBadge})")
                    appendLine("   Aksi: ${it.recommendation}")
                }
            }

            val doneItems = items.filter { it.status == InsightActionStatus.DONE }
            if (doneItems.isNotEmpty()) {
                appendLine()
                appendLine("*SUDAH DITINDAK (${doneItems.size}):*")
                doneItems.take(4).forEach { it ->
                    appendLine("• ${it.title}${if (it.note.isNotBlank()) " — ${it.note}" else ""}")
                }
            }
        }.trim()
    }
}

fun InsightActionEntity.toStatus(): InsightActionStatus = InsightActionStatus.fromCode(status)
