# M245 Sales Intelligence (Native Android)

Aplikasi analitik penjualan FMCG / distribusi berbasis **100% Native Android (Kotlin + Jetpack Compose + Room SQLite)** tanpa sistem login dan beroperasi penuh secara lokal offline di perangkat.

## Modul Aktif — Tahap 1
- **Core Data & Offline Storage**: Impor multi-file LBP (`.txt`, `.csv`, `.tsv`, `.dat`), Master Outlet DMP, dan snapshot `.db` ke database lokal Room SQLite, lengkap dengan data contoh 3 periode dan ekspor CSV.
- **Global Filter Engine**: Pencarian instan, filter rentang tanggal, tipe transaksi (`Semua`, `Faktur`, `Return`), Month Picker multi-periode, serta filter multi-pilih 13 dimensi.
- **Overview**: Snapshot Harian, 11 KPI utama, Analisis PVM Karton (`Divisi`/`Subbrand`/`SKU`), Perbandingan Periode/5W/13W, Tren & Proyeksi 7 Langkah, Komposisi Channel, Top 8 Salesman & Produk, Ringkasan Kabupaten, serta grafik produktivitas Salesman (`Scatter`/`Bar`/`Radar`).
- **Outlet**: Monitoring Outlet (`Aktif`, `Belum Transaksi`, `Semua`) dengan tabel 2 baris (`IN OMS` & `IN CTN`) untuk `Avg 5W`, `Avg 13W`, `Avg LM`, `TGT Bulanan`, `Capai`, dan `Gap`.
- **Salesman & Produk**: Tabel kontribusi multi-kolom yang dapat diurutkan, drill-through rincian transaksi sepanjang masa, dan ekspor CSV.

## Tahap Berikutnya
- **Tahap 2**: Target, Insentif, Hari Kerja (HK) lanjutan, Must Have SKU, dan Program Promosi.
- **Tahap 3**: Pivot Table kustom, Territory/Map, Comparison lanjutan, Churn/CLV, dan Simulator.
- **Tahap 4**: AI Insight & Chatbot dengan integrasi Gemini otomatis.
