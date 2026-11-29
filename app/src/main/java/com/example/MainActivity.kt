package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UserProfile
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.data.repository.AniTrackRepository
import com.example.domain.RankSystem
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.AvatarImage
import com.example.ui.components.LevelUpPillToast
import com.example.ui.components.RankBadge
import com.example.ui.components.RankChangeOverlay
import com.example.ui.components.UsernamePickerDialog
import com.example.ui.components.WelcomeOverlay
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AnimeDetailDialog
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicProfileDialog
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.AccentPink
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.AniTrackTheme
import com.example.ui.viewmodel.AniTrackViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_BROWSE = "browse"
const val ROUTE_WATCHLIST = "watchlist"
const val ROUTE_COMMUNITY = "community"
const val ROUTE_PROFILE = "profile"
const val ROUTE_ADMIN = "admin"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AniTrackTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            AniTrackMainShell(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AniTrackMainShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AniTrackViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val rankPrefs = app.getSharedPreferences("anitrack_fx", Context.MODE_PRIVATE)
                AniTrackViewModel(AniTrackRepository(db), currentUserId, rankPrefs)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val continueWatchingState by viewModel.continueWatchingState.collectAsStateWithLifecycle()
    val myWatchlistPageState by viewModel.myWatchlistPageState.collectAsStateWithLifecycle()
    val publicWatchlistPageState by viewModel.publicWatchlistPageState.collectAsStateWithLifecycle()
    val selectedAnimeEntry by viewModel.selectedAnimeEntry.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val myFavoritesState by viewModel.myFavoritesState.collectAsStateWithLifecycle()
    val myFollowing by viewModel.myFollowingState.collectAsStateWithLifecycle()
    val noticesState by viewModel.noticesState.collectAsStateWithLifecycle()
    val catalogPicksState by viewModel.catalogPicksState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfigState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()

    val airingState by viewModel.airingState.collectAsStateWithLifecycle()
    val popularState by viewModel.popularState.collectAsStateWithLifecycle()
    val topRatedState by viewModel.topRatedState.collectAsStateWithLifecycle()
    val upcomingState by viewModel.upcomingState.collectAsStateWithLifecycle()
    val catalogMetadataById by viewModel.catalogMetadataById.collectAsStateWithLifecycle()
    val recommendedGenreState by viewModel.recommendedGenreState.collectAsStateWithLifecycle()
    val browseUiState by viewModel.browseUiState.collectAsStateWithLifecycle()

    val selectedMedia by viewModel.selectedMedia.collectAsStateWithLifecycle()
    val canNavigateDetailBack by viewModel.canNavigateDetailBack.collectAsStateWithLifecycle()
    val charactersState by viewModel.charactersState.collectAsStateWithLifecycle()
    val streamingLinksState by viewModel.streamingLinksState.collectAsStateWithLifecycle()
    val selectedPublicUser by viewModel.selectedPublicUser.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val welcomeEvent by viewModel.welcomeEvent.collectAsStateWithLifecycle()
    val rankChangeEvent by viewModel.rankChangeEvent.collectAsStateWithLifecycle()
    val levelUpEvent by viewModel.levelUpEvent.collectAsStateWithLifecycle()
    val usernameDialogState by viewModel.usernameDialogState.collectAsStateWithLifecycle()
    val isUpdatingPhoto by viewModel.isUpdatingPhoto.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    var headerSearchOpen by rememberSaveable { mutableStateOf(false) }
    var headerQuery by rememberSaveable { mutableStateOf("") }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun submitHeaderSearch() {
        val clean = headerQuery.trim()
        headerSearchOpen = false
        viewModel.searchBrowse(clean)
        navigateToTab(ROUTE_BROWSE)
    }

    val tabs = remember(viewModel.isAdmin) {
        buildList {
            add(NavTab(ROUTE_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home))
            add(NavTab(ROUTE_BROWSE, "Browse", Icons.Rounded.Explore, Icons.Outlined.Explore))
            add(NavTab(ROUTE_WATCHLIST, "List", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks))
            add(NavTab(ROUTE_COMMUNITY, "Social", Icons.Rounded.Forum, Icons.Outlined.Forum))
            add(NavTab(ROUTE_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person))
            if (viewModel.isAdmin) {
                add(NavTab(ROUTE_ADMIN, "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings))
            }
        }
    }

    val activeProfile = (profileState as? UiState.Success)?.data
    val activeLevel = (activeProfile?.level ?: 1L).toInt().coerceIn(1, RankSystem.MAX_LEVEL)
    val activePrestige = (activeProfile?.prestige ?: 0L).toInt().coerceAtLeast(0)
    val statusByAnimeId = activeProfile?.idx.orEmpty()
    val statusCnt = activeProfile?.statusCnt.orEmpty()
    val viewerGenreCnt = activeProfile?.genreCnt.orEmpty()
    val favAnimeIds = remember(activeProfile?.favAnime) {
        activeProfile?.favAnime?.map { it.id.toInt() }?.toSet().orEmpty()
    }
    val fallbackProfile = activeProfile ?: UserProfile(
        id = currentUserId,
        uid = currentUserId,
        displayName = Firebase.auth.currentUser?.displayName ?: "Otaku",
        photoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
    )

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            if (headerSearchOpen) {
                                OutlinedTextField(
                                    value = headerQuery,
                                    onValueChange = { headerQuery = it },
                                    placeholder = { Text("Search anime...", maxLines = 1) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { submitHeaderSearch() }),
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            if (headerQuery.isNotEmpty()) {
                                                headerQuery = ""
                                            } else {
                                                headerSearchOpen = false
                                            }
                                        }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Close search")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AccentViolet,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("header_search_input")
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (viewModel.isAdmin) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            color = AccentPink.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "ADMIN",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AccentPink,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(end = 10.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (headerSearchOpen) {
                                            submitHeaderSearch()
                                        } else {
                                            headerQuery = browseUiState.query
                                            headerSearchOpen = true
                                        }
                                    },
                                    modifier = Modifier.testTag("header_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search anime",
                                        tint = AccentViolet
                                    )
                                }
                                if (!headerSearchOpen) {
                                    RankBadge(level = activeLevel, prestige = activePrestige, compact = true)
                                    AvatarImage(
                                        photoUrl = activeProfile?.photoUrl ?: fallbackProfile.photoUrl,
                                        displayName = fallbackProfile.displayName,
                                        contentDescription = "Your profile avatar",
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, AccentViolet, CircleShape)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            tabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    profile = activeProfile,
                                    airingState = airingState,
                                    popularState = popularState,
                                    topRatedState = topRatedState,
                                    upcomingState = upcomingState,
                                    continueWatchingState = continueWatchingState,
                                    recommendedGenreState = recommendedGenreState,
                                    catalogMetadataById = catalogMetadataById,
                                    statusByAnimeId = statusByAnimeId,
                                    noticesState = noticesState,
                                    catalogPicksState = catalogPicksState,
                                    appConfig = appConfig,
                                    onAnimeClick = { viewModel.selectMedia(it) },
                                    onIncrementEpisode = viewModel::incrementEpisode,
                                    onRetryCatalog = { viewModel.loadInitialCatalog(force = true) },
                                    onQuickGenreClick = { genreId ->
                                        viewModel.selectGenre(genreId)
                                        navigateToTab(ROUTE_BROWSE)
                                    },
                                    onBrowseAllClick = { navigateToTab(ROUTE_BROWSE) }
                                )
                            }
                            composable(ROUTE_BROWSE) {
                                BrowseScreen(
                                    browseUiState = browseUiState,
                                    statusByAnimeId = statusByAnimeId,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSearchSubmit = { viewModel.searchBrowse() },
                                    onGenreSelected = viewModel::selectGenre,
                                    onLoadMore = viewModel::loadMoreBrowse,
                                    onAnimeClick = { viewModel.selectMedia(it) }
                                )
                            }
                            composable(ROUTE_WATCHLIST) {
                                WatchlistScreen(
                                    watchlistPageState = myWatchlistPageState,
                                    statusCnt = statusCnt,
                                    catalogMetadataById = catalogMetadataById,
                                    onSelectFilter = viewModel::selectWatchlistFilter,
                                    onLoadMore = viewModel::loadMoreMyWatchlist,
                                    onRetry = viewModel::retryMyWatchlist,
                                    onIncrementEpisode = viewModel::incrementEpisode,
                                    onRemoveEntry = viewModel::removeFromWatchlist,
                                    onAnimeClick = { viewModel.selectMedia(it) }
                                )
                            }
                            composable(ROUTE_COMMUNITY) {
                                CommunityScreen(
                                    activeProfile = fallbackProfile,
                                    postsState = postsState,
                                    leaderboardState = leaderboardState,
                                    followingUids = myFollowing,
                                    currentUserId = currentUserId,
                                    isAdmin = viewModel.isAdmin,
                                    observePostLiked = viewModel::observePostLiked,
                                    observePostComments = viewModel::observePostComments,
                                    onCreatePost = { text ->
                                        viewModel.createPost(
                                            profile = fallbackProfile,
                                            type = "text",
                                            text = text
                                        )
                                    },
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::toggleLike,
                                    onAddComment = { postId, text ->
                                        viewModel.addComment(postId, fallbackProfile, text)
                                    },
                                    onDeleteComment = viewModel::deleteComment,
                                    onOpenAnimeFromFeed = { animeId, title, coverUrl ->
                                        viewModel.selectMedia(
                                            AniListMedia(
                                                id = animeId,
                                                title = AniListTitle(english = title),
                                                coverImage = AniListCoverImage(
                                                    large = coverUrl,
                                                    extraLarge = coverUrl
                                                )
                                            )
                                        )
                                    },
                                    onOpenPublicProfile = viewModel::openPublicProfile,
                                    onToggleFollow = { targetUid, currentlyFollowing ->
                                        viewModel.toggleFollow(targetUid, fallbackProfile, currentlyFollowing)
                                    }
                                )
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    profileState = profileState,
                                    favoritesState = myFavoritesState,
                                    isAdmin = viewModel.isAdmin,
                                    isUpdatingPhoto = isUpdatingPhoto,
                                    hasGooglePhoto = Firebase.auth.currentUser?.photoUrl != null,
                                    onPhotoSelected = { uri -> viewModel.updateProfilePhotoFromUri(context, uri) },
                                    onResetToGooglePhoto = viewModel::resetProfilePhotoToGoogle,
                                    onOpenUsernamePicker = { currentName ->
                                        viewModel.openUsernamePicker(currentName, isFirstTime = false)
                                    },
                                    onUpdateBio = viewModel::updateBio,
                                    onAnimeClick = { viewModel.selectMedia(it) },
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }
                            if (viewModel.isAdmin) {
                                composable(ROUTE_ADMIN) {
                                    AdminScreen(
                                        adminUsersState = adminUsersState,
                                        noticesState = noticesState,
                                        catalogPicksState = catalogPicksState,
                                        postsState = postsState,
                                        appConfig = appConfig,
                                        onPublishAppVersion = viewModel::publishAppVersion,
                                        onPublishNotice = viewModel::publishAdminNotice,
                                        onDeleteNotice = viewModel::deleteAdminNotice,
                                        onPublishCatalogPick = viewModel::publishCatalogPick,
                                        onDeleteCatalogPick = viewModel::deleteCatalogPick,
                                        onUpdateUserStatus = viewModel::updateUserStatus
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val publicUser = selectedPublicUser
        if (publicUser != null) {
            val isFollowing = publicUser.uid in myFollowing
            PublicProfileDialog(
                user = publicUser,
                isMe = publicUser.uid == currentUserId,
                isFollowing = isFollowing,
                viewerGenreCnt = viewerGenreCnt,
                publicWatchlistState = publicWatchlistPageState,
                publicFavoritesFlow = remember(publicUser.uid) { viewModel.observePublicFavorites(publicUser.uid) },
                publicFollowersFlow = remember(publicUser.uid) { viewModel.observePublicFollowers(publicUser.uid) },
                onLoadMoreWatchlist = viewModel::loadMorePublicWatchlist,
                onRetryWatchlist = viewModel::retryPublicWatchlist,
                onDismiss = { viewModel.openPublicProfile(null) },
                onToggleFollow = { viewModel.toggleFollow(publicUser.uid, fallbackProfile, isFollowing) },
                onAnimeClick = { viewModel.selectMedia(it) }
            )
        }

        val detailMedia = selectedMedia
        if (detailMedia != null) {
            val favCharIds = remember(myFavoritesState) {
                (myFavoritesState as? UiState.Success)?.data?.map { it.charId.toInt() }?.toSet().orEmpty()
            }
            AnimeDetailDialog(
                media = detailMedia,
                existingEntry = selectedAnimeEntry,
                charactersState = charactersState,
                streamingLinksState = streamingLinksState,
                reviewsFlow = remember(detailMedia.id) { viewModel.observeAnimeReviews(detailMedia.id) },
                favoriteCharIds = favCharIds,
                isFavAnime = detailMedia.id in favAnimeIds,
                canNavigateBack = canNavigateDetailBack,
                currentUserId = currentUserId,
                isAdmin = viewModel.isAdmin,
                observePostLiked = viewModel::observePostLiked,
                observePostComments = viewModel::observePostComments,
                onDismiss = { viewModel.selectMedia(null) },
                onNavigateBack = viewModel::navigateDetailBack,
                onOpenRelatedAnime = viewModel::openRelatedMedia,
                onBlockedEpisodeTap = viewModel::notifyUnairedEpisodeBlocked,
                onSaveWatchlist = { status, eps, score ->
                    viewModel.saveWatchlistEntry(
                        animeId = detailMedia.id,
                        title = detailMedia.displayTitle,
                        coverUrl = detailMedia.coverImage?.extraLarge ?: detailMedia.coverImage?.large,
                        status = status,
                        episodesWatched = eps,
                        totalEpisodes = detailMedia.episodes ?: 0,
                        score = score,
                        genres = detailMedia.genres
                    )
                },
                onRemoveWatchlist = viewModel::removeFromWatchlist,
                onToggleFavoriteAnime = { viewModel.toggleFavoriteAnime(detailMedia) },
                onToggleFavoriteChar = { ch, currentlyFav ->
                    viewModel.toggleFavoriteCharacter(
                        character = ch,
                        animeId = detailMedia.id,
                        animeTitle = detailMedia.displayTitle,
                        currentlyFavorited = currentlyFav
                    )
                },
                onSubmitStructuredReview = { story, sound, art, body, spoiler ->
                    viewModel.submitAnimeReview(
                        profile = fallbackProfile,
                        animeId = detailMedia.id,
                        animeTitle = detailMedia.displayTitle,
                        animeCoverUrl = detailMedia.coverImage?.large ?: detailMedia.coverImage?.extraLarge,
                        story = story,
                        sound = sound,
                        art = art,
                        text = body,
                        spoiler = spoiler
                    )
                },
                onDeletePost = viewModel::deletePost,
                onToggleLike = viewModel::toggleLike,
                onAddComment = { postId, commentText ->
                    viewModel.addComment(postId, fallbackProfile, commentText)
                },
                onDeleteComment = viewModel::deleteComment
            )
        }

        LevelUpPillToast(level = levelUpEvent)

        welcomeEvent?.let { evt ->
            WelcomeOverlay(
                displayName = evt.displayName,
                isFirstTime = evt.isFirstTime,
                onDismiss = viewModel::dismissWelcome
            )
        }

        rankChangeEvent?.let { evt ->
            RankChangeOverlay(
                fromLevel = evt.fromLevel,
                toLevel = evt.toLevel,
                onDismiss = viewModel::dismissRankChange
            )
        }

        usernameDialogState?.let { dialog ->
            UsernamePickerDialog(
                initialName = dialog.initialName,
                isFirstTime = dialog.isFirstTime,
                isSaving = dialog.isSaving,
                errorMessage = dialog.errorMessage,
                onClearError = viewModel::clearUsernameError,
                onSave = viewModel::submitClaimUsername,
                onDismiss = viewModel::dismissUsernamePicker
            )
        }
    }
}
