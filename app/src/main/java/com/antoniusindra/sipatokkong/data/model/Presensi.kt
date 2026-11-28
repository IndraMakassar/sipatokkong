package com.antoniusindra.sipatokkong.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Insert payload for `public.presensi` — one home visit logged by a volunteer.
 */
@Serializable
data class PresensiInsert(
    @SerialName("anak_id") val anakId: String,
    @SerialName("relawan_id") val relawanId: String,
    /** ISO `yyyy-MM-dd`, matching the `date` column. */
    val tanggal: String,
    val catatan: String? = null,
    @SerialName("foto_path") val fotoPath: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

/**
 * Full `public.presensi` row.
 */
@Serializable
data class Presensi(
    val id: String,
    @SerialName("anak_id") val anakId: String,
    @SerialName("relawan_id") val relawanId: String,
    val tanggal: String,
    val catatan: String? = null,
    @SerialName("foto_path") val fotoPath: String? = null,
    @SerialName("foto_thumb_path") val fotoThumbPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    /** Null when the stored text is not a valid date, rather than throwing while a list renders. */
    val parsedDate: LocalDate? get() = runCatching { LocalDate.parse(tanggal) }.getOrNull()
}
