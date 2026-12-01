package com.example.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminNotice
import com.example.data.model.AppConfig
import com.example.data.model.CatalogPick
import com.example.data.model.CommunityPost
import com.example.data.model.FavoriteCharacter
import com.example.data.model.FollowerEntry
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PostComment
import com.example.data.model.UserProfile
import com.example.data.model.WallpaperCategory
import com.example.data.model.WallpaperItem
import com.example.data.model.WallpaperReport
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListCoverImage
import com.example.data.network.AniListMedia
import com.example.data.network.AniListTitle
import com.example.data.network.AnimeCharacterItem
import com.example.data.network.JikanGenres
import com.example.data.network.RelatedAnimeItem
import com.example.data.network.StreamingLink
import com.example.data.repository.AniTrackRepository
import com.example.domain.AnimeEpisodeUtils
import com.example.domain.RankSystem
import com.example.ui.components.encodeAvatarUriToDataUrl
import com.example.ui.components.encodeWallpaperUriToDataUrl
import com.example.ui.components.saveWallpaperToDevice
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WelcomeEvent(
    val displayName: String,
    val isFirstTime: Boolean
)

data class RankChangeEvent(
    val fromLevel: Int,
    val toLevel: Int
)

data class UsernameDialogState(
    val initialName: String,
    val isFirstTime: Boolean,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class RecommendedGenreRow(
    val genre: String,
    val items: List<AniListMedia>
)

data class CatalogLoadingState(
    val progress: Float = 0f,
    val statusText: String = "Loading anime catalog..."
)

data class BrowseUiState(
    val items: List<AniListMedia> = emptyList(),
    val query: String = "",
    val selectedGenreId: Int = 0,
    val nextPage: Int = 1,
    val hasMore: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

data class WatchlistPageUiState(
    val selectedFilter: WatchStatus? = null,
    val items: List<WatchlistEntry> = emptyList(),
    val hasMore: Boolean = false,
    val isInitialLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

data class PublicWatchlistPageUiState(
    val targetUid: String = "",
    val items: List<WatchlistEntry> = emptyList(),
    val hasMore: Boolean = false,
    val isInitialLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class AniTrackViewModel(
    private val repository: AniTrackRepository,
    private val currentUserId: String,
    private val rankPrefs: SharedPreferences? = null
) : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    val isAdmin: Boolean
        get() {
            val user = auth.currentUser ?: return false
            return user.isEmailVerified &&
                user.email?.equals(RankSystem.ADMIN_EMAIL, ignoreCase = true) == true
        }

    // --- Real-Time Firestore Streams ---
    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val continueWatchingState: StateFlow<UiState<List<WatchlistEntry>>> = repository.observeContinueWatching(currentUserId)
        .map<List<WatchlistEntry>, UiState<List<WatchlistEntry>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load continue watching")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _myWatchlistPageState = MutableStateFlow(WatchlistPageUiState())
    val myWatchlistPageState: StateFlow<WatchlistPageUiState> = _myWatchlistPageState.asStateFlow()

    private val _publicWatchlistPageState = MutableStateFlow(PublicWatchlistPageUiState())
    val publicWatchlistPageState: StateFlow<PublicWatchlistPageUiState> = _publicWatchlistPageState.asStateFlow()

    private val _selectedAnimeEntry = MutableStateFlow<WatchlistEntry?>(null)
    val selectedAnimeEntry: StateFlow<WatchlistEntry?> = _selectedAnimeEntry.asStateFlow()

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard(currentUserId)
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load leaderboard")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val postsState: StateFlow<UiState<List<CommunityPost>>> = repository.observePosts(currentUserId)
        .map<List<CommunityPost>, UiState<List<CommunityPost>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load community feed")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myFavoritesState: StateFlow<UiState<List<FavoriteCharacter>>> = repository.observeFavorites(currentUserId, currentUserId)
        .map<List<FavoriteCharacter>, UiState<List<FavoriteCharacter>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load favorites")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myFollowingState: StateFlow<Set<String>> = repository.observeFollowing(currentUserId)
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val noticesState: StateFlow<UiState<List<AdminNotice>>> = repository.observeNotices(currentUserId)
        .map<List<AdminNotice>, UiState<List<AdminNotice>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load notices")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val catalogPicksState: StateFlow<UiState<List<CatalogPick>>> = repository.observeCatalogPicks(currentUserId)
        .map<List<CatalogPick>, UiState<List<CatalogPick>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load featured picks")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val appConfigState: StateFlow<AppConfig?> = repository.observeAppConfig(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = if (isAdmin) {
        repository.observeAllUsersForAdmin(currentUserId)
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { emit(unwrapStreamError(it, "Failed to load users")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    } else {
        MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val approvedWallpapersState: StateFlow<UiState<List<WallpaperItem>>> = repository.observeApprovedWallpapers(currentUserId)
        .map<List<WallpaperItem>, UiState<List<WallpaperItem>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load wallpapers")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myWallpapersState: StateFlow<UiState<List<WallpaperItem>>> = repository.observeMyWallpapers(currentUserId)
        .map<List<WallpaperItem>, UiState<List<WallpaperItem>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load your uploads")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val pendingWallpapersState: StateFlow<UiState<List<WallpaperItem>>> = if (isAdmin) {
        repository.observePendingWallpapersForAdmin(currentUserId)
            .map<List<WallpaperItem>, UiState<List<WallpaperItem>>> { UiState.Success(it) }
            .catch { emit(unwrapStreamError(it, "Failed to load pending wallpapers")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    } else {
        MutableStateFlow<UiState<List<WallpaperItem>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val reportedWallpapersState: StateFlow<UiState<List<WallpaperItem>>> = if (isAdmin) {
        repository.observeReportedWallpapersForAdmin(currentUserId)
            .map<List<WallpaperItem>, UiState<List<WallpaperItem>>> { UiState.Success(it) }
            .catch { emit(unwrapStreamError(it, "Failed to load reported wallpapers")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    } else {
        MutableStateFlow<UiState<List<WallpaperItem>>>(UiState.Success(emptyList())).asStateFlow()
    }

    private val _isUploadingWallpaper = MutableStateFlow(false)
    val isUploadingWallpaper: StateFlow<Boolean> = _isUploadingWallpaper.asStateFlow()

    // --- Home 4-Row Catalog (6h Cache) + Paginated Jikan Browse ---
    private val _airingState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val airingState: StateFlow<UiState<List<AniListMedia>>> = _airingState.asStateFlow()

    private val _popularState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val popularState: StateFlow<UiState<List<AniListMedia>>> = _popularState.asStateFlow()

    private val _topRatedState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val topRatedState: StateFlow<UiState<List<AniListMedia>>> = _topRatedState.asStateFlow()

    private val _upcomingState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val upcomingState: StateFlow<UiState<List<AniListMedia>>> = _upcomingState.asStateFlow()

    private val _catalogMetadataById = MutableStateFlow<Map<Int, AniListMedia>>(emptyMap())
    val catalogMetadataById: StateFlow<Map<Int, AniListMedia>> = _catalogMetadataById.asStateFlow()

    private val _recommendedGenreState = MutableStateFlow<RecommendedGenreRow?>(null)
    val recommendedGenreState: StateFlow<RecommendedGenreRow?> = _recommendedGenreState.asStateFlow()

    private val _catalogLoadingState = MutableStateFlow(CatalogLoadingState())
    val catalogLoadingState: StateFlow<CatalogLoadingState> = _catalogLoadingState.asStateFlow()

    private val _browseUiState = MutableStateFlow(BrowseUiState())
    val browseUiState: StateFlow<BrowseUiState> = _browseUiState.asStateFlow()

    private val _selectedMedia = MutableStateFlow<AniListMedia?>(null)
    val selectedMedia: StateFlow<AniListMedia?> = _selectedMedia.asStateFlow()

    private val _canNavigateDetailBack = MutableStateFlow(false)
    val canNavigateDetailBack: StateFlow<Boolean> = _canNavigateDetailBack.asStateFlow()

    private val _charactersState = MutableStateFlow<UiState<List<AnimeCharacterItem>>>(UiState.Success(emptyList()))
    val charactersState: StateFlow<UiState<List<AnimeCharacterItem>>> = _charactersState.asStateFlow()

    private val _streamingLinksState = MutableStateFlow<UiState<List<StreamingLink>>>(UiState.Success(emptyList()))
    val streamingLinksState: StateFlow<UiState<List<StreamingLink>>> = _streamingLinksState.asStateFlow()

    private val _selectedPublicUser = MutableStateFlow<LeaderboardEntry?>(null)
    val selectedPublicUser: StateFlow<LeaderboardEntry?> = _selectedPublicUser.asStateFlow()

    private val _publicUserState = MutableStateFlow<UiState<LeaderboardEntry>>(UiState.Loading)
    val publicUserState: StateFlow<UiState<LeaderboardEntry>> = _publicUserState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // --- FX & Username Modal State ---
    private val _welcomeEvent = MutableStateFlow<WelcomeEvent?>(null)
    val welcomeEvent: StateFlow<WelcomeEvent?> = _welcomeEvent.asStateFlow()

    private val _rankChangeEvent = MutableStateFlow<RankChangeEvent?>(null)
    val rankChangeEvent: StateFlow<RankChangeEvent?> = _rankChangeEvent.asStateFlow()

    private val _levelUpEvent = MutableStateFlow<Int?>(null)
    val levelUpEvent: StateFlow<Int?> = _levelUpEvent.asStateFlow()

    private val _usernameDialogState = MutableStateFlow<UsernameDialogState?>(null)
    val usernameDialogState: StateFlow<UsernameDialogState?> = _usernameDialogState.asStateFlow()

    private val _isUpdatingPhoto = MutableStateFlow(false)
    val isUpdatingPhoto: StateFlow<Boolean> = _isUpdatingPhoto.asStateFlow()

    private var lastHandledRankStateKey: String? = null
    private var rankStateWriteInFlight = false
    private var welcomeShownForSession = false
    private var browseSeq: Long = 0L
    private val seenBrowseIds = mutableSetOf<Int>()
    private var myWatchlistCursor: DocumentSnapshot? = null
    private var myWatchlistSeq: Long = 0L
    private val seenMyWatchlistIds = mutableSetOf<Long>()
    private var publicWatchlistCursor: DocumentSnapshot? = null
    private var publicWatchlistSeq: Long = 0L
    private val seenPublicWatchlistIds = mutableSetOf<Long>()
    private var publicUserJob: Job? = null
    private var activePublicUserId: String? = null
    private val mediaBackStack = ArrayDeque<AniListMedia>()
    private var detailSeq: Long = 0L
    private var recSeq: Long = 0L
    private var lastRecGenre: String? = null

    init {
        bootstrapSession()
        loadMyWatchlist(reset = true)
        loadInitialCatalog(force = false)
        loadBrowse(reset = true)
        observeRankChanges()
        observePersonalizedRecommendations()
    }

    private fun bootstrapSession() {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            repository.ensureUserProfileAndSync(user)
                .onSuccess { bootstrap ->
                    if (!welcomeShownForSession) {
                        welcomeShownForSession = true
                        _welcomeEvent.value = WelcomeEvent(
                            displayName = bootstrap.profile.displayName,
                            isFirstTime = bootstrap.isNewUser
                        )
                    }
                    checkRankAndLevel(bootstrap.profile)
                    if (!bootstrap.profile.statsMigrated) {
                        if (bootstrap.profile.animeCount > 0L || bootstrap.profile.episodes > 0L) {
                            _toastMessage.value = "Upgrading your list…"
                        }
                        repository.migrateStatsCountersIfNeeded(user.uid)
                            .onSuccess { migratedExisting ->
                                if (migratedExisting) {
                                    loadMyWatchlist(reset = true)
                                }
                            }
                    }
                    if (bootstrap.isNewUser || !bootstrap.profile.nameSet) {
                        delay(2900)
                        if (_usernameDialogState.value == null) {
                            _usernameDialogState.value = UsernameDialogState(
                                initialName = bootstrap.profile.displayName,
                                isFirstTime = true
                            )
                        }
                    }
                }
                .onFailure { e ->
                    Log.w(TAG, "Profile bootstrap failed", e)
                }
        }
    }

    private fun observeRankChanges() {
        viewModelScope.launch {
            profileState.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                checkRankAndLevel(profile)
            }
        }
    }

    private fun persistRankNotificationSilently(lvl: Int, rankId: String) {
        if (rankStateWriteInFlight) return
        rankStateWriteInFlight = true
        viewModelScope.launch {
            try {
                repository.saveRankNotificationState(
                    rankVersion = RankSystem.RANK_VERSION,
                    lastNotifiedLevel = lvl,
                    lastNotifiedRank = rankId
                )
            } finally {
                rankStateWriteInFlight = false
            }
        }
        rankPrefs?.edit()
            ?.putString("rank_id_$currentUserId", rankId)
            ?.putInt("rank_level_$currentUserId", lvl)
            ?.apply()
    }

    private fun checkRankAndLevel(profile: UserProfile) {
        val lvl = RankSystem.levelFrom(profile.animeCount.toInt())
        val newRank = RankSystem.getRank(lvl)

        val stateKey = "${profile.uid}|v${profile.rankVersion}|L${profile.lastNotifiedLevel}|R${profile.lastNotifiedRank}|c${profile.animeCount}"
        if (stateKey == lastHandledRankStateKey) return

        // Silent cross-device migration from v1 (Lv 1-100) to v2 (Lv 1-1050)
        if (profile.rankVersion.toInt() != RankSystem.RANK_VERSION || profile.lastNotifiedLevel <= 0L) {
            lastHandledRankStateKey = stateKey
            persistRankNotificationSilently(lvl, newRank.id)
            return
        }

        val prevLevel = profile.lastNotifiedLevel.toInt().coerceIn(1, RankSystem.MAX_LEVEL)
        val prevRank = if (profile.lastNotifiedRank.isNotBlank()) {
            RankSystem.RANKS.firstOrNull { it.id == profile.lastNotifiedRank } ?: RankSystem.getRank(prevLevel)
        } else {
            RankSystem.getRank(prevLevel)
        }

        lastHandledRankStateKey = stateKey

        if (lvl > prevLevel || newRank.tier > prevRank.tier) {
            persistRankNotificationSilently(lvl, newRank.id)
            if (newRank.id != prevRank.id) {
                _rankChangeEvent.value = RankChangeEvent(fromLevel = prevLevel, toLevel = lvl)
            } else {
                viewModelScope.launch {
                    _levelUpEvent.value = lvl
                    delay(2300)
                    if (_levelUpEvent.value == lvl) {
                        _levelUpEvent.value = null
                    }
                }
            }
        } else if (lvl < prevLevel || newRank.id != prevRank.id) {
            // Keep persisted baseline in sync if user removes a completed anime
            persistRankNotificationSilently(lvl, newRank.id)
        }
    }

    fun dismissWelcome() {
        _welcomeEvent.value = null
    }

    fun dismissRankChange() {
        _rankChangeEvent.value = null
    }

    fun openUsernamePicker(currentName: String, isFirstTime: Boolean = false) {
        _usernameDialogState.value = UsernameDialogState(
            initialName = currentName,
            isFirstTime = isFirstTime
        )
    }

    fun dismissUsernamePicker() {
        _usernameDialogState.value = null
    }

    fun clearUsernameError() {
        _usernameDialogState.value = _usernameDialogState.value?.copy(errorMessage = null)
    }

    fun submitClaimUsername(rawName: String) {
        val currentDialog = _usernameDialogState.value ?: return
        _usernameDialogState.value = currentDialog.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            repository.claimUsername(rawName)
                .onSuccess { claimed ->
                    _usernameDialogState.value = null
                    _toastMessage.value = "Username updated to \"$claimed\""
                }
                .onFailure { err ->
                    _usernameDialogState.value = currentDialog.copy(
                        isSaving = false,
                        errorMessage = err.localizedMessage ?: "Could not save username"
                    )
                }
        }
    }

    fun updateProfilePhotoFromUri(context: Context, uri: Uri) {
        if (_isUpdatingPhoto.value) return
        _isUpdatingPhoto.value = true
        viewModelScope.launch {
            try {
                val dataUrl = encodeAvatarUriToDataUrl(context, uri)
                if (dataUrl == null) {
                    _toastMessage.value = "Could not process selected photo"
                } else {
                    repository.updateProfilePhoto(dataUrl)
                        .onSuccess { _toastMessage.value = "Profile picture updated!" }
                        .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update photo" }
                }
            } finally {
                _isUpdatingPhoto.value = false
            }
        }
    }

    fun resetProfilePhotoToGoogle() {
        if (_isUpdatingPhoto.value) return
        _isUpdatingPhoto.value = true
        val googleUrl = auth.currentUser?.photoUrl?.toString()
        viewModelScope.launch {
            try {
                repository.updateProfilePhoto(googleUrl)
                    .onSuccess {
                        _toastMessage.value = if (googleUrl != null) {
                            "Restored Google profile picture"
                        } else {
                            "Profile picture cleared"
                        }
                    }
                    .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to reset photo" }
            } finally {
                _isUpdatingPhoto.value = false
            }
        }
    }

    private fun indexMediaMetadata(items: List<AniListMedia>) {
        if (items.isEmpty()) return
        _catalogMetadataById.update { existing ->
            val next = existing.toMutableMap()
            for (item in items) {
                if (item.id <= 0) continue
                val prev = next[item.id]
                next[item.id] = if (prev == null) {
                    item
                } else {
                    item.copy(
                        airedEpisodes = if (item.airedEpisodes > 0) item.airedEpisodes else prev.airedEpisodes,
                        nextEpisodeNumber = item.nextEpisodeNumber ?: prev.nextEpisodeNumber,
                        status = item.status ?: prev.status,
                        episodes = item.episodes ?: prev.episodes,
                        relations = item.relations.ifEmpty { prev.relations },
                        studiosList = item.studiosList.ifEmpty { prev.studiosList },
                        description = item.description ?: prev.description,
                        bannerImage = item.bannerImage ?: prev.bannerImage
                    )
                }
            }
            next
        }
    }

    private fun observePersonalizedRecommendations() {
        viewModelScope.launch {
            profileState.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                val topGenre = AnimeEpisodeUtils.pickRecommendedGenre(profile.animeCount, profile.genreCnt)
                if (topGenre == null) {
                    lastRecGenre = null
                    _recommendedGenreState.value = null
                    return@collect
                }
                val excludedIds = profile.idx.keys.mapNotNull { it.toIntOrNull() }.toSet()
                val existingRow = _recommendedGenreState.value
                if (topGenre == lastRecGenre && existingRow != null && existingRow.genre == topGenre) {
                    val filtered = existingRow.items.filter { it.id !in excludedIds }
                    if (filtered.isEmpty()) {
                        _recommendedGenreState.value = null
                    } else if (filtered.size != existingRow.items.size) {
                        _recommendedGenreState.value = existingRow.copy(items = filtered)
                    }
                    return@collect
                }
                lastRecGenre = topGenre
                val reqSeq = ++recSeq
                repository.fetchGenreRecommendations(topGenre, excludedIds)
                    .onSuccess { items ->
                        if (reqSeq != recSeq) return@onSuccess
                        indexMediaMetadata(items)
                        _recommendedGenreState.value = if (items.isNotEmpty()) {
                            RecommendedGenreRow(genre = topGenre, items = items)
                        } else {
                            null
                        }
                    }
                    .onFailure {
                        if (reqSeq == recSeq && _recommendedGenreState.value?.genre != topGenre) {
                            _recommendedGenreState.value = null
                        }
                    }
            }
        }
    }

    fun loadInitialCatalog(force: Boolean = false) {
        viewModelScope.launch {
            _catalogLoadingState.value = CatalogLoadingState(
                progress = 0.08f,
                statusText = "Loading anime catalog..."
            )
            _airingState.value = UiState.Loading
            _popularState.value = UiState.Loading
            _topRatedState.value = UiState.Loading
            _upcomingState.value = UiState.Loading

            repository.fetchHomeRows(
                prefs = rankPrefs,
                force = force,
                onProgress = { pct, text ->
                    _catalogLoadingState.value = CatalogLoadingState(pct, text)
                }
            ).onSuccess { rows ->
                if (rows.isEmpty) {
                    val err = UiState.Error("Failed to load anime catalog")
                    _airingState.value = err
                    _popularState.value = err
                    _topRatedState.value = err
                    _upcomingState.value = err
                } else {
                    indexMediaMetadata(rows.airing + rows.popular + rows.top + rows.upcoming)
                    _airingState.value = UiState.Success(rows.airing)
                    _popularState.value = UiState.Success(rows.popular)
                    _topRatedState.value = UiState.Success(rows.top)
                    _upcomingState.value = UiState.Success(rows.upcoming)
                }
            }.onFailure { err ->
                val errState = UiState.Error(err.localizedMessage ?: "Failed to load catalog")
                _airingState.value = errState
                _popularState.value = errState
                _topRatedState.value = errState
                _upcomingState.value = errState
            }
        }
    }

    fun updateSearchQuery(newQuery: String) {
        _browseUiState.update { it.copy(query = newQuery) }
    }

    fun selectGenre(genreId: Int) {
        val current = _browseUiState.value
        if (current.selectedGenreId == genreId && current.items.isNotEmpty() && current.errorMessage == null) {
            return
        }
        _browseUiState.update { it.copy(selectedGenreId = genreId) }
        loadBrowse(reset = true)
    }

    fun searchBrowse(query: String = _browseUiState.value.query) {
        _browseUiState.update { it.copy(query = query) }
        loadBrowse(reset = true)
    }

    fun refreshBrowseCatalog() {
        loadInitialCatalog(force = true)
        loadBrowse(reset = true, notifyOnRefresh = true)
    }

    fun loadMoreBrowse() {
        val state = _browseUiState.value
        if (state.isInitialLoading || state.isLoadingMore || !state.hasMore) return
        loadBrowse(reset = false)
    }

    private fun loadBrowse(reset: Boolean, notifyOnRefresh: Boolean = false) {
        val reqSeq = ++browseSeq
        val snapshot = _browseUiState.value
        val targetPage = if (reset) 1 else snapshot.nextPage

        if (reset) {
            seenBrowseIds.clear()
            _browseUiState.update {
                it.copy(
                    isInitialLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                    nextPage = 1
                )
            }
        } else {
            _browseUiState.update {
                it.copy(
                    isLoadingMore = true,
                    errorMessage = null
                )
            }
        }

        viewModelScope.launch {
            val res = repository.fetchBrowsePage(
                query = snapshot.query,
                genreId = snapshot.selectedGenreId,
                page = targetPage,
                limit = 24
            )
            if (reqSeq != browseSeq) return@launch

            res.onSuccess { pageRes ->
                indexMediaMetadata(pageRes.items)
                val freshItems = pageRes.items.filter { seenBrowseIds.add(it.id) }
                val combined = if (reset) freshItems else _browseUiState.value.items + freshItems
                _browseUiState.update {
                    it.copy(
                        items = combined,
                        nextPage = targetPage + 1,
                        hasMore = pageRes.hasNextPage,
                        isInitialLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
                if (notifyOnRefresh) {
                    _toastMessage.value = "Loaded ${combined.size} anime ✅"
                }
            }.onFailure {
                if (reset) {
                    val cachedFallback = filterCachedCatalogForBrowse(
                        query = snapshot.query,
                        genreId = snapshot.selectedGenreId
                    )
                    if (cachedFallback.isNotEmpty()) {
                        seenBrowseIds.addAll(cachedFallback.map { it.id })
                        _browseUiState.update {
                            it.copy(
                                items = cachedFallback,
                                hasMore = false,
                                isInitialLoading = false,
                                isLoadingMore = false,
                                errorMessage = null
                            )
                        }
                        _toastMessage.value = "Showing ${cachedFallback.size} cached anime (offline)"
                    } else {
                        _browseUiState.update {
                            it.copy(
                                items = emptyList(),
                                hasMore = false,
                                isInitialLoading = false,
                                isLoadingMore = false,
                                errorMessage = "Check your connection and try again"
                            )
                        }
                        if (notifyOnRefresh) {
                            _toastMessage.value = "Refresh failed ⚠️"
                        }
                    }
                } else {
                    _browseUiState.update { it.copy(isLoadingMore = false) }
                    _toastMessage.value = "Load failed ⚠️"
                }
            }
        }
    }

    private fun filterCachedCatalogForBrowse(query: String, genreId: Int): List<AniListMedia> {
        val clean = query.trim().ifBlank { null }
        val genreOption = genreId.takeIf { it > 0 }?.let { id ->
            JikanGenres.ALL.firstOrNull { it.id == id }?.name?.takeIf { it != "All" }
        }
        val mappedGenre = AnimeEpisodeUtils.mapGenreForAniList(genreOption)
        return _catalogMetadataById.value.values
            .filter { media ->
                val matchesQuery = clean == null ||
                    media.displayTitle.contains(clean, ignoreCase = true) ||
                    media.title?.romaji?.contains(clean, ignoreCase = true) == true
                val matchesGenre = genreOption == null || media.genres.any { g ->
                    g.equals(genreOption, ignoreCase = true) ||
                        (mappedGenre != null && g.equals(mappedGenre, ignoreCase = true))
                }
                matchesQuery && matchesGenre
            }
            .sortedByDescending { it.popularity ?: it.averageScore ?: 0 }
            .take(48)
    }

    fun selectWatchlistFilter(status: WatchStatus?) {
        val current = _myWatchlistPageState.value
        if (current.selectedFilter == status && !current.isInitialLoading && current.errorMessage == null) {
            return
        }
        _myWatchlistPageState.update { it.copy(selectedFilter = status) }
        loadMyWatchlist(reset = true)
    }

    fun loadMoreMyWatchlist() {
        val state = _myWatchlistPageState.value
        if (state.isInitialLoading || state.isLoadingMore || !state.hasMore) return
        loadMyWatchlist(reset = false)
    }

    fun retryMyWatchlist() {
        loadMyWatchlist(reset = true)
    }

    private fun loadMyWatchlist(reset: Boolean) {
        val reqSeq = ++myWatchlistSeq
        val filter = _myWatchlistPageState.value.selectedFilter
        val cursor = if (reset) null else myWatchlistCursor
        if (reset) {
            myWatchlistCursor = null
            seenMyWatchlistIds.clear()
            _myWatchlistPageState.update {
                it.copy(
                    isInitialLoading = true,
                    isLoadingMore = false,
                    errorMessage = null
                )
            }
        } else {
            _myWatchlistPageState.update {
                it.copy(
                    isLoadingMore = true,
                    errorMessage = null
                )
            }
        }

        viewModelScope.launch {
            val res = repository.fetchMyWatchlistPage(
                userId = currentUserId,
                status = filter,
                lastDoc = cursor,
                pageSize = 24
            )
            if (reqSeq != myWatchlistSeq) return@launch

            res.onSuccess { pageRes ->
                myWatchlistCursor = pageRes.lastSnapshot
                val freshItems = pageRes.items.filter { seenMyWatchlistIds.add(it.animeId) }
                val combined = if (reset) freshItems else _myWatchlistPageState.value.items + freshItems
                _myWatchlistPageState.update {
                    it.copy(
                        items = combined,
                        hasMore = pageRes.hasMore,
                        isInitialLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                if (reset) {
                    _myWatchlistPageState.update {
                        it.copy(
                            items = emptyList(),
                            hasMore = false,
                            isInitialLoading = false,
                            isLoadingMore = false,
                            errorMessage = err.localizedMessage ?: "Failed to load watchlist"
                        )
                    }
                } else {
                    _myWatchlistPageState.update { it.copy(isLoadingMore = false) }
                    _toastMessage.value = "Failed to load more"
                }
            }
        }
    }

    fun selectMedia(media: AniListMedia?, pushHistory: Boolean = false) {
        if (media == null) {
            detailSeq++
            mediaBackStack.clear()
            _canNavigateDetailBack.value = false
            _selectedMedia.value = null
            _selectedAnimeEntry.value = null
            _charactersState.value = UiState.Success(emptyList())
            _streamingLinksState.value = UiState.Success(emptyList())
            return
        }

        if (pushHistory) {
            val current = _selectedMedia.value
            if (current != null && current.id != media.id) {
                mediaBackStack.addLast(current)
            }
        } else {
            // Fresh root open from Home/Browse/Watchlist resets any prior history
            mediaBackStack.clear()
        }
        _canNavigateDetailBack.value = mediaBackStack.isNotEmpty()
        openMediaSession(media)
    }

    fun openRelatedMedia(related: RelatedAnimeItem) {
        val cached = _catalogMetadataById.value[related.malId]
        val seed = cached ?: AniListMedia(
            id = related.malId,
            title = AniListTitle(english = related.title),
            coverImage = AniListCoverImage(
                large = related.coverUrl,
                extraLarge = related.coverUrl
            ),
            episodes = related.episodes,
            status = related.status,
            seasonYear = related.seasonYear,
            format = related.format
        )
        selectMedia(seed, pushHistory = true)
    }

    fun navigateDetailBack() {
        val previous = mediaBackStack.removeLastOrNull()
        _canNavigateDetailBack.value = mediaBackStack.isNotEmpty()
        if (previous != null) {
            openMediaSession(previous)
        } else {
            selectMedia(null)
        }
    }

    private fun openMediaSession(media: AniListMedia) {
        val reqSeq = ++detailSeq
        val cached = _catalogMetadataById.value[media.id]
        val initialMedia = if (cached != null) {
            media.copy(
                title = media.title ?: cached.title,
                coverImage = media.coverImage ?: cached.coverImage,
                bannerImage = media.bannerImage ?: cached.bannerImage,
                episodes = media.episodes ?: cached.episodes,
                airedEpisodes = if (media.airedEpisodes > 0) media.airedEpisodes else cached.airedEpisodes,
                nextEpisodeNumber = media.nextEpisodeNumber ?: cached.nextEpisodeNumber,
                status = media.status ?: cached.status,
                seasonYear = media.seasonYear ?: cached.seasonYear,
                format = media.format ?: cached.format,
                genres = media.genres.ifEmpty { cached.genres },
                description = media.description ?: cached.description,
                studiosList = media.studiosList.ifEmpty { cached.studiosList },
                relations = media.relations.ifEmpty { cached.relations }
            )
        } else {
            media
        }

        _selectedMedia.value = initialMedia
        val seedEntry = (continueWatchingState.value as? UiState.Success)?.data
            ?.firstOrNull { it.animeId.toInt() == media.id }
            ?: _myWatchlistPageState.value.items.firstOrNull { it.animeId.toInt() == media.id }
        _selectedAnimeEntry.value = seedEntry
        _charactersState.value = UiState.Loading
        _streamingLinksState.value = UiState.Loading

        viewModelScope.launch {
            repository.fetchMyWatchlistEntry(currentUserId, initialMedia.id).onSuccess { entry ->
                if (detailSeq == reqSeq && _selectedMedia.value?.id == initialMedia.id) {
                    _selectedAnimeEntry.value = entry
                }
            }

            repository.fetchAnimeById(initialMedia.id).onSuccess { fresh ->
                indexMediaMetadata(listOf(fresh))
                if (detailSeq == reqSeq && _selectedMedia.value?.id == initialMedia.id) {
                    val current = _selectedMedia.value ?: initialMedia
                    _selectedMedia.value = fresh.copy(
                        title = fresh.title ?: current.title,
                        coverImage = fresh.coverImage ?: current.coverImage,
                        bannerImage = fresh.bannerImage ?: current.bannerImage,
                        episodes = fresh.episodes ?: current.episodes,
                        airedEpisodes = if (fresh.airedEpisodes > 0) fresh.airedEpisodes else current.airedEpisodes,
                        nextEpisodeNumber = fresh.nextEpisodeNumber ?: current.nextEpisodeNumber,
                        status = fresh.status ?: current.status,
                        genres = fresh.genres.ifEmpty { current.genres },
                        description = fresh.description ?: current.description,
                        studiosList = fresh.studiosList.ifEmpty { current.studiosList },
                        relations = fresh.relations.ifEmpty { current.relations }
                    )
                }
            }

            val res = repository.fetchAnimeCharacters(initialMedia.id)
            if (detailSeq == reqSeq && _selectedMedia.value?.id == initialMedia.id) {
                _charactersState.value = res.fold(
                    onSuccess = { UiState.Success(it) },
                    onFailure = { UiState.Success(emptyList()) }
                )
            }
            delay(350)
            if (detailSeq == reqSeq && _selectedMedia.value?.id == initialMedia.id) {
                val streamsRes = repository.fetchAnimeStreamingLinks(initialMedia.id)
                if (detailSeq == reqSeq && _selectedMedia.value?.id == initialMedia.id) {
                    _streamingLinksState.value = streamsRes.fold(
                        onSuccess = { UiState.Success(it) },
                        onFailure = { UiState.Success(emptyList()) }
                    )
                }
            }
        }
    }

    fun openPublicProfile(user: LeaderboardEntry?) {
        if (user == null) {
            publicUserJob?.cancel()
            activePublicUserId = null
            _selectedPublicUser.value = null
            _publicUserState.value = UiState.Loading
            publicWatchlistSeq++
            publicWatchlistCursor = null
            seenPublicWatchlistIds.clear()
            _publicWatchlistPageState.value = PublicWatchlistPageUiState()
        } else {
            openPublicProfileById(targetUid = user.uid, seedEntry = user)
        }
    }

    fun ensurePublicProfileLoaded(targetUid: String) {
        if (targetUid.isBlank()) return
        if (activePublicUserId == targetUid && _publicUserState.value !is UiState.Error) return
        openPublicProfileById(targetUid = targetUid)
    }

    fun openPublicProfileById(
        targetUid: String,
        seedEntry: LeaderboardEntry? = null,
        seedPost: CommunityPost? = null
    ) {
        val cleanUid = targetUid.trim()
        if (cleanUid.isEmpty()) return

        val cachedFromLeaderboard = (leaderboardState.value as? UiState.Success)
            ?.data
            ?.firstOrNull { it.uid == cleanUid }
        val resolvedSeed = seedEntry ?: cachedFromLeaderboard ?: seedPost?.let { post ->
            LeaderboardEntry(
                id = cleanUid,
                uid = cleanUid,
                displayName = post.authorName.ifBlank { "Otaku" },
                photoUrl = post.authorPhotoUrl,
                level = post.authorLevel.coerceAtLeast(1L),
                prestige = post.authorPrestige.coerceAtLeast(0L),
                rankLabel = post.authorRankLabel.ifBlank { "NEWBIE I" },
                verified = post.authorVerified
            )
        }

        activePublicUserId = cleanUid
        _selectedPublicUser.value = resolvedSeed
        _publicUserState.value = if (resolvedSeed != null) {
            UiState.Success(resolvedSeed)
        } else {
            UiState.Loading
        }

        loadPublicWatchlist(targetUid = cleanUid, reset = true)

        publicUserJob?.cancel()
        publicUserJob = viewModelScope.launch {
            repository.observePublicUser(cleanUid, currentUserId)
                .catch { err ->
                    if (activePublicUserId == cleanUid && resolvedSeed == null) {
                        _publicUserState.value = unwrapStreamError(err, "Failed to load user profile")
                    }
                }
                .collect { entry ->
                    if (activePublicUserId != cleanUid) return@collect
                    if (entry != null) {
                        _selectedPublicUser.value = entry
                        _publicUserState.value = UiState.Success(entry)
                    } else if (resolvedSeed != null) {
                        _selectedPublicUser.value = resolvedSeed
                        _publicUserState.value = UiState.Success(resolvedSeed)
                    } else {
                        _publicUserState.value = UiState.Error("User profile not found")
                    }
                }
        }
    }

    fun loadMorePublicWatchlist() {
        val state = _publicWatchlistPageState.value
        if (state.targetUid.isBlank() || state.isInitialLoading || state.isLoadingMore || !state.hasMore) return
        loadPublicWatchlist(targetUid = state.targetUid, reset = false)
    }

    fun retryPublicWatchlist() {
        val targetUid = _publicWatchlistPageState.value.targetUid
        if (targetUid.isNotBlank()) {
            loadPublicWatchlist(targetUid = targetUid, reset = true)
        }
    }

    private fun loadPublicWatchlist(targetUid: String, reset: Boolean) {
        val reqSeq = ++publicWatchlistSeq
        val cursor = if (reset) null else publicWatchlistCursor
        if (reset) {
            publicWatchlistCursor = null
            seenPublicWatchlistIds.clear()
            _publicWatchlistPageState.value = PublicWatchlistPageUiState(
                targetUid = targetUid,
                isInitialLoading = true
            )
        } else {
            _publicWatchlistPageState.update {
                it.copy(
                    isLoadingMore = true,
                    errorMessage = null
                )
            }
        }

        viewModelScope.launch {
            val res = repository.fetchPublicWatchlistPage(
                targetUid = targetUid,
                lastDoc = cursor,
                pageSize = 24
            )
            if (reqSeq != publicWatchlistSeq) return@launch

            res.onSuccess { pageRes ->
                publicWatchlistCursor = pageRes.lastSnapshot
                val freshItems = pageRes.items.filter { seenPublicWatchlistIds.add(it.animeId) }
                val combined = if (reset) freshItems else _publicWatchlistPageState.value.items + freshItems
                _publicWatchlistPageState.update {
                    it.copy(
                        targetUid = targetUid,
                        items = combined,
                        hasMore = pageRes.hasMore,
                        isInitialLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                if (reset) {
                    _publicWatchlistPageState.update {
                        it.copy(
                            targetUid = targetUid,
                            items = emptyList(),
                            hasMore = false,
                            isInitialLoading = false,
                            isLoadingMore = false,
                            errorMessage = err.localizedMessage ?: "Failed to load list"
                        )
                    }
                } else {
                    _publicWatchlistPageState.update { it.copy(isLoadingMore = false) }
                    _toastMessage.value = "Failed to load more"
                }
            }
        }
    }

    fun observePublicFavorites(targetUid: String): Flow<List<FavoriteCharacter>> =
        repository.observeFavorites(targetUid, currentUserId).catch { emit(emptyList()) }

    fun observePublicFollowers(targetUid: String): Flow<List<FollowerEntry>> =
        repository.observeFollowers(targetUid, currentUserId).catch { emit(emptyList()) }

    fun observePostLiked(postId: String): Flow<Boolean> =
        repository.observePostLike(postId, currentUserId).catch { emit(false) }

    fun observePostComments(postId: String): Flow<List<PostComment>> =
        repository.observePostComments(postId, currentUserId).catch { emit(emptyList()) }

    fun observeAnimeReviews(animeId: Int): Flow<List<CommunityPost>> =
        repository.observeAnimeReviews(animeId, currentUserId).catch { emit(emptyList()) }

    fun observeUserReviews(targetUid: String): Flow<List<CommunityPost>> =
        repository.observeUserReviews(targetUid, currentUserId).catch { emit(emptyList()) }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun notifyUnairedEpisodeBlocked() {
        _toastMessage.value = "That episode has not aired yet ⚠️"
    }

    fun saveWatchlistEntry(
        animeId: Int,
        title: String,
        coverUrl: String?,
        status: WatchStatus,
        episodesWatched: Int,
        totalEpisodes: Int,
        score: Int,
        genres: List<String>
    ) {
        val meta = _selectedMedia.value?.takeIf { it.id == animeId } ?: _catalogMetadataById.value[animeId]
        if (episodesWatched > 0 && AnimeEpisodeUtils.isUnairedBlocked(
                targetEpisode = episodesWatched,
                airedEpisodes = meta?.airedEpisodes ?: 0,
                status = meta?.status,
                nextEpisodeNumber = meta?.nextEpisodeNumber
            )
        ) {
            _toastMessage.value = "That episode has not aired yet ⚠️"
            return
        }

        viewModelScope.launch {
            repository.upsertWatchlistItem(
                animeId = animeId,
                title = title,
                coverUrl = coverUrl,
                status = status,
                episodesWatched = episodesWatched,
                totalEpisodes = totalEpisodes,
                score = score,
                genres = genres
            ).onSuccess {
                val updatedEntry = WatchlistEntry(
                    id = animeId.toString(),
                    userId = currentUserId,
                    animeId = animeId.toLong(),
                    title = title.trim().ifBlank { "Untitled Anime" }.take(200),
                    coverUrl = coverUrl?.take(500),
                    status = status.name,
                    episodesWatched = episodesWatched.coerceIn(0, 5000).toLong(),
                    totalEpisodes = totalEpisodes.coerceIn(0, 5000).toLong(),
                    score = score.coerceIn(0, 10).toLong(),
                    genres = genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10),
                    publicVisible = true
                )
                if (_selectedMedia.value?.id == animeId) {
                    _selectedAnimeEntry.value = updatedEntry
                }
                seenMyWatchlistIds.add(animeId.toLong())
                _myWatchlistPageState.update { state ->
                    val matchesFilter = state.selectedFilter == null || state.selectedFilter == status
                    val without = state.items.filterNot { it.animeId.toInt() == animeId }
                    val nextItems = if (matchesFilter) {
                        val existingIdx = state.items.indexOfFirst { it.animeId.toInt() == animeId }
                        if (existingIdx >= 0) {
                            state.items.toMutableList().apply { set(existingIdx, updatedEntry) }
                        } else {
                            listOf(updatedEntry) + without
                        }
                    } else {
                        seenMyWatchlistIds.remove(animeId.toLong())
                        without
                    }
                    state.copy(items = nextItems)
                }
                _toastMessage.value = "Updated \"$title\" • Rank synced!"
            }.onFailure { e ->
                _toastMessage.value = e.localizedMessage ?: "Failed to update watchlist"
            }
        }
    }

    fun incrementEpisode(entry: WatchlistEntry) {
        val meta = _catalogMetadataById.value[entry.animeId.toInt()]
        val total = entry.totalEpisodes.toInt().takeIf { it > 0 } ?: (meta?.episodes ?: 0)
        val currentEp = entry.episodesWatched.toInt()
        if (total > 0 && currentEp >= total) return
        val nextEp = currentEp + 1
        if (AnimeEpisodeUtils.isUnairedBlocked(
                targetEpisode = nextEp,
                airedEpisodes = meta?.airedEpisodes ?: 0,
                status = meta?.status,
                nextEpisodeNumber = meta?.nextEpisodeNumber
            )
        ) {
            _toastMessage.value = "That episode has not aired yet ⚠️"
            return
        }
        val maxEp = if (total > 0) total else 5000
        val clampedNext = nextEp.coerceAtMost(maxEp)
        val nextStatus = when {
            total > 0 && clampedNext >= total -> WatchStatus.COMPLETED
            entry.watchStatus == WatchStatus.PLANNING -> WatchStatus.WATCHING
            else -> entry.watchStatus
        }
        saveWatchlistEntry(
            animeId = entry.animeId.toInt(),
            title = entry.title,
            coverUrl = entry.coverUrl,
            status = nextStatus,
            episodesWatched = clampedNext,
            totalEpisodes = total,
            score = entry.score.toInt(),
            genres = entry.genres
        )
    }

    fun markAnimeAsCompleted(media: AniListMedia) {
        if (media.id <= 0) return
        val isUnaired = media.status == "NOT_YET_RELEASED" ||
            (media.status == "RELEASING" && media.nextEpisodeNumber == 1 && media.airedEpisodes <= 0)
        if (isUnaired) {
            _toastMessage.value = "This anime has not aired yet ⚠️"
            return
        }
        val totalEps = media.episodes ?: 0
        val limit = AnimeEpisodeUtils.openEpisodeLimit(
            episodes = media.episodes,
            airedEpisodes = media.airedEpisodes,
            status = media.status,
            nextEpisodeNumber = media.nextEpisodeNumber
        )
        val watched = when {
            totalEps > 0 && limit >= totalEps -> totalEps
            limit in 1..4999 -> limit
            totalEps > 0 -> totalEps
            media.airedEpisodes > 0 -> media.airedEpisodes
            else -> 0
        }
        val existingScore = _myWatchlistPageState.value.items
            .firstOrNull { it.animeId.toInt() == media.id }?.score?.toInt()
            ?: (continueWatchingState.value as? UiState.Success)?.data
                ?.firstOrNull { it.animeId.toInt() == media.id }?.score?.toInt()
            ?: 0

        saveWatchlistEntry(
            animeId = media.id,
            title = media.displayTitle,
            coverUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
            status = WatchStatus.COMPLETED,
            episodesWatched = watched,
            totalEpisodes = totalEps,
            score = existingScore,
            genres = media.genres
        )
    }

    fun removeFromWatchlist(animeId: Int) {
        viewModelScope.launch {
            repository.removeWatchlistItem(animeId)
                .onSuccess {
                    if (_selectedMedia.value?.id == animeId) {
                        _selectedAnimeEntry.value = null
                    }
                    seenMyWatchlistIds.remove(animeId.toLong())
                    _myWatchlistPageState.update { state ->
                        state.copy(items = state.items.filterNot { it.animeId.toInt() == animeId })
                    }
                    _toastMessage.value = "Removed from My List"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to remove item" }
        }
    }

    fun toggleFavoriteAnime(media: AniListMedia) {
        viewModelScope.launch {
            repository.toggleFavoriteAnime(media)
                .onSuccess { added ->
                    _toastMessage.value = if (added) "Added to Top 5 ⭐" else "Removed from Top 5"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Top 5 is full. Remove one first."
                }
        }
    }

    fun toggleFavoriteCharacter(
        character: AnimeCharacterItem,
        animeId: Int,
        animeTitle: String,
        currentlyFavorited: Boolean
    ) {
        viewModelScope.launch {
            repository.toggleFavoriteCharacter(character, animeId, animeTitle, currentlyFavorited)
                .onSuccess {
                    _toastMessage.value = if (currentlyFavorited) {
                        "Removed ${character.name} from favorites"
                    } else {
                        "Starred ${character.name} ★"
                    }
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update favorite" }
        }
    }

    fun toggleFollow(targetUid: String, myProfile: UserProfile, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            repository.toggleFollowUser(targetUid, myProfile, currentlyFollowing)
                .onSuccess {
                    _toastMessage.value = if (currentlyFollowing) "Unfollowed user" else "Following user!"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update follow" }
        }
    }

    fun createPost(
        profile: UserProfile,
        type: String,
        text: String,
        animeId: Int? = null,
        animeTitle: String? = null,
        animeCoverUrl: String? = null,
        rating: Int? = null
    ) {
        viewModelScope.launch {
            repository.createPost(profile, type, text, animeId, animeTitle, animeCoverUrl, rating)
                .onSuccess { _toastMessage.value = "Published to Community Feed!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to publish post" }
        }
    }

    fun submitAnimeReview(
        profile: UserProfile,
        animeId: Int,
        animeTitle: String,
        animeCoverUrl: String?,
        story: Double,
        sound: Double,
        art: Double,
        text: String,
        spoiler: Boolean
    ) {
        viewModelScope.launch {
            repository.submitAnimeReview(
                profile = profile,
                animeId = animeId,
                animeTitle = animeTitle,
                animeCoverUrl = animeCoverUrl,
                story = story,
                sound = sound,
                art = art,
                text = text,
                spoiler = spoiler
            ).onSuccess { isUpdate ->
                _toastMessage.value = if (isUpdate) "Review updated ⭐" else "Review posted ⭐"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to submit review"
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess { _toastMessage.value = "Post deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete post" }
        }
    }

    fun toggleLike(postId: String, currentlyLiked: Boolean) {
        viewModelScope.launch {
            repository.toggleLikePost(postId, currentlyLiked)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update like" }
        }
    }

    fun addComment(postId: String, profile: UserProfile, text: String) {
        viewModelScope.launch {
            repository.addComment(postId, profile, text)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to add comment" }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete comment" }
        }
    }

    fun updateBio(bio: String) {
        viewModelScope.launch {
            repository.updateBio(bio)
                .onSuccess { _toastMessage.value = "Bio updated!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update bio" }
        }
    }

    fun updateProfileInfo(displayName: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfileInfo(displayName, bio)
                .onSuccess { _toastMessage.value = "Profile updated!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun updateCustomTitle(newTitle: String) {
        viewModelScope.launch {
            repository.updateCustomTitle(newTitle)
                .onSuccess { _toastMessage.value = "Custom otaku title updated" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update title" }
        }
    }

    // --- Admin Actions ---
    fun publishAppVersion(latestVersion: String, notes: String) {
        viewModelScope.launch {
            repository.publishAppVersion(latestVersion, notes)
                .onSuccess { _toastMessage.value = "Published app version v$latestVersion" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to publish version" }
        }
    }

    fun publishAdminNotice(title: String, message: String) {
        viewModelScope.launch {
            repository.postAdminNotice(title, message)
                .onSuccess { _toastMessage.value = "Notice broadcast to all users" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to publish notice" }
        }
    }

    fun deleteAdminNotice(noticeId: String) {
        viewModelScope.launch {
            repository.deleteAdminNotice(noticeId)
                .onSuccess { _toastMessage.value = "Notice removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete notice" }
        }
    }

    fun publishCatalogPick(
        animeId: Int,
        title: String,
        coverUrl: String?,
        channelName: String,
        officialUrl: String,
        badgeNote: String
    ) {
        viewModelScope.launch {
            repository.postCatalogPick(animeId, title, coverUrl, channelName, officialUrl, badgeNote)
                .onSuccess { _toastMessage.value = "Official channel pick added" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to add pick" }
        }
    }

    fun deleteCatalogPick(pickId: String) {
        viewModelScope.launch {
            repository.deleteCatalogPick(pickId)
                .onSuccess { _toastMessage.value = "Catalog pick removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete pick" }
        }
    }

    fun updateUserStatus(targetUid: String, verified: Boolean, banned: Boolean) {
        viewModelScope.launch {
            repository.adminUpdateUserStatus(targetUid, verified, banned)
                .onSuccess { _toastMessage.value = "User permissions updated" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update user" }
        }
    }

    // --- Community Wallpapers Actions ---
    fun observeWallpaperReports(wallpaperId: String): Flow<List<WallpaperReport>> =
        repository.observeWallpaperReports(wallpaperId, currentUserId)
            .catch { emit(emptyList()) }

    fun submitWallpaperFromUri(
        context: Context,
        profile: UserProfile,
        title: String,
        animeTitle: String,
        category: WallpaperCategory,
        uri: Uri,
        onSuccess: () -> Unit
    ) {
        if (_isUploadingWallpaper.value) return
        viewModelScope.launch {
            _isUploadingWallpaper.value = true
            try {
                val dataUrl = encodeWallpaperUriToDataUrl(context, uri)
                if (dataUrl == null) {
                    _toastMessage.value = "Could not process selected wallpaper image."
                    return@launch
                }
                repository.submitWallpaper(profile, title, animeTitle, category, dataUrl)
                    .onSuccess {
                        _toastMessage.value = "Submitted for admin approval!"
                        onSuccess()
                    }
                    .onFailure { _toastMessage.value = it.localizedMessage ?: "Upload failed" }
            } finally {
                _isUploadingWallpaper.value = false
            }
        }
    }

    fun submitWallpaperFromUrl(
        profile: UserProfile,
        title: String,
        animeTitle: String,
        category: WallpaperCategory,
        imageUrl: String,
        onSuccess: () -> Unit
    ) {
        if (_isUploadingWallpaper.value) return
        viewModelScope.launch {
            _isUploadingWallpaper.value = true
            try {
                repository.submitWallpaper(profile, title, animeTitle, category, imageUrl)
                    .onSuccess {
                        _toastMessage.value = "Submitted for admin approval!"
                        onSuccess()
                    }
                    .onFailure { _toastMessage.value = it.localizedMessage ?: "Upload failed" }
            } finally {
                _isUploadingWallpaper.value = false
            }
        }
    }

    fun downloadWallpaper(context: Context, wallpaper: WallpaperItem) {
        viewModelScope.launch {
            saveWallpaperToDevice(context, wallpaper.imageUrl, wallpaper.title)
                .onSuccess { savedMsg ->
                    _toastMessage.value = savedMsg
                    repository.incrementWallpaperDownload(wallpaper.id)
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to download wallpaper"
                }
        }
    }

    fun reportWallpaper(
        wallpaper: WallpaperItem,
        reporterProfile: UserProfile,
        reason: String,
        details: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.reportWallpaper(wallpaper.id, wallpaper.title, reporterProfile, reason, details)
                .onSuccess {
                    _toastMessage.value = "Wallpaper reported to admins"
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to submit report"
                }
        }
    }

    fun deleteWallpaper(wallpaperId: String) {
        viewModelScope.launch {
            repository.deleteWallpaper(wallpaperId)
                .onSuccess { _toastMessage.value = "Wallpaper deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete wallpaper" }
        }
    }

    fun approveWallpaper(wallpaperId: String) {
        viewModelScope.launch {
            repository.moderateWallpaper(wallpaperId, approve = true)
                .onSuccess { _toastMessage.value = "Wallpaper approved and published!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to approve wallpaper" }
        }
    }

    fun rejectWallpaper(wallpaperId: String, reason: String) {
        viewModelScope.launch {
            repository.moderateWallpaper(wallpaperId, approve = false, rejectionReason = reason)
                .onSuccess { _toastMessage.value = "Wallpaper rejected" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to reject wallpaper" }
        }
    }

    fun dismissWallpaperReports(wallpaperId: String) {
        viewModelScope.launch {
            repository.dismissWallpaperReports(wallpaperId)
                .onSuccess { _toastMessage.value = "Reports cleared" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to dismiss reports" }
        }
    }

    private fun unwrapStreamError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.message ?: fallback)
    }

    private companion object {
        const val TAG = "AniTrackVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
