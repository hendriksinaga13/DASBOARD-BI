#include "engine/M245ExportEngine.h"

#include <QColor>
#include <QDir>
#include <QFile>
#include <QFont>
#include <QFontMetricsF>
#include <QImage>
#include <QPageLayout>
#include <QPageSize>
#include <QPainter>
#include <QPainterPath>
#include <QPdfWriter>
#include <QPen>
#include <QTextStream>
#include <algorithm>
#include <cmath>
#include <vector>

namespace m245 {

namespace {

constexpr double kMinCanvasWidth = 1160.0;
constexpr double kMaxCanvasWidth = 3200.0;
constexpr double kMaxPageHeight = 2520.0;
constexpr double kOuterPad = 34.0;
constexpr double kCellPadX = 12.0;
constexpr double kCellPadY = 9.0;
constexpr double kHeaderPadY = 11.0;
constexpr double kLineHeightBody = 22.0;
constexpr double kLineHeightHeader = 23.0;
constexpr double kMinRowHeight = 42.0;
constexpr double kMinHeaderHeight = 54.0;

const QColor kColorPrimary(31, 78, 70);        // Deep Forest Slate
const QColor kColorPrimaryDark(22, 59, 53);
const QColor kColorBgLinen(246, 244, 239);     // Warm Linen
const QColor kColorCard(255, 253, 249);        // Warm Ivory
const QColor kColorZebra(248, 245, 238);
const QColor kColorIndexEven(241, 237, 228);
const QColor kColorIndexOdd(235, 230, 219);
const QColor kColorBorderOuter(205, 196, 181);
const QColor kColorGridLine(218, 211, 198);
const QColor kColorHeaderDivider(255, 255, 255, 64);
const QColor kColorKpiBorder(224, 218, 206);
const QColor kColorInk(28, 35, 33);
const QColor kColorMuted(94, 106, 101);
const QColor kColorBannerSub(215, 236, 229);
const QColor kColorBadgeBg(255, 255, 255, 46);

enum class AlignMode { Left, Center, Right };

struct ColSpec {
    QString header;
    bool isIndex = false;
    bool isNumeric = false;
    AlignMode align = AlignMode::Left;
    double width = 110.0;
};

QStringList wrapLines(const QString& raw, const QFontMetricsF& fm, double maxW, int maxLines) {
    QString clean = raw.simplified();
    if (clean.isEmpty()) return {QStringLiteral("—")};
    if (maxLines <= 1 || fm.horizontalAdvance(clean) <= maxW) {
        return {fm.elidedText(clean, Qt::ElideRight, maxW)};
    }
    const QStringList words = clean.split(QLatin1Char(' '), Qt::SkipEmptyParts);
    QStringList lines;
    QString current;
    for (int i = 0; i < words.size(); ++i) {
        const QString& w = words[i];
        QString candidate = current.isEmpty() ? w : (current + QLatin1Char(' ') + w);
        if (fm.horizontalAdvance(candidate) <= maxW) {
            current = candidate;
        } else {
            if (!current.isEmpty()) {
                if (lines.size() == maxLines - 1) {
                    QString rest = current + QLatin1Char(' ') + words.mid(i).join(QLatin1Char(' '));
                    lines.push_back(fm.elidedText(rest, Qt::ElideRight, maxW));
                    return lines;
                }
                lines.push_back(current);
                current = w;
            } else {
                lines.push_back(fm.elidedText(w, Qt::ElideRight, maxW));
                if (lines.size() >= maxLines) return lines;
            }
        }
    }
    if (!current.isEmpty()) {
        lines.push_back(fm.elidedText(current, Qt::ElideRight, maxW));
    }
    return lines.isEmpty() ? QStringList{QStringLiteral("—")} : lines;
}

std::vector<ColSpec> buildColumnSpecs(const TableExportDocument& doc) {
    std::vector<ColSpec> specs;
    specs.reserve(doc.headers.size() + 1);
    specs.push_back({QStringLiteral("No"), true, true, AlignMode::Center, 68.0});

    for (size_t c = 0; c < doc.headers.size(); ++c) {
        QString h = QString::fromStdString(doc.headers[c]);
        QString low = h.toLower();
        bool isNum = false;
        for (const auto& row : doc.rows) {
            if (c < row.size() && row[c].isNumeric) {
                isNum = true;
                break;
            }
        }
        bool isCenter = !isNum && (
            low.contains(QStringLiteral("tanggal")) ||
            low.contains(QStringLiteral("status")) ||
            low.contains(QStringLiteral("tipe")) ||
            low.contains(QStringLiteral("divisi")) ||
            low.contains(QStringLiteral("prioritas")) ||
            low.contains(QStringLiteral("pcode")) ||
            low.contains(QStringLiteral("no outlet"))
        );
        AlignMode align = isNum ? AlignMode::Right : (isCenter ? AlignMode::Center : AlignMode::Left);
        specs.push_back({h, false, isNum, align, 110.0});
    }
    return specs;
}

QString escapeCsvField(const QString& s) {
    if (s.contains(QLatin1Char('"')) || s.contains(QLatin1Char(',')) ||
        s.contains(QLatin1Char(';')) || s.contains(QLatin1Char('\n'))) {
        QString copy = s;
        copy.replace(QLatin1Char('"'), QStringLiteral("\"\""));
        return QLatin1Char('"') + copy + QLatin1Char('"');
    }
    return s;
}

} // namespace

PngExportResult M245ExportEngine::exportFullTablePngPages(
    const TableExportDocument& doc,
    const QString& outputDirectory,
    const QString& baseFileNameWithoutExt,
    QString* errorOut
) {
    PngExportResult result;
    QDir().mkpath(outputDirectory);

    QFont fontTag(QStringLiteral("Segoe UI"), 11, QFont::Bold);
    QFont fontTitle(QStringLiteral("Segoe UI"), 20, QFont::Bold);
    QFont fontContTitle(QStringLiteral("Segoe UI"), 15, QFont::Bold);
    QFont fontSub(QStringLiteral("Segoe UI"), 11);
    QFont fontBadge(QStringLiteral("Segoe UI"), 11, QFont::Bold);
    QFont fontKpiLabel(QStringLiteral("Segoe UI"), 10);
    QFont fontKpiValue(QStringLiteral("Consolas"), 16, QFont::Bold);
    QFont fontHeader(QStringLiteral("Segoe UI"), 11, QFont::Bold);
    QFont fontBody(QStringLiteral("Segoe UI"), 10);
    QFont fontNum(QStringLiteral("Consolas"), 10, QFont::Bold);
    QFont fontFooter(QStringLiteral("Segoe UI"), 10);
    QFont fontFooterBold(QStringLiteral("Segoe UI"), 10, QFont::Bold);

    QFontMetricsF fmHeader(fontHeader);
    QFontMetricsF fmBody(fontBody);
    QFontMetricsF fmNum(fontNum);

    auto colSpecs = buildColumnSpecs(doc);

    // Measure every column across 100% of rows
    for (size_t c = 0; c < colSpecs.size(); ++c) {
        auto& spec = colSpecs[c];
        if (spec.isIndex) {
            QString maxNo = QString::number(std::max<size_t>(99, doc.rows.size()));
            double w = std::max(fmNum.horizontalAdvance(maxNo) + kCellPadX * 2.0 + 8.0,
                                fmHeader.horizontalAdvance(spec.header) + kCellPadX * 2.0);
            spec.width = std::clamp(w, 64.0, 96.0);
        } else {
            double hSingle = fmHeader.horizontalAdvance(spec.header) + kCellPadX * 2.0 + 6.0;
            double hFloor = spec.header.contains(QLatin1Char(' '))
                ? std::min(hSingle, hSingle * 0.65 + 18.0)
                : hSingle;

            const QFontMetricsF& fm = spec.isNumeric ? fmNum : fmBody;
            double maxCellW = 0.0;
            double sumCellW = 0.0;
            int samples = 0;
            for (const auto& row : doc.rows) {
                if (c - 1 < row.size()) {
                    QString txt = QString::fromStdString(row[c - 1].displayText);
                    if (!txt.isEmpty() && txt != QStringLiteral("—")) {
                        double cw = fm.horizontalAdvance(txt) + kCellPadX * 2.0 + 8.0;
                        maxCellW = std::max(maxCellW, cw);
                        sumCellW += cw;
                        samples++;
                    }
                }
            }
            double avgW = samples > 0 ? (sumCellW / samples) : 0.0;
            if (spec.isNumeric || spec.align == AlignMode::Center) {
                spec.width = std::clamp(std::max(hFloor, maxCellW), 92.0, 192.0);
            } else {
                double balanced = (maxCellW > 260.0 && avgW < 190.0) ? std::max(avgW * 1.45, 220.0) : maxCellW;
                spec.width = std::clamp(std::max(hFloor, balanced), 120.0, 300.0);
            }
        }
    }

    double rawTableW = 0.0;
    for (const auto& s : colSpecs) rawTableW += s.width;
    double minTableW = kMinCanvasWidth - kOuterPad * 2.0;
    double maxTableW = kMaxCanvasWidth - kOuterPad * 2.0;

    if (rawTableW < minTableW && colSpecs.size() > 1) {
        double idxW = colSpecs.front().width;
        double factor = (minTableW - idxW) / std::max(1.0, rawTableW - idxW);
        for (size_t i = 1; i < colSpecs.size(); ++i) colSpecs[i].width *= factor;
        rawTableW = minTableW;
    } else if (rawTableW > maxTableW && colSpecs.size() > 1) {
        double idxW = colSpecs.front().width;
        double factor = (maxTableW - idxW) / std::max(1.0, rawTableW - idxW);
        double recalc = idxW;
        for (size_t i = 1; i < colSpecs.size(); ++i) {
            colSpecs[i].width = std::max(80.0, colSpecs[i].width * factor);
            recalc += colSpecs[i].width;
        }
        rawTableW = recalc;
    }

    int canvasWidth = static_cast<int>(std::ceil(rawTableW + kOuterPad * 2.0));
    double innerWidth = canvasWidth - kOuterPad * 2.0;

    // Wrap headers
    std::vector<QStringList> wrappedHeaders;
    int maxHeaderLines = 1;
    for (const auto& spec : colSpecs) {
        auto lines = wrapLines(spec.header, fmHeader, std::max(24.0, spec.width - kCellPadX * 2.0), 2);
        maxHeaderLines = std::max<int>(maxHeaderLines, lines.size());
        wrappedHeaders.push_back(std::move(lines));
    }
    double tableHeaderH = std::max(kMinHeaderHeight, maxHeaderLines * kLineHeightHeader + kHeaderPadY * 2.0);

    // Measure every row
    struct MeasuredRow {
        int rowNumber = 0;
        std::vector<QStringList> cellLines;
        double height = kMinRowHeight;
    };
    std::vector<MeasuredRow> measuredRows;
    measuredRows.reserve(doc.rows.size());

    for (size_t r = 0; r < doc.rows.size(); ++r) {
        MeasuredRow mr;
        mr.rowNumber = static_cast<int>(r) + 1;
        mr.cellLines.reserve(colSpecs.size());
        int maxLines = 1;
        for (size_t c = 0; c < colSpecs.size(); ++c) {
            const auto& spec = colSpecs[c];
            QString txt = spec.isIndex
                ? QString::number(mr.rowNumber)
                : (c - 1 < doc.rows[r].size() ? QString::fromStdString(doc.rows[r][c - 1].displayText) : QStringLiteral("—"));
            const QFontMetricsF& fm = (spec.isIndex || spec.isNumeric) ? fmNum : fmBody;
            int lim = (spec.isIndex || spec.isNumeric) ? 1 : 3;
            auto lines = wrapLines(txt, fm, std::max(24.0, spec.width - kCellPadX * 2.0), lim);
            maxLines = std::max<int>(maxLines, lines.size());
            mr.cellLines.push_back(std::move(lines));
        }
        mr.height = std::max(kMinRowHeight, maxLines * kLineHeightBody + kCellPadY * 2.0);
        measuredRows.push_back(std::move(mr));
    }

    // Responsive KPI grid geometry
    int kpiCols = innerWidth >= 1860.0 ? std::min<int>(6, std::max<int>(1, static_cast<int>(doc.kpis.size())))
                                       : (innerWidth >= 1100.0 ? std::min<int>(3, std::max<int>(1, static_cast<int>(doc.kpis.size())))
                                                               : std::min<int>(2, std::max<int>(1, static_cast<int>(doc.kpis.size()))));
    int kpiRows = doc.kpis.empty() ? 0 : static_cast<int>(std::ceil(static_cast<double>(doc.kpis.size()) / kpiCols));
    double kpiTileH = 88.0;
    double kpiGap = 14.0;
    double kpiSectionH = kpiRows > 0 ? (kpiRows * kpiTileH + (kpiRows - 1) * kpiGap + 20.0) : 0.0;

    // Slice into multi-page HD pages
    struct PageSlice {
        int pageIdx = 0;
        bool isFirst = true;
        int startIdx = 0;
        int endExclusive = 0;
        double tableH = 0.0;
        int totalH = 0;
    };
    std::vector<PageSlice> pages;
    constexpr double kFirstBannerH = 148.0;
    constexpr double kContBannerH = 82.0;
    constexpr double kBannerGap = 20.0;
    constexpr double kFooterH = 54.0;

    if (measuredRows.empty()) {
        double tblH = tableHeaderH + 76.0;
        int totH = std::max(620, static_cast<int>(std::ceil(kOuterPad + kFirstBannerH + kBannerGap + kpiSectionH + tblH + kFooterH)));
        pages.push_back({0, true, 0, 0, tblH, totH});
    } else {
        int cursor = 0;
        while (cursor < static_cast<int>(measuredRows.size())) {
            bool isFirst = pages.empty();
            double topChrome = isFirst ? (kOuterPad + kFirstBannerH + kBannerGap + kpiSectionH)
                                       : (kOuterPad + kContBannerH + kBannerGap);
            double avail = std::max(180.0, kMaxPageHeight - topChrome - tableHeaderH - kFooterH - 4.0);
            int start = cursor;
            double used = 0.0;
            while (cursor < static_cast<int>(measuredRows.size())) {
                double rh = measuredRows[static_cast<size_t>(cursor)].height;
                if (cursor > start && used + rh > avail) break;
                used += rh;
                cursor++;
            }
            double tblH = tableHeaderH + used + 4.0;
            int totH = static_cast<int>(std::ceil(topChrome + tblH + kFooterH));
            pages.push_back({static_cast<int>(pages.size()), isFirst, start, cursor, tblH, totH});
        }
    }

    int totalPages = static_cast<int>(pages.size());
    int padDigits = totalPages >= 100 ? 3 : 2;
    QString qTitle = QString::fromStdString(doc.title);
    QString qSub = QString::fromStdString(doc.subtitle);
    QString qFilter = QString::fromStdString(doc.filterSummary);
    QString qTime = QString::fromStdString(doc.generatedAtLabel);

    for (const auto& pg : pages) {
        QImage img(canvasWidth, pg.totalH, QImage::Format_ARGB32);
        img.fill(kColorBgLinen);

        QPainter p(&img);
        p.setRenderHint(QPainter::Antialiasing, true);
        p.setRenderHint(QPainter::TextAntialiasing, true);

        double y = kOuterPad;
        QString pageLabel = QStringLiteral("Hal %1/%2").arg(pg.pageIdx + 1).arg(totalPages);

        if (pg.isFirst) {
            QRectF bannerRect(kOuterPad, y, innerWidth, kFirstBannerH);
            p.setPen(Qt::NoPen);
            p.setBrush(kColorPrimary);
            p.drawRoundedRect(bannerRect, 20.0, 20.0);

            p.setFont(fontTag);
            p.setPen(kColorBannerSub);
            p.drawText(QRectF(kOuterPad + 26.0, y + 14.0, innerWidth - 260.0, 28.0), Qt::AlignLeft | Qt::AlignVCenter,
                       QStringLiteral("M245 SALES INTELLIGENCE · TABEL PENUH"));
            p.drawText(QRectF(kOuterPad + 26.0, y + 14.0, innerWidth - 52.0, 28.0), Qt::AlignRight | Qt::AlignVCenter, qTime);

            QString badge = QStringLiteral("%1 baris · %2 kolom · %3")
                .arg(doc.rows.size()).arg(doc.headers.size()).arg(pageLabel);
            QFontMetricsF fmBadge(fontBadge);
            double badgeW = fmBadge.horizontalAdvance(badge) + 28.0;
            QRectF badgeRect(kOuterPad + innerWidth - 26.0 - badgeW, y + 56.0, badgeW, 34.0);
            p.setPen(Qt::NoPen);
            p.setBrush(kColorBadgeBg);
            p.drawRoundedRect(badgeRect, 17.0, 17.0);
            p.setFont(fontBadge);
            p.setPen(Qt::white);
            p.drawText(badgeRect, Qt::AlignCenter, badge);

            p.setFont(fontTitle);
            QFontMetricsF fmTitle(fontTitle);
            double titleMaxW = std::max(220.0, badgeRect.left() - (kOuterPad + 26.0) - 20.0);
            p.drawText(QRectF(kOuterPad + 26.0, y + 50.0, titleMaxW, 44.0), Qt::AlignLeft | Qt::AlignVCenter,
                       fmTitle.elidedText(qTitle, Qt::ElideRight, titleMaxW));

            QString subLine = qSub.isEmpty() ? qFilter : (qFilter.isEmpty() ? qSub : qSub + QStringLiteral(" · ") + qFilter);
            p.setFont(fontSub);
            p.setPen(kColorBannerSub);
            QFontMetricsF fmSub(fontSub);
            p.drawText(QRectF(kOuterPad + 26.0, y + 104.0, innerWidth - 52.0, 30.0), Qt::AlignLeft | Qt::AlignVCenter,
                       fmSub.elidedText(subLine, Qt::ElideRight, innerWidth - 52.0));

            y += kFirstBannerH + kBannerGap;

            if (!doc.kpis.empty()) {
                double tileW = (innerWidth - kpiGap * (kpiCols - 1)) / kpiCols;
                for (size_t idx = 0; idx < doc.kpis.size(); ++idx) {
                    int r = static_cast<int>(idx) / kpiCols;
                    int c = static_cast<int>(idx) % kpiCols;
                    QRectF tile(kOuterPad + c * (tileW + kpiGap), y + r * (kpiTileH + kpiGap), tileW, kpiTileH);
                    p.setBrush(kColorCard);
                    p.setPen(QPen(kColorKpiBorder, 1.5));
                    p.drawRoundedRect(tile, 14.0, 14.0);

                    p.setFont(fontKpiLabel);
                    p.setPen(kColorMuted);
                    p.drawText(QRectF(tile.left() + 16.0, tile.top() + 10.0, tileW - 32.0, 24.0),
                               Qt::AlignLeft | Qt::AlignVCenter, QString::fromStdString(doc.kpis[idx].first));

                    p.setFont(fontKpiValue);
                    p.setPen(kColorInk);
                    p.drawText(QRectF(tile.left() + 16.0, tile.top() + 38.0, tileW - 32.0, 40.0),
                               Qt::AlignLeft | Qt::AlignVCenter, QString::fromStdString(doc.kpis[idx].second));
                }
                y += kpiSectionH;
            }
        } else {
            QRectF bannerRect(kOuterPad, y, innerWidth, kContBannerH);
            p.setPen(Qt::NoPen);
            p.setBrush(kColorPrimary);
            p.drawRoundedRect(bannerRect, 16.0, 16.0);

            QString contBadge = QStringLiteral("Lanjutan · Baris %1–%2 dari %3 · %4")
                .arg(pg.startIdx + 1).arg(pg.endExclusive).arg(doc.rows.size()).arg(pageLabel);
            QFontMetricsF fmBadge(fontBadge);
            double badgeW = fmBadge.horizontalAdvance(contBadge) + 28.0;
            QRectF badgeRect(kOuterPad + innerWidth - 22.0 - badgeW, y + (kContBannerH - 34.0) / 2.0, badgeW, 34.0);
            p.setBrush(kColorBadgeBg);
            p.drawRoundedRect(badgeRect, 17.0, 17.0);
            p.setFont(fontBadge);
            p.setPen(Qt::white);
            p.drawText(badgeRect, Qt::AlignCenter, contBadge);

            double leftMaxW = std::max(200.0, badgeRect.left() - (kOuterPad + 24.0) - 18.0);
            p.setFont(fontContTitle);
            p.drawText(QRectF(kOuterPad + 24.0, y + 12.0, leftMaxW, 30.0), Qt::AlignLeft | Qt::AlignVCenter, qTitle);
            p.setFont(fontSub);
            p.setPen(kColorBannerSub);
            p.drawText(QRectF(kOuterPad + 24.0, y + 44.0, leftMaxW, 26.0), Qt::AlignLeft | Qt::AlignVCenter, qFilter);

            y += kContBannerH + kBannerGap;
        }

        // Table frame with rounded clipping
        QRectF tableRect(kOuterPad, y, innerWidth, pg.tableH);
        p.save();
        QPainterPath clip;
        clip.addRoundedRect(tableRect, 14.0, 14.0);
        p.setClipPath(clip);

        p.fillRect(tableRect, kColorCard);
        p.fillRect(QRectF(tableRect.left(), tableRect.top(), tableRect.width(), tableHeaderH), kColorPrimary);

        // Header text & dividers
        double colX = tableRect.left();
        p.setFont(fontHeader);
        for (size_t c = 0; c < colSpecs.size(); ++c) {
            double colRight = (c + 1 == colSpecs.size()) ? tableRect.right() : (colX + colSpecs[c].width);
            const auto& lines = wrappedHeaders[c];
            double blockH = lines.size() * kLineHeightHeader;
            double ty = tableRect.top() + (tableHeaderH - blockH) / 2.0;
            int qtAlign = (colSpecs[c].align == AlignMode::Right) ? Qt::AlignRight
                        : (colSpecs[c].align == AlignMode::Center ? Qt::AlignHCenter : Qt::AlignLeft);
            p.setPen(Qt::white);
            for (const QString& ln : lines) {
                p.drawText(QRectF(colX + kCellPadX, ty, (colRight - colX) - kCellPadX * 2.0, kLineHeightHeader),
                           qtAlign | Qt::AlignVCenter, ln);
                ty += kLineHeightHeader;
            }
            if (c + 1 < colSpecs.size()) {
                p.setPen(QPen(kColorHeaderDivider, 1.2));
                p.drawLine(QPointF(colRight, tableRect.top() + 6.0), QPointF(colRight, tableRect.top() + tableHeaderH - 6.0));
            }
            colX = colRight;
        }

        p.setPen(QPen(kColorPrimaryDark, 1.8));
        p.drawLine(QPointF(tableRect.left(), tableRect.top() + tableHeaderH),
                   QPointF(tableRect.right(), tableRect.top() + tableHeaderH));

        double bodyTop = tableRect.top() + tableHeaderH;
        if (pg.startIdx == pg.endExclusive) {
            p.setFont(fontFooter);
            p.setPen(kColorMuted);
            p.drawText(QRectF(tableRect.left() + 24.0, bodyTop + 18.0, innerWidth - 48.0, 36.0),
                       Qt::AlignLeft | Qt::AlignVCenter, QStringLiteral("Belum ada baris data pada halaman aktif."));
        } else {
            double rowY = bodyTop;
            double idxColW = colSpecs.front().width;
            for (int r = pg.startIdx; r < pg.endExclusive; ++r) {
                const auto& mr = measuredRows[static_cast<size_t>(r)];
                bool isOdd = ((r - pg.startIdx) % 2) == 1;
                if (isOdd) {
                    p.fillRect(QRectF(tableRect.left(), rowY, tableRect.width(), mr.height), kColorZebra);
                }
                p.fillRect(QRectF(tableRect.left(), rowY, idxColW, mr.height), isOdd ? kColorIndexOdd : kColorIndexEven);

                double cellX = tableRect.left();
                for (size_t c = 0; c < colSpecs.size(); ++c) {
                    double cellRight = (c + 1 == colSpecs.size()) ? tableRect.right() : (cellX + colSpecs[c].width);
                    const auto& lines = mr.cellLines[c];
                    p.setFont(colSpecs[c].isIndex ? fontNum : (colSpecs[c].isNumeric ? fontNum : fontBody));
                    p.setPen(colSpecs[c].isIndex ? kColorMuted : kColorInk);
                    int qtAlign = (colSpecs[c].align == AlignMode::Right) ? Qt::AlignRight
                                : (colSpecs[c].align == AlignMode::Center ? Qt::AlignHCenter : Qt::AlignLeft);
                    double blockH = lines.size() * kLineHeightBody;
                    double ty = rowY + (mr.height - blockH) / 2.0;
                    for (const QString& ln : lines) {
                        p.drawText(QRectF(cellX + kCellPadX, ty, (cellRight - cellX) - kCellPadX * 2.0, kLineHeightBody),
                                   qtAlign | Qt::AlignVCenter, ln);
                        ty += kLineHeightBody;
                    }
                    cellX = cellRight;
                }

                // Thin horizontal gridline
                p.setPen(QPen(kColorGridLine, 1.15));
                p.drawLine(QPointF(tableRect.left(), rowY + mr.height), QPointF(tableRect.right(), rowY + mr.height));
                rowY += mr.height;
            }

            // Thin vertical gridlines across all column boundaries
            p.setPen(QPen(kColorGridLine, 1.15));
            double vx = tableRect.left();
            for (size_t c = 0; c + 1 < colSpecs.size(); ++c) {
                vx += colSpecs[c].width;
                p.drawLine(QPointF(vx, bodyTop), QPointF(vx, rowY));
            }
        }
        p.restore();

        // Outer table border
        p.setPen(QPen(kColorBorderOuter, 1.8));
        p.setBrush(Qt::NoBrush);
        p.drawRoundedRect(tableRect, 14.0, 14.0);

        // Footer
        QRectF footRect(kOuterPad + 4.0, pg.totalH - 42.0, innerWidth - 8.0, 30.0);
        p.setFont(fontFooter);
        p.setPen(kColorMuted);
        p.drawText(footRect, Qt::AlignLeft | Qt::AlignVCenter,
                   QStringLiteral("M245 Sales Intelligence Desktop · %1").arg(qTitle));

        QString footRight = doc.rows.empty()
            ? QStringLiteral("Halaman %1 / %2 · 0 Baris · %3 Kolom").arg(pg.pageIdx + 1).arg(totalPages).arg(doc.headers.size())
            : QStringLiteral("Halaman %1 / %2 · Baris %3–%4 dari %5 · %6 Kolom")
                  .arg(pg.pageIdx + 1).arg(totalPages).arg(pg.startIdx + 1).arg(pg.endExclusive)
                  .arg(doc.rows.size()).arg(doc.headers.size());
        p.setFont(fontFooterBold);
        p.setPen(kColorPrimary);
        p.drawText(footRect, Qt::AlignRight | Qt::AlignVCenter, footRight);

        p.end();

        QString outName = (totalPages == 1)
            ? QStringLiteral("%1.png").arg(baseFileNameWithoutExt)
            : QStringLiteral("%1_hal%2.png").arg(baseFileNameWithoutExt).arg(pg.pageIdx + 1, padDigits, 10, QLatin1Char('0'));
        QString outPath = QDir(outputDirectory).filePath(outName);
        if (!img.save(outPath, "PNG")) {
            if (errorOut) *errorOut = QStringLiteral("Gagal menyimpan file PNG: %1").arg(outPath);
            return result;
        }
        result.filePaths.push_back(outPath);
    }

    result.pageCount = totalPages;
    result.totalRows = static_cast<int>(doc.rows.size());
    result.totalDataColumns = static_cast<int>(doc.headers.size());
    result.canvasWidth = canvasWidth;
    return result;
}

bool M245ExportEngine::exportPdf(
    const TableExportDocument& doc,
    const QString& outputFilePath,
    QString* errorOut
) {
    QPdfWriter writer(outputFilePath);
    writer.setPageSize(QPageSize(QPageSize::A4));
    writer.setPageOrientation(QPageLayout::Landscape);
    writer.setResolution(150);

    QPainter p(&writer);
    if (!p.isActive()) {
        if (errorOut) *errorOut = QStringLiteral("Gagal membuat file PDF");
        return false;
    }

    const double pageW = writer.width();
    const double pageH = writer.height();
    const double margin = 48.0;
    const double innerW = pageW - margin * 2.0;

    QFont titleFont(QStringLiteral("Segoe UI"), 13, QFont::Bold);
    QFont subFont(QStringLiteral("Segoe UI"), 8);
    QFont headFont(QStringLiteral("Segoe UI"), 7, QFont::Bold);
    QFont bodyFont(QStringLiteral("Segoe UI"), 7);

    auto colSpecs = buildColumnSpecs(doc);
    double totalColWeight = 0.0;
    std::vector<double> colWidths(colSpecs.size(), 1.0);
    for (size_t c = 0; c < colSpecs.size(); ++c) {
        colWidths[c] = colSpecs[c].isIndex ? 0.55 : (colSpecs[c].isNumeric ? 1.05 : 1.55);
        totalColWeight += colWidths[c];
    }
    for (double& w : colWidths) w = innerW * (w / std::max(1.0, totalColWeight));

    double headerH = 34.0;
    double rowH = 26.0;
    int pageNum = 1;

    auto drawPageHeader = [&](double& y) {
        p.fillRect(QRectF(margin, y, innerW, 56.0), kColorPrimary);
        p.setFont(titleFont);
        p.setPen(Qt::white);
        p.drawText(QRectF(margin + 14.0, y + 6.0, innerW - 180.0, 26.0), Qt::AlignLeft | Qt::AlignVCenter,
                   QString::fromStdString(doc.title));
        p.setFont(subFont);
        p.setPen(kColorBannerSub);
        p.drawText(QRectF(margin + 14.0, y + 32.0, innerW - 28.0, 20.0), Qt::AlignLeft | Qt::AlignVCenter,
                   QString::fromStdString(doc.filterSummary));
        p.drawText(QRectF(margin + 14.0, y + 8.0, innerW - 28.0, 22.0), Qt::AlignRight | Qt::AlignVCenter,
                   QStringLiteral("Hal %1 · %2").arg(pageNum).arg(QString::fromStdString(doc.generatedAtLabel)));
        y += 66.0;

        // Table Header
        p.fillRect(QRectF(margin, y, innerW, headerH), kColorPrimary);
        p.setFont(headFont);
        double x = margin;
        for (size_t c = 0; c < colSpecs.size(); ++c) {
            p.setPen(Qt::white);
            QFontMetricsF fm(headFont);
            p.drawText(QRectF(x + 4.0, y, colWidths[c] - 8.0, headerH), Qt::AlignCenter,
                       fm.elidedText(colSpecs[c].header, Qt::ElideRight, colWidths[c] - 8.0));
            if (c + 1 < colSpecs.size()) {
                p.setPen(QPen(kColorHeaderDivider, 1.0));
                p.drawLine(QPointF(x + colWidths[c], y), QPointF(x + colWidths[c], y + headerH));
            }
            x += colWidths[c];
        }
        y += headerH;
    };

    double y = margin;
    drawPageHeader(y);

    p.setFont(bodyFont);
    QFontMetricsF fmBody(bodyFont);
    for (size_t r = 0; r < doc.rows.size(); ++r) {
        if (y + rowH > pageH - margin - 24.0) {
            writer.newPage();
            pageNum++;
            y = margin;
            drawPageHeader(y);
            p.setFont(bodyFont);
        }
        if (r % 2 == 1) {
            p.fillRect(QRectF(margin, y, innerW, rowH), kColorZebra);
        }
        double x = margin;
        for (size_t c = 0; c < colSpecs.size(); ++c) {
            QString txt = colSpecs[c].isIndex
                ? QString::number(r + 1)
                : (c - 1 < doc.rows[r].size() ? QString::fromStdString(doc.rows[r][c - 1].displayText) : QStringLiteral("—"));
            int align = (colSpecs[c].align == AlignMode::Right) ? Qt::AlignRight
                      : (colSpecs[c].align == AlignMode::Center ? Qt::AlignHCenter : Qt::AlignLeft);
            p.setPen(kColorInk);
            p.drawText(QRectF(x + 4.0, y, colWidths[c] - 8.0, rowH), align | Qt::AlignVCenter,
                       fmBody.elidedText(txt, Qt::ElideRight, colWidths[c] - 8.0));
            p.setPen(QPen(kColorGridLine, 0.8));
            p.drawRect(QRectF(x, y, colWidths[c], rowH));
            x += colWidths[c];
        }
        y += rowH;
    }

    p.end();
    return true;
}

bool M245ExportEngine::exportExcelCsv(
    const TableExportDocument& doc,
    const QString& outputFilePath,
    QString* errorOut
) {
    QFile file(outputFilePath);
    if (!file.open(QIODevice::WriteOnly | QIODevice::Truncate | QIODevice::Text)) {
        if (errorOut) *errorOut = file.errorString();
        return false;
    }
    // Write UTF-8 BOM so Microsoft Excel on Windows opens Indonesian text cleanly
    file.write("\xEF\xBB\xBF");

    QTextStream out(&file);
    out << "No";
    for (const auto& h : doc.headers) {
        out << "," << escapeCsvField(QString::fromStdString(h));
    }
    out << "\n";

    for (size_t r = 0; r < doc.rows.size(); ++r) {
        out << (r + 1);
        for (size_t c = 0; c < doc.headers.size(); ++c) {
            QString val = (c < doc.rows[r].size()) ? QString::fromStdString(doc.rows[r][c].displayText) : QString();
            out << "," << escapeCsvField(val);
        }
        out << "\n";
    }
    file.close();
    return true;
}

} // namespace m245
