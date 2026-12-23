# Status Implementasi — ATIK Client Preview v2

## Definisi status

- **Demo interaktif**: tampilan dapat dibuka dan komponen utama bisa ditekan pada walkthrough HTML/CSS/JS (offline dalam browser dan WebView Android). Ini bukan berarti backend nyata atau halaman native Kotlin sudah selesai.
- **Native dasar**: ada kode Kotlin/XML lama di proyek, tetapi belum diverifikasi build/run pada HP.
- **Produksi**: membutuhkan integrasi server, hak akses, validasi, testing, dan migrasi SQL terpisah; **belum siap**.

| No | Layar rancangan | Client preview | Backend / native produksi |
|---:|---|---|---|
| 01 | Masuk | Demo interaktif | LoginActivity lama, belum teruji|
| 02 | Daftar | Demo validasi lokal | RegisterActivity lama, belum teruji |
| 03 | Verifikasi email | Demo input 8 digit | VerifyEmailActivity lama, belum teruji |
| 04 | Akun & pengaturan | Demo profil/preferensi | ProfileActivity lama hanya sebagian |
| 05 | Beranda | Demo dengan poster/banner/kategori | MainActivity katalog lama ada |
| 06 | Jelajah acara | Demo pencarian/filter | Native layar khusus belum ada |
| 07 | Detail acara | Demo detail dan pilih tiket | DetailEventActivity lama ada |
| 08 | Data pemesan | Demo form tervalidasi | CheckoutActivity lama ada |
| 09 | Konfirmasi pesanan | Demo rincian biaya & persetujuan | CheckoutActivity lama ada |
| 10 | Metode pembayaran | Demo pilihan eksklusif | CheckoutActivity lama metode simulasi |
| 11 | Instruksi pembayaran | Demo ilustrasi non-payable | CheckoutActivity lama metode simulasi |
| 12 | Pembayaran berhasil | Demo status tanpa server | Perlu backend status otoritatif |
| 13 | Tiket Saya | Demo tab & status | CheckoutActivity lama hanya sebagian |
| 14 | E-tiket | Demo print/PDF lokal | QR/PDF lama ada; produksi belum diverifikasi |
| 15 | Dasbor EO | Demo grafik & metrik | Native dan query agregasi belum ada |
| 16 | Profil & verifikasi EO | Demo 4 tahap | EoRegistrationActivity lama ada |
| 17 | Acara Saya | Demo tab & progres | Native belum ada |
| 18 | Editor acara | Demo alur 5 tahap | Native CRUD/draf belum ada |
| 19 | Pesanan & peserta | Demo filter/ekspor CSV | Query RLS/export produksi belum ada |
| 20 | Check-in QR | Demo valid/duplikat; bukan kamera | Kamera & verifikasi atomik server belum ada |
| 21 | Laporan acara | Demo statistik & CSV | Query agregasi server belum ada |
| 22 | Petugas acara | Demo undangan dan masa tugas | Backend RBAC/masa tugas belum ada |
| 23 | Paket promosi | Demo Rp300k/Rp3,5jt | Paket simulasi server belum ada |
| 24 | Kelola kampanye | Demo target/jadwal/banner | CRUD promosi server belum ada |

**Pop-up:** Pilih tiket, Filter acara, Batalkan pesanan = tiga dialog interaktif dalam walkthrough. `TicketSelectionSheet.kt` lama tersedia secara native untuk pilihan tiket. Menu internal **DEMO • 24** bukan bagian dari desain aplikasi, melainkan pintasan presentasi.

## Audit kebutuhan yang belum ditutup

1. **Pembayaran**: hanya simulasi. Midtrans tidak dihubungkan; tidak menerima uang sungguhan, tidak mengubah status order pada server, dan tidak ada webhook.
2. **Supabase**: autentikasi & katalog lama tetap tersedia, tetapi demo tidak menggunakan tabel aktual. SQL baru tidak dipasang dan tidak ada perubahan destruktif pada database.
3. **Petugas / EO**: undangan, akses terbatas, verifikasi, serta pencabutan akses membutuhkan desain RLS, tabel, dan pengujian multi-user.
4. **E-tiket**: QR demo sengaja nonvalid; production harus menghasilkan dan memverifikasi token unik per tiket secara aman serta mencegah scan ulang melalui transaksi atomik.
5. **AdMob**: belum dipasang. ID uji resmi baru boleh diaktifkan setelah dependency & penempatan disepakati dan build dapat diuji.
6. **Notifikasi**: belum terhubung ke tabel Supabase.
7. **Data gambar**: demo menggunakan aset lokal tiga acara. Upload poster EO melalui Supabase Storage belum tersedia pada semua layar.
8. **Konsistensi desain**: desain sumber 43 gambar mencakup revisi dan state; visual walkthrough telah disusun menggunakan revisi terbaru yang diketahui. Belum dapat diberikan nilai kesesuaian 9,5/10 tanpa perbandingan screenshot Android nyata setiap halaman.

## Cara menunjukkan kemampuan ke client dengan jujur

Sampaikan: “Ini pratinjau interaktif 24 halaman dan 3 pop-up ATIK dengan data simulasi. Proyek Kotlin asli disertakan untuk kelanjutan integrasi. Tidak ada transaksi nyata dan fungsi server belum semuanya terhubung.”
