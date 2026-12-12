#pragma once

#include "engine/M245AnalyticsEngine.h"
#include "engine/M245Database.h"
#include "engine/M245Models.h"

#include <QComboBox>
#include <QFrame>
#include <QLabel>
#include <QLineEdit>
#include <QMainWindow>
#include <QPushButton>
#include <QTableWidget>
#include <vector>

namespace m245 {

class MainWindow : public QMainWindow {
    Q_OBJECT

public:
    explicit MainWindow(QWidget* parent = nullptr);
    ~MainWindow() override = default;

private slots:
    void onToggleSidebar();
    void onImportFile();
    void onLoadDemoData();
    void onClearDatabase();
    void onFilterChanged();
    void onExportPng();
    void onExportPdf();
    void onExportCsv();

private:
    void setupUi();
    void initDatabaseAndLoad();
    void selectTab(ExportTabScope scope);
    void recomputeAndRender();
    void refreshFilterCombos();
    void renderKpiCards(const TableExportDocument& doc);
    void renderDataTable(const TableExportDocument& doc);
    TableExportDocument buildCurrentDocument() const;
    QString currentTimestampLabel() const;

    M245Database db_;
    std::vector<TransactionRecord> allTransactions_;
    std::vector<OutletMasterRecord> allMasterOutlets_;
    FilterState filterState_;
    DashboardSnapshot snapshot_;
    ExportTabScope activeScope_ = ExportTabScope::OVERVIEW;
    bool updatingFilters_ = false;

    // UI widgets
    QFrame* sidebar_ = nullptr;
    QLabel* pageTitleLabel_ = nullptr;
    QLabel* pageSubtitleLabel_ = nullptr;

    QComboBox* periodCombo_ = nullptr;
    QComboBox* salesmanCombo_ = nullptr;
    QComboBox* rayonCombo_ = nullptr;
    QComboBox* transTypeCombo_ = nullptr;
    QLineEdit* searchEdit_ = nullptr;

    std::vector<std::pair<ExportTabScope, QPushButton*>> navButtons_;
    std::vector<std::pair<QLabel*, QLabel*>> kpiLabels_;
    QTableWidget* tableWidget_ = nullptr;
};

} // namespace m245
