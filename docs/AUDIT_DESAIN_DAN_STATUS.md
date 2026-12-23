# ATIK — Audit rancangan 24 layar / 3 pop-up

Acuan: 43 gambar terkirim, termasuk revisi. Dua desain terakhir tidak disertakan; hasil implementasi **tidak** boleh mengisi perbedaannya dengan tebakan. File `daftar_referensi.csv` memetakan nomor kiriman ke gambar pratinjau yang tersedia.

**Definisi status**: `ADA` = komponen/kode dasarnya terdapat di proyek asli, **bukan** bukti bahwa tampilannya sudah sama atau fungsinya telah teruji. `BELUM` = layar/fitur tidak mempunyai implementasi setara yang terdeteksi. `TAHAP 1` = source-nya telah diperbaiki pada paket ini; masih perlu verifikasi pada HP.

| No | Layar | Status source | Temuan |
|---:|---|---|---|
| 01 | Masuk | ADA | Activity autentikasi, UI belum diaudit visual |
| 02 | Daftar | ADA | Registration form sudah ada |
| 03 | Verifikasi email | ADA | VerifyEmailActivity sudah ada; batas 8 digit perlu diuji |
| 04 | Akun & pengaturan | SEBAGIAN | ProfileActivity untuk pelengkapan profil; layar pengaturan lengkap belum ada |
| 05 | Beranda | TAHAP 1 | Header, wave, banner tanpa tulisan ganda, kategori diperbaiki; belum ada screenshot hasil build |
| 06 | Jelajah acara | BELUM | Menu Jelajah masih fokus pencarian di Beranda |
| 07 | Detail acara | ADA | DetailEventActivity sudah ada |
| 08 | Data pemesan | ADA | CheckoutActivity.showBuyerForm |
| 09 | Konfirmasi pesanan | ADA | CheckoutActivity.showPreview |
| 10 | Metode pembayaran | ADA | CheckoutActivity.showMethods; metode simulasi |
| 11 | Instruksi pembayaran | ADA | CheckoutActivity.showInstructions; simulasi |
| 12 | Pembayaran berhasil | SEBAGIAN | State/hasil masih simulasi, bukan Midtrans produksi |
| 13 | Tiket Saya | SEBAGIAN | CheckoutActivity.showOrders; tiga tab belum sama mockup |
| 14 | E-tiket | ADA | QR dan PDF dasar; belum diaudit pergantian banyak tiket |
| 15 | Dasbor EO | BELUM | Tidak ditemukan Activity/Fragment setara |
| 16 | Profil & verifikasi EO | SEBAGIAN | EoRegistrationActivity ada; didaftarkan ke Manifest, akses dari profil belum tersambung |
| 17 | Acara Saya | BELUM | Belum ada layar khusus |
| 18 | Editor acara | BELUM | Belum ada alur draf 5 tahap |
| 19 | Pesanan & peserta | BELUM | Belum ada layar laporan daftar pesanan EO |
| 20 | Check-in QR | BELUM | Belum ada scanner/validasi check-in |
| 21 | Laporan acara | BELUM | Belum ada layar/filter/ekspor |
| 22 | Petugas acara | BELUM | Belum ada pengelolaan akses petugas |
| 23 | Paket promosi | BELUM | Belum ada pembelian paket promosi simulasi |
| 24 | Kelola kampanye | BELUM | Belum ada editor kampanye |

**Pop-up**: Pilih tiket = ADA (`TicketSelectionSheet.kt`, perlu audit visual). Filter acara = BELUM. Batalkan pesanan = BELUM dilengkapi dialog sesuai mockup.

## Kontradiksi desain yang perlu dipegang
- Dashboard EO memiliki variasi grafik batang dan garis; referensi #41 menampilkan garis dengan titik harian.
- `Nilai tiket` di beberapa varian tidak sama (Rp9.600.000 vs Rp7.325.000). Nilai harus berasal dari agregasi transaksi, tidak di-hardcode.
- `Pesanan & peserta` versi akhir #42: “Menampilkan 3 pesanan”; jumlah pesanan tidak boleh disamakan dengan tiket terjual.
- `Acara Saya` versi terbaru #43: Design Lab sudah **Terbit**, 25/100 tiket terjual (bukan draf).
- Layar e-tiket dan bukti transaksi harus merefleksikan **simulasi** dengan jelas. QR pembayaran simulasi tidak boleh dapat disalahpahami sebagai permintaan transfer uang asli.
- Harga paket promosi menurut arahan: Rp300.000/bulan atau Rp3.500.000/tahun. Tidak membuat pembayaran nyata.

## Tidak dilakukan dalam Tahap 1
- Belum ada perubahan schema/SQL.
- Belum menambahkan AdMob (tidak boleh mengaku syarat tugas telah terpenuhi).
- Belum membangun APK karena lingkungan ini tidak memiliki Android SDK dan distribusi Gradle tidak tersedia offline.
- Tidak menandai hasil visual sebagai ACC sebelum screenshot aktual pada perangkat.
