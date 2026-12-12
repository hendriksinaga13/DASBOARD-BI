# M245 Sales Intelligence — C++17 Desktop (Qt 6 Widgets · Windows)

Proyek ini adalah refactor arsitektur **Mesin Inti M245** ke **C++17 modern + Qt 6 Widgets (CMake)** untuk Windows Desktop. Aplikasi Android di root proyek tetap utuh.

## Arsitektur Mesin (`src/engine/`)

| Modul | Ketergantungan | Fungsi Utama |
|---|---|---|
| `M245Models.h` | C++17 STL | Struktur data LBP, DMP, Filter 13 dimensi, KPI, Outlet (16 kol), Salesman (11 kol), Produk (12 kol), Insight, dan Dokumen Ekspor |
| `M245Formatters.h` | C++17 STL | Formatter angka Indonesia (`Rp 12,5 jt`, pemisah titik ribuan, persen, normalisasi teks) |
| `M245Parser` | C++17 STL | Parser LBP & DMP otomatis (auto-delimiter `\| ; \t ,`, 26+13 alias kolom, konversi karton `CAR/n`, normalisasi tanggal `DMY`/`YMD`) |
| `M245FilterEngine` | C++17 STL | Penyaringan cepat lintas 13 dimensi, rentang tanggal, tipe transaksi `F`/`R`, dan pencarian bebas huruf besar-kecil |
| `M245AnalyticsEngine` | C++17 STL | Kalkulasi KPI (`F - R`), benchmark **Avg 5W / Avg 13W / Avg LM**, monitoring Outlet (Aktif/Belum/Semua), Salesman, Produk, dan Insight otomatis |
| `M245Database` | `Qt6::Sql` (`QSQLITE`) | Penyimpanan offline lokal `m245_desktop.db` dengan indeks kolom & batch transaction insert |
| `M245ExportEngine` | `Qt6::Gui` (`QPainter`, `QPdfWriter`) | Ekspor **PNG Tabel Penuh HD** (100% kolom lebar kanvas otomatis, 100% baris multi-halaman `_hal01.png`, kolom `No`, garis grid rapi), **PDF A4 Landscape**, dan **CSV Excel (UTF-8 BOM)** |

---

## Prasyarat Build di Windows

1. **Qt 6.5+** (komponen `Qt 6 Desktop` — MSVC 2022 64-bit atau MinGW 64-bit)
2. **CMake 3.21+** dan **Ninja** (atau Visual Studio 2022)

## Cara Build & Jalankan di Windows (PowerShell)

```powershell
cd desktop_cpp

# Sesuaikan CMAKE_PREFIX_PATH dengan lokasi instalasi Qt 6 Anda
cmake -B build -G "Ninja" -DCMAKE_BUILD_TYPE=Release `
      -DCMAKE_PREFIX_PATH="C:/Qt/6.7.2/msvc2022_64"

cmake --build build --config Release

# Jalankan unit test mesin C++17
ctest --test-dir build --output-on-failure

# Paketkan DLL Qt agar M245Desktop.exe bisa langsung diklik ganda
C:\Qt\6.7.2\msvc2022_64\bin\windeployqt.exe build\M245Desktop.exe
```

## Build Khusus Mesin C++17 & Unit Test (Tanpa Qt)

```bash
cmake -B build_core -DM245_BUILD_GUI=OFF -DM245_BUILD_TESTS=ON
cmake --build build_core
ctest --test-dir build_core --output-on-failure
```
