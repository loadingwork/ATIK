# Urutan Demo ATIK untuk Client (±5–8 menit)

**Pembukaan:** ATIK adalah platform ticketing dengan dua area: pembeli dan penyelenggara (EO). Versi ini demonstrasi alur interaksi, bukan sistem live.

1. **Beranda pembeli:** tunjukkan banner Senja di Kota Lama, kategori, rekomendasi, acara terdekat.
2. **Jelajah:** cari acara, buka Filter dan pilih kategori/kota/harga. Tunjukkan bahwa tombol Reset dan Terapkan terpisah.
3. **Pemesanan:** Detail Acara → Pilih Tiket → data pemesan → konfirmasi rincian biaya → pilihan metode pembayaran. Contoh dua tiket Reguler: Rp150.000 + biaya layanan Rp10.500 = **Rp160.500**.
4. **Pembayaran simulasi:** tunjukkan ilustrasi QR tidak dapat dipakai untuk bayar; klik *Simulasikan pembayaran berhasil*, bukan membayar sungguhan.
5. **E-tiket:** tiket akan terlihat pada Tiket Saya, memiliki tampilan QR demonstrasi dan opsi cetak sebagai PDF di browser/Android Print.
6. **EO:** klik *Alihkan ke EO* → Dashboard → Acara Saya → editor lima langkah → pesanan & peserta → Check-in → laporan → petugas.
7. **Promosi:** paket bulanan Rp300.000 / tahunan Rp3.500.000 → pengaturan kampanye. Tegaskan pembelian paket hanya simulasi.
8. **Penutup:** tunjukkan file Kotlin, resource Android, dan rencana integrasi lanjutan dengan Supabase/Midtrans setelah backend siap.

**Jangan tunjukkan sebagai fitur produksi:** QR tiket, QR pembayaran, statistik transaksi, status verifikasi EO, undangan, AdMob, reset password, atau pembayaran nyata.
