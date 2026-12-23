# ATIK — Asisten Tiket | Source Android + Client Preview

**Isi paket ini terdiri dari dua bagian yang berbeda:**

1. **Pratinjau client interaktif, offline:** 24 layar dan 3 pop-up dibuat sebagai walkthrough responsif HTML/CSS/JS. Bisa dicoba melalui browser tanpa Android Studio, Supabase, atau koneksi Internet. Menggunakan aset ATIK yang tersedia dan data contoh.
2. **Proyek Android Studio Kotlin asli:** autentikasi, katalog, detail acara, checkout, dan pendaftaran EO yang telah ada tetap dipertahankan. `ClientPreviewActivity` menampilkan walkthrough offline melalui Android `WebView`, sebagai mode presentasi default. Menu aplikasi dapat membuka `MainActivity` asli yang menggunakan sesi dan konfigurasi Supabase.

**Penting:** 24 layar pratinjau **belum semuanya diimplementasikan sebagai layar native Kotlin/XML** dan **bukan aplikasi produksi**. Fitur Supabase asli serta transaksi belum diuji end-to-end. QR pada walkthrough tidak valid untuk masuk acara dan QR pembayaran bukan QR nyata. Angka penjualan, nama, harga, status, dan promosi adalah data simulasi. Fitur AdMob, backend EO penuh, status pembayaran yang ditetapkan server, dan keamanan scan tiket produksi belum diimplementasikan.

## Cara menunjukkan ke client — tanpa build APK

1. Ekstrak ZIP pengiriman.
2. Klik `BUKA_DEMO_CLIENT.html` atau buka `Client_Demo_Offline/index.html` di Chrome/Edge.
3. Gunakan panel kiri untuk pindah ke seluruh 24 halaman dan 3 pop-up; pada tampilan HP tekan tombol kecil **DEMO • 24** di pojok atas.
4. Mulai dengan **Beranda → Detail acara → Pilih tiket → Data pemesan → Konfirmasi → Metode pembayaran → Instruksi → Simulasikan pembayaran berhasil → E-tiket**.
5. Untuk EO gunakan **Alihkan ke EO → Dashboard → Acara Saya → Editor / Pesanan & Peserta / Check-in / Laporan / Petugas → Paket Promosi → Kelola Kampanye**.

Walkthrough menyimpan perubahan di memori pada sesi yang sedang berjalan; refresh/reset kembali ke nilai awal. Tidak ada uang berpindah atau akun server terbuat.

## Cara menjalankan mode client di Android Studio

1. Buka **folder proyek ini** melalui Android Studio. Konfigurasi asli: AGP `9.4.1`, Gradle `9.6.0`, compile/target SDK `37`, min SDK `26`; JDK Android Studio harus kompatibel dengan konfigurasi aslinya.
2. Copy `local.properties.example` menjadi `local.properties`; isi `sdk.dir` untuk path Android SDK. Isi URL dan publishable key Supabase **hanya jika ingin menguji `MainActivity` asli**. Kunci `service_role` **jangan pernah** dimasukkan ke APK.
3. Jalankan perintah PowerShell di bawah setelah Gradle dan Android SDK siap.
4. Jika build berhasil, jalankan `:app:installDebug` atau Run di Android Studio. Launcher membuka walkthrough **mode demo**. Mode aplikasi terhubung dapat dibuka dari menu overflow (opsi *Buka aplikasi dengan Supabase*).

Perintah PowerShell yang benar:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
.\gradlew.bat :app:installDebug --console=plain
```

APK debug (jika build berhasil) akan di `app/build/outputs/apk/debug/app-debug.apk`.

## QA yang sudah dilakukan

- Parser XML: 64 file resource XML berhasil dibaca.
- Referensi ID/resource Android: 96 ID yang direferensikan Kotlin ada di XML; 14 drawable dan 11 layout Kotlin ada di resource.
- 24 layar + 3 pop-up: lulus uji render dan navigasi otomatis JavaScript dengan Node.
- Chromium: 6 layar dipotret untuk review; 48 kombinasi layar (24 × dua lebar HP 390 dan 320 px) dicek tanpa horizontal overflow maupun error JavaScript.
- **Belum berhasil dilakukan:** build Android `assembleDebug` (Android SDK/Gradle distro tidak tersedia di lingkungan pengerjaan), inspeksi visual langsung di HP, pengujian API live, dan audit keamanan produksi. Tidak ada APK baru dalam paket ini.

Rujukan: `docs/IMPLEMENTATION_STATUS.md`, `docs/QA_BROWSER_REPORT.json`, `docs/QA_RESOURCE_AUDIT.json` dan `docs/mockup_preview/`.
# ATIK
