# ArFinance v1.11.go

Aplikasi manajemen keuangan pribadi Android native berbasis **Kotlin**, **XML (Dark Corporate Minimal)**, dan **Room Database (SQLite)** dengan dukungan penuh **GitHub Actions CI/CD** untuk menghasilkan APK Debug secara otomatis.

## Identitas Aplikasi

- **Application Name**: ArFinance
- **Developer**: ARDY LASRO GANDA SIHOMBING
- **GitHub Organization / Username**: `ArdyProject`
- **Repository**: `ArdyProject/ArFinance`
- **Package Name**: `com.ArFinance.go`
- **Version Name**: `v1.11.go`
- **Version Code**: `111`
- **Minimum SDK**: Android 8.0 (API 26)
- **Target SDK**: Android 14 (API 34) / Compile SDK 35

---

## Fitur Utama

1. **Dashboard Real-Time**: Total saldo dompet, pemasukan, pengeluaran, saldo bersih, ringkasan tabungan, progres anggaran, ringkasan hutang/piutang, grafik pemasukan vs pengeluaran, serta filter periode (Hari Ini, Minggu Ini, Bulan Ini, Tahun Ini, Rentang Khusus).
2. **Manajemen Transaksi**: Pemasukan, Pengeluaran, Transfer Internal (tidak dihitung sebagai pemasukan/pengeluaran), Setoran/Penarikan Tabungan, pencarian, filter kategori/jenis/tanggal, serta pengurutan nominal & tanggal.
3. **Target Tabungan**: Target ganda, progres persentase, setoran & penarikan dana yang terhubung langsung ke saldo dompet melalui transaksi internal, dan riwayat mutasi.
4. **Anggaran Bulanan**: Batas pengeluaran per kategori dengan kalkulasi otomatis, peringatan saat mendekati batas (≥80%), dan peringatan saat anggaran terlampaui (>100%).
5. **Kalender Transaksi**: Tampilan bulanan dengan indikator transaksi harian, ringkasan pemasukan & pengeluaran per tanggal, navigasi antar bulan, dan filter jenis.
6. **Statistik Keuangan**: Grafik Batang Pemasukan vs Pengeluaran, Grafik Donat Pengeluaran per Kategori, Grafik Garis Perkembangan Saldo, serta ringkasan Tabungan & Anggaran dari data Room aktual.
7. **Hutang & Piutang**: Pencatatan hutang dan piutang, cicilan sebagian, pelunasan penuh, riwayat pembayaran, dan pengingat jatuh tempo (pembayaran pokok tidak dihitung sebagai pengeluaran konsumtif).
8. **Pembaca Notifikasi M-Banking (`NotificationListenerService`)**: Merekam riwayat notifikasi finansial lokal dari aplikasi yang diizinkan pengguna. Tidak pernah membaca OTP/PIN/Password, tidak mengirim data ke server, dan tidak mencatat transaksi secara otomatis — dilengkapi tombol **"Catat Transaksi"** menuju form yang dapat diedit.
9. **Pengingat Otomatis (`WorkManager`)**: Pengingat harian pukul **08:00 WIB** dan **18:00 WIB** (`Asia/Jakarta`) menggunakan *unique periodic work* dengan penanganan perubahan timezone, restart perangkat, dan izin `POST_NOTIFICATIONS` (Android 13+).
10. **Kunci Aplikasi (`BiometricPrompt`)**: Menggunakan biometrik atau kunci layar perangkat (PIN/Pola/Password) secara otomatis saat aplikasi kembali dari background tanpa menyimpan kredensial.
11. **Kalkulator Rupiah Internal**: Mendukung operasi dasar, desimal, persentase, penanganan aman pembagian dengan nol, format Rupiah, dan tombol **Gunakan Hasil ke Form Transaksi**.
12. **CSV Import/Export & Backup/Restore Database**: Ekspor/Impor CSV UTF-8 dengan validasi & preview sebelum impor (anti-duplikat UUID), serta Backup & Restore SQLite melalui Storage Access Framework dengan validasi integritas sebelum pemulihan.

---

## Cara Push ke Repository GitHub & Menjalankan Build APK

1. Ekstrak seluruh isi file ZIP ke folder proyek lokal Anda, lalu inisialisasi dan push ke repository `ArdyProject/ArFinance`:

```bash
git init
git add .
git commit -m "Implement ArFinance v1.11.go Android native application"
git branch -M main
git remote add origin https://github.com/ArdyProject/ArFinance.git
git push -u origin main
```

2. Workflow GitHub Actions berada di `.github/workflows/build.yml` dan otomatis berjalan pada:
   - Setiap `push` ke branch `main` atau `master`
   - Pemicu manual melalui tab **Actions → Build ArFinance Debug APK → Run workflow (`workflow_dispatch`)**

---

## Lokasi Download APK dari GitHub Actions Artifacts

1. Buka repository GitHub Anda (`https://github.com/ArdyProject/ArFinance`).
2. Klik tab **Actions**.
3. Pilih run workflow terbaru **Build ArFinance Debug APK** yang berstatus hijau (selesai).
4. Scroll ke bagian **Artifacts** di bagian bawah halaman summary.
5. Klik **ArFinance-v1.11.go-debug** untuk mengunduh file ZIP berisi `app-debug.apk` (hasil dari `app/build/outputs/apk/debug/app-debug.apk`).
