package com.antoniusindra.sipatokkong.ui.volunteer

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.core.media.CameraUriManager
import com.antoniusindra.sipatokkong.core.media.MediaUploadLimits
import com.antoniusindra.sipatokkong.data.model.MediaKind
import com.antoniusindra.sipatokkong.ui.components.MediaPickerBox
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePresensiScreen(
    onBack: () -> Unit,
    viewModel: CreatePresensiViewModel = viewModel(factory = CreatePresensiViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var isLocating by remember { mutableStateOf(false) }

    LaunchedEffect(ui.isSuccess) {
        if (ui.isSuccess) {
            Toast.makeText(context, "Kunjungan berhasil dicatat!", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    var tempUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            tempUri?.let { viewModel.onFotoPicked(it) }
        }
    }

    /**
     * Resolves a GPS fix with a bounded 5-second timeout so an indoor home visit with weak GPS
     * never leaves the volunteer stuck on a spinner.
     */
    fun captureLocationAndSubmit() {
        isLocating = true
        val done = AtomicBoolean(false)
        val cts = CancellationTokenSource()
        val mainHandler = Handler(Looper.getMainLooper())

        fun finishWith(lat: Double?, lon: Double?) {
            if (done.compareAndSet(false, true)) {
                isLocating = false
                viewModel.submit(lat, lon)
            }
        }

        mainHandler.postDelayed({
            if (!done.get()) {
                cts.cancel()
                finishWith(null, null)
            }
        }, 5_000L)

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                finishWith(location?.latitude, location?.longitude)
            }
            .addOnFailureListener {
                finishWith(null, null)
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        if (granted) {
            captureLocationAndSubmit()
        } else {
            viewModel.submit()
        }
    }

    fun handleSubmit() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            captureLocationAndSubmit()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = { Text("Catat Kunjungan", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppBackground,
                    titleContentColor = BrandTeal,
                    navigationIconContentColor = BrandTeal,
                ),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Pilih Anak ----
            SectionLabel("Pilih Anak*")
            ChildDropdown(
                children = ui.children,
                isLoading = ui.isLoadingChildren,
                selectedName = ui.selectedChildName,
                onSelect = viewModel::onAnakSelected,
            )
            if (!ui.isLoadingChildren && ui.children.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Daftar anak kosong. Pastikan admin sudah menugaskan anak kepada Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::retryLoadChildren) { Text("Muat Ulang") }
                }
            }

            // ---- Tanggal ----
            SectionLabel("Tanggal Kunjungan*")
            DeadlineField(
                deadline = ui.tanggal,
                label = "Tanggal Kunjungan",
            )

            // ---- Catatan ----
            SectionLabel("Catatan Sesi")
            OutlinedTextField(
                value = ui.catatan,
                onValueChange = viewModel::onCatatanChange,
                label = { Text("Apa yang dikerjakan hari ini?") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- Foto bukti ----
            SectionLabel("Foto Bukti Kunjungan*")
            MediaPickerBox(
                hasMedia = ui.fotoUri != null,
                previewUrl = ui.fotoUri,
                mediaKind = MediaKind.IMAGE.takeIf { ui.fotoUri != null },
                mediaName = null,
                onPick = {
                    val uri = CameraUriManager.createTempUri(context)
                    tempUri = uri
                    cameraLauncher.launch(uri)
                },
                emptyPrompt = "Ketuk untuk ambil foto",
                formatHint = MediaUploadLimits.IMAGE_ONLY_HINT,
            )
            Text(
                text = if (ui.fotoUri != null) {
                    MediaUploadLimits.IMAGE_ONLY_HINT + " Lokasi GPS dicatat otomatis bila diizinkan."
                } else {
                    "Lokasi GPS dicatat otomatis bila diizinkan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
            )

            ui.error?.let { message ->
                Surface(
                    color = StatusRedBg,
                    contentColor = StatusRedText,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }

            val busy = ui.isSubmitting || isLocating
            Button(
                onClick = ::handleSubmit,
                enabled = ui.canSubmit && !isLocating,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandTeal,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isLocating) "Mengambil lokasi..." else "Menyimpan...",
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text("Simpan Kunjungan", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
