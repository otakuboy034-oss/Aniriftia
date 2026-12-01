package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperReport
import com.example.data.model.WallpaperStatus
import com.example.domain.WallpaperUtils
import com.example.ui.components.AvatarImage
import com.example.ui.components.RankBadge
import com.example.ui.components.WallpaperImage
import com.example.ui.theme.CosmicBg
import com.example.ui.theme.CosmicOutline
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurface2
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MythicGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpapersScreen(
    activeProfile: UserProfile,
    currentUserId: String,
    isAdmin: Boolean,
    approvedWallpapersState: UiState<List<WallpaperItem>>,
    myWallpapersState: UiState<List<WallpaperItem>>,
    pendingWallpapersState: UiState<List<WallpaperItem>>,
    reportedWallpapersState: UiState<List<WallpaperItem>>,
    isUploadingWallpaper: Boolean,
    observeWallpaperReports: (String) -> Flow<List<WallpaperReport>>,
    onBack: () -> Unit,
    onUploadFromUri: (String, String, WallpaperCategory, Uri, () -> Unit) -> Unit,
    onUploadFromUrl: (String, String, WallpaperCategory, String, () -> Unit) -> Unit,
    onDownload: (WallpaperItem) -> Unit,
    onReport: (WallpaperItem, String, String, () -> Unit) -> Unit,
    onDelete: (String) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit,
    onDismissReports: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategory by rememberSaveable { mutableStateOf(WallpaperCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var previewWallpaper by remember { mutableStateOf<WallpaperItem?>(null) }
    var reportTarget by remember { mutableStateOf<WallpaperItem?>(null) }
    var uploadDialogOpen by rememberSaveable { mutableStateOf(false) }
    var rejectTarget by remember { mutableStateOf<WallpaperItem?>(null) }
    var inspectReportsTarget by remember { mutableStateOf<WallpaperItem?>(null) }

    val approvedList = (approvedWallpapersState as? UiState.Success)?.data.orEmpty()
    val myUploadsList = (myWallpapersState as? UiState.Success)?.data.orEmpty()
    val pendingList = (pendingWallpapersState as? UiState.Success)?.data.orEmpty()
    val reportedList = (reportedWallpapersState as? UiState.Success)?.data.orEmpty()
    val adminBadgeCount = pendingList.size + reportedList.size

    val filteredApproved = remember(approvedList, selectedCategory, searchQuery) {
        WallpaperUtils.filterApprovedWallpapers(approvedList, selectedCategory, searchQuery)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CosmicBg,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("wallpapers_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Wallpapers",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Community Anime Gallery",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlueSoft
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { uploadDialogOpen = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .height(40.dp)
                            .testTag("wallpapers_upload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = "Upload wallpaper",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Upload", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CosmicBg)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val tabTitles = remember(isAdmin, approvedList.size, myUploadsList.size, adminBadgeCount) {
                buildList {
                    add("Gallery (${approvedList.size})")
                    add("My Uploads (${myUploadsList.size})")
                    if (isAdmin) {
                        add(if (adminBadgeCount > 0) "Review ($adminBadgeCount)" else "Review")
                    }
                }
            }

            SecondaryTabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabTitles.lastIndex),
                containerColor = CosmicSurface,
                contentColor = ElectricBlueSoft
            ) {
                tabTitles.forEachIndexed { idx, label ->
                    val tag = when (idx) {
                        0 -> "wallpapers_tab_gallery"
                        1 -> "wallpapers_tab_my_uploads"
                        else -> "wallpapers_tab_review"
                    }
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == idx) Color.White else TextSecondary
                            )
                        },
                        modifier = Modifier.testTag(tag)
                    )
                }
            }

            when (selectedTab) {
                0 -> WallpaperGalleryTab(
                    state = approvedWallpapersState,
                    filteredItems = filteredApproved,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    onCategorySelected = { selectedCategory = it },
                    onSearchQueryChange = { searchQuery = it },
                    onWallpaperClick = { previewWallpaper = it },
                    onOpenUpload = { uploadDialogOpen = true }
                )

                1 -> MyWallpaperUploadsTab(
                    state = myWallpapersState,
                    onWallpaperClick = { previewWallpaper = it },
                    onDelete = onDelete,
                    onOpenUpload = { uploadDialogOpen = true }
                )

                2 -> if (isAdmin) {
                    AdminWallpaperReviewTab(
                        pendingState = pendingWallpapersState,
                        reportedState = reportedWallpapersState,
                        onPreview = { previewWallpaper = it },
                        onApprove = onApprove,
                        onRequestReject = { rejectTarget = it },
                        onInspectReports = { inspectReportsTarget = it },
                        onDismissReports = onDismissReports,
                        onDelete = onDelete
                    )
                }
            }
        }
    }

    val activePreview = previewWallpaper
    if (activePreview != null) {
        WallpaperPreviewDialog(
            wallpaper = activePreview,
            canDelete = activePreview.uploaderUid == currentUserId || isAdmin,
            onDismiss = { previewWallpaper = null },
            onDownload = {
                onDownload(activePreview)
            },
            onReport = {
                previewWallpaper = null
                reportTarget = activePreview
            },
            onDelete = {
                previewWallpaper = null
                onDelete(activePreview.id)
            }
        )
    }

    if (uploadDialogOpen) {
        WallpaperUploadDialog(
            isUploading = isUploadingWallpaper,
            onDismiss = { if (!isUploadingWallpaper) uploadDialogOpen = false },
            onSubmitUri = { title, animeTitle, category, uri ->
                onUploadFromUri(title, animeTitle, category, uri) {
                    uploadDialogOpen = false
                    selectedTab = 1
                }
            },
            onSubmitUrl = { title, animeTitle, category, url ->
                onUploadFromUrl(title, animeTitle, category, url) {
                    uploadDialogOpen = false
                    selectedTab = 1
                }
            }
        )
    }

    val activeReport = reportTarget
    if (activeReport != null) {
        WallpaperReportDialog(
            wallpaper = activeReport,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                onReport(activeReport, reason, details) {
                    reportTarget = null
                }
            }
        )
    }

    val activeReject = rejectTarget
    if (activeReject != null) {
        var reasonText by remember(activeReject.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = CosmicSurface,
            title = { Text("Reject Wallpaper", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Provide an optional reason for rejecting \"${activeReject.title}\":",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { if (it.length <= 200) reasonText = it },
                        label = { Text("Rejection reason (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CrimsonDanger,
                            unfocusedBorderColor = CosmicOutline
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReject(activeReject.id, reasonText)
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger, contentColor = Color(0xFF28050D))
                ) {
                    Text("Reject", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val inspectTarget = inspectReportsTarget
    if (inspectTarget != null) {
        val reports by remember(inspectTarget.id) {
            observeWallpaperReports(inspectTarget.id)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        AlertDialog(
            onDismissRequest = { inspectReportsTarget = null },
            containerColor = CosmicSurface,
            title = {
                Text(
                    text = "Reports for ${inspectTarget.title}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (reports.isEmpty()) {
                        Text(
                            text = "No detailed report entries loaded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        reports.forEach { report ->
                            Surface(
                                color = CosmicSurface2,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CosmicOutline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = report.reason,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrimsonDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (report.details.isNotBlank()) {
                                        Text(
                                            text = report.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "Reported by ${report.reporterName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectReportsTarget = null }) {
                    Text("Close", color = ElectricBlueSoft, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun WallpaperGalleryTab(
    state: UiState<List<WallpaperItem>>,
    filteredItems: List<WallpaperItem>,
    selectedCategory: WallpaperCategory,
    searchQuery: String,
    onCategorySelected: (WallpaperCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onWallpaperClick: (WallpaperItem) -> Unit,
    onOpenUpload: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search by title, anime, or creator...", color = TextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricBlueSoft)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CosmicSurface,
                    unfocusedContainerColor = CosmicSurface,
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = CosmicOutline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpapers_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallpaperCategory.entries.forEach { category ->
                    val active = selectedCategory == category
                    FilterChip(
                        selected = active,
                        onClick = { onCategorySelected(category) },
                        label = {
                            Text(
                                text = category.label,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CosmicSurface,
                            labelColor = TextSecondary,
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricBlueSoft
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            borderColor = CosmicOutline,
                            selectedBorderColor = ElectricBlue
                        )
                    )
                }
            }
        }

        when (state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricBlue)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        color = CrimsonDanger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            is UiState.Success -> {
                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = ElectricBlue.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Wallpaper,
                                        contentDescription = null,
                                        tint = ElectricBlueSoft,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (state.data.isEmpty()) {
                                    "No approved wallpapers yet"
                                } else {
                                    "No wallpapers match your filter"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Share your favorite anime art with the community. Approved uploads appear here for everyone!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Button(
                                onClick = onOpenUpload,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricBlue,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Upload Wallpaper", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredItems, key = { it.id }) { wallpaper ->
                            WallpaperGridCard(
                                wallpaper = wallpaper,
                                onClick = { onWallpaperClick(wallpaper) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperGridCard(
    wallpaper: WallpaperItem,
    onClick: () -> Unit
) {
    Surface(
        color = CosmicSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CosmicOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("wallpaper_card_${wallpaper.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
        ) {
            WallpaperImage(
                imageUrl = wallpaper.imageUrl,
                contentDescription = wallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Category pill
            Surface(
                color = CosmicBg.copy(alpha = 0.78f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = wallpaper.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlueSoft,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Bottom gradient info
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CosmicBg.copy(alpha = 0.88f),
                                CosmicBg.copy(alpha = 0.96f)
                            )
                        )
                    )
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = wallpaper.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = wallpaper.animeTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlueSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Downloads",
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = wallpaper.downloadsCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyWallpaperUploadsTab(
    state: UiState<List<WallpaperItem>>,
    onWallpaperClick: (WallpaperItem) -> Unit,
    onDelete: (String) -> Unit,
    onOpenUpload: () -> Unit
) {
    when (state) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricBlue)
            }
        }

        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(state.message, color = CrimsonDanger)
            }
        }

        is UiState.Success -> {
            if (state.data.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "You haven't uploaded any wallpapers yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Uploaded wallpapers will show in the gallery after admin approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onOpenUpload,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White)
                        ) {
                            Text("Upload Your First Wallpaper", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.data, key = { "my_${it.id}" }) { wp ->
                        val (statusColor, statusIcon) = when (wp.wallpaperStatus) {
                            WallpaperStatus.APPROVED -> EmeraldSuccess to Icons.Rounded.CheckCircle
                            WallpaperStatus.PENDING -> MythicGold to Icons.Rounded.HourglassTop
                            WallpaperStatus.REJECTED -> CrimsonDanger to Icons.Rounded.Close
                        }
                        Surface(
                            color = CosmicSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CosmicOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onWallpaperClick(wp) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                WallpaperImage(
                                    imageUrl = wp.imageUrl,
                                    contentDescription = wp.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 92.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = wp.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${wp.animeTitle} • ${wp.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = statusColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = statusIcon,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = wp.wallpaperStatus.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    if (wp.wallpaperStatus == WallpaperStatus.REJECTED && !wp.rejectionReason.isNullOrBlank()) {
                                        Text(
                                            text = "Reason: ${wp.rejectionReason}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonDanger
                                        )
                                    } else if (wp.wallpaperStatus == WallpaperStatus.APPROVED) {
                                        Text(
                                            text = "${wp.downloadsCount} downloads",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlueSoft
                                        )
                                    }
                                }
                                IconButton(onClick = { onDelete(wp.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete upload",
                                        tint = CrimsonDanger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWallpaperReviewTab(
    pendingState: UiState<List<WallpaperItem>>,
    reportedState: UiState<List<WallpaperItem>>,
    onPreview: (WallpaperItem) -> Unit,
    onApprove: (String) -> Unit,
    onRequestReject: (WallpaperItem) -> Unit,
    onInspectReports: (WallpaperItem) -> Unit,
    onDismissReports: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val pending = (pendingState as? UiState.Success)?.data.orEmpty()
    val reported = (reportedState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Pending Admin Approval (${pending.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (pending.isEmpty()) {
            item {
                Surface(
                    color = CosmicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CosmicOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "All caught up! No pending wallpapers right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(pending, key = { "pending_${it.id}" }) { wp ->
                Surface(
                    color = CosmicSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MythicGold.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPreview(wp) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WallpaperImage(
                                imageUrl = wp.imageUrl,
                                contentDescription = wp.title,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(wp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("${wp.animeTitle} • ${wp.category}", style = MaterialTheme.typography.bodySmall, color = ElectricBlueSoft)
                                Text("By ${wp.uploaderName} (Lv.${wp.uploaderLevel})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApprove(wp.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF04261B)),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRequestReject(wp) },
                                border = BorderStroke(1.dp, CrimsonDanger),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDanger),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Text("Reject", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Reported Wallpapers (${reported.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (reported.isEmpty()) {
            item {
                Surface(
                    color = CosmicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CosmicOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No reported wallpapers to review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(reported, key = { "reported_${it.id}" }) { wp ->
                Surface(
                    color = CosmicSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPreview(wp) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WallpaperImage(
                                imageUrl = wp.imageUrl,
                                contentDescription = wp.title,
                                modifier = Modifier
                                    .size(width = 64.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(wp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("${wp.reportsCount} report(s) • ${wp.animeTitle}", style = MaterialTheme.typography.bodySmall, color = CrimsonDanger, fontWeight = FontWeight.SemiBold)
                                Text("Uploaded by ${wp.uploaderName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onInspectReports(wp) },
                                border = BorderStroke(1.dp, ElectricBlue),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricBlueSoft),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text("Details", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onDismissReports(wp.id) },
                                border = BorderStroke(1.dp, EmeraldSuccess),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldSuccess),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text("Keep", maxLines = 1)
                            }
                            Button(
                                onClick = { onDelete(wp.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger, contentColor = Color(0xFF28050D)),
                                modifier = Modifier.weight(1f).height(42.dp)
                            ) {
                                Text("Remove", maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewDialog(
    wallpaper: WallpaperItem,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = CosmicSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CosmicOutline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .background(CosmicBg)
                ) {
                    WallpaperImage(
                        imageUrl = wallpaper.imageUrl,
                        contentDescription = wallpaper.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(CosmicBg.copy(alpha = 0.78f))
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White)
                    }
                    Surface(
                        color = CosmicBg.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = wallpaper.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlueSoft,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = wallpaper.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${wallpaper.animeTitle} • ${wallpaper.downloadsCount} downloads",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlueSoft
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarImage(
                            photoUrl = wallpaper.uploaderPhotoUrl,
                            displayName = wallpaper.uploaderName,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(1.dp, ElectricBlue, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wallpaper.uploaderName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            RankBadge(level = wallpaper.uploaderLevel.toInt().coerceAtLeast(1), compact = true)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallpaper_download_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download", fontWeight = FontWeight.Bold)
                        }

                        if (wallpaper.wallpaperStatus == WallpaperStatus.APPROVED) {
                            OutlinedButton(
                                onClick = onReport,
                                border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDanger),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wallpaper_report_button")
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = "Report", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Report", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (canDelete) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .border(1.dp, CosmicOutline, RoundedCornerShape(14.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete wallpaper",
                                    tint = CrimsonDanger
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
private fun WallpaperUploadDialog(
    isUploading: Boolean,
    onDismiss: () -> Unit,
    onSubmitUri: (String, String, WallpaperCategory, Uri) -> Unit,
    onSubmitUrl: (String, String, WallpaperCategory, String) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var animeTitle by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(WallpaperCategory.MOBILE) }
    var useDirectUrl by rememberSaveable { mutableStateOf(false) }
    var directUrl by rememberSaveable { mutableStateOf("") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
        }
    }

    val validationError = remember(title, animeTitle, useDirectUrl, directUrl, selectedUri) {
        when {
            title.trim().length < 2 -> "Enter a title (min 2 chars)"
            animeTitle.trim().isEmpty() -> "Enter the anime name"
            useDirectUrl && (!directUrl.trim().startsWith("https://") || directUrl.trim().length < 12) ->
                "Enter a valid https:// image URL"
            !useDirectUrl && selectedUri == null -> "Pick an image from your gallery"
            else -> null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = CosmicSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CosmicOutline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upload Wallpaper",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    IconButton(onClick = onDismiss, enabled = !isUploading) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                // Clear helper note about admin approval
                Surface(
                    color = ElectricBlue.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Uploaded wallpapers will show in the gallery after admin approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Toggle Photo Picker vs HTTPS URL
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useDirectUrl,
                        onClick = { useDirectUrl = false },
                        leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Device Photo") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricBlueSoft
                        )
                    )
                    FilterChip(
                        selected = useDirectUrl,
                        onClick = { useDirectUrl = true },
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("HTTPS Link") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricBlueSoft
                        )
                    )
                }

                if (!useDirectUrl) {
                    Surface(
                        color = CosmicSurface2,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (selectedUri != null) ElectricBlue else CosmicOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(164.dp)
                            .clickable(enabled = !isUploading) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            val uri = selectedUri
                            if (uri != null) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected wallpaper preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = CosmicBg.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "Change Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = ElectricBlueSoft,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Tap to choose wallpaper from gallery",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = directUrl,
                        onValueChange = { if (it.length <= 600) directUrl = it },
                        label = { Text("Direct HTTPS Image URL") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Wallpaper Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = animeTitle,
                    onValueChange = { if (it.length <= 120) animeTitle = it },
                    label = { Text("Anime Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WallpaperCategory.UPLOAD_CATEGORIES.forEach { itemCategory ->
                            val selected = category == itemCategory
                            FilterChip(
                                selected = selected,
                                onClick = { category = itemCategory },
                                label = { Text(itemCategory.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricBlueSoft
                                )
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        if (useDirectUrl) {
                            onSubmitUrl(title, animeTitle, category, directUrl)
                        } else {
                            selectedUri?.let { uri ->
                                onSubmitUri(title, animeTitle, category, uri)
                            }
                        }
                    },
                    enabled = validationError == null && !isUploading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wallpaper_submit_upload_button")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Submitting...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Submit for Approval", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperReportDialog(
    wallpaper: WallpaperItem,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(WallpaperUtils.REPORT_REASONS.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicSurface,
        title = {
            Text(
                text = "Report Wallpaper",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Why are you reporting \"${wallpaper.title}\"?",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                WallpaperUtils.REPORT_REASONS.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReason = reason }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = CrimsonDanger)
                        )
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 300) details = it },
                    label = { Text("Additional details (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonDanger, contentColor = Color(0xFF28050D))
            ) {
                Text("Submit Report", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
