package com.antoniusindra.sipatokkong.data.repository

import com.antoniusindra.sipatokkong.data.model.Presensi
import com.antoniusindra.sipatokkong.data.model.PresensiInsert
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.hours

/** Volunteer attendance ("presensi") — one row per home visit, with a proof photo and optional GPS. */
class PresensiRepository(private val client: SupabaseClient) {

    suspend fun uploadFoto(anakId: String, bytes: ByteArray): String =
        client.uploadChildMedia("presensi", anakId, bytes, "jpg")

    /**
     * Logs one visit.
     *
     * Includes a deployment-gap safety net: if migration `0019_presensi_location.sql` has not yet
     * been applied to the remote database and PostgREST rejects `latitude`/`longitude` as unknown
     * columns (`PGRST204` / `42703`), the insert retries without coordinates so attendance logging
     * stays uninterrupted.
     */
    suspend fun create(insert: PresensiInsert) {
        try {
            client.postgrest.from("presensi").insert(insert)
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            val missingLocationCol = (insert.latitude != null || insert.longitude != null) &&
                (msg.contains("latitude") || msg.contains("longitude")) &&
                (msg.contains("pgrst204") || msg.contains("42703") || msg.contains("schema cache") || msg.contains("does not exist"))
            if (missingLocationCol) {
                client.postgrest.from("presensi").insert(insert.copy(latitude = null, longitude = null))
            } else {
                throw e
            }
        }
    }

    /** The signed-in volunteer's own visits, newest first. */
    suspend fun listForCurrentVolunteer(): List<Presensi> =
        client.postgrest.from("presensi")
            .select { order("tanggal", Order.DESCENDING) }
            .decodeList()

    /** Every visit in a date range, both ends inclusive — for the admin recap. */
    suspend fun listBetween(from: LocalDate, to: LocalDate): List<Presensi> =
        client.postgrest.from("presensi")
            .select {
                filter {
                    gte("tanggal", from.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    lte("tanggal", to.format(DateTimeFormatter.ISO_LOCAL_DATE))
                }
                order("tanggal", Order.DESCENDING)
            }
            .decodeList()

    /** Every visit logged by [relawanId] in `[from, to]`, newest first — for the admin proof view. */
    suspend fun listForRelawan(relawanId: String, from: LocalDate, to: LocalDate): List<Presensi> =
        client.postgrest.from("presensi")
            .select {
                filter {
                    eq("relawan_id", relawanId)
                    gte("tanggal", from.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    lte("tanggal", to.format(DateTimeFormatter.ISO_LOCAL_DATE))
                }
                order("tanggal", Order.DESCENDING)
            }
            .decodeList()

    /** Every visit logged for [anakId] in `[from, to]`, newest first — for the admin child proof view. */
    suspend fun listForAnak(anakId: String, from: LocalDate, to: LocalDate): List<Presensi> =
        client.postgrest.from("presensi")
            .select {
                filter {
                    eq("anak_id", anakId)
                    gte("tanggal", from.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    lte("tanggal", to.format(DateTimeFormatter.ISO_LOCAL_DATE))
                }
                order("tanggal", Order.DESCENDING)
            }
            .decodeList()

    /** Temporary signed URL for a private proof photo (for display). */
    suspend fun signedFotoUrl(path: String): String =
        client.storage.from("presensi").createSignedUrl(path, 1.hours)
}
