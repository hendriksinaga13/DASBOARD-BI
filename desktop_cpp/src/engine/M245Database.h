#pragma once

#include "engine/M245Models.h"
#include <QSqlDatabase>
#include <QString>
#include <vector>

namespace m245 {

class M245Database {
public:
    M245Database() = default;
    ~M245Database();

    bool open(const QString& dbFilePath, QString* errorOut = nullptr);
    void close();
    bool isOpen() const;

    bool insertLbpBatch(
        const UploadedFileRecord& fileMeta,
        const std::vector<TransactionRecord>& rows,
        QString* errorOut = nullptr
    );

    bool replaceDmpBatch(
        const UploadedFileRecord& fileMeta,
        const std::vector<OutletMasterRecord>& outlets,
        QString* errorOut = nullptr
    );

    std::vector<TransactionRecord> loadAllTransactions() const;
    std::vector<OutletMasterRecord> loadAllMasterOutlets() const;
    std::vector<UploadedFileRecord> loadUploadedFiles() const;

    bool clearAllData(QString* errorOut = nullptr);

private:
    bool ensureSchema(QString* errorOut);
    QString connectionName_;
    QSqlDatabase db_;
};

} // namespace m245
