package com.sipat.sipat.model

import com.google.firebase.Timestamp

data class ProduksiEntry(
    val id: String = "",
    val tanggal: String = "",
    val waktu: String = "",
    val telur_normal: Double = 0.0,
    val telur_rusak: Double = 0.0,
    val total_telur: Double = 0.0,
    val catatan: String = "",
    val petugas: String = "",
    val petugas_id: String = "",
    val timestamp: Timestamp? = null
)

data class PakanEntry(
    val id: String = "",
    val jenis_pakan: String = "",
    val jumlah: Long = 0,
    val tipe: String = "",
    val harga_total: Long = 0,
    val terbayar: Long = 0,
    val status_pembayaran: String = "",
    val tanggal: String = "",
    val waktu: String = "",
    val petugas_id: String = "",
    val timestamp: Timestamp? = null
)

data class PopulasiEntry(
    val id: String = "",
    val tipe: String = "",
    val jumlah: Long = 0,
    val catatan: String = "",
    val tanggal: String = "",
    val waktu: String = "",
    val petugas_id: String = "",
    val timestamp: Timestamp? = null
)

data class UserActivity(
    val judul: String = "",
    val deskripsi: String = "",
    val tipe: String = "",
    val petugas_id: String = "",
    val petugas_nama: String = "",
    val timestamp: Timestamp? = null
)
