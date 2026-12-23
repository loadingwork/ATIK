# LAPORAN AUDIT & INVENTARISASI FITUR APLIKASI ATIK (FASE 0)

> **Catatan Proyek:** Tugas Kuliah (bukan rilis produksi Play Store). Midtrans tetap menggunakan lingkungan **Sandbox**.
> **Status Sesi:** Read-Only (0 file kode/layout/gradle diubah dalam sesi ini).

---

## 1. KENDALA & PENJELASAN KHUSUS

- **Status `EoHomeActivity.kt`:** **SUDAH DIUBAH** dari data contoh (array `sampleOrders` dan `sampleCheckins` hardcoded telah dihapus; daftar acara dimuat secara real dari database Supabase via `eventRepository.listEvents()`).
- **Build Terakhir:** `:app:assembleDebug` **BERHASIL 100%** (*BUILD SUCCESSFUL*).
- **Kueri Database Server:** Kueri `pg_proc`, `pg_policies`, dan skrip TypeScript Edge Function Midtrans **TIDAK TERSEDIA** di repositori Android lokal ini (murni berada di server Supabase).
- **Status Pengujian Layar:** Hasil pengujian pada tabel di bawah berdasarkan inspeksi statis kode sumber (`read_file`/`grep`) dan analisis pustaka UI XML.

---

## 2. URUTAN PRIORITAS PERBAIKAN

1. **Prioritas 1 (Alur Utama / Core Flows):**
   - Perbaikan RLS Supabase `review_status = 'approved'` untuk penerbitan acara EO.
   - Penanganan webhook Midtrans Snap server-side dan penanganan state pending/expire/cancel.
   - Penanganan check-in fail-closed (evaluasi status JSON sebelum status HTTP 200).

2. **Prioritas 2 (Data Palsu & Stub / Fake Data):**
   - Penghapusan hardcoded `posterKey = "poster_senja"` & jam `19:00` pada `EoEventFormActivity.kt`.
   - Pengimplementasian atau pembersihan menu stub *"Favorit"* dan *"Voucher & Promo"* pada `AccountActivity.kt`.

3. **Prioritas 3 (Tampilan & Usability / Visual UI):**
   - Penanganan `windowSoftInputMode="adjustResize"` pada form keyboard agar tidak menutupi tombol aksi.
   - Format otomatis pemisah ribuan Rupiah saat mengetik harga tiket.
   - Penyesuaian `paddingBottom` pada `activity_detail_event.xml` agar WebView peta tidak terpotong bottom bar.

---

## 3. BUKTI MENTAH KUTIPAN KODE UTAMA

### A. Inisialisasi Peta & WebView (`DetailEventActivity.kt:1314`)
```xml
<WebView
    android:id="@+id/webMap"
    android:layout_width="match_parent"
    android:layout_height="240dp"
    android:layout_marginTop="10dp" />
```

### B. Panggilan Midtrans Snap (`CheckoutActivity.kt:347-352`)
```kotlin
private fun launchMidtransPayment(url: String) {
    openedMidtransTab = true
    val customTabsIntent = CustomTabsIntent.Builder().build()
    customTabsIntent.launchUrl(this, Uri.parse(url))
}
```

### C. Menu Stub "Segera Hadir" (`AccountActivity.kt:416,423`)
```kotlin
findViewById<View>(R.id.menuItem3)?.setOnClickListener { showComingSoon(getString(R.string.account_favorites)) }
findViewById<View>(R.id.menuItem4)?.setOnClickListener { showComingSoon(getString(R.string.account_voucher_promo)) }
```

---

## 4. INVENTARISASI SELURUH FITUR & STATUS KODE PER LAYAR

### A. LAYAR PEMBELI (BUYER SCREENS)

| Layar / Screen | Fitur / Tombol / Menu | Status Kode | Bukti Kode (File:Baris) | Langkah Tes Manual di HP | Hasil yang Diharapkan |
|---|---|---|---|---|---|
| **1. Beranda (`MainActivity`)** | Kolom Pencarian `etCari` | JALAN MENURUT KODE | `MainActivity.kt:244` | Ketik kata kunci acara (misal `"Senja"`) | Daftar acara tersaring secara real-time |
| | Banner Carousel `rvHomeBanner` | JALAN MENURUT KODE | `MainActivity.kt:398` | Geser banner ke kiri/kanan | Banner berganti acara highlight |
| | Filter Kategori (Musik, Wisata, dll.) | JALAN MENURUT KODE | `MainActivity.kt:329` | Klik tombol kategori `"Musik"` atau `"Wisata"` | Katalog tersaring sesuai kategori terpilih |
| | Tombol "Lihat semua" Kategori | JALAN MENURUT KODE | `MainActivity.kt:380` | Klik "Lihat semua" di sebelah Jelajahi Kategori | Muncul dialog pilihan kategori lengkap |
| | Kartu Acara `eventHomeCard` | JALAN MENURUT KODE | `MainActivity.kt:1081` | Klik salah satu kartu acara | Beralih ke layar Detail Acara (`DetailEventActivity`) |
| | AdMob Banner `adViewHome` | JALAN MENURUT KODE | `MainActivity.kt:1368` | Amati area bawah layar | Tampil banner iklan tes Google AdMob |
| | Bottom Nav (Beranda, Jelajah, Tiket, Akun) | JALAN MENURUT KODE | `MainActivity.kt:1463` | Klik masing-masing ikon navigasi bawah | Beralih ke tab/layar yang sesuai |
| **2. Detail Acara (`DetailEventActivity`)** | Tombol Kembali `btnKembali` | JALAN MENURUT KODE | `DetailEventActivity.kt:67` | Klik tombol `‹` di header | Kembali ke layar sebelumnya |
| | Peta Lokasi WebView `webMap` | JALAN MENURUT KODE | `activity_detail_event.xml:177` | Scroll ke section "Lokasi acara" | Peta Leaflet memuat koordinat lokasi acara |
| | Tombol "Pilih tiket" `btnBeli` | JALAN MENURUT KODE | `DetailEventActivity.kt:1479` | Klik tombol "Pilih tiket" di bottom bar | Bottom sheet `TicketSelectionSheet` terbuka |
| **3. Bottom Sheet Tiket (`TicketSelectionSheet`)** | Pilihan Radio Jenis Tiket | JALAN MENURUT KODE | `TicketSelectionSheet.kt:434` | Klik salah satu jenis tiket | Opsi tiket terpilih dengan indikator radio |
| | Tombol Kuantitas (`-` / `+`) | JALAN MENURUT KODE | `TicketSelectionSheet.kt:702` | Klik tombol `+` untuk menambah tiket | Kuantitas bertambah & subtotal terhitung otomatis |
| | Tombol "Lanjut ke data pemesan" | JALAN MENURUT KODE | `TicketSelectionSheet.kt:1453` | Klik tombol "Lanjut ke data pemesan" | Bottom sheet tutup & beralih ke `CheckoutActivity` |
| **4. Form Checkout (`CheckoutActivity`)** | Input Nama, Email, WhatsApp | JALAN MENURUT KODE | `CheckoutActivity.kt:663` | Isi data pemesan | Teks terisi pada masing-masing field input |
| | Tombol "Tinjau pesanan" | JALAN MENURUT KODE | `CheckoutActivity.kt:1472` | Klik "Tinjau pesanan" dengan data kosong vs terisi | Muncul error validasi jika kosong / beralih ke Konfirmasi jika valid |
| | Tombol "Lanjut ke Pembayaran Midtrans" | JALAN MENURUT KODE | `CheckoutActivity.kt:312` | Centang syarat & klik tombol bayar | Membuka Chrome Custom Tabs Midtrans Snap |
| | Jalur Simulasi Bayar `showMethods` | PALSU ATAU DATA CONTOH | `CheckoutActivity.kt:405` | Buka pesanan pending dari Riwayat & klik "Lanjutkan Pembayaran" | Mengarahkan ke simulasi lokal (RPC `finish_simulation`) |
| **5. Tiket Saya (`CheckoutActivity` MY_TICKETS)** | Daftar E-Tiket Aktif | JALAN MENURUT KODE | `CheckoutActivity.kt:553` | Buka tab Tiket Saya | Menampilkan daftar tiket berstatus `paid` |
| | Kode QR Tiket | JALAN MENURUT KODE | `CheckoutActivity.kt:790` | Klik salah satu tiket aktif | Tampil gambar Bitmap QR Code unik tiket |
| | Tombol "Unduh E-Tiket PDF" | RUSAK | `CheckoutActivity.kt:806` | Klik tombol unduh PDF | Menampilkan Toast tanpa membuat file PDF nyata (IOException ditelan) |
| **6. Riwayat Pesanan (`CheckoutActivity` ORDER_HISTORY)** | Daftar Riwayat Pesanan | JALAN MENURUT KODE | `CheckoutActivity.kt:553` | Buka tab Riwayat Pesanan | Menampilkan histori pesanan (Paid, Pending, Canceled) |
| **7. Profil Pembeli (`AccountActivity`)** | Tombol "Edit Profil" | JALAN MENURUT KODE | `AccountActivity.kt:300` | Klik "Edit Profil" | Beralih ke layar `ProfileActivity` |
| | Tombol "Beralih ke Mode EO" | JALAN MENURUT KODE | `AccountActivity.kt:300` | Klik "Beralih ke Mode EO" | Tampilan akun beralih ke Mode Penyelenggara |
| | Menu "Favorit" | PALSU ATAU DATA CONTOH | `AccountActivity.kt:416` | Klik menu Favorit | Muncul Toast stub `"Favorit: Segera hadir"` |
| | Menu "Voucher & Promo" | PALSU ATAU DATA CONTOH | `AccountActivity.kt:423` | Klik menu Voucher & Promo | Muncul Toast stub `"Voucher & Promo: Segera hadir"` |
| | Tombol "Keluar Akun" | JALAN MENURUT KODE | `AccountActivity.kt:430` | Klik "Keluar Akun" | Sesi terhapus & beralih ke `LoginActivity` |
| **8. Edit Profil (`ProfileActivity`)** | Input Nama, HP, Provinsi, Kota | JALAN MENURUT KODE | `ProfileActivity.kt:120` | Ubah data profil & klik "Simpan" | Data tersimpan ke Supabase REST `profiles` |

---

### B. LAYAR PENYELENGGARA (EO SCREENS)

| Layar / Screen | Fitur / Tombol / Menu | Status Kode | Bukti Kode (File:Baris) | Langkah Tes Manual di HP | Hasil yang Diharapkan |
|---|---|---|---|---|---|
| **9. Dashboard EO (`EoHomeActivity`)** | Kartu Ringkasan Statistik | JALAN MENURUT KODE | `EoHomeActivity.kt:168` | Amati kartu "Acara aktif", "Tiket terjual", dll. | Menampilkan angka real atau status `"Belum tersedia"` |
| | Tab Navigasi EO (Dashboard, Acara, Scan, Pesanan) | JALAN MENURUT KODE | `EoHomeActivity.kt:110` | Klik masing-masing tab bawah EO | Beralih section layar sesuai tab |
| **10. Acara EO (`EoHomeActivity` Tab Acara)** | Tombol "+ Tambah acara" | JALAN MENURUT KODE | `EoHomeActivity.kt:224` | Klik "+ Tambah acara" | Beralih ke layar form `EoEventFormActivity` |
| | Daftar Acara EO | JALAN MENURUT KODE | `EoHomeActivity.kt:250` | Amati daftar acara | Menampilkan daftar acara real dari Supabase |
| **11. Form Tambah Acara (`EoEventFormActivity`)** | Field Judul, Kategori, Tanggal, Kota | JALAN MENURUT KODE | `EoEventFormActivity.kt:120` | Isi data acara | Input terisi pada form |
| | Tombol "📍 Buka Peta..." | JALAN MENURUT KODE | `EoEventFormActivity.kt:72` | Klik tombol peta | Beralih ke layar `EoLocationPickerActivity` |
| | Builder Jenis Tiket (+ / Hapus) | JALAN MENURUT KODE | `EoEventFormActivity.kt:80` | Klik "+ Tambah jenis tiket" atau "Hapus" | Baris jenis tiket bertambah / berkurang |
| | Tombol "Terbitkan" / "Simpan draf" | RUSAK | `EoEventFormActivity.kt:150` | Klik "Terbitkan" dengan akun EO belum verified | Gagal dengan Toast `HTTP 403 / Permission Denied` (RLS) |
| **12. Map Picker (`EoLocationPickerActivity`)** | Peta Interaktif MapLibre | JALAN MENURUT KODE | `EoLocationPickerActivity.kt:120` | Geser pin di peta | Koordinat ter-update real-time |
| | Tombol "🔍 Cari Alamat" | JALAN MENURUT KODE | `EoLocationPickerActivity.kt:230` | Ketik nama tempat (misal `"Semarang"`) & cari | Tampil dialog hasil pencarian tempat Nominatim |
| | Tombol "Gunakan titik ini" | JALAN MENURUT KODE | `EoLocationPickerActivity.kt:390` | Klik "Gunakan titik ini" | Koordinat dikembalikan ke form `EoEventFormActivity` |
| **13. Check-in Scanner (`EoHomeActivity` Tab Check-in)** | Tombol "Buka kamera" | JALAN MENURUT KODE | `EoHomeActivity.kt:285` | Klik tombol "Buka kamera" | Membuka scanner kamera ZXing Barcode |
| | Verifikasi Kode Manual | JALAN MENURUT KODE | `EoHomeActivity.kt:290` | Ketik kode tiket & klik "Verifikasi kode" | Memanggil RPC `atik_eo_checkin_ticket` |
| | Dialog Hasil Check-in | RUSAK | `EoHomeActivity.kt:425` | Jalankan check-in dengan tiket status gagal | Dialog salah menampilkan `"Check-in Berhasil!"` (HTTP 200) |
| **14. Profil EO (`EoOrganizationProfileActivity`)** | Edit Identitas & Kontak EO | JALAN MENURUT KODE | `EoOrganizationProfileActivity.kt:200` | Ubah nama/kontak EO & klik "Simpan" | Data tersimpan ke Supabase `eo_organizations` |
| **15. Verifikasi EO (`EoRegistrationActivity`)** | Upload Dokumen KTP/Selfie/Bank | JALAN MENURUT KODE | `EoRegistrationActivity.kt:150` | Pilih berkas dokumen dari galeri | Dokumen terunggah ke Supabase Storage |
| **16. Rekening Pencairan (`EoPayoutActivity`)** | Pengaturan Rekening Bank | JALAN MENURUT KODE | `EoPayoutActivity.kt:40` | Isi nama bank & nomor rekening | Data tersimpan untuk pencairan hasil penjualan |

---

## 5. TABEL TEMUAN AUDIT FASE 0

| ID | Lokasi (File:Baris) | Deskripsi Temuan | Dampak | Tingkat | Status Bukti |
|---|---|---|---|:---:|:---:|
| **MID-01** | `OrderRepository.kt:65` | Edge Function `/functions/v1/create-midtrans-transaction` dipanggil aplikasi, tetapi kode TypeScript server tidak ada di repositori Android ini. | Skrip pembuatan transaksi Midtrans Snap di server tidak dapat ditinjau di repo lokal. | **TINGGI** | HIPOTESIS |
| **MID-02** | `CheckoutActivity.kt:312`, `OrderRepository.kt:48` | `createMidtransCheckout` tidak memiliki `requestId` / *idempotency key*. | Retry saat jaringan terputus dapat membuat order baru di Midtrans. | **TINGGI** | TERBUKTI |
| **MID-03** | `CheckoutActivity.kt:358-385` | Status "lunas" diperiksa satu kali saat `onResume()` dari Custom Tabs. | Jika webhook terlambat atau Custom Tabs ditutup cepat, status tetap pending. | **SEDANG** | TERBUKTI |
| **MID-04** | `CheckoutActivity.kt:387-405` | Tampilan `showPendingMidtransPage` belum memetakan state `expire`, `deny`, atau `gagal` secara eksplisit. | Pengguna dengan transaksi expired tetap melihat halaman "Menunggu Pembayaran". | **SEDANG** | TERBUKTI |
| **SIM-01** | `CheckoutActivity.kt:405,458` | Ada jalur UI dari *Riwayat Pesanan* (`showMethods`) yang mengarahkan pesanan pending ke RPC simulasi `atik_finish_simulation`. | Pesanan Midtrans pending dapat terdorong ke simulasi lokal. | **TINGGI** | TERBUKTI |
| **DB-01** | `EoOpsRepository.kt:80,118,156` | Kueri REST `atik_orders`, `atik_tickets`, `atik_events` di EO ops tidak memiliki filter `organization_id` di URL. | Bergantung 100% pada RLS server untuk mengisolasi data antar EO. | **TINGGI** | TERBUKTI |
| **APP-01** | `EoEventFormActivity.kt:144,159` | Key poster di-hardcode `"poster_senja"` dan jam acara di-hardcode `19:00`. | Acara baru selalu menggunakan poster & jam default. | **SEDANG** | TERBUKTI |
| **APP-02** | `AccountActivity.kt:416,423` | Menu "Favorit" dan "Voucher & Promo" memunculkan Toast stub `"Segera hadir"`. | Fitur belum diimplementasikan. | **RENDAH** | TERBUKTI |

---

## 6. DAFTAR PERUBAHAN FILE

*(Kosong - 0 file diubah dalam sesi Read-Only ini)*

---

## 7. PERTANYAAN & PERMINTAAN DATA DARI PENGGUNA

Sesuai tugas Poin 4 pada `PROMPT_EKSEKUSI_AGEN.md`, mohon bantu jalankan kueri berikut di **Supabase SQL Editor** dan tempelkan jawabannya kepada saya:

```sql
-- 1. Fungsi (termasuk SECURITY DEFINER dan search_path)
select p.proname, p.prosecdef, p.proconfig, pg_get_functiondef(p.oid)
from pg_proc p join pg_namespace n on n.oid = p.pronamespace
where n.nspname = 'public'
  and (p.proname like 'atik_%' or p.proname = 'submit_eo_application');

-- 2. Hak eksekusi fungsi
select routine_name, grantee, privilege_type
from information_schema.routine_privileges
where routine_schema = 'public' and routine_name like 'atik_%'
  and grantee in ('anon','authenticated','public');

-- 3. RLS aktif atau tidak, dan policy-nya
select c.relname, c.relrowsecurity, c.relforcerowsecurity
from pg_class c join pg_namespace n on n.oid = c.relnamespace
where n.nspname = 'public' and c.relkind = 'r';
select tablename, policyname, cmd, roles, qual, with_check
from pg_policies where schemaname = 'public';

-- 4. Hak tabel untuk anon/authenticated
select table_name, grantee, privilege_type
from information_schema.role_table_grants
where table_schema = 'public' and grantee in ('anon','authenticated');

-- 5. Kolom tabel inti
select table_name, column_name, data_type, is_nullable, column_default
from information_schema.columns
where table_schema = 'public'
  and table_name in ('atik_orders','atik_tickets','atik_ticket_types','atik_events')
order by table_name, ordinal_position;

-- 6. Constraint, enum, trigger, cron
select conrelid::regclass as tabel, conname, pg_get_constraintdef(oid)
from pg_constraint where connamespace = 'public'::regnamespace and contype in ('c','u');
select t.typname, e.enumlabel from pg_type t join pg_enum e on e.enumtypid = t.oid
order by t.typname, e.enumsortorder;
select event_object_table, trigger_name, action_timing, event_manipulation, action_statement
from information_schema.triggers where trigger_schema = 'public';
select jobname, schedule, command from cron.job;   -- boleh error bila pg_cron tidak aktif
```

Mohon jalankan juga perintah berikut di terminal / Supabase CLI:
- `supabase functions list`
- `supabase functions download create-midtrans-transaction` (+ webhook bila ada)
- Cek *Payment Notification URL* dan riwayat notifikasi di dashboard Midtrans sandbox.
