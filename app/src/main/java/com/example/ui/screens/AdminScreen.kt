package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.CommunityPost
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperItem
import com.example.ui.components.RankBadge
import com.example.ui.components.WallpaperImage
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.viewmodel.UiState

@Composable
fun AdminScreen(
    adminUsersState: UiState<List<UserProfile>>,
    noticesState: UiState<List<AdminNotice>>,
    catalogPicksState: UiState<List<CatalogPick>>,
    postsState: UiState<List<CommunityPost>>,
    pendingWallpapersState: UiState<List<WallpaperItem>>,
    reportedWallpapersState: UiState<List<WallpaperItem>>,
    appConfig: AppConfig?,
    onPublishAppVersion: (String, String) -> Unit,
    onPublishNotice: (String, String) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onPublishCatalogPick: (Int, String, String?, String, String, String) -> Unit,
    onDeleteCatalogPick: (String) -> Unit,
    onUpdateUserStatus: (String, Boolean, Boolean) -> Unit,
    onApproveWallpaper: (String) -> Unit,
    onRejectWallpaper: (String, String) -> Unit,
    onDismissWallpaperReports: (String) -> Unit,
    onDeleteWallpaper: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var versionTag by remember(appConfig?.latestVersion) { mutableStateOf(appConfig?.latestVersion ?: "2.0.0") }
    var versionNotes by remember(appConfig?.notes) { mutableStateOf(appConfig?.notes ?: "") }

    var noticeTitle by remember { mutableStateOf("") }
    var noticeMessage by remember { mutableStateOf("") }

    var pickTitle by remember { mutableStateOf("") }
    var pickAnimeId by remember { mutableStateOf("16498") }
    var pickChannel by remember { mutableStateOf("Muse Asia") }
    var pickUrl by remember { mutableStateOf("https://www.youtube.com/@MuseAsia") }
    var pickBadge by remember { mutableStateOf("Official YouTube") }

    val userCount = (adminUsersState as? UiState.Success)?.data?.size ?: 0
    val postCount = (postsState as? UiState.Success)?.data?.size ?: 0
    val noticeCount = (noticesState as? UiState.Success)?.data?.size ?: 0
    val pickCount = (catalogPicksState as? UiState.Success)?.data?.size ?: 0
    val pendingWallpapers = (pendingWallpapersState as? UiState.Success)?.data.orEmpty()
    val reportedWallpapers = (reportedWallpapersState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Site Stats
        item {
            Surface(
                color = AccentPink.copy(alpha = 0.12f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AccentPink.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = AccentPink)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ADMIN CONSOLE",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentPink,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Verified Administrator Session",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminStatBox("USERS", userCount.toString(), Modifier.weight(1f))
                        AdminStatBox("POSTS", postCount.toString(), Modifier.weight(1f))
                        AdminStatBox("WALLPAPERS", (pendingWallpapers.size + reportedWallpapers.size).toString(), Modifier.weight(1f))
                        AdminStatBox("PICKS", pickCount.toString(), Modifier.weight(1f))
                    }
                }
            }
        }

        // Wallpaper Moderation Queue
        if (pendingWallpapers.isNotEmpty() || reportedWallpapers.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = MythicGold)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Wallpaper Moderation (${pendingWallpapers.size} pending • ${reportedWallpapers.size} reported)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(pendingWallpapers, key = { "admin_wp_pending_${it.id}" }) { wp ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MythicGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WallpaperImage(
                                imageUrl = wp.imageUrl,
                                contentDescription = wp.title,
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(wp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${wp.animeTitle} • ${wp.category}", style = MaterialTheme.typography.bodySmall, color = AccentViolet)
                                Text("Submitted by ${wp.uploaderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveWallpaper(wp.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF04261B)),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRejectWallpaper(wp.id, "Does not meet wallpaper quality guidelines.") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDanger),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text("Reject", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            items(reportedWallpapers, key = { "admin_wp_reported_${it.id}" }) { wp ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CrimsonDanger.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WallpaperImage(
                            imageUrl = wp.imageUrl,
                            contentDescription = wp.title,
                            modifier = Modifier
                                .width(52.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${wp.reportsCount} report(s) • ${wp.animeTitle}", style = MaterialTheme.typography.bodySmall, color = CrimsonDanger)
                        }
                        OutlinedButton(onClick = { onDismissWallpaperReports(wp.id) }) {
                            Text("Keep")
                        }
                        IconButton(onClick = { onDeleteWallpaper(wp.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove wallpaper", tint = CrimsonDanger)
                        }
                    }
                }
            }
        }

        // Publish App Version (/config/app)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = AccentViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("Publish App Version", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = versionTag,
                        onValueChange = { if (it.length <= 40) versionTag = it },
                        label = { Text("Version (e.g. 2.1.0)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = versionNotes,
                        onValueChange = { if (it.length <= 500) versionNotes = it },
                        label = { Text("Release Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onPublishAppVersion(versionTag, versionNotes) },
                        enabled = versionTag.isNotBlank() && versionNotes.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Publish Version Banner", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Broadcast Notice Form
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AccentPink)
                        Spacer(Modifier.width(8.dp))
                        Text("Broadcast Community Notice", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = noticeTitle,
                        onValueChange = { noticeTitle = it },
                        label = { Text("Notice Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_title_input")
                    )
                    OutlinedTextField(
                        value = noticeMessage,
                        onValueChange = { noticeMessage = it },
                        label = { Text("Announcement Message") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_notice_message_input")
                    )
                    Button(
                        onClick = {
                            onPublishNotice(noticeTitle, noticeMessage)
                            noticeTitle = ""
                            noticeMessage = ""
                        },
                        enabled = noticeTitle.isNotBlank() && noticeMessage.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_publish_notice_button")
                    ) {
                        Text("Publish Notice")
                    }
                }
            }
        }

        if (noticesState is UiState.Success && noticesState.data.isNotEmpty()) {
            items(noticesState.data, key = { "notice_${it.id}" }) { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(notice.title, style = MaterialTheme.typography.titleSmall)
                            Text(notice.message, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDeleteNotice(notice.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete notice", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Curated Legal Catalog Pick Form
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, tint = MythicGold)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Official Legal Channel Pick", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = pickTitle,
                        onValueChange = { pickTitle = it },
                        label = { Text("Anime Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pickAnimeId,
                            onValueChange = { pickAnimeId = it.filter { ch -> ch.isDigit() } },
                            label = { Text("MAL / AniList ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pickChannel,
                            onValueChange = { pickChannel = it },
                            label = { Text("Channel") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = pickUrl,
                        onValueChange = { pickUrl = it },
                        label = { Text("Official HTTPS URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pickBadge,
                        onValueChange = { pickBadge = it },
                        label = { Text("Badge Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onPublishCatalogPick(
                                pickAnimeId.toIntOrNull() ?: 1,
                                pickTitle,
                                null,
                                pickChannel,
                                pickUrl,
                                pickBadge
                            )
                            pickTitle = ""
                        },
                        enabled = pickTitle.isNotBlank() && pickUrl.startsWith("https://"),
                        colors = ButtonDefaults.buttonColors(containerColor = MythicGold, contentColor = Color(0xFF2B1B00)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_add_pick_button")
                    ) {
                        Text("Publish Official Pick", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (catalogPicksState is UiState.Success && catalogPicksState.data.isNotEmpty()) {
            items(catalogPicksState.data, key = { "pick_${it.id}" }) { pick ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pick.title, style = MaterialTheme.typography.titleSmall)
                            Text("${pick.channelName} • ${pick.officialUrl}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDeleteCatalogPick(pick.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete pick", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // User Moderation List
        item {
            Text(
                text = "Registered Users Moderation",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (adminUsersState is UiState.Success) {
            items(adminUsersState.data, key = { "user_${it.uid}" }) { user ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = buildString {
                                        if (!user.usernameKey.isNullOrBlank()) {
                                            append("@${user.usernameKey}")
                                        } else {
                                            append(user.uid.take(8))
                                        }
                                        append(" • Lv.${user.level} • ${user.animeCount} completed")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RankBadge(level = user.level.toInt(), prestige = user.prestige.toInt(), compact = true)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Verified", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = user.verified,
                                    onCheckedChange = { checked ->
                                        onUpdateUserStatus(user.uid, checked, user.banned)
                                    }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Banned", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = user.banned,
                                    onCheckedChange = { checked ->
                                        onUpdateUserStatus(user.uid, user.verified, checked)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = AccentViolet, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
