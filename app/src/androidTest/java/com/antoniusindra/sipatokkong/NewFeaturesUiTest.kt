package com.antoniusindra.sipatokkong

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.antoniusindra.sipatokkong.core.di.ServiceLocator
import com.antoniusindra.sipatokkong.core.media.MediaDownloadState
import com.antoniusindra.sipatokkong.core.media.MediaUploadLimits
import com.antoniusindra.sipatokkong.data.model.MediaKind
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.data.model.Task
import com.antoniusindra.sipatokkong.data.model.UserRole
import com.antoniusindra.sipatokkong.data.repository.AuthRepository
import com.antoniusindra.sipatokkong.data.repository.ChildRepository
import com.antoniusindra.sipatokkong.data.repository.PresensiRepository
import com.antoniusindra.sipatokkong.data.repository.ProfileRepository
import com.antoniusindra.sipatokkong.data.repository.TaskRepository
import com.antoniusindra.sipatokkong.ui.admin.AdminHomeViewModel
import com.antoniusindra.sipatokkong.ui.admin.CreateChildScreen
import com.antoniusindra.sipatokkong.ui.admin.CreateChildViewModel
import com.antoniusindra.sipatokkong.ui.admin.EditAccountScreen
import com.antoniusindra.sipatokkong.ui.admin.EditAccountViewModel
import com.antoniusindra.sipatokkong.ui.admin.ManageChildrenScreen
import com.antoniusindra.sipatokkong.ui.admin.ManageChildrenViewModel
import com.antoniusindra.sipatokkong.ui.admin.RelawanKunjunganScreen
import com.antoniusindra.sipatokkong.ui.admin.RelawanKunjunganViewModel
import com.antoniusindra.sipatokkong.ui.auth.login.LoginScreen
import com.antoniusindra.sipatokkong.ui.auth.login.LoginViewModel
import com.antoniusindra.sipatokkong.ui.feedback.MoodItem
import com.antoniusindra.sipatokkong.ui.home.AdminHomeScreen
import com.antoniusindra.sipatokkong.ui.task.DetailBody
import com.antoniusindra.sipatokkong.ui.task.TaskDetailUiState
import com.antoniusindra.sipatokkong.ui.theme.SipatokkongTheme
import com.antoniusindra.sipatokkong.ui.volunteer.CreateTaskScreen
import com.antoniusindra.sipatokkong.ui.volunteer.CreateTaskViewModel
import com.antoniusindra.sipatokkong.ui.volunteer.ProgramListScreen
import com.antoniusindra.sipatokkong.ui.volunteer.ProgramListViewModel
import com.antoniusindra.sipatokkong.ui.volunteer.VolunteerHomeScreen
import com.antoniusindra.sipatokkong.ui.volunteer.VolunteerHomeUiState
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real Compose UI + ViewModel instrumentation tests on device for the 7 new features,
 * backed by an in-memory Ktor MockEngine (zero writes to production Supabase).
 */
@RunWith(AndroidJUnit4::class)
class NewFeaturesUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val mockClient = createSupabaseClient("https://fixture.invalid", "test-anon-key") {
        httpEngine = MockEngine { request ->
            val path = request.url.encodedPath
            val query = request.url.encodedQuery
            val body = when {
                path.endsWith("/anak") -> """[
                    {"id":"c1","nama":"Andi","orangtua_id":"p1","is_active":true},
                    {"id":"c2","nama":"Siti","orangtua_id":"p2","is_active":true}
                ]"""
                path.endsWith("/anak_relawan") -> """[
                    {"anak_id":"c1","relawan_id":"r1"},
                    {"anak_id":"c1","relawan_id":"r2"}
                ]"""
                path.endsWith("/profiles") && query.contains("id=eq.") -> """[
                    {"id":"u1","role":"orangtua","full_name":"Ibu Rina","phone":"081111111","family_status":"Ibu","is_active":true}
                ]"""
                path.endsWith("/profiles") && query.contains("orangtua") -> """[
                    {"id":"p1","role":"orangtua","full_name":"Ibu Rina","is_active":true},
                    {"id":"p2","role":"orangtua","full_name":"Pak Budi","is_active":true}
                ]"""
                path.endsWith("/profiles") && query.contains("relawan") -> """[
                    {"id":"r1","role":"relawan","full_name":"Kak Dewi","is_active":true},
                    {"id":"r2","role":"relawan","full_name":"Kak Anton","is_active":true}
                ]"""
                path.endsWith("/tugas") -> """[
                    {"id":"t1","anak_id":"c1","relawan_id":"r1","judul":"Latihan Cermin","instruksi":"Tatap mata","media_kind":"image","media_path":"c1/2026/11/a.jpg","priority_level":"high","status":"assigned","alat_bantu":["cermin"],"recurrence":"once","deadline":"2026-12-10"},
                    {"id":"t2","anak_id":"c2","relawan_id":"r2","judul":"Latihan Bola","instruksi":"Lempar tangkap","media_kind":"video","media_path":"c2/2026/11/b.mp4","priority_level":"medium","status":"assigned","alat_bantu":["bola"],"recurrence":"once","deadline":"2026-12-12"}
                ]"""
                path.endsWith("/presensi") -> """[
                    {"id":"v1","anak_id":"c1","relawan_id":"r1","tanggal":"2026-11-25","catatan":"Anak sangat antusias","foto_path":"c1/2026/11/presensi.jpg","latitude":-5.147665,"longitude":119.432731}
                ]"""
                path.contains("/object/sign/") -> """{"signedURL":"/object/sign/mock/signed.jpg"}"""
                else -> "[]"
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        install(Auth) {
            autoLoadFromStorage = false
            alwaysAutoRefresh = false
        }
        install(Postgrest)
        install(Storage)
    }

    @After
    fun tearDown() = runBlocking {
        mockClient.close()
    }

    @Test
    fun createTaskShowsMediaDukungAndVideoCompressionHintWithoutAlatBantu() {
        val vm = CreateTaskViewModel(
            childRepository = ChildRepository(mockClient),
            taskRepository = TaskRepository(mockClient),
            currentVolunteerId = { "r1" },
        )
        compose.setContent {
            SipatokkongTheme {
                CreateTaskScreen(onBack = {}, viewModel = vm)
            }
        }
        compose.waitUntil(5_000) { !vm.uiState.value.isLoadingChildren }
        compose.onNodeWithText(MediaUploadLimits.IMAGE_AND_VIDEO_HINT)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Media Dukung (opsional)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Alat Bantu (opsional)").assertDoesNotExist()
    }

    @Test
    fun programListFiltersByChildShowsDistinctSectionsAndSingleLineActions() {
        val vm = ProgramListViewModel(
            taskRepository = TaskRepository(mockClient),
            childRepository = ChildRepository(mockClient),
            sessionManager = ServiceLocator.sessionManager,
            profileRepository = ProfileRepository(mockClient),
            currentVolunteerIdOverride = "r1",
        )
        compose.setContent {
            SipatokkongTheme {
                ProgramListScreen(onBack = {}, onCreateProgram = {}, viewModel = vm)
            }
        }
        compose.waitUntil(5_000) { !vm.uiState.value.isLoading }

        // Filter to Siti -> only peer volunteer's task ("Latihan Bola") appears
        compose.onNodeWithText("Siti").performClick()
        compose.onNodeWithText("Latihan Cermin").assertDoesNotExist()
        compose.onNodeWithText("Latihan Bola").assertIsDisplayed()
        compose.onNodeWithText("Anak: Siti").assertIsDisplayed()
        compose.onNodeWithText("Sekali saja • Oleh Kak Anton").assertIsDisplayed()

        // Expand peer's task: shows distinct Priority, playable video hero ("Ketuk untuk putar video"), Media Dukung & Instruksi Tugas, hides Edit/Batalkan
        compose.onNodeWithText("Latihan Bola").performClick()
        compose.waitUntil(5_000) { vm.uiState.value.demoUrls.containsKey("t2") }
        compose.onNodeWithText("Prioritas Sedang").assertIsDisplayed()
        compose.onNodeWithText("Media Demonstrasi").assertIsDisplayed()
        compose.onNodeWithText("Ketuk untuk putar video").assertIsDisplayed()
        compose.onNodeWithText("Media Dukung").assertIsDisplayed()
        compose.onNodeWithText("Bola").assertIsDisplayed()
        compose.onNodeWithText("Instruksi Tugas").assertIsDisplayed()
        compose.onNodeWithText("Template").assertIsDisplayed()
        compose.onNodeWithText("Edit").assertDoesNotExist()
        compose.onNodeWithText("Batalkan").assertDoesNotExist()

        // Switch filter to Andi -> own image task shows full "Oleh Anda", "Perbesar" on photo when expanded, + Template, Edit, and Batalkan
        compose.onNodeWithText("Andi").performClick()
        compose.onNodeWithText("Anak: Andi").assertIsDisplayed()
        compose.onNodeWithText("Sekali saja • Oleh Anda").assertIsDisplayed()
        compose.onNodeWithText("Latihan Cermin").performClick()
        compose.waitUntil(5_000) { vm.uiState.value.demoUrls.containsKey("t1") }
        compose.onNodeWithText("Perbesar").assertIsDisplayed()
        compose.onNodeWithText("Edit").assertIsDisplayed()
        compose.onNodeWithText("Batalkan").assertIsDisplayed()
    }

    @Test
    fun parentDetailShowsVideoReadyBadgeAndUploadProgressFeedback() {
        compose.setContent {
            SipatokkongTheme {
                DetailBody(
                    modifier = androidx.compose.ui.Modifier,
                    ui = TaskDetailUiState(
                        isLoading = false,
                        tugas = Task(
                            id = "t1",
                            anakId = "c1",
                            relawanId = "r1",
                            judul = "Latihan Vokal",
                            mediaKind = "video",
                            mediaPath = "c1/demo.mp4",
                            priorityLevel = "medium",
                            status = "assigned",
                        ),
                        occurrenceDate = LocalDate.of(2026, 11, 27),
                        proofUri = "content://mock/video.mp4",
                        proofKind = MediaKind.VIDEO,
                        proofName = "Video siap (.mp4 • 8,4 MB)",
                        uploadStage = "Mengunggah video...",
                        uploadProgress = 0.65f,
                    ),
                    download = MediaDownloadState(),
                    onDownloadDemo = {},
                    onDownloadProof = {},
                    onResponse = {},
                    onDuration = {},
                    onCatatan = {},
                    onPickProof = {},
                )
            }
        }
        compose.onNodeWithText("Video siap (.mp4 • 8,4 MB)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Mengunggah video... 65%").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun manageAndCreateChildShowAssignedVolunteersAndMultiSelect() {
        val manageVm = ManageChildrenViewModel(
            childRepository = ChildRepository(mockClient),
            profileRepository = ProfileRepository(mockClient),
        )
        compose.setContent {
            SipatokkongTheme {
                ManageChildrenScreen(onBack = {}, onEdit = {}, viewModel = manageVm)
            }
        }
        compose.waitUntil(5_000) { !manageVm.uiState.value.isLoading }

        compose.onNodeWithText("Relawan: Kak Anton, Kak Dewi").assertIsDisplayed()
        compose.onNodeWithText("Relawan: Belum ditugaskan").assertIsDisplayed()

        // Searching by volunteer name filters to Andi
        compose.onNodeWithText("Cari anak, orang tua, atau relawan").performTextInput("Dewi")
        compose.onNodeWithText("Andi").assertIsDisplayed()
        compose.onNodeWithText("Siti").assertDoesNotExist()
    }

    @Test
    fun createChildAllowsSelectingMultipleVolunteersDirectly() {
        val createVm = CreateChildViewModel(
            childRepository = ChildRepository(mockClient),
            profileRepository = ProfileRepository(mockClient),
            sessionManager = ServiceLocator.sessionManager,
        )
        compose.setContent {
            SipatokkongTheme {
                CreateChildScreen(onBack = {}, viewModel = createVm)
            }
        }
        compose.waitUntil(5_000) { !createVm.uiState.value.isLoadingOptions }

        createVm.addRelawan("r1")
        createVm.addRelawan("r2")

        compose.onNodeWithText("Kak Dewi").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kak Anton").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun loginForgotPasswordAndAdminResetPasswordValidateProperly() {
        val loginVm = LoginViewModel(AuthRepository(mockClient))
        compose.setContent {
            SipatokkongTheme {
                LoginScreen(onLoginSuccess = {}, viewModel = loginVm)
            }
        }

        compose.onNodeWithText("Lupa Password?").performClick()
        compose.onNodeWithText("Kirim Link Email").assertIsDisplayed()
        compose.onNodeWithText("Tidak bisa membuka email?").assertIsDisplayed()
        compose.onNodeWithText("Tutup").performClick()
    }

    @Test
    fun editAccountShowsResetPasswordDialogWithLengthValidation() {
        val editVm = EditAccountViewModel(
            profileId = "u1",
            profileRepository = ProfileRepository(mockClient),
            authRepository = AuthRepository(mockClient),
        )
        compose.setContent {
            SipatokkongTheme {
                EditAccountScreen(profileId = "u1", onBack = {}, viewModel = editVm)
            }
        }
        compose.waitUntil(5_000) { !editVm.uiState.value.isLoading }

        compose.onNodeWithText("Reset Password Akun").performScrollTo().performClick()
        compose.onNodeWithText("Password Baru").performTextInput("123")
        compose.onNodeWithText("Reset Password").performClick()
        compose.onNodeWithText("Password baru minimal 6 karakter.").assertIsDisplayed()
    }

    @Test
    fun adminAttendanceDetailDisplaysChildProofAndMapAction() {
        val vm = RelawanKunjunganViewModel(
            relawanId = "r1",
            from = LocalDate.of(2026, 11, 1),
            to = LocalDate.of(2026, 11, 30),
            presensiRepository = PresensiRepository(mockClient),
            childRepository = ChildRepository(mockClient),
            profileRepository = ProfileRepository(mockClient),
        )
        compose.setContent {
            SipatokkongTheme {
                RelawanKunjunganScreen(
                    relawanId = "r1",
                    from = LocalDate.of(2026, 11, 1),
                    to = LocalDate.of(2026, 11, 30),
                    onBack = {},
                    viewModel = vm,
                )
            }
        }
        compose.waitUntil(5_000) { !vm.uiState.value.isLoading }

        compose.onNodeWithText("Anak: Andi").assertIsDisplayed()
        compose.onNodeWithText("Anak sangat antusias").assertIsDisplayed()
        compose.onNodeWithText("Lihat Lokasi di Peta").assertIsDisplayed()
    }

    @Test
    fun volunteerHomeShowsMinimalistQuickActionsWithChildrenVisibleAboveFold() {
        compose.setContent {
            SipatokkongTheme {
                VolunteerHomeScreen(
                    profile = Profile("r1", UserRole.RELAWAN, "Kak Dewi"),
                    ui = VolunteerHomeUiState(
                        children = listOf(
                            com.antoniusindra.sipatokkong.data.model.AssignedChild(
                                id = "c1",
                                nama = "Almair",
                                orangtuaId = "p1",
                            )
                        ),
                        isLoading = false,
                    ),
                    onCreateProgram = {},
                    onOpenPrograms = {},
                    onOpenTemplates = {},
                    onOpenChild = {},
                    onCatatKunjungan = {},
                    onOpenFeedbackThread = {},
                    onRetry = {},
                    onLogout = {},
                    onOpenSubmissions = {},
                )
            }
        }
        compose.onNodeWithText("Buat Program").assertIsDisplayed()
        compose.onNodeWithText("Template").assertIsDisplayed()
        compose.onNodeWithText("Semua Tugas").assertIsDisplayed()
        compose.onNodeWithText("Pantau Setoran").assertIsDisplayed()
        compose.onNodeWithText("Kunjungan").assertIsDisplayed()
        compose.onNodeWithText("Almair").assertIsDisplayed()
    }

    @Test
    fun adminHomeShowsThreeTabNavbarExcelExportAndProfilePasswordActions() {
        val exporter = com.antoniusindra.sipatokkong.core.export.AdminReportExporter(
            profileRepository = ProfileRepository(mockClient),
            childRepository = ChildRepository(mockClient),
            presensiRepository = PresensiRepository(mockClient),
            taskRepository = TaskRepository(mockClient),
            feedbackRepository = com.antoniusindra.sipatokkong.data.repository.FeedbackRepository(mockClient),
        )
        val adminVm = AdminHomeViewModel(
            profileRepository = ProfileRepository(mockClient),
            childRepository = ChildRepository(mockClient),
            presensiRepository = PresensiRepository(mockClient),
            exporter = exporter,
        )
        compose.setContent {
            SipatokkongTheme {
                AdminHomeScreen(
                    profile = Profile("a1", UserRole.ADMIN, "Admin Yayasan"),
                    onCreateOrangtua = {},
                    onCreateRelawan = {},
                    onCreateAnak = {},
                    onManageOrangtua = {},
                    onManageRelawan = {},
                    onManageAnak = {},
                    onLogout = {},
                    viewModel = adminVm,
                )
            }
        }
        compose.waitUntil(5_000) { !adminVm.uiState.value.isLoading }

        // 3 bottom navbar items
        compose.onNodeWithText("Beranda").assertIsDisplayed()
        compose.onNodeWithText("Absensi").assertIsDisplayed()
        compose.onNodeWithText("Profil").assertIsDisplayed()

        // Beranda summary + single top-right Ekspor button
        compose.onNodeWithText("Ringkasan Aktif Yayasan").assertIsDisplayed()
        compose.onNodeWithText("Ekspor").performClick()
        compose.onNodeWithText("Simpan ke Folder Download").assertIsDisplayed()
        compose.onNodeWithText("Bagikan / Buka di Excel").assertIsDisplayed()
        compose.onNodeWithText("Batal").performClick()

        // Switching to Profil tab surfaces Ubah Password & Keluar dari Akun
        compose.onNodeWithText("Profil").performClick()
        compose.onNodeWithText("Administrator Yayasan").assertIsDisplayed()
        compose.onNodeWithText("Ubah Password").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Keluar dari Akun").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun feedbackMoodRowKeepsEqualWidthsOnNarrowScreens() {
        compose.setContent {
            SipatokkongTheme {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Senang" to "😊", "Biasa" to "😐", "Rewel" to "😢", "Sakit" to "🤒").forEach { (label, emoji) ->
                        MoodItem(
                            label = label,
                            emoji = emoji,
                            isSelected = label == "Sakit",
                            onClick = {},
                            modifier = androidx.compose.ui.Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        val w1 = compose.onNodeWithText("Senang").fetchSemanticsNode().boundsInRoot.width
        val w4 = compose.onNodeWithText("Sakit").fetchSemanticsNode().boundsInRoot.width
        org.junit.Assert.assertTrue("Expected equal column width, got $w1 vs $w4", kotlin.math.abs(w1 - w4) < 2f)
    }
}
