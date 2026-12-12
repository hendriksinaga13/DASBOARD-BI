#include "engine/M245Database.h"

#include <QDir>
#include <QFileInfo>
#include <QSqlError>
#include <QSqlQuery>
#include <QStringList>
#include <QVariant>

namespace m245 {

M245Database::~M245Database() {
    close();
}

bool M245Database::open(const QString& dbFilePath, QString* errorOut) {
    close();
    QFileInfo fi(dbFilePath);
    QDir().mkpath(fi.absolutePath());

    connectionName_ = QStringLiteral("m245_sqlite_conn");
    if (QSqlDatabase::contains(connectionName_)) {
        db_ = QSqlDatabase::database(connectionName_);
    } else {
        db_ = QSqlDatabase::addDatabase(QStringLiteral("QSQLITE"), connectionName_);
    }
    db_.setDatabaseName(dbFilePath);
    if (!db_.open()) {
        if (errorOut) *errorOut = db_.lastError().text();
        return false;
    }

    QSqlQuery pragma(db_);
    pragma.exec(QStringLiteral("PRAGMA journal_mode = WAL;"));
    pragma.exec(QStringLiteral("PRAGMA synchronous = NORMAL;"));
    pragma.exec(QStringLiteral("PRAGMA temp_store = MEMORY;"));

    return ensureSchema(errorOut);
}

void M245Database::close() {
    if (db_.isValid()) {
        if (db_.isOpen()) db_.close();
        db_ = QSqlDatabase();
    }
    if (!connectionName_.isEmpty() && QSqlDatabase::contains(connectionName_)) {
        QSqlDatabase::removeDatabase(connectionName_);
    }
}

bool M245Database::isOpen() const {
    return db_.isValid() && db_.isOpen();
}

bool M245Database::ensureSchema(QString* errorOut) {
    QSqlQuery q(db_);
    const QStringList statements = {
        QStringLiteral(
            "CREATE TABLE IF NOT EXISTS transactions ("
            "  id INTEGER PRIMARY KEY AUTOINCREMENT,"
            "  file_id TEXT NOT NULL,"
            "  day TEXT,"
            "  periode TEXT,"
            "  week TEXT,"
            "  invoice TEXT,"
            "  tt TEXT,"
            "  salesman TEXT,"
            "  sales_team TEXT,"
            "  rayon TEXT,"
            "  outlet_no TEXT,"
            "  outlet_name TEXT,"
            "  outlet_key TEXT,"
            "  tipe TEXT,"
            "  pcode TEXT,"
            "  product TEXT,"
            "  kemasan TEXT,"
            "  isi_per_carton INTEGER,"
            "  subbrand TEXT,"
            "  divisi TEXT,"
            "  qty_pcs REAL,"
            "  qty_carton REAL,"
            "  amount REAL,"
            "  disc REAL,"
            "  disc1kh REAL,"
            "  pro_amount REAL,"
            "  total REAL,"
            "  channel TEXT,"
            "  kabupaten TEXT,"
            "  kecamatan TEXT,"
            "  kelurahan TEXT"
            ");"
        ),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_tx_periode ON transactions(periode);"),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_tx_salesman ON transactions(salesman);"),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_tx_outlet ON transactions(outlet_key);"),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_tx_day ON transactions(day);"),
        QStringLiteral(
            "CREATE TABLE IF NOT EXISTS outlet_master ("
            "  id INTEGER PRIMARY KEY AUTOINCREMENT,"
            "  file_id TEXT NOT NULL,"
            "  outlet_no TEXT,"
            "  name TEXT,"
            "  outlet_key TEXT UNIQUE,"
            "  alamat TEXT,"
            "  rayon TEXT,"
            "  kabupaten TEXT,"
            "  kecamatan TEXT,"
            "  kelurahan TEXT,"
            "  tipe TEXT,"
            "  grup TEXT,"
            "  channel TEXT,"
            "  salesman TEXT,"
            "  sales_team TEXT,"
            "  kredit_limit REAL"
            ");"
        ),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_dmp_salesman ON outlet_master(salesman);"),
        QStringLiteral("CREATE INDEX IF NOT EXISTS idx_dmp_rayon ON outlet_master(rayon);"),
        QStringLiteral(
            "CREATE TABLE IF NOT EXISTS uploaded_files ("
            "  file_id TEXT PRIMARY KEY,"
            "  file_name TEXT,"
            "  file_type TEXT,"
            "  row_count INTEGER,"
            "  error_count INTEGER,"
            "  months_csv TEXT,"
            "  size_bytes INTEGER,"
            "  imported_at TEXT"
            ");"
        )
    };

    for (const QString& sql : statements) {
        if (!q.exec(sql)) {
            if (errorOut) *errorOut = q.lastError().text();
            return false;
        }
    }
    return true;
}

bool M245Database::insertLbpBatch(
    const UploadedFileRecord& fileMeta,
    const std::vector<TransactionRecord>& rows,
    QString* errorOut
) {
    if (!isOpen()) {
        if (errorOut) *errorOut = QStringLiteral("Database belum dibuka");
        return false;
    }
    if (!db_.transaction()) {
        if (errorOut) *errorOut = db_.lastError().text();
        return false;
    }

    QSqlQuery q(db_);
    q.prepare(QStringLiteral(
        "INSERT INTO transactions ("
        "file_id, day, periode, week, invoice, tt, salesman, sales_team, rayon,"
        "outlet_no, outlet_name, outlet_key, tipe, pcode, product, kemasan, isi_per_carton,"
        "subbrand, divisi, qty_pcs, qty_carton, amount, disc, disc1kh, pro_amount, total,"
        "channel, kabupaten, kecamatan, kelurahan"
        ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?);"
    ));

    for (const auto& r : rows) {
        q.addBindValue(QString::fromStdString(r.fileId));
        q.addBindValue(QString::fromStdString(r.day));
        q.addBindValue(QString::fromStdString(r.periode));
        q.addBindValue(QString::fromStdString(r.week));
        q.addBindValue(QString::fromStdString(r.invoice));
        q.addBindValue(QString::fromStdString(r.tt));
        q.addBindValue(QString::fromStdString(r.salesman));
        q.addBindValue(QString::fromStdString(r.salesTeam));
        q.addBindValue(QString::fromStdString(r.rayon));
        q.addBindValue(QString::fromStdString(r.outletNo));
        q.addBindValue(QString::fromStdString(r.outletName));
        q.addBindValue(QString::fromStdString(r.outletKey));
        q.addBindValue(QString::fromStdString(r.tipe));
        q.addBindValue(QString::fromStdString(r.pcode));
        q.addBindValue(QString::fromStdString(r.product));
        q.addBindValue(QString::fromStdString(r.kemasan));
        q.addBindValue(r.isiPerCarton);
        q.addBindValue(QString::fromStdString(r.subbrand));
        q.addBindValue(QString::fromStdString(r.divisi));
        q.addBindValue(r.qtyPcs);
        q.addBindValue(r.qtyCarton);
        q.addBindValue(r.amount);
        q.addBindValue(r.disc);
        q.addBindValue(r.disc1kh);
        q.addBindValue(r.proAmount);
        q.addBindValue(r.total);
        q.addBindValue(QString::fromStdString(r.channel));
        q.addBindValue(QString::fromStdString(r.kabupaten));
        q.addBindValue(QString::fromStdString(r.kecamatan));
        q.addBindValue(QString::fromStdString(r.kelurahan));
        if (!q.exec()) {
            if (errorOut) *errorOut = q.lastError().text();
            db_.rollback();
            return false;
        }
    }

    QSqlQuery fq(db_);
    fq.prepare(QStringLiteral(
        "INSERT OR REPLACE INTO uploaded_files "
        "(file_id, file_name, file_type, row_count, error_count, months_csv, size_bytes, imported_at) "
        "VALUES (?,?,?,?,?,?,?,?);"
    ));
    fq.addBindValue(QString::fromStdString(fileMeta.fileId));
    fq.addBindValue(QString::fromStdString(fileMeta.fileName));
    fq.addBindValue(QString::fromStdString(fileMeta.fileType));
    fq.addBindValue(fileMeta.rowCount);
    fq.addBindValue(fileMeta.errorCount);
    fq.addBindValue(QString::fromStdString(fileMeta.monthsCsv));
    fq.addBindValue(static_cast<qlonglong>(fileMeta.sizeBytes));
    fq.addBindValue(QString::fromStdString(fileMeta.importedAt));
    if (!fq.exec()) {
        if (errorOut) *errorOut = fq.lastError().text();
        db_.rollback();
        return false;
    }

    if (!db_.commit()) {
        if (errorOut) *errorOut = db_.lastError().text();
        return false;
    }
    return true;
}

bool M245Database::replaceDmpBatch(
    const UploadedFileRecord& fileMeta,
    const std::vector<OutletMasterRecord>& outlets,
    QString* errorOut
) {
    if (!isOpen()) {
        if (errorOut) *errorOut = QStringLiteral("Database belum dibuka");
        return false;
    }
    if (!db_.transaction()) {
        if (errorOut) *errorOut = db_.lastError().text();
        return false;
    }

    QSqlQuery q(db_);
    q.prepare(QStringLiteral(
        "INSERT OR REPLACE INTO outlet_master ("
        "file_id, outlet_no, name, outlet_key, alamat, rayon, kabupaten, kecamatan,"
        "kelurahan, tipe, grup, channel, salesman, sales_team, kredit_limit"
        ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?);"
    ));

    for (const auto& o : outlets) {
        q.addBindValue(QString::fromStdString(o.fileId));
        q.addBindValue(QString::fromStdString(o.outletNo));
        q.addBindValue(QString::fromStdString(o.name));
        q.addBindValue(QString::fromStdString(o.outletKey));
        q.addBindValue(QString::fromStdString(o.alamat));
        q.addBindValue(QString::fromStdString(o.rayon));
        q.addBindValue(QString::fromStdString(o.kabupaten));
        q.addBindValue(QString::fromStdString(o.kecamatan));
        q.addBindValue(QString::fromStdString(o.kelurahan));
        q.addBindValue(QString::fromStdString(o.tipe));
        q.addBindValue(QString::fromStdString(o.grup));
        q.addBindValue(QString::fromStdString(o.channel));
        q.addBindValue(QString::fromStdString(o.salesman));
        q.addBindValue(QString::fromStdString(o.salesTeam));
        q.addBindValue(o.kreditLimit);
        if (!q.exec()) {
            if (errorOut) *errorOut = q.lastError().text();
            db_.rollback();
            return false;
        }
    }

    QSqlQuery fq(db_);
    fq.prepare(QStringLiteral(
        "INSERT OR REPLACE INTO uploaded_files "
        "(file_id, file_name, file_type, row_count, error_count, months_csv, size_bytes, imported_at) "
        "VALUES (?,?,?,?,?,?,?,?);"
    ));
    fq.addBindValue(QString::fromStdString(fileMeta.fileId));
    fq.addBindValue(QString::fromStdString(fileMeta.fileName));
    fq.addBindValue(QString::fromStdString(fileMeta.fileType));
    fq.addBindValue(fileMeta.rowCount);
    fq.addBindValue(fileMeta.errorCount);
    fq.addBindValue(QString::fromStdString(fileMeta.monthsCsv));
    fq.addBindValue(static_cast<qlonglong>(fileMeta.sizeBytes));
    fq.addBindValue(QString::fromStdString(fileMeta.importedAt));
    if (!fq.exec()) {
        if (errorOut) *errorOut = fq.lastError().text();
        db_.rollback();
        return false;
    }

    if (!db_.commit()) {
        if (errorOut) *errorOut = db_.lastError().text();
        return false;
    }
    return true;
}

std::vector<TransactionRecord> M245Database::loadAllTransactions() const {
    std::vector<TransactionRecord> out;
    if (!isOpen()) return out;

    QSqlQuery q(db_);
    if (!q.exec(QStringLiteral(
            "SELECT id, file_id, day, periode, week, invoice, tt, salesman, sales_team, rayon,"
            "outlet_no, outlet_name, outlet_key, tipe, pcode, product, kemasan, isi_per_carton,"
            "subbrand, divisi, qty_pcs, qty_carton, amount, disc, disc1kh, pro_amount, total,"
            "channel, kabupaten, kecamatan, kelurahan FROM transactions;"
        ))) {
        return out;
    }
    while (q.next()) {
        TransactionRecord r;
        r.id = q.value(0).toLongLong();
        r.fileId = q.value(1).toString().toStdString();
        r.day = q.value(2).toString().toStdString();
        r.periode = q.value(3).toString().toStdString();
        r.week = q.value(4).toString().toStdString();
        r.invoice = q.value(5).toString().toStdString();
        r.tt = q.value(6).toString().toStdString();
        r.salesman = q.value(7).toString().toStdString();
        r.salesTeam = q.value(8).toString().toStdString();
        r.rayon = q.value(9).toString().toStdString();
        r.outletNo = q.value(10).toString().toStdString();
        r.outletName = q.value(11).toString().toStdString();
        r.outletKey = q.value(12).toString().toStdString();
        r.tipe = q.value(13).toString().toStdString();
        r.pcode = q.value(14).toString().toStdString();
        r.product = q.value(15).toString().toStdString();
        r.kemasan = q.value(16).toString().toStdString();
        r.isiPerCarton = q.value(17).toInt();
        r.subbrand = q.value(18).toString().toStdString();
        r.divisi = q.value(19).toString().toStdString();
        r.qtyPcs = q.value(20).toDouble();
        r.qtyCarton = q.value(21).toDouble();
        r.amount = q.value(22).toDouble();
        r.disc = q.value(23).toDouble();
        r.disc1kh = q.value(24).toDouble();
        r.proAmount = q.value(25).toDouble();
        r.total = q.value(26).toDouble();
        r.channel = q.value(27).toString().toStdString();
        r.kabupaten = q.value(28).toString().toStdString();
        r.kecamatan = q.value(29).toString().toStdString();
        r.kelurahan = q.value(30).toString().toStdString();
        out.push_back(std::move(r));
    }
    return out;
}

std::vector<OutletMasterRecord> M245Database::loadAllMasterOutlets() const {
    std::vector<OutletMasterRecord> out;
    if (!isOpen()) return out;

    QSqlQuery q(db_);
    if (!q.exec(QStringLiteral(
            "SELECT id, file_id, outlet_no, name, outlet_key, alamat, rayon, kabupaten, kecamatan,"
            "kelurahan, tipe, grup, channel, salesman, sales_team, kredit_limit FROM outlet_master;"
        ))) {
        return out;
    }
    while (q.next()) {
        OutletMasterRecord o;
        o.id = q.value(0).toLongLong();
        o.fileId = q.value(1).toString().toStdString();
        o.outletNo = q.value(2).toString().toStdString();
        o.name = q.value(3).toString().toStdString();
        o.outletKey = q.value(4).toString().toStdString();
        o.alamat = q.value(5).toString().toStdString();
        o.rayon = q.value(6).toString().toStdString();
        o.kabupaten = q.value(7).toString().toStdString();
        o.kecamatan = q.value(8).toString().toStdString();
        o.kelurahan = q.value(9).toString().toStdString();
        o.tipe = q.value(10).toString().toStdString();
        o.grup = q.value(11).toString().toStdString();
        o.channel = q.value(12).toString().toStdString();
        o.salesman = q.value(13).toString().toStdString();
        o.salesTeam = q.value(14).toString().toStdString();
        o.kreditLimit = q.value(15).toDouble();
        out.push_back(std::move(o));
    }
    return out;
}

std::vector<UploadedFileRecord> M245Database::loadUploadedFiles() const {
    std::vector<UploadedFileRecord> out;
    if (!isOpen()) return out;

    QSqlQuery q(db_);
    if (!q.exec(QStringLiteral(
            "SELECT file_id, file_name, file_type, row_count, error_count, months_csv, size_bytes, imported_at "
            "FROM uploaded_files ORDER BY imported_at DESC;"
        ))) {
        return out;
    }
    while (q.next()) {
        UploadedFileRecord f;
        f.fileId = q.value(0).toString().toStdString();
        f.fileName = q.value(1).toString().toStdString();
        f.fileType = q.value(2).toString().toStdString();
        f.rowCount = q.value(3).toInt();
        f.errorCount = q.value(4).toInt();
        f.monthsCsv = q.value(5).toString().toStdString();
        f.sizeBytes = q.value(6).toLongLong();
        f.importedAt = q.value(7).toString().toStdString();
        out.push_back(std::move(f));
    }
    return out;
}

bool M245Database::clearAllData(QString* errorOut) {
    if (!isOpen()) return false;
    if (!db_.transaction()) return false;
    QSqlQuery q(db_);
    const QStringList tables = {
        QStringLiteral("DELETE FROM transactions;"),
        QStringLiteral("DELETE FROM outlet_master;"),
        QStringLiteral("DELETE FROM uploaded_files;")
    };
    for (const QString& sql : tables) {
        if (!q.exec(sql)) {
            if (errorOut) *errorOut = q.lastError().text();
            db_.rollback();
            return false;
        }
    }
    return db_.commit();
}

} // namespace m245
