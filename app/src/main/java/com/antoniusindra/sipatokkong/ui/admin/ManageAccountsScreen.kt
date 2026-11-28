package com.antoniusindra.sipatokkong.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antoniusindra.sipatokkong.data.model.Profile
import com.antoniusindra.sipatokkong.data.model.UserRole
import com.antoniusindra.sipatokkong.ui.components.EmptyState
import com.antoniusindra.sipatokkong.ui.components.ErrorRetry
import com.antoniusindra.sipatokkong.ui.theme.AppBackground
import com.antoniusindra.sipatokkong.ui.theme.BrandTeal
import com.antoniusindra.sipatokkong.ui.theme.IconBoxBg
import com.antoniusindra.sipatokkong.ui.theme.MutedText
import com.antoniusindra.sipatokkong.ui.theme.StatusRedBg
import com.antoniusindra.sipatokkong.ui.theme.StatusRedText

/**
 * Admin list of accounts for a single role, with search and direct `+` shortcut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageAccountsScreen(
    role: UserRole,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onCreate: (() -> Unit)? = null,
    viewModel: ManageAccountsViewModel = viewModel(
        key = "manage_accounts_${role.name}",
        factory = ManageAccountsViewModel.factory(role),
    ),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()

    val roleName = when (role) {
        UserRole.ORANGTUA -> "Orang Tua"
        UserRole.RELAWAN -> "Relawan"
        else -> "User"
    }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            TopAppBar(
                title = { Text("Kelola Akun $roleName", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (onCreate != null) {
                        IconButton(onClick = onCreate) {
                            Icon(Icons.Filled.Add, contentDescription = "Tambah Akun $roleName", tint = BrandTeal)
                        }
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
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            OutlinedTextField(
                value = ui.query,
                onValueChange = viewModel::onQueryChange,
                label = { Text("Cari nama atau telepon") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))

            when {
                ui.isLoading -> CenteredBox { CircularProgressIndicator(color = BrandTeal) }

                ui.error != null -> CenteredBox {
                    ErrorRetry(message = ui.error!!, onRetry = viewModel::refresh)
                }

                ui.visibleProfiles.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Person,
                    title = if (ui.profiles.isEmpty()) "Belum ada akun $roleName" else "Tidak ada hasil",
                    subtitle = if (ui.profiles.isEmpty()) {
                        "Akun $roleName yang didaftarkan akan muncul di sini."
                    } else {
                        "Tidak ada akun untuk pencarian \"${ui.query}\"."
                    },
                )

                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(ui.visibleProfiles, key = { it.id }) { profile ->
                        AccountRow(profile = profile, onClick = { onEdit(profile.id) })
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(profile: Profile, onClick: () -> Unit) {
    val initial = profile.fullName.trim().firstOrNull()?.uppercaseChar()
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(IconBoxBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (initial != null) {
                    Text(
                        initial.toString(),
                        color = BrandTeal,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = BrandTeal)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!profile.isActive) {
                        Spacer(Modifier.width(8.dp))
                        InactiveBadge()
                    }
                }
                val subtitle = listOfNotNull(
                    profile.phone?.takeIf { it.isNotBlank() } ?: "Tanpa nomor telepon",
                    profile.specialization?.takeIf { it.isNotBlank() }
                        ?: profile.familyStatus?.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MutedText,
                )
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedText,
            )
        }
    }
}

@Composable
internal fun InactiveBadge() {
    Surface(
        color = StatusRedBg,
        contentColor = StatusRedText,
        shape = RoundedCornerShape(20.dp),
    ) {
        Text(
            text = "Nonaktif",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
internal fun CenteredBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        content()
    }
}
