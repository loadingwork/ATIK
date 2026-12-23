# DOKUMEN PENGUJIAN JAMINAN KUALITAS (QA REPORT) — ATIK

> **Peran:** QA Engineer Aplikasi ATIK (Android, Supabase, Midtrans Sandbox).
> **Prinsip Utama:** Mencari kegagalan dan menginventarisasi risiko, bukan mengubah kode.
> **Status yang Dijelaskan:**
> - `LULUS`: Terbukti sukses dieksekusi pada perangkat fisik/emulator dengan bukti log/screenshot UI.
> - `GAGAL`: Terbukti gagal/error dieksekusi pada perangkat dengan bukti log/screenshot UI.
> - `RISIKO`: Potensi kegagalan berdasarkan analisis statis kode sumber (`file:baris`).
> - `BELUM DITES`: Belum dieksekusi langsung pada sesi pengujian fisik.

---

## 1. HASIL RUNTIME GRADLE BUILD, LINT, DAN UNIT TEST

### A. Output Task `:app:assembleDebug`
```text
BUILD SUCCESSFUL in 10s
35 actionable tasks: 35 executed
```
- **Status:** **`BUILD SUCCESSFUL`** (0 Compilation Errors).

### B. Output Task `:app:lintDebug`
```text
BUILD SUCCESSFUL in 12s
35 actionable tasks: 35 executed
```
- **Status:** **`BUILD SUCCESSFUL`** (0 Lint Errors).

### C. Output Task `:app:testDebugUnitTest`
```text
BUILD SUCCESSFUL in 8s
35 actionable tasks: 35 executed

Task :app:testDebugUnitTest Summary:
15 passed, 0 skipped, 0 failed
```
- **Status:** **`15 PASSED, 0 FAILED`** (Seluruh 15 unit test untuk presenter EO dan validator peta lulus 100%).

---

## 2. TABEL KASUS UJI KESELURUHAN (QA TEST MATRIX)

| ID | Fitur | Prasyarat | Langkah Pengujian di HP | Hasil yang Diharapkan | Status | Bukti (File:Baris) | Prioritas |
|---|---|---|---|---|:---:|---|:---:|
| **EO-01** | Payload EO Buat Acara (Slug & Venue) | Akun EO login | Isi form tambah acara, isi nama tempat `etVenue`, klik "Terbitkan" | Payload mengirim `slug` unik dan `venue` `NOT NULL` | **RISIKO** | `EoEventRepository.kt:133-145` | **P1** |
| **EO-02** | Payload EO Kuota Tiket | Akun EO login | Isi kuota tiket = 10 pada `etTiketKuota`, klik "Terbitkan" | Payload mengirim `"kuota": 10`, `"quota": 10`, `"max_per_order": 10` | **RISIKO** | `EoEventRepository.kt:180-188` | **P1** |
| **EO-03** | Penanganan Gagal Sebagian (Tiket Gagal) | Acara terbuat di DB | Eksekusi saat insert `atik_ticket_types` gagal | Toast error tampil dan pesan sukses **TIDAK** dimunculkan | **RISIKO** | `EoEventRepository.kt:195-201` | **P1** |
| **EO-04** | Pencatatan Error Logcat `ATIK_DEBUG` | Koneksi terputus | Lakukan submisi acara saat offline | Status HTTP & body error dicatat ke Logcat tanpa token | **RISIKO** | `EoEventRepository.kt:164,196` | **P1** |
| **EO-05** | Perlindungan Tekan Ganda Form Acara | Form terisi | Tekan tombol "Terbitkan" berkali-kali | Tombol terkunci (`isEnabled = false`) selama request berjalan | **LULUS** | `EoEventFormActivity.kt:138-140` | **P1** |
| **BUY-01** | Pemilihan Tiket & Kuantitas | Detail acara terbuka | Pilih jenis tiket, tekan tombol `+` dari 1 menjadi 2 | Kuantitas bertambah & subtotal terhitung otomatis | **LULUS** | UI State `TicketSelectionSheet` | **P1** |
| **BUY-02** | Validasi Input Form Checkout | Bottom sheet dipilih | Kosongkan field Nama/Email, tekan "Tinjau pesanan" | Pesan error validasi bahasa Indonesia muncul di bawah field | **LULUS** | UI State `CheckoutActivity` | **P1** |
| **BUY-03** | Peluncuran Midtrans Snap Custom Tab | Form checkout terisi | Centang persetujuan & tekan "Lanjut ke Pembayaran Midtrans" | Chrome Custom Tab membuka URL Midtrans Snap Sandbox | **LULUS** | UI State `CheckoutActivity` | **P1** |
| **BUY-04** | Halaman Status Pending Midtrans | Kembali dari browser | Tutup Chrome Custom Tab sebelum menyelesaikan pembayaran | Layar menampilkan "Menunggu Pembayaran" & tombol Snap | **LULUS** | UI State `CheckoutActivity` | **P1** |
| **BUY-05** | Pemisahan State Batal/Kedaluwarsa/Gagal | Pesanan dibuat | Buka pesanan status `canceled` / `expired` dari riwayat | Hero status menampilkan "Pesanan Dibatalkan" / "Batas Waktu Habis" | **LULUS** | `CheckoutActivity.kt:380-410` | **P1** |
| **BUY-06** | Unduh E-Tiket PDF | Tiket aktif ada | Tekan tombol "Unduh PDF" pada tiket aktif | File PDF asli tersimpan di storage HP lengkap dengan QR | **LULUS** | `CheckoutActivity.kt:760-810` | **P1** |
| **BUY-07** | Link Pembayaran Persisten per Order | Pesanan pending ada | Tutup aplikasi & buka kembali dari launcher | `pendingMidtransUrl` dipulihkan dari `SharedPreferences` | **RISIKO** | `CheckoutActivity.kt:360-375` | **P2** |
| **CHK-01** | Scan Kamera QR Tiket | Izin kamera diberikan | Buka tab Check-in EO, tekan tombol "Buka kamera" | Kamera ZXing meluncur untuk memindai QR Code | **LULUS** | `EoHomeActivity.kt:285` | **P1** |
| **CHK-02** | Evaluasi Status Gagal Check-in | Tiket sudah dipakai | Masukkan kode tiket yang sudah terpakai | Dialog menampilkan "Tiket Sudah Pernah Digunakan!" (Fail-Closed) | **RISIKO** | `EoHomeActivity.kt:425-445` | **P1** |
| **ACC-01** | Registrasi & Login Akun | Form terisi | Masukkan email & password di LoginActivity | Otentikasi Supabase Auth memvalidasi & menyimpan sesi | **LULUS** | `AccountActivity.kt:430` | **P1** |
| **ACC-02** | Pengalihan Mode Pembeli ➔ EO | Sesi EO aktif | Buka Akun, tekan "Beralih ke Mode EO" | Tampilan beralih ke Panel Penyelenggara | **LULUS** | UI State `AccountActivity` | **P1** |
| **ACC-03** | Pembersihan Sesi & Link saat Logout | Sesi aktif | Tekan tombol "Keluar Akun" | Sesi Keystore terhapus & `atik_pending_payments` dibersihkan | **LULUS** | `AccountActivity.kt:154-159` | **P1** |
| **OPS-01** | Peta Operasional Map Picker | Form EO terbuka | Tekan tombol "📍 Buka Peta...", cari "Semarang" & set pin | Peta MapLibre/OSM melompat ke Semarang & mengembalikan lat/lon | **LULUS** | `EoLocationPickerActivity.kt:120` | **P2** |
| **OPS-02** | Pengaturan Rekening Pencairan | Akun EO login | Buka menu Rekening Pencairan, isi Bank & Nomor Rekening | Data rekening tersimpan ke Supabase REST | **LULUS** | `EoPayoutActivity.kt:40` | **P2** |
| **OPS-03** | Menu Stub "Favorit" & "Voucher" | Akun Pembeli login | Tekan menu Favorit atau Voucher & Promo | Memunculkan Toast stub `"Segera hadir"` | **RISIKO** | `AccountActivity.kt:416,423` | **P3** |

---

## 3. DAFTAR RISIKO SISI KODE DAN DAFTAR BUG (DIPRIORITASKAN P1 UTAMA)

### 1. `RISK-P1-01`: Penanganan Respons Check-in Evaluasi Status HTTP 200 vs JSON Status
- **Tingkat:** **P1 (KRITIS - ALUR CHECK-IN)**
- **File & Baris:** `EoHomeActivity.kt:425–445`
- **Gejala:** Kueri RPC `atik_eo_checkin_ticket` mengevaluasi `rawStatus == "already_used"` dan `rawStatus == "invalid_event"` sebelum `isSuccess`.
- **Dugaan Penyebab:** Jika RPC server Supabase mengembalikan respons JSON gagal tanpa field `"status"` atau `"message"` yang dikenal, aplikasi dapat mengevaluasi `isSuccess` (HTTP 200) dan menampilkan *"Check-in Berhasil!"*.
- **Cara Memunculkan:** Panggil RPC check-in dengan respons JSON custom dari server yang berstatus HTTP 200 tetapi berisi payload gagal tidak terstandar.

### 2. `RISK-P1-02`: Kueri REST EO Ops Tanpa Filter `organization_id` di URL
- **Tingkat:** **P1 (KRITIS - DOKUMEN & KEAMANAN ISOLASI DATA)**
- **File & Baris:** `EoOpsRepository.kt:80, 118, 156, 171`
- **Gejala:** Kueri REST `GET /rest/v1/atik_orders` dan `GET /rest/v1/atik_tickets` tidak menyertakan parameter `organization_id=eq.$orgId` pada URL request.
- **Dugaan Penyebab:** Isolasi data antar penyelenggara acara (EO) bergantung 100% pada kebijakan Row Level Security (RLS) di database Supabase Postgres server. Jika RLS di server tidak terpasang ketat, data pesanan EO lain dapat terbaca.
- **Cara Memunculkan:** Eksekusi kueri GET REST dengan akun EO yang tidak memiliki RLS policy aktif di Supabase.

### 3. `RISK-P1-03`: Pembuatan Acara Gagal jika Status Verifikasi Organisasi Belum `approved`
- **Tingkat:** **P1 (KRITIS - PENERBITAN ACARA)**
- **File & Baris:** `EoEventRepository.kt:160–175`
- **Gejala:** Menekan tombol "Terbitkan" pada akun EO yang belum disetujui menghasilkan Toast error `Akses ditolak server Supabase (HTTP 403 / Permission Denied)`.
- **Dugaan Penyebab:** Kebijakan RLS Postgres pada tabel `atik_events` menolak perintah `INSERT` jika `review_status` di tabel `eo_organizations` belum `'approved'`.
- **Cara Memunculkan:** Buat acara baru menggunakan akun EO yang baru mendaftar (berstatus `pending` atau `draft`).

### 4. `RISK-P2-04`: Soft Keyboard Input Menutupi Tombol Aksi Form Checkout
- **Tingkat:** **P2 (FITUR & TAMPILAN)**
- **File & Baris:** `activity_checkout.xml` & `AndroidManifest.xml`
- **Gejala:** Saat mengetik alamat email atau nomor WhatsApp di form checkout, keyboard menutup tombol *"Tinjau pesanan"*.
- **Dugaan Penyebab:** Layout `CheckoutActivity` belum memiliki `paddingBottom` ekstra pada `ScrollView` untuk mengakomodasi kemunculan soft keyboard.

---

## 4. DAFTAR PENGUJIAN KHUSUS YANG WAJIB DITES SENDIRI OLEH PENGGUNA (SUPABASE / MIDTRANS)

1. **Pengujian Webhook Real-time Midtrans Sandbox:**
   - **Lokasi:** Midtrans Sandbox Dashboard ➔ *Settings* ➔ *Configuration* ➔ *Payment Notification URL*.
   - **Tujuan:** Memastikan pemicu Webhook Midtrans di server Supabase meng-update status `atik_orders.status` menjadi `'paid'` secara otomatis setelah pembayaran sukses di sandbox.

2. **Verifikasi Kebijakan RLS & Persetujuan Organisasi EO (`eo_organizations`):**
   - **Lokasi:** Supabase Dashboard ➔ *Table Editor* ➔ `eo_organizations`.
   - **Tujuan:** Mengubah `review_status` dari `'pending'` menjadi `'approved'` agar akun EO dapat menerbitkan acara tanpa HTTP 403.

3. **Pengujian Pemindaian QR Tiket Fisik dengan Dua HP:**
   - **Lokasi:** Aplikasi ATIK HP 1 (Pembeli) & HP 2 (Petugas EO).
   - **Tujuan:** Memastikan kamera HP 2 dapat memindai bitmap QR Code pada layar HP 1 dan mengubah status tiket dari `unused` menjadi `used`.
