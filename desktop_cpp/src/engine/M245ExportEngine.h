#pragma once

#include "engine/M245Models.h"
#include <QString>
#include <QStringList>

namespace m245 {

struct PngExportResult {
    QStringList filePaths;
    int pageCount = 0;
    int totalRows = 0;
    int totalDataColumns = 0;
    int canvasWidth = 0;
};

class M245ExportEngine {
public:
    // Full-table HD PNG export (100% columns auto-wide, 100% rows auto multi-page, "No" col + thin gridlines)
    static PngExportResult exportFullTablePngPages(
        const TableExportDocument& doc,
        const QString& outputDirectory,
        const QString& baseFileNameWithoutExt,
        QString* errorOut = nullptr
    );

    // Native A4 Landscape PDF export with repeated headers & thin gridlines
    static bool exportPdf(
        const TableExportDocument& doc,
        const QString& outputFilePath,
        QString* errorOut = nullptr
    );

    // Excel-ready UTF-8 BOM CSV export (100% rows & 100% columns)
    static bool exportExcelCsv(
        const TableExportDocument& doc,
        const QString& outputFilePath,
        QString* errorOut = nullptr
    );
};

} // namespace m245
