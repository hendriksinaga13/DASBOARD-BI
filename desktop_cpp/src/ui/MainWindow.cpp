#include "ui/MainWindow.h"

#include "engine/M245ExportEngine.h"
#include "engine/M245FilterEngine.h"
#include "engine/M245Formatters.h"
#include "engine/M245Parser.h"
#include "ui/M245Theme.h"

#include <QDateTime>
#include <QDir>
#include <QFileDialog>
#include <QFileInfo>
#include <QHBoxLayout>
#include <QHeaderView>
#include <QMessageBox>
#include <QStandardPaths>
#include <QStatusBar>
#include <QStyle>
#include <QVBoxLayout>

namespace m245 {

MainWindow::MainWindow(QWidget* parent)
    : QMainWindow(parent) {
    setWindowTitle(QStringLiteral("M245 Sales Intelligence — C++17 Desktop Engine"));
    resize(1380, 860);
    setMinimumSize(1024, 680);
    setStyleSheet(theme::stylesheet());

    setupUi();
    initDatabaseAndLoad();
}

void MainWindow::setupUi() {
    auto* root = new QWidget(this);
    root->setObjectName(QStringLiteral("RootCentral"));
    auto* rootLayout = new QHBoxLayout(root);
    rootLayout->setContentsMargins(0, 0, 0, 0);
    rootLayout->setSpacing(0);

    // 1. Collapsible Left Navigation Sidebar
    sidebar_ = new QFrame(root);
    sidebar_->setObjectName(QStringLiteral("Sidebar"));
    sidebar_->setFixedWidth(238);
    auto* sideLayout = new QVBoxLayout(sidebar_);
    sideLayout->setContentsMargins(16, 20, 16, 18);
    sideLayout->setSpacing(6);

    auto* brandTitle = new QLabel(QStringLiteral("M245 Desktop"), sidebar_);
    brandTitle->setObjectName(QStringLiteral("BrandTitle"));
    auto* brandSub = new QLabel(QStringLiteral("C++17 Core Engine · Qt 6"), sidebar_);
    brandSub->setObjectName(QStringLiteral("BrandSubtitle"));
    sideLayout->addWidget(brandTitle);
    sideLayout->addWidget(brandSub);
    sideLayout->addSpacing(14);

    auto addNav = [&](ExportTabScope scope, const QString& label) {
        auto* btn = new QPushButton(label, sidebar_);
        btn->setProperty("class", QStringLiteral("NavButton"));
        btn->setCursor(Qt::PointingHandCursor);
        connect(btn, &QPushButton::clicked, this, [this, scope]() { selectTab(scope); });
        sideLayout->addWidget(btn);
        navButtons_.push_back({scope, btn});
    };

    addNav(ExportTabScope::OVERVIEW,     QStringLiteral("Overview Penjualan"));
    addNav(ExportTabScope::OUTLET_SEMUA, QStringLiteral("Outlet — Semua (16 Kol)"));
    addNav(ExportTabScope::OUTLET_AKTIF, QStringLiteral("Outlet — Aktif"));
    addNav(ExportTabScope::OUTLET_BELUM, QStringLiteral("Outlet — Belum Transaksi"));
    addNav(ExportTabScope::SALESMAN,     QStringLiteral("Performa Salesman"));
    addNav(ExportTabScope::PRODUK,       QStringLiteral("Kontribusi Produk / SKU"));
    addNav(ExportTabScope::INSIGHT,      QStringLiteral("Insight Otomatis"));

    sideLayout->addStretch(1);

    auto* importBtn = new QPushButton(QStringLiteral("+ Impor File LBP / DMP"), sidebar_);
    importBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    importBtn->setCursor(Qt::PointingHandCursor);
    connect(importBtn, &QPushButton::clicked, this, &MainWindow::onImportFile);
    sideLayout->addWidget(importBtn);

    auto* demoBtn = new QPushButton(QStringLiteral("Muat Data Contoh (4 Bln)"), sidebar_);
    demoBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    demoBtn->setCursor(Qt::PointingHandCursor);
    connect(demoBtn, &QPushButton::clicked, this, &MainWindow::onLoadDemoData);
    sideLayout->addWidget(demoBtn);

    auto* clearBtn = new QPushButton(QStringLiteral("Reset Database Lokal"), sidebar_);
    clearBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    clearBtn->setCursor(Qt::PointingHandCursor);
    connect(clearBtn, &QPushButton::clicked, this, &MainWindow::onClearDatabase);
    sideLayout->addWidget(clearBtn);

    rootLayout->addWidget(sidebar_);

    // 2. Main Content Workspace
    auto* content = new QWidget(root);
    auto* mainLayout = new QVBoxLayout(content);
    mainLayout->setContentsMargins(18, 16, 18, 14);
    mainLayout->setSpacing(12);

    // Top Header Bar
    auto* topBar = new QFrame(content);
    topBar->setObjectName(QStringLiteral("TopBar"));
    auto* topLayout = new QHBoxLayout(topBar);
    topLayout->setContentsMargins(14, 10, 14, 10);
    topLayout->setSpacing(10);

    auto* menuBtn = new QPushButton(QStringLiteral("☰ Menu"), topBar);
    menuBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    menuBtn->setCursor(Qt::PointingHandCursor);
    connect(menuBtn, &QPushButton::clicked, this, &MainWindow::onToggleSidebar);
    topLayout->addWidget(menuBtn);

    auto* titleCol = new QVBoxLayout();
    titleCol->setSpacing(2);
    pageTitleLabel_ = new QLabel(QStringLiteral("Laporan Overview Penjualan M245"), topBar);
    pageTitleLabel_->setStyleSheet(QStringLiteral("font-size: 16px; font-weight: 700; color: #1F4E46;"));
    pageSubtitleLabel_ = new QLabel(QStringLiteral("Mesin Analitik C++17 & SQLite Offline"), topBar);
    pageSubtitleLabel_->setStyleSheet(QStringLiteral("font-size: 11px; color: #5E6A65;"));
    titleCol->addWidget(pageTitleLabel_);
    titleCol->addWidget(pageSubtitleLabel_);
    topLayout->addLayout(titleCol, 1);

    auto* exportPngBtn = new QPushButton(QStringLiteral("Export Gambar HD"), topBar);
    exportPngBtn->setProperty("class", QStringLiteral("PrimaryBtn"));
    exportPngBtn->setCursor(Qt::PointingHandCursor);
    connect(exportPngBtn, &QPushButton::clicked, this, &MainWindow::onExportPng);

    auto* exportPdfBtn = new QPushButton(QStringLiteral("Export PDF"), topBar);
    exportPdfBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    exportPdfBtn->setCursor(Qt::PointingHandCursor);
    connect(exportPdfBtn, &QPushButton::clicked, this, &MainWindow::onExportPdf);

    auto* exportCsvBtn = new QPushButton(QStringLiteral("Export Excel (CSV)"), topBar);
    exportCsvBtn->setProperty("class", QStringLiteral("SecondaryBtn"));
    exportCsvBtn->setCursor(Qt::PointingHandCursor);
    connect(exportCsvBtn, &QPushButton::clicked, this, &MainWindow::onExportCsv);

    topLayout->addWidget(exportPngBtn);
    topLayout->addWidget(exportPdfBtn);
    topLayout->addWidget(exportCsvBtn);
    mainLayout->addWidget(topBar);

    // Filter Bar
    auto* filterCard = new QFrame(content);
    filterCard->setObjectName(QStringLiteral("FilterCard"));
    auto* filterLayout = new QHBoxLayout(filterCard);
    filterLayout->setContentsMargins(14, 10, 14, 10);
    filterLayout->setSpacing(10);

    periodCombo_ = new QComboBox(filterCard);
    salesmanCombo_ = new QComboBox(filterCard);
    rayonCombo_ = new QComboBox(filterCard);
    transTypeCombo_ = new QComboBox(filterCard);
    transTypeCombo_->addItem(QStringLiteral("Semua Transaksi"), 0);
    transTypeCombo_->addItem(QStringLiteral("Faktur (F)"), 1);
    transTypeCombo_->addItem(QStringLiteral("Return (R)"), 2);

    searchEdit_ = new QLineEdit(filterCard);
    searchEdit_->setPlaceholderText(QStringLiteral("Cari outlet, salesman, produk, faktur..."));

    filterLayout->addWidget(new QLabel(QStringLiteral("Periode:"), filterCard));
    filterLayout->addWidget(periodCombo_);
    filterLayout->addWidget(new QLabel(QStringLiteral("Salesman:"), filterCard));
    filterLayout->addWidget(salesmanCombo_);
    filterLayout->addWidget(new QLabel(QStringLiteral("Rayon:"), filterCard));
    filterLayout->addWidget(rayonCombo_);
    filterLayout->addWidget(transTypeCombo_);
    filterLayout->addWidget(searchEdit_, 1);

    connect(periodCombo_, &QComboBox::currentIndexChanged, this, &MainWindow::onFilterChanged);
    connect(salesmanCombo_, &QComboBox::currentIndexChanged, this, &MainWindow::onFilterChanged);
    connect(rayonCombo_, &QComboBox::currentIndexChanged, this, &MainWindow::onFilterChanged);
    connect(transTypeCombo_, &QComboBox::currentIndexChanged, this, &MainWindow::onFilterChanged);
    connect(searchEdit_, &QLineEdit::textChanged, this, &MainWindow::onFilterChanged);
    mainLayout->addWidget(filterCard);

    // KPI Cards Row (6 cards)
    auto* kpiRow = new QHBoxLayout();
    kpiRow->setSpacing(10);
    for (int i = 0; i < 6; ++i) {
        auto* card = new QFrame(content);
        card->setProperty("class", QStringLiteral("KpiCard"));
        auto* v = new QVBoxLayout(card);
        v->setContentsMargins(12, 10, 12, 10);
        v->setSpacing(4);
        auto* lbl = new QLabel(QStringLiteral("—"), card);
        lbl->setProperty("class", QStringLiteral("KpiLabel"));
        auto* val = new QLabel(QStringLiteral("0"), card);
        val->setProperty("class", QStringLiteral("KpiValue"));
        v->addWidget(lbl);
        v->addWidget(val);
        kpiRow->addWidget(card, 1);
        kpiLabels_.push_back({lbl, val});
    }
    mainLayout->addLayout(kpiRow);

    // Main Full-Column Sortable Data Table
    tableWidget_ = new QTableWidget(content);
    tableWidget_->setAlternatingRowColors(true);
    tableWidget_->setEditTriggers(QAbstractItemView::NoEditTriggers);
    tableWidget_->setSelectionBehavior(QAbstractItemView::SelectRows);
    tableWidget_->setSortingEnabled(true);
    tableWidget_->verticalHeader()->setVisible(false);
    tableWidget_->horizontalHeader()->setStretchLastSection(true);
    tableWidget_->horizontalHeader()->setDefaultAlignment(Qt::AlignLeft | Qt::AlignVCenter);
    mainLayout->addWidget(tableWidget_, 1);

    rootLayout->addWidget(content, 1);
    setCentralWidget(root);

    statusBar()->showMessage(QStringLiteral("Siap — Muat file LBP/DMP atau klik Muat Data Contoh untuk menguji mesin."));
}

void MainWindow::initDatabaseAndLoad() {
    QString dataDir = QStandardPaths::writableLocation(QStandardPaths::AppDataLocation);
    QString dbPath = QDir(dataDir).filePath(QStringLiteral("m245_desktop.db"));
    QString err;
    if (!db_.open(dbPath, &err)) {
        QMessageBox::warning(this, QStringLiteral("Database SQLite"),
                             QStringLiteral("Gagal membuka database lokal:\n%1").arg(err));
    } else {
        allTransactions_ = db_.loadAllTransactions();
        allMasterOutlets_ = db_.loadAllMasterOutlets();
    }

    if (allTransactions_.empty() && allMasterOutlets_.empty()) {
        // Seed initial demo dataset in memory so workbench is immediately interactive
        M245Parser::generateDemoDataset(allTransactions_, allMasterOutlets_);
        statusBar()->showMessage(QStringLiteral("Database kosong — Menampilkan data contoh M245 (4 bulan)."));
    } else {
        statusBar()->showMessage(
            QStringLiteral("Database lokal dimuat: %1 baris LBP · %2 master outlet DMP")
                .arg(allTransactions_.size()).arg(allMasterOutlets_.size()));
    }

    selectTab(ExportTabScope::OVERVIEW);
}

void MainWindow::onToggleSidebar() {
    sidebar_->setVisible(!sidebar_->isVisible());
}

void MainWindow::selectTab(ExportTabScope scope) {
    activeScope_ = scope;
    for (auto& kv : navButtons_) {
        kv.second->setProperty("active", kv.first == scope);
        kv.second->style()->unpolish(kv.second);
        kv.second->style()->polish(kv.second);
    }
    recomputeAndRender();
}

void MainWindow::onImportFile() {
    const QString path = QFileDialog::getOpenFileName(
        this,
        QStringLiteral("Pilih File LBP atau DMP (CSV / TXT / Pipe)"),
        QString(),
        QStringLiteral("Data M245 (*.csv *.txt *.tsv);;Semua File (*.*)")
    );
    if (path.isEmpty()) return;

    QFileInfo fi(path);
    const std::string fileId = QStringLiteral("file_%1").arg(QDateTime::currentMSecsSinceEpoch()).toStdString();
    ParseResult parsed = M245Parser::parseFile(path.toStdString(), fileId);

    if (parsed.fileType == DetectedFileType::UNKNOWN) {
        QString reason = parsed.errors.empty()
            ? QStringLiteral("Format file tidak dikenali.")
            : QString::fromStdString(parsed.errors.front().reason);
        QMessageBox::warning(this, QStringLiteral("Impor Gagal"), reason);
        return;
    }

    UploadedFileRecord meta;
    meta.fileId = fileId;
    meta.fileName = fi.fileName().toStdString();
    meta.fileType = (parsed.fileType == DetectedFileType::LBP) ? "LBP" : "DMP";
    meta.rowCount = (parsed.fileType == DetectedFileType::LBP)
        ? static_cast<int>(parsed.transactions.size())
        : static_cast<int>(parsed.outlets.size());
    meta.errorCount = static_cast<int>(parsed.errors.size());
    meta.sizeBytes = fi.size();
    meta.importedAt = currentTimestampLabel().toStdString();
    for (size_t i = 0; i < parsed.months.size(); ++i) {
        if (i > 0) meta.monthsCsv += ",";
        meta.monthsCsv += parsed.months[i];
    }

    QString dbErr;
    bool ok = false;
    if (parsed.fileType == DetectedFileType::LBP) {
        ok = db_.insertLbpBatch(meta, parsed.transactions, &dbErr);
    } else {
        ok = db_.replaceDmpBatch(meta, parsed.outlets, &dbErr);
    }
    if (!ok) {
        QMessageBox::critical(this, QStringLiteral("Error SQLite"), dbErr);
        return;
    }

    allTransactions_ = db_.loadAllTransactions();
    allMasterOutlets_ = db_.loadAllMasterOutlets();
    filterState_ = FilterState{};
    recomputeAndRender();

    statusBar()->showMessage(
        QStringLiteral("Impor %1 berhasil: %2 baris (%3 error). Total LBP: %4 · DMP: %5")
            .arg(QString::fromStdString(meta.fileType))
            .arg(meta.rowCount)
            .arg(meta.errorCount)
            .arg(allTransactions_.size())
            .arg(allMasterOutlets_.size()));
}

void MainWindow::onLoadDemoData() {
    std::vector<TransactionRecord> txs;
    std::vector<OutletMasterRecord> outlets;
    M245Parser::generateDemoDataset(txs, outlets);

    QString err;
    db_.clearAllData(&err);
    UploadedFileRecord lbpMeta{"demo_lbp", "demo_lbp_4bln.csv", "LBP", static_cast<int>(txs.size()), 0, "2026-09,2026-10,2026-11,2026-12", 0, currentTimestampLabel().toStdString()};
    UploadedFileRecord dmpMeta{"demo_dmp", "demo_dmp_master.csv", "DMP", static_cast<int>(outlets.size()), 0, "", 0, currentTimestampLabel().toStdString()};
    db_.insertLbpBatch(lbpMeta, txs, &err);
    db_.replaceDmpBatch(dmpMeta, outlets, &err);

    allTransactions_ = db_.loadAllTransactions();
    allMasterOutlets_ = db_.loadAllMasterOutlets();
    filterState_ = FilterState{};
    recomputeAndRender();
    statusBar()->showMessage(
        QStringLiteral("Data contoh dimuat ke SQLite: %1 baris transaksi · %2 master outlet.")
            .arg(allTransactions_.size()).arg(allMasterOutlets_.size()));
}

void MainWindow::onClearDatabase() {
    auto reply = QMessageBox::question(
        this,
        QStringLiteral("Konfirmasi Reset"),
        QStringLiteral("Hapus seluruh transaksi LBP dan master outlet DMP di database lokal?")
    );
    if (reply != QMessageBox::Yes) return;

    QString err;
    db_.clearAllData(&err);
    allTransactions_.clear();
    allMasterOutlets_.clear();
    filterState_ = FilterState{};
    recomputeAndRender();
    statusBar()->showMessage(QStringLiteral("Database lokal berhasil dibersihkan."));
}

void MainWindow::onFilterChanged() {
    if (updatingFilters_) return;

    filterState_.activeMonths.clear();
    if (periodCombo_->currentIndex() > 0) {
        filterState_.activeMonths.insert(periodCombo_->currentText().toStdString());
    }

    filterState_.selections.clear();
    if (salesmanCombo_->currentIndex() > 0) {
        filterState_.selections[FilterDimension::SALESMAN].insert(salesmanCombo_->currentText().toStdString());
    }
    if (rayonCombo_->currentIndex() > 0) {
        filterState_.selections[FilterDimension::RAYON].insert(rayonCombo_->currentText().toStdString());
    }

    int ttIdx = transTypeCombo_->currentIndex();
    filterState_.transType = (ttIdx == 1) ? TransTypeFilter::FAKTUR
                           : (ttIdx == 2 ? TransTypeFilter::RETURN_ONLY : TransTypeFilter::ALL);
    filterState_.query = searchEdit_->text().trimmed().toStdString();

    recomputeAndRender();
}

void MainWindow::refreshFilterCombos() {
    updatingFilters_ = true;

    auto populate = [](QComboBox* combo, const QString& allLabel, const std::vector<std::string>& items) {
        QString prev = combo->currentText();
        combo->clear();
        combo->addItem(allLabel);
        int restoreIdx = 0;
        for (size_t i = 0; i < items.size(); ++i) {
            QString qItem = QString::fromStdString(items[i]);
            combo->addItem(qItem);
            if (qItem == prev) restoreIdx = static_cast<int>(i) + 1;
        }
        combo->setCurrentIndex(restoreIdx);
    };

    populate(periodCombo_, QStringLiteral("Semua Periode"), snapshot_.allMonths);

    std::vector<std::string> salesmen;
    auto sIt = snapshot_.availableOptions.find(FilterDimension::SALESMAN);
    if (sIt != snapshot_.availableOptions.end()) salesmen = sIt->second;
    populate(salesmanCombo_, QStringLiteral("Semua Salesman"), salesmen);

    std::vector<std::string> rayons;
    auto rIt = snapshot_.availableOptions.find(FilterDimension::RAYON);
    if (rIt != snapshot_.availableOptions.end()) rayons = rIt->second;
    populate(rayonCombo_, QStringLiteral("Semua Rayon"), rayons);

    updatingFilters_ = false;
}

void MainWindow::recomputeAndRender() {
    snapshot_ = M245AnalyticsEngine::computeDashboard(allTransactions_, allMasterOutlets_, filterState_);
    refreshFilterCombos();

    TableExportDocument doc = buildCurrentDocument();
    pageTitleLabel_->setText(QString::fromStdString(doc.title));
    pageSubtitleLabel_->setText(
        QStringLiteral("%1 · %2 baris terfilter dari %3 baris")
            .arg(QString::fromStdString(doc.filterSummary))
            .arg(snapshot_.filteredRowCount)
            .arg(snapshot_.totalRawRows));

    renderKpiCards(doc);
    renderDataTable(doc);
}

void MainWindow::renderKpiCards(const TableExportDocument& doc) {
    for (size_t i = 0; i < kpiLabels_.size(); ++i) {
        if (i < doc.kpis.size()) {
            kpiLabels_[i].first->setText(QString::fromStdString(doc.kpis[i].first));
            kpiLabels_[i].second->setText(QString::fromStdString(doc.kpis[i].second));
            kpiLabels_[i].first->parentWidget()->setVisible(true);
        } else {
            kpiLabels_[i].first->parentWidget()->setVisible(false);
        }
    }
}

void MainWindow::renderDataTable(const TableExportDocument& doc) {
    tableWidget_->setSortingEnabled(false);
    tableWidget_->clear();

    const int colCount = static_cast<int>(doc.headers.size()) + 1; // Prepend "No"
    tableWidget_->setColumnCount(colCount);
    tableWidget_->setRowCount(static_cast<int>(doc.rows.size()));

    QStringList headers;
    headers << QStringLiteral("No");
    for (const auto& h : doc.headers) headers << QString::fromStdString(h);
    tableWidget_->setHorizontalHeaderLabels(headers);

    for (size_t r = 0; r < doc.rows.size(); ++r) {
        auto* noItem = new QTableWidgetItem(QString::number(r + 1));
        noItem->setTextAlignment(Qt::AlignCenter);
        tableWidget_->setItem(static_cast<int>(r), 0, noItem);

        for (size_t c = 0; c < doc.headers.size(); ++c) {
            const TableCell& cell = (c < doc.rows[r].size()) ? doc.rows[r][c] : TableCell{"—", false, false, 0.0};
            auto* item = new QTableWidgetItem(QString::fromStdString(cell.displayText));
            if (cell.isNumeric) {
                item->setTextAlignment(Qt::AlignRight | Qt::AlignVCenter);
            } else {
                item->setTextAlignment(Qt::AlignLeft | Qt::AlignVCenter);
            }
            tableWidget_->setItem(static_cast<int>(r), static_cast<int>(c) + 1, item);
        }
    }

    tableWidget_->resizeColumnsToContents();
    tableWidget_->setColumnWidth(0, 56);
    tableWidget_->setSortingEnabled(true);
}

TableExportDocument MainWindow::buildCurrentDocument() const {
    return M245AnalyticsEngine::buildExportDocument(
        activeScope_,
        snapshot_,
        filterState_,
        currentTimestampLabel().toStdString()
    );
}

QString MainWindow::currentTimestampLabel() const {
    return QDateTime::currentDateTime().toString(QStringLiteral("dd MMM yyyy, HH:mm"));
}

void MainWindow::onExportPng() {
    const QString outDir = QFileDialog::getExistingDirectory(
        this,
        QStringLiteral("Pilih Folder Output Gambar HD (Tabel Penuh)")
    );
    if (outDir.isEmpty()) return;

    TableExportDocument doc = buildCurrentDocument();
    QString baseName = QStringLiteral("m245_%1_%2")
        .arg(QString::fromStdString(doc.fileSlug))
        .arg(QDateTime::currentDateTime().toString(QStringLiteral("yyyyMMdd_HHmm")));

    QString err;
    PngExportResult res = M245ExportEngine::exportFullTablePngPages(doc, outDir, baseName, &err);
    if (!err.isEmpty() || res.filePaths.isEmpty()) {
        QMessageBox::warning(this, QStringLiteral("Gagal Export PNG"), err);
        return;
    }

    QString msg = QStringLiteral("Berhasil mencetak %1 gambar HD (%2 baris · %3 kolom · lebar %4px) ke:\n%5")
        .arg(res.pageCount).arg(res.totalRows).arg(res.totalDataColumns).arg(res.canvasWidth).arg(outDir);
    statusBar()->showMessage(QStringLiteral("Export PNG selesai: %1 gambar HD (%2 baris · %3 kolom)")
                                 .arg(res.pageCount).arg(res.totalRows).arg(res.totalDataColumns));
    QMessageBox::information(this, QStringLiteral("Export PNG Tabel Penuh"), msg);
}

void MainWindow::onExportPdf() {
    TableExportDocument doc = buildCurrentDocument();
    QString defaultName = QStringLiteral("m245_%1_%2.pdf")
        .arg(QString::fromStdString(doc.fileSlug))
        .arg(QDateTime::currentDateTime().toString(QStringLiteral("yyyyMMdd_HHmm")));
    const QString path = QFileDialog::getSaveFileName(
        this,
        QStringLiteral("Simpan Laporan PDF"),
        defaultName,
        QStringLiteral("PDF Document (*.pdf)")
    );
    if (path.isEmpty()) return;

    QString err;
    if (!M245ExportEngine::exportPdf(doc, path, &err)) {
        QMessageBox::warning(this, QStringLiteral("Gagal Export PDF"), err);
        return;
    }
    statusBar()->showMessage(QStringLiteral("PDF berhasil disimpan: %1").arg(path));
    QMessageBox::information(this, QStringLiteral("Export PDF"), QStringLiteral("Laporan PDF tersimpan di:\n%1").arg(path));
}

void MainWindow::onExportCsv() {
    TableExportDocument doc = buildCurrentDocument();
    QString defaultName = QStringLiteral("m245_%1_%2.csv")
        .arg(QString::fromStdString(doc.fileSlug))
        .arg(QDateTime::currentDateTime().toString(QStringLiteral("yyyyMMdd_HHmm")));
    const QString path = QFileDialog::getSaveFileName(
        this,
        QStringLiteral("Simpan File Excel (CSV UTF-8)"),
        defaultName,
        QStringLiteral("Excel CSV (*.csv)")
    );
    if (path.isEmpty()) return;

    QString err;
    if (!M245ExportEngine::exportExcelCsv(doc, path, &err)) {
        QMessageBox::warning(this, QStringLiteral("Gagal Export CSV"), err);
        return;
    }
    statusBar()->showMessage(QStringLiteral("CSV Excel berhasil disimpan: %1").arg(path));
    QMessageBox::information(this, QStringLiteral("Export Excel CSV"), QStringLiteral("File CSV siap buka di Excel:\n%1").arg(path));
}

} // namespace m245
