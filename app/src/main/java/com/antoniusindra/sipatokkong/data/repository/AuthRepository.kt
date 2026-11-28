package com.antoniusindra.sipatokkong.data.repository

import com.antoniusindra.sipatokkong.BuildConfig
import com.antoniusindra.sipatokkong.core.util.UserFacingException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class AuthRepository(private val client: SupabaseClient) {

    suspend fun signIn(email: String, password: String) {
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signUp(email: String, password: String): String {
        val result = client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        return result?.id ?: throw Exception("Gagal mendaftarkan user: ID tidak ditemukan")
    }

    /** Sends a Supabase password-recovery link to [email] targeting `sipatokkong://auth/reset`. */
    suspend fun sendPasswordResetEmail(email: String) {
        client.auth.resetPasswordForEmail(
            email = email.trim(),
            redirectUrl = PASSWORD_RESET_REDIRECT_URL,
        )
    }

    /** Updates the password of the currently signed-in (or recovery-authenticated) user. */
    suspend fun updateOwnPassword(newPassword: String) {
        client.auth.updateUser {
            password = newPassword
        }
    }

    /**
     * Resets another user's password via the `admin-reset-password` Edge Function.
     *
     * Requires the caller to hold an active admin session; authorization is verified server-side
     * against `public.profiles` before touching `auth.users`.
     */
    suspend fun adminResetPassword(targetUserId: String, newPassword: String) {
        val token = client.auth.currentAccessTokenOrNull()
            ?: throw UserFacingException("Sesi admin tidak ditemukan. Silakan masuk kembali.")

        val url = "${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/admin-reset-password"
        val payload = buildJsonObject {
            put("user_id", targetUserId)
            put("new_password", newPassword)
        }.toString()

        val http = HttpClient(OkHttp)
        try {
            val response = http.post(url) {
                header(HttpHeaders.Authorization, "Bearer $token")
                header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                setBody(payload)
            }
            if (!response.status.isSuccess()) {
                val body = response.bodyAsText()
                val serverError = runCatching {
                    Json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
                }.getOrNull()?.takeIf { it.isNotBlank() }

                val message = when {
                    serverError != null -> serverError
                    response.status.value == 401 ->
                        com.antoniusindra.sipatokkong.core.util.ErrorText.SESSION_EXPIRED
                    response.status.value == 404 ->
                        "Layanan reset password belum aktif di server (Edge Function belum di-deploy)."
                    else -> "Gagal mereset password akun."
                }
                throw UserFacingException(message)
            }
        } finally {
            http.close()
        }
    }

    suspend fun signOut() {
        client.auth.signOut()
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val PASSWORD_RESET_REDIRECT_URL = "sipatokkong://auth/reset"
    }
}
