package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FavoriteCharacter
import com.example.data.model.UserProfile
import com.example.data.network.AniListMedia
import com.example.domain.RankSystem
import com.example.ui.components.AvatarImage
import com.example.ui.components.ProfileAnalyticsSection
import com.example.ui.components.RankBadge
import com.example.ui.components.RankEmblemIcon
import com.example.ui.components.RankProgressCard
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.UiState

@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    favoritesState: UiState<List<FavoriteCharacter>>,
    isAdmin: Boolean,
    isUpdatingPhoto: Boolean,
    hasGooglePhoto: Boolean,
    onPhotoSelected: (Uri) -> Unit,
    onResetToGooglePhoto: () -> Unit,
    onOpenUsernamePicker: (currentName: String) -> Unit,
    onUpdateBio: (String) -> Unit,
    onAnimeClick: (AniListMedia) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (profileState) {
        UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentViolet)
            }
        }
        is UiState.Error -> {
            Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(profileState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val profile = profileState.data
            if (profile == null) {
                Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentViolet)
                }
                return
            }

            val level = profile.level.toInt().coerceIn(0, RankSystem.MAX_LEVEL)
            val prestige = profile.prestige.toInt().coerceAtLeast(0)
            val rank = RankSystem.getRank(level)

            var bioDraft by remember(profile.bio) { mutableStateOf(profile.bio) }
            val favs = (favoritesState as? UiState.Success)?.data.orEmpty()
            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) onPhotoSelected(uri)
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, rank.accentColor.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.BottomCenter) {
                                val frameBrush = Brush.linearGradient(listOf(rank.accentColor, AccentViolet, AccentPink))
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 14.dp)
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, frameBrush, CircleShape)
                                        .clickable(enabled = !isUpdatingPhoto) {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("profile_avatar_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AvatarImage(
                                        photoUrl = profile.photoUrl,
                                        displayName = profile.displayName,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isUpdatingPhoto) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.5f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(28.dp),
                                                strokeWidth = 2.5.dp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(AccentViolet)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        .clickable(enabled = !isUpdatingPhoto) {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = "Change profile photo",
                                        tint = Color(0xFF0E091E),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                RankBadge(level = level, prestige = prestige, compact = true)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                if (profile.verified) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!profile.usernameKey.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "@${profile.usernameKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentViolet
                                )
                            }
                            if (profile.bio.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (isAdmin) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = AccentPink.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = AccentPink, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("ADMIN ROLE ACTIVE", style = MaterialTheme.typography.labelMedium, color = AccentPink)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isUpdatingPhoto,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("change_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isUpdatingPhoto) "Updating..." else "Change Photo")
                                }
                                if (hasGooglePhoto || !profile.photoUrl.isNullOrBlank()) {
                                    TextButton(
                                        onClick = onResetToGooglePhoto,
                                        enabled = !isUpdatingPhoto,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("reset_photo_button")
                                    ) {
                                        Text(if (hasGooglePhoto) "Google Photo" else "Reset Photo")
                                    }
                                }
                            }
                        }
                    }
                }

                // Level & Rank Card
                item {
                    RankProgressCard(
                        animeCount = profile.animeCount.toInt(),
                        episodes = profile.episodes.toInt(),
                        reviews = profile.reviews.toInt()
                    )
                }

                // Viewer Archetype, Genre Profile, Status Breakdown & Top 5 Anime
                item {
                    ProfileAnalyticsSection(
                        animeCount = profile.animeCount.toInt(),
                        episodes = profile.episodes.toInt(),
                        statusCnt = profile.statusCnt,
                        genreCnt = profile.genreCnt,
                        favAnime = profile.favAnime,
                        onFavoriteAnimeClick = onAnimeClick
                    )
                }

                // Edit Name & Bio
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = AccentViolet, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Edit Profile", style = MaterialTheme.typography.titleMedium)
                                }
                                OutlinedButton(
                                    onClick = { onOpenUsernamePicker(profile.displayName) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_username_picker_button")
                                ) {
                                    Text("Change Name")
                                }
                            }
                            Text(
                                text = "Current display name: ${profile.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = bioDraft,
                                onValueChange = { if (it.length <= 300) bioDraft = it },
                                label = { Text("Bio (e.g. Favorite genres, quotes)") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_bio_input")
                            )
                            Button(
                                onClick = { onUpdateBio(bioDraft) },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color(0xFF0E091E)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_profile_button")
                            ) {
                                Text("Save Bio", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Favorite Characters Preview
                if (favs.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Favorite Characters (${favs.size})", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(favs, key = { it.charId }) { fav ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .width(104.dp)
                                            .border(1.dp, MythicGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            AsyncImage(
                                                model = fav.imageUrl,
                                                contentDescription = fav.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(52.dp).clip(CircleShape)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(fav.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(fav.animeTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // All 22 Rank Emblems Roadmap
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Rank Emblem Progression (Lv 1–1050 + Prestige)", style = MaterialTheme.typography.titleMedium)
                            RankSystem.RANKS.forEach { tier ->
                                val unlocked = level >= tier.minLevel
                                val reqAnime = RankSystem.countFor(tier.minLevel)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (unlocked) tier.accentColor.copy(alpha = 0.12f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RankEmblemIcon(level = tier.minLevel, size = 34.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tier.name, style = MaterialTheme.typography.titleSmall, color = tier.accentColor)
                                        Text(
                                            text = "Lv ${tier.minLevel}–${tier.maxLevel} • $reqAnime+ anime",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (unlocked) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (unlocked) {
                                        Text("UNLOCKED", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
