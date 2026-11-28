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
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListMedia
import com.example.data.network.AnimeCharacterItem
import com.example.data.repository.AniTrackRepository
import com.example.domain.RankSystem
import com.example.ui.components.encodeAvatarUriToDataUrl
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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

    val watchlistState: StateFlow<UiState<List<WatchlistEntry>>> = repository.observeWatchlist(currentUserId)
        .map<List<WatchlistEntry>, UiState<List<WatchlistEntry>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load watchlist")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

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

    // --- Home & Browse Anime Catalog (Jikan v4 + AniList fallback) ---
    private val _trendingState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val trendingState: StateFlow<UiState<List<AniListMedia>>> = _trendingState.asStateFlow()

    private val _topRatedState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val topRatedState: StateFlow<UiState<List<AniListMedia>>> = _topRatedState.asStateFlow()

    private val _browseState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val browseState: StateFlow<UiState<List<AniListMedia>>> = _browseState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGenre = MutableStateFlow("All")
    val selectedGenre: StateFlow<String> = _selectedGenre.asStateFlow()

    private val _selectedMedia = MutableStateFlow<AniListMedia?>(null)
    val selectedMedia: StateFlow<AniListMedia?> = _selectedMedia.asStateFlow()

    private val _charactersState = MutableStateFlow<UiState<List<AnimeCharacterItem>>>(UiState.Success(emptyList()))
    val charactersState: StateFlow<UiState<List<AnimeCharacterItem>>> = _charactersState.asStateFlow()

    private val _selectedPublicUser = MutableStateFlow<LeaderboardEntry?>(null)
    val selectedPublicUser: StateFlow<LeaderboardEntry?> = _selectedPublicUser.asStateFlow()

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

    init {
        bootstrapSession()
        loadInitialCatalog()
        observeRankChanges()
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

    fun loadInitialCatalog() {
        viewModelScope.launch {
            _trendingState.value = UiState.Loading
            _topRatedState.value = UiState.Loading
            _browseState.value = UiState.Loading

            val trending = repository.fetchTopAnime(filter = "airing", limit = 20)
            _trendingState.value = trending.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load trending anime") }
            )

            // Gentle pacing for Jikan API 3 req/sec limit
            delay(380)
            val top = repository.fetchTopAnime(filter = null, limit = 25)
            _topRatedState.value = top.fold(
                onSuccess = { list ->
                    _browseState.value = UiState.Success(list)
                    UiState.Success(list)
                },
                onFailure = { err ->
                    _browseState.value = trending.fold(
                        onSuccess = { UiState.Success(it) },
                        onFailure = { UiState.Error(err.localizedMessage ?: "Could not load catalog") }
                    )
                    UiState.Error(err.localizedMessage ?: "Failed to load top anime")
                }
            )
        }
    }

    fun updateSearchQuery(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun selectGenre(genre: String) {
        _selectedGenre.value = genre
    }

    fun searchBrowse(query: String = _searchQuery.value) {
        _searchQuery.value = query
        _browseState.value = UiState.Loading
        viewModelScope.launch {
            val res = if (query.isBlank()) {
                repository.fetchTopAnime(filter = null, limit = 25)
            } else {
                repository.searchAnime(query = query, limit = 25)
            }
            _browseState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Could not search anime") }
            )
        }
    }

    fun selectMedia(media: AniListMedia?) {
        _selectedMedia.value = media
        if (media == null) {
            _charactersState.value = UiState.Success(emptyList())
            return
        }
        _charactersState.value = UiState.Loading
        viewModelScope.launch {
            if (media.description.isNullOrBlank() || media.studiosList.isEmpty()) {
                repository.fetchAnimeById(media.id).onSuccess { fullMedia ->
                    if (_selectedMedia.value?.id == media.id) {
                        _selectedMedia.value = fullMedia
                    }
                }
            }
            val res = repository.fetchAnimeCharacters(media.id)
            if (_selectedMedia.value?.id == media.id) {
                _charactersState.value = res.fold(
                    onSuccess = { UiState.Success(it) },
                    onFailure = { UiState.Success(emptyList()) }
                )
            }
        }
    }

    fun openPublicProfile(user: LeaderboardEntry?) {
        _selectedPublicUser.value = user
    }

    fun observePublicWatchlist(targetUid: String): Flow<List<WatchlistEntry>> =
        repository.observePublicWatchlist(targetUid, currentUserId).catch { emit(emptyList()) }

    fun observePublicFavorites(targetUid: String): Flow<List<FavoriteCharacter>> =
        repository.observeFavorites(targetUid, currentUserId).catch { emit(emptyList()) }

    fun observePublicFollowers(targetUid: String): Flow<List<FollowerEntry>> =
        repository.observeFollowers(targetUid, currentUserId).catch { emit(emptyList()) }

    fun observePostLiked(postId: String): Flow<Boolean> =
        repository.observePostLike(postId, currentUserId).catch { emit(false) }

    fun observePostComments(postId: String): Flow<List<PostComment>> =
        repository.observePostComments(postId, currentUserId).catch { emit(emptyList()) }

    fun clearToast() {
        _toastMessage.value = null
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
                _toastMessage.value = "Updated \"$title\" • Rank synced!"
            }.onFailure { e ->
                _toastMessage.value = e.localizedMessage ?: "Failed to update watchlist"
            }
        }
    }

    fun incrementEpisode(entry: WatchlistEntry) {
        val total = entry.totalEpisodes.toInt()
        val maxEp = if (total > 0) total else 5000
        val nextEp = (entry.episodesWatched.toInt() + 1).coerceAtMost(maxEp)
        val nextStatus = when {
            total > 0 && nextEp >= total -> WatchStatus.COMPLETED
            entry.watchStatus == WatchStatus.PLANNING -> WatchStatus.WATCHING
            else -> entry.watchStatus
        }
        saveWatchlistEntry(
            animeId = entry.animeId.toInt(),
            title = entry.title,
            coverUrl = entry.coverUrl,
            status = nextStatus,
            episodesWatched = nextEp,
            totalEpisodes = total,
            score = entry.score.toInt(),
            genres = entry.genres
        )
    }

    fun removeFromWatchlist(animeId: Int) {
        viewModelScope.launch {
            repository.removeWatchlistItem(animeId)
                .onSuccess { _toastMessage.value = "Removed from My List" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to remove item" }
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
