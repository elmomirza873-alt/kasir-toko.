# KASIR TOKO — Build APK tanpa Android Studio

Laptop lama tetap bisa dipakai. APK dibuild oleh GitHub Actions di cloud.

## 1. Buat repository GitHub
- Buka GitHub dan login.
- Pilih New repository.
- Nama: `kasir-toko-android`
- Pilih Public atau Private.
- Create repository.

## 2. Upload isi proyek
Ekstrak ZIP ini di Windows. Di halaman repository GitHub pilih **Add file > Upload files**.
Upload semua isi folder proyek, termasuk folder `.github/workflows/build-apk.yml`.
Commit ke branch `main`.

Jika folder `.github` tidak terlihat di Windows Explorer, aktifkan **Organize > Folder and search options > View > Show hidden files**.

## 3. Jalankan build
- Buka tab **Actions** di repository.
- Pilih workflow **Build KASIR TOKO APK**.
- Jika workflow belum otomatis berjalan, pilih **Run workflow**.
- Tunggu sampai status hijau.

## 4. Download APK
Buka hasil workflow yang berhasil. Di bagian **Artifacts**, download `KASIR-TOKO-debug-apk`.
Ekstrak ZIP artifact tersebut untuk mendapatkan `app-debug.apk`.

## 5. Pasang di HP Android
Kirim `app-debug.apk` ke HP Android, izinkan instalasi aplikasi dari sumber yang diizinkan, lalu instal.

## 6. Printer
Pasangkan printer thermal Bluetooth dari Pengaturan Bluetooth Android terlebih dahulu.
Buka aplikasi > Pengaturan > Printer > **Pilih Printer Bluetooth** > pilih printer > **Tes cetak**.

## Catatan
- Versi ini memakai Bluetooth Classic SPP ESC/POS.
- Printer harus sudah dipasangkan di Android.
- Format awal: printer thermal 58 mm sekitar 32 karakter/baris.
- APK debug cocok untuk pengujian. Untuk distribusi resmi, buat APK release/signing setelah pengujian berhasil.


## Catatan pemeriksaan/perbaikan
- Perhitungan tanggal dashboard dan laporan menggunakan tanggal lokal perangkat.
- Diskon transaksi divalidasi agar tidak negatif atau melebihi subtotal.
- Harga dan stok produk divalidasi sebelum disimpan.
- Pengeluaran divalidasi sebelum disimpan.
- File restore diperiksa struktur dasar dan tipe datanya sebelum mengganti data aktif.
- Nomor WhatsApp lokal berawalan 08/8 dinormalisasi ke format 62 saat berbagi struk.

Tetap lakukan uji coba pada perangkat Android dan printer fisik. PIN masih disimpan lokal tanpa enkripsi; jangan menganggapnya sebagai pengamanan data tingkat tinggi. Data tetap tersimpan per perangkat dan tidak tersinkronisasi otomatis ke perangkat lain.
