package com.antoniusindra.sipatokkong

import com.antoniusindra.sipatokkong.core.media.MediaUploadLimits
import com.antoniusindra.sipatokkong.core.media.MediaUploadLimits.PickValidation
import com.antoniusindra.sipatokkong.core.media.stableMediaCacheKey
import com.antoniusindra.sipatokkong.core.util.ErrorText
import com.antoniusindra.sipatokkong.core.util.UserFacingException
import com.antoniusindra.sipatokkong.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUploadLimitsTest {

    @Test
    fun `supported images pass even when raw camera file exceeds 6 MB before compression`() {
        val rawTenMb = 10L * 1024 * 1024
        val result = MediaUploadLimits.validatePickedMedia("image/jpeg", rawTenMb)
        assertTrue(result is PickValidation.Valid)
        val valid = result as PickValidation.Valid
        assertEquals(MediaKind.IMAGE, valid.kind)
        assertEquals("jpg", valid.ext)
    }

    @Test
    fun `webp image maps to webp extension`() {
        val result = MediaUploadLimits.validatePickedMedia("image/webp", 150_000L)
        assertTrue(result is PickValidation.Valid)
        assertEquals("webp", (result as PickValidation.Valid).ext)
    }

    @Test
    fun `png and heic images map to supported image extensions`() {
        val png = MediaUploadLimits.validatePickedMedia("image/png", 500_000L)
        assertTrue(png is PickValidation.Valid)
        assertEquals("png", (png as PickValidation.Valid).ext)

        val heic = MediaUploadLimits.validatePickedMedia("image/heic", 2_000_000L)
        assertTrue(heic is PickValidation.Valid)
        assertEquals("heic", (heic as PickValidation.Valid).ext)
    }

    @Test
    fun `mp4 and mov videos up to 150 MB raw pick limit are accepted with Video siap label`() {
        val fortyMb = 40L * 1024 * 1024
        val result = MediaUploadLimits.validatePickedMedia("video/mp4", fortyMb)
        assertTrue(result is PickValidation.Valid)
        val valid = result as PickValidation.Valid
        assertEquals(MediaKind.VIDEO, valid.kind)
        assertEquals("mp4", valid.ext)
        assertTrue(valid.isAlreadyMp4)
        assertTrue(valid.displayLabel.contains("Video siap"))
        assertTrue(valid.displayLabel.contains("40"))

        val mov = MediaUploadLimits.validatePickedMedia("video/quicktime", fortyMb)
        assertTrue(mov is PickValidation.Valid)
        assertEquals(MediaKind.VIDEO, (mov as PickValidation.Valid).kind)
    }

    @Test
    fun `filename extension fallback resolves video when OEM picker returns null mime`() {
        val result = MediaUploadLimits.validatePickedMedia(
            mime = null,
            sizeBytes = 15L * 1024 * 1024,
            displayName = "VID_20261127_170000.mp4",
        )
        assertTrue(result is PickValidation.Valid)
        assertEquals(MediaKind.VIDEO, (result as PickValidation.Valid).kind)
    }

    @Test
    fun `video above 150 MB raw pick limit is rejected immediately`() {
        val overLimit = MediaUploadLimits.MAX_RAW_VIDEO_PICK_BYTES + 1024L
        val result = MediaUploadLimits.validatePickedMedia("video/mp4", overLimit)
        assertTrue(result is PickValidation.Invalid)
        assertTrue((result as PickValidation.Invalid).message.contains("150 MB"))
    }

    @Test
    fun `unsupported mime types are rejected`() {
        val result = MediaUploadLimits.validatePickedMedia("application/pdf", 10_000L)
        assertTrue(result is PickValidation.Invalid)
    }

    @Test
    fun `UserFacingException passes verbatim through ErrorText`() {
        val msg = "Ukuran video melebihi batas maksimal 150 MB."
        assertEquals(msg, ErrorText.of(UserFacingException(msg), "Gagal menyimpan"))
    }

    @Test
    fun `stableMediaCacheKey strips ephemeral signed URL tokens so cache hits repeat opens`() {
        val signedA = "https://example.supabase.co/storage/v1/object/sign/tugas-demo/c1/2026/11/a.jpg?token=abc123"
        val signedB = "https://example.supabase.co/storage/v1/object/sign/tugas-demo/c1/2026/11/a.jpg?token=xyz987"
        assertEquals(stableMediaCacheKey(signedA), stableMediaCacheKey(signedB))
        assertEquals(
            "https://example.supabase.co/storage/v1/object/sign/tugas-demo/c1/2026/11/a.jpg",
            stableMediaCacheKey(signedA),
        )
    }
}
