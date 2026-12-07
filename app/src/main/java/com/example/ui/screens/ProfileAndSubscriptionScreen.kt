package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.catalog.CuratedCatalog
import com.example.data.model.AccountRole
import com.example.data.model.CatalogMedia
import com.example.data.model.PaymentMethod
import com.example.data.model.SubscriptionPlan
import com.example.data.model.UserAccount
import com.example.data.model.ViewerProfile
import com.example.data.model.WatchHistoryEntry
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSubscriptionScreen(
    userAccount: UserAccount?,
    profiles: List<ViewerProfile>,
    activeProfileId: String,
    watchlistItems: List<CatalogMedia>,
    watchHistory: List<WatchHistoryEntry>,
    completedDownloadsCount: Int,
    isActionLoading: Boolean,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateRole: (AccountRole, String) -> Unit,
    onUpdateSubscription: (SubscriptionPlan, PaymentMethod) -> Unit,
    onToggleFavoriteGenre: (String, List<String>) -> Unit,
    onSaveSubProfile: (String?, String, Boolean, String, String) -> Unit,
    onDeleteSubProfile: (String) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onSelectMedia: (CatalogMedia) -> Unit
) {
    val currentRole = userAccount?.roleEnum() ?: AccountRole.NORMAL
    val currentPlan = userAccount?.planEnum() ?: SubscriptionPlan.FREE
    val favoriteGenres = userAccount?.favoriteGenres ?: emptyList()

    var selectedPayment by remember(userAccount?.paymentMethod) {
        mutableStateOf(
            userAccount?.paymentEnum()?.takeIf { it != PaymentMethod.NONE } ?: PaymentMethod.ORANGE_MONEY
        )
    }
    var cinemaStudioName by remember(userAccount?.cinemaName) {
        mutableStateOf(userAccount?.cinemaName?.ifBlank { "Ciné Faso" } ?: "Ciné Faso")
    }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editingSubProfile by remember { mutableStateOf<ViewerProfile?>(null) }
    var showCreateSubProfile by remember { mutableStateOf(false) }
    var pinPromptProfile by remember { mutableStateOf<ViewerProfile?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val likedCount = remember(watchHistory) { watchHistory.count { it.liked } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // User Identity Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(CrimsonPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (userAccount?.displayName?.firstOrNull() ?: 'F').uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = userAccount?.displayName ?: "Cinéphile Faso",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Espace local Faso.cinema",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = CinemaGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = currentRole.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CinemaGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(color = EmeraldOffline.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = currentPlan.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldOffline,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = { showEditNameDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Modifier le nom", tint = CinemaGold)
                    }
                }
            }
        }

        // Viewer Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatBox("Vus", "${watchHistory.size}", CinemaGold, Modifier.weight(1f))
                ProfileStatBox("Favoris", "$likedCount", CrimsonPrimary, Modifier.weight(1f))
                ProfileStatBox("Hors-ligne", "$completedDownloadsCount", EmeraldOffline, Modifier.weight(1f))
                ProfileStatBox("Ma Liste", "${watchlistItems.size}", TextPrimary, Modifier.weight(1f))
            }
        }

        // Account Style Switcher (Compte Normal vs Compte Cinéma)
        item {
            SectionBlockTitle("Style de Compte (Normal / Cinéma)", Icons.Filled.Movie)
            Spacer(Modifier.height(8.dp))
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountRole.entries.forEach { role ->
                        val selected = currentRole == role
                        Surface(
                            color = if (selected) CrimsonPrimary.copy(alpha = 0.16f) else ObsidianElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (selected) CrimsonPrimary else OutlineSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdateRole(role, cinemaStudioName) }
                                .testTag("role_option_${role.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(role.label, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                    Text(role.subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                                }
                                if (selected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CrimsonPrimary)
                                }
                            }
                        }
                    }

                    if (currentRole == AccountRole.CINEMA) {
                        OutlinedTextField(
                            value = cinemaStudioName,
                            onValueChange = { cinemaStudioName = it },
                            label = { Text("Nom officiel du Cinéma / Studio") },
                            singleLine = true,
                            trailingIcon = {
                                TextButton(onClick = { onUpdateRole(AccountRole.CINEMA, cinemaStudioName) }) {
                                    Text("Sauver", color = CinemaGold)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Secure Sub-Profiles Management
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionBlockTitle("Profils Sécurisés (${profiles.size}/${currentPlan.maxProfiles})", Icons.Filled.Security)
                TextButton(
                    onClick = { showCreateSubProfile = true },
                    enabled = profiles.size < currentPlan.maxProfiles
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ajouter", color = CinemaGold)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { prof ->
                    val isActive = prof.id == activeProfileId
                    Surface(
                        color = if (isActive) CinemaGold.copy(alpha = 0.14f) else ObsidianCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isActive) CinemaGold else OutlineSubtle, RoundedCornerShape(12.dp))
                            .clickable {
                                if (prof.pinCode.isNotBlank() && prof.id != activeProfileId) {
                                    pinInput = ""
                                    pinError = null
                                    pinPromptProfile = prof
                                } else {
                                    onSwitchProfile(prof.id)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = if (isActive) CinemaGold else TextPrimary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(prof.name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = buildString {
                                            append(if (prof.kidsProfile) "Jeunesse (TP)" else "Standard")
                                            if (prof.pinCode.isNotBlank()) append(" • PIN activé")
                                            if (isActive) append(" • Actif")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (prof.pinCode.isNotBlank()) {
                                    Icon(Icons.Filled.Lock, contentDescription = "PIN", tint = CinemaGold, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { editingSubProfile = prof }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Modifier profil", tint = TextSecondary)
                                }
                                if (prof.id != "principal") {
                                    IconButton(onClick = { onDeleteSubProfile(prof.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = CrimsonPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly Subscriptions
        item {
            SectionBlockTitle("Abonnements Mensuels", Icons.Filled.WorkspacePremium)
            Spacer(Modifier.height(8.dp))

            Text("Mode de paiement mensuel :", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                listOf(PaymentMethod.ORANGE_MONEY, PaymentMethod.MOOV_MONEY, PaymentMethod.CARD).forEach { method ->
                    FilterChip(
                        selected = selectedPayment == method,
                        onClick = { selectedPayment = method },
                        label = { Text(method.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            selectedContainerColor = CinemaGold.copy(alpha = 0.25f),
                            selectedLabelColor = CinemaGold
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubscriptionPlan.entries.forEach { plan ->
                    val isCurrent = currentPlan == plan
                    Surface(
                        color = if (isCurrent) CinemaGold.copy(alpha = 0.14f) else ObsidianCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isCurrent) CinemaGold else OutlineSubtle, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${plan.title} — ${plan.priceLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (plan == SubscriptionPlan.VIP) CinemaGold else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${plan.qualityLabel} • ${plan.maxProfiles} profil(s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onUpdateSubscription(
                                        plan,
                                        if (plan == SubscriptionPlan.FREE) PaymentMethod.NONE else selectedPayment
                                    )
                                },
                                enabled = !isCurrent && !isActionLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCurrent) EmeraldOffline else CrimsonPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("subscribe_${plan.name.lowercase()}")
                            ) {
                                Text(if (isCurrent) "Actif" else "Choisir")
                            }
                        }
                    }
                }
            }
        }

        // Personalized Recommendation Genre Preferences
        item {
            SectionBlockTitle("Vos genres favoris (Recommandations)", Icons.Filled.CheckCircle)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CuratedCatalog.allGenres.forEach { genre ->
                    val selected = genre in favoriteGenres
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleFavoriteGenre(genre, favoriteGenres) },
                        label = { Text(genre) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            selectedContainerColor = CrimsonPrimary,
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }
        }

        // Ma Liste Preview
        if (watchlistItems.isNotEmpty()) {
            item {
                SectionBlockTitle("Ma Liste (${watchlistItems.size})", Icons.Filled.Movie)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    watchlistItems.forEach { media ->
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMedia(media) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(media.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                Text(media.sectionEnum().label, color = CinemaGold, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showEditNameDialog) {
        var nameInput by remember(userAccount?.displayName) {
            mutableStateOf(userAccount?.displayName ?: "Cinéphile Faso")
        }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Modifier votre nom", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(60) },
                    label = { Text("Nom affiché") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(nameInput)
                        showEditNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    if (showCreateSubProfile || editingSubProfile != null) {
        val target = editingSubProfile
        var name by remember(target?.id) { mutableStateOf(target?.name ?: "") }
        var kids by remember(target?.id) { mutableStateOf(target?.kidsProfile ?: false) }
        var pin by remember(target?.id) { mutableStateOf(target?.pinCode ?: "") }

        AlertDialog(
            onDismissRequest = {
                showCreateSubProfile = false
                editingSubProfile = null
            },
            containerColor = ObsidianCard,
            title = {
                Text(
                    text = if (target == null) "Nouveau profil sécurisé" else "Modifier « ${target.name} »",
                    color = TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        label = { Text("Nom du profil") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Code PIN à 4 chiffres (optionnel)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mode Jeunesse (Contenu TP uniquement)", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = kids, onCheckedChange = { kids = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSubProfile(target?.id, name, kids, target?.avatarColorHex ?: "#F5B841", pin)
                        showCreateSubProfile = false
                        editingSubProfile = null
                    },
                    enabled = name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text(if (target == null) "Créer" else "Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateSubProfile = false
                    editingSubProfile = null
                }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    if (pinPromptProfile != null) {
        val target = pinPromptProfile!!
        AlertDialog(
            onDismissRequest = { pinPromptProfile = null },
            containerColor = ObsidianCard,
            title = { Text("Code PIN — ${target.name}", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        text = "Entrez le code PIN de sécurité pour activer ce profil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.take(8) },
                        label = { Text("Code PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(pinError!!, color = CrimsonPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput == target.pinCode) {
                            onSwitchProfile(target.id)
                            pinPromptProfile = null
                        } else {
                            pinError = "Code PIN incorrect"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Text("Déverrouiller")
                }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptProfile = null }) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun SectionBlockTitle(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
    }
}
