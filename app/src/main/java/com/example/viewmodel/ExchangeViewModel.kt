package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.AiResultState
import com.example.data.CommunityMetrics
import com.example.data.CommunityRepository
import com.example.data.GeminiAiRepository
import com.example.data.ListingType
import com.example.data.SessionPlanResult
import com.example.data.SkillCategory
import com.example.data.SkillListing
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class ListingFilter {
    ALL,
    OFFERING,
    REQUESTING
}

sealed interface ListingsUiState {
    data object Loading : ListingsUiState
    data class Success(val items: List<SkillListing>) : ListingsUiState
    data class Error(val message: String) : ListingsUiState
}

class ExchangeViewModel(
    private val repository: CommunityRepository,
    private val aiRepository: GeminiAiRepository
) : ViewModel() {

    private val seedAttempted = AtomicBoolean(false)

    private val _filter = MutableStateFlow(ListingFilter.ALL)
    val filter: StateFlow<ListingFilter> = _filter.asStateFlow()

    val listingsState: StateFlow<ListingsUiState> = repository.observeListings()
        .map<List<SkillListing>, ListingsUiState> { items ->
            if (items.isEmpty() && seedAttempted.compareAndSet(false, true)) {
                viewModelScope.launch { repository.seedStarterListingsIfEmpty() }
            }
            ListingsUiState.Success(items)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(ListingsUiState.Error(root.message ?: "Failed to load community listings."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ListingsUiState.Loading
        )

    val metricsState: StateFlow<CommunityMetrics> = repository.observeMetrics()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(CommunityMetrics())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CommunityMetrics()
        )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _plannerListing = MutableStateFlow<SkillListing?>(null)
    val plannerListing: StateFlow<SkillListing?> = _plannerListing.asStateFlow()

    private val _sessionPlanState = MutableStateFlow<AiResultState<SessionPlanResult>>(AiResultState.Idle)
    val sessionPlanState: StateFlow<AiResultState<SessionPlanResult>> = _sessionPlanState.asStateFlow()

    fun setFilter(filter: ListingFilter) {
        _filter.value = filter
    }

    fun addListing(
        type: ListingType,
        title: String,
        description: String,
        category: SkillCategory,
        durationMinutes: Int,
        area: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addListing(
                type = type,
                title = title,
                description = description,
                category = category,
                durationMinutes = durationMinutes,
                area = area
            )
            _isSubmitting.value = false
            result.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Failed to publish listing.") }
        }
    }

    fun deleteListing(
        listingId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.deleteListing(listingId)
            result.onSuccess { onSuccess() }
                .onFailure { onError(it.localizedMessage ?: "Could not remove listing.") }
        }
    }

    fun openSessionPlanner(listing: SkillListing, language: AppLanguage) {
        _plannerListing.value = listing
        generateSessionPlan(listing, language)
    }

    fun retrySessionPlanner(language: AppLanguage) {
        val current = _plannerListing.value ?: return
        generateSessionPlan(current, language)
    }

    fun dismissSessionPlanner() {
        _plannerListing.value = null
        _sessionPlanState.value = AiResultState.Idle
    }

    private fun generateSessionPlan(listing: SkillListing, language: AppLanguage) {
        viewModelScope.launch {
            _sessionPlanState.value = AiResultState.Loading
            try {
                val plan = aiRepository.generateSessionPlan(listing, language)
                _sessionPlanState.value = AiResultState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e("ExchangeVM", "Session planner timed out", e)
                _sessionPlanState.value = AiResultState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ExchangeVM", "Session planner failed", e)
                _sessionPlanState.value = AiResultState.Error(
                    e.localizedMessage ?: "Could not generate session plan."
                )
            }
        }
    }
}
