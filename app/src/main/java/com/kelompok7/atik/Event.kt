package com.kelompok7.atik

data class Event(
    val id: Int,
    val judul: String,
    val kategori: String,
    val tanggal: String,
    val lokasi: String,
    val harga: Int,
    val gambar: Int,
    val deskripsi: String,
    val posterUrl: String = ""
) {
    fun hargaRupiah(): String = "Rp" + String.format("%,d", harga).replace(',', '.')
}