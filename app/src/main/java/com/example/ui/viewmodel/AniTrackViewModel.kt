package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminNotice
import com.example.data.model.AnimeReview
import com.example.data.model.CatalogPick
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UserProfile
import com.example.data.model.WatchStatus
import com.example.data.model.WatchlistEntry
import com.example.data.network.AniListMedia
import com.example.data.repository.AniTrackRepository
import com.example.domain.RankSystem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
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

enum class DiscoverSort(val label: String, val aniListSort: String) {
    TRENDING("Trending", "TRENDING_DESC"),
    POPULAR("Popular", "POPULARITY_DESC"),
    TOP_RATED("Top Rated", "SCORE_DESC")
}

class AniTrackViewModel(
    private val repository: AniTrackRepository,
    private val currentUserId: String
) : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    val isAdmin: Boolean
        get() {
            val user = auth.currentUser ?: return false
            return user.isEmailVerified &&
                user.email?.equals(RankSystem.ADMIN_EMAIL, ignoreCase = true) == true
        }

    // --- Real-Time Firestore Streams with Two-Tier Error Unwrapping ---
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

    val reviewsState: StateFlow<UiState<List<AnimeReview>>> = repository.observeReviews(currentUserId)
        .map<List<AnimeReview>, UiState<List<AnimeReview>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load reviews")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val noticesState: StateFlow<UiState<List<AdminNotice>>> = repository.observeNotices(currentUserId)
        .map<List<AdminNotice>, UiState<List<AdminNotice>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load notices")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val catalogPicksState: StateFlow<UiState<List<CatalogPick>>> = repository.observeCatalogPicks(currentUserId)
        .map<List<CatalogPick>, UiState<List<CatalogPick>>> { UiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load featured picks")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = if (isAdmin) {
        repository.observeAllUsersForAdmin(currentUserId)
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { emit(unwrapStreamError(it, "Failed to load users")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    } else {
        MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList())).asStateFlow()
    }

    // --- Discover (AniList GraphQL) ---
    private val _discoverState = MutableStateFlow<UiState<List<AniListMedia>>>(UiState.Loading)
    val discoverState: StateFlow<UiState<List<AniListMedia>>> = _discoverState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSort = MutableStateFlow(DiscoverSort.TRENDING)
    val selectedSort: StateFlow<DiscoverSort> = _selectedSort.asStateFlow()

    private val _selectedMedia = MutableStateFlow<AniListMedia?>(null)
    val selectedMedia: StateFlow<AniListMedia?> = _selectedMedia.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        bootstrapSession()
        loadDiscover()
    }

    private fun bootstrapSession() {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            repository.ensureUserProfileAndSync(user)
                .onFailure { e ->
                    Log.w(TAG, "Profile bootstrap failed", e)
                }
        }
    }

    fun loadDiscover(
        sort: DiscoverSort = _selectedSort.value,
        query: String = _searchQuery.value
    ) {
        _selectedSort.value = sort
        _searchQuery.value = query
        _discoverState.value = UiState.Loading
        viewModelScope.launch {
            val result = repository.fetchAnimeList(
                sort = sort.aniListSort,
                search = query.takeIf { it.isNotBlank() }
            )
            _discoverState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Could not reach AniList catalog") }
            )
        }
    }

    fun updateSearchQuery(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun selectMedia(media: AniListMedia?) {
        _selectedMedia.value = media
    }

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
                _toastMessage.value = "Saved \"$title\" to watchlist"
            }.onFailure { e ->
                _toastMessage.value = e.localizedMessage ?: "Failed to update watchlist"
            }
        }
    }

    fun incrementEpisode(entry: WatchlistEntry) {
        val maxEp = if (entry.totalEpisodes > 0) entry.totalEpisodes.toInt() else 5000
        val nextEp = (entry.episodesWatched.toInt() + 1).coerceAtMost(maxEp)
        val nextStatus = if (entry.totalEpisodes > 0 && nextEp >= entry.totalEpisodes.toInt()) {
            WatchStatus.COMPLETED
        } else {
            entry.watchStatus
        }
        saveWatchlistEntry(
            animeId = entry.animeId.toInt(),
            title = entry.title,
            coverUrl = entry.coverUrl,
            status = nextStatus,
            episodesWatched = nextEp,
            totalEpisodes = entry.totalEpisodes.toInt(),
            score = entry.score.toInt(),
            genres = entry.genres
        )
    }

    fun removeFromWatchlist(animeId: Int) {
        viewModelScope.launch {
            repository.removeWatchlistItem(animeId)
                .onSuccess { _toastMessage.value = "Removed from watchlist" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to remove item" }
        }
    }

    fun submitReview(
        profile: UserProfile,
        animeId: Int,
        animeTitle: String,
        animeCoverUrl: String?,
        rating: Int,
        body: String
    ) {
        viewModelScope.launch {
            repository.postReview(profile, animeId, animeTitle, animeCoverUrl, rating, body)
                .onSuccess { _toastMessage.value = "Review published! +XP earned" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to post review" }
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            repository.deleteReview(reviewId)
                .onSuccess { _toastMessage.value = "Review deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete review" }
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
