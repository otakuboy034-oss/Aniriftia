package com.example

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import coil.compose.AsyncImage
import com.example.data.model.UserProfile
import com.example.data.repository.AniTrackRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.RankBadge
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AnimeDetailDialog
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.AniTrackTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.viewmodel.AniTrackViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DISCOVER = "discover"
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
                AniTrackViewModel(AniTrackRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val watchlistState by viewModel.watchlistState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val noticesState by viewModel.noticesState.collectAsStateWithLifecycle()
    val catalogPicksState by viewModel.catalogPicksState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val selectedMedia by viewModel.selectedMedia.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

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

    val tabs = remember(viewModel.isAdmin) {
        buildList {
            add(NavTab(ROUTE_DISCOVER, "Discover", Icons.Rounded.Explore, Icons.Outlined.Explore))
            add(NavTab(ROUTE_WATCHLIST, "Watchlist", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks))
            add(NavTab(ROUTE_COMMUNITY, "Arena", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard))
            add(NavTab(ROUTE_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person))
            if (viewModel.isAdmin) {
                add(NavTab(ROUTE_ADMIN, "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings))
            }
        }
    }

    val activeProfile = (profileState as? UiState.Success)?.data
    val activeLevel = (activeProfile?.level ?: 1L).toInt().coerceIn(1, 1000)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (viewModel.isAdmin) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = NeonMagenta.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "ADMIN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonMagenta,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            RankBadge(level = activeLevel, compact = true)
                            if (!activeProfile?.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = activeProfile?.photoUrl,
                                    contentDescription = "Your profile avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, NeonCyan, CircleShape)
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
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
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
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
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
                        startDestination = ROUTE_DISCOVER
                    ) {
                        composable(ROUTE_DISCOVER) {
                            DiscoverScreen(
                                discoverState = discoverState,
                                noticesState = noticesState,
                                catalogPicksState = catalogPicksState,
                                searchQuery = searchQuery,
                                selectedSort = selectedSort,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSearchSubmit = { viewModel.loadDiscover() },
                                onSortSelected = { sort -> viewModel.loadDiscover(sort = sort) },
                                onAnimeClick = viewModel::selectMedia
                            )
                        }
                        composable(ROUTE_WATCHLIST) {
                            WatchlistScreen(
                                watchlistState = watchlistState,
                                onIncrementEpisode = viewModel::incrementEpisode,
                                onRemoveEntry = viewModel::removeFromWatchlist
                            )
                        }
                        composable(ROUTE_COMMUNITY) {
                            CommunityScreen(
                                leaderboardState = leaderboardState,
                                reviewsState = reviewsState,
                                currentUserId = currentUserId,
                                isAdmin = viewModel.isAdmin,
                                onDeleteReview = viewModel::deleteReview
                            )
                        }
                        composable(ROUTE_PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                isAdmin = viewModel.isAdmin,
                                onUpdateCustomTitle = viewModel::updateCustomTitle,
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
                                    reviewsState = reviewsState,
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

    val detailMedia = selectedMedia
    if (detailMedia != null) {
        val currentWatchlist = (watchlistState as? UiState.Success)?.data.orEmpty()
        val existingEntry = currentWatchlist.firstOrNull { it.animeId.toInt() == detailMedia.id }
        val fallbackProfile = activeProfile ?: UserProfile(
            id = currentUserId,
            uid = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName ?: "Otaku",
            email = Firebase.auth.currentUser?.email ?: "",
            photoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
        )
        AnimeDetailDialog(
            media = detailMedia,
            existingEntry = existingEntry,
            onDismiss = { viewModel.selectMedia(null) },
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
            onSubmitReview = { rating, body ->
                viewModel.submitReview(
                    profile = fallbackProfile,
                    animeId = detailMedia.id,
                    animeTitle = detailMedia.displayTitle,
                    animeCoverUrl = detailMedia.coverImage?.large,
                    rating = rating,
                    body = body
                )
            }
        )
    }
}
