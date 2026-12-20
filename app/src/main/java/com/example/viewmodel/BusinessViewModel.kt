package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.AiResultState
import com.example.data.CommunityRepository
import com.example.data.GeminiAiRepository
import com.example.data.PricingResult
import com.example.data.PromoResult
import com.example.data.SkillGuideResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BusinessTab {
    PRICING,
    PROMO,
    SKILL_GUIDE
}

class BusinessViewModel(
    private val aiRepository: GeminiAiRepository,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(BusinessTab.PRICING)
    val selectedTab: StateFlow<BusinessTab> = _selectedTab.asStateFlow()

    // Pricing inputs & result
    private val _itemName = MutableStateFlow("")
    val itemName: StateFlow<String> = _itemName.asStateFlow()

    private val _quantityText = MutableStateFlow("")
    val quantityText: StateFlow<String> = _quantityText.asStateFlow()

    private val _totalCostText = MutableStateFlow("")
    val totalCostText: StateFlow<String> = _totalCostText.asStateFlow()

    private val _pricingState = MutableStateFlow<AiResultState<PricingResult>>(AiResultState.Idle)
    val pricingState: StateFlow<AiResultState<PricingResult>> = _pricingState.asStateFlow()

    // Promo inputs & result
    private val _promoDescription = MutableStateFlow("")
    val promoDescription: StateFlow<String> = _promoDescription.asStateFlow()

    private val _promoPhotoUri = MutableStateFlow<Uri?>(null)
    val promoPhotoUri: StateFlow<Uri?> = _promoPhotoUri.asStateFlow()

    private val _promoState = MutableStateFlow<AiResultState<PromoResult>>(AiResultState.Idle)
    val promoState: StateFlow<AiResultState<PromoResult>> = _promoState.asStateFlow()

    // Skill guide inputs & result
    private val _skillQuestion = MutableStateFlow("")
    val skillQuestion: StateFlow<String> = _skillQuestion.asStateFlow()

    private val _skillPhotoUri = MutableStateFlow<Uri?>(null)
    val skillPhotoUri: StateFlow<Uri?> = _skillPhotoUri.asStateFlow()

    private val _skillGuideState = MutableStateFlow<AiResultState<SkillGuideResult>>(AiResultState.Idle)
    val skillGuideState: StateFlow<AiResultState<SkillGuideResult>> = _skillGuideState.asStateFlow()

    fun selectTab(tab: BusinessTab) {
        _selectedTab.value = tab
    }

    fun updateItemName(value: String) { _itemName.value = value }
    fun updateQuantity(value: String) { _quantityText.value = value.filter { it.isDigit() } }
    fun updateTotalCost(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }
        if (filtered.count { it == '.' } <= 1) _totalCostText.value = filtered
    }
    fun updatePromoDescription(value: String) { _promoDescription.value = value }
    fun updatePromoPhoto(uri: Uri?) { _promoPhotoUri.value = uri }
    fun updateSkillQuestion(value: String) { _skillQuestion.value = value }
    fun updateSkillPhoto(uri: Uri?) { _skillPhotoUri.value = uri }

    fun calculatePricing(language: AppLanguage, validationMessage: String) {
        val name = _itemName.value.trim()
        val qty = _quantityText.value.toIntOrNull() ?: 0
        val cost = _totalCostText.value.toDoubleOrNull() ?: 0.0
        if (name.isBlank() || qty <= 0 || cost <= 0.0) {
            _pricingState.value = AiResultState.Error(validationMessage)
            return
        }
        viewModelScope.launch {
            _pricingState.value = AiResultState.Loading
            try {
                val result = aiRepository.analyzePricing(name, qty, cost, language)
                _pricingState.value = AiResultState.Success(result)
                communityRepository.incrementMetric(CommunityRepository.MetricField.BUSINESSES_HELPED)
            } catch (e: TimeoutCancellationException) {
                Log.e("BusinessVM", "Pricing timed out", e)
                _pricingState.value = AiResultState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BusinessVM", "Pricing failed", e)
                _pricingState.value = AiResultState.Error(e.localizedMessage ?: "Could not calculate pricing.")
            }
        }
    }

    fun generatePromo(photo: Bitmap?, language: AppLanguage, validationMessage: String) {
        val desc = _promoDescription.value.trim()
        if (desc.isBlank() && photo == null) {
            _promoState.value = AiResultState.Error(validationMessage)
            return
        }
        viewModelScope.launch {
            _promoState.value = AiResultState.Loading
            try {
                val result = aiRepository.generatePromoPack(desc, photo, language)
                _promoState.value = AiResultState.Success(result)
                communityRepository.incrementMetric(CommunityRepository.MetricField.BUSINESSES_HELPED)
            } catch (e: TimeoutCancellationException) {
                Log.e("BusinessVM", "Promo timed out", e)
                _promoState.value = AiResultState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BusinessVM", "Promo failed", e)
                _promoState.value = AiResultState.Error(e.localizedMessage ?: "Could not create promo pack.")
            }
        }
    }

    fun generateSkillGuide(photo: Bitmap?, language: AppLanguage, validationMessage: String) {
        val q = _skillQuestion.value.trim()
        if (q.isBlank() && photo == null) {
            _skillGuideState.value = AiResultState.Error(validationMessage)
            return
        }
        viewModelScope.launch {
            _skillGuideState.value = AiResultState.Loading
            try {
                val result = aiRepository.generateSkillGuide(q, photo, language)
                _skillGuideState.value = AiResultState.Success(result)
                communityRepository.incrementMetric(CommunityRepository.MetricField.BUSINESSES_HELPED)
            } catch (e: TimeoutCancellationException) {
                Log.e("BusinessVM", "Skill guide timed out", e)
                _skillGuideState.value = AiResultState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BusinessVM", "Skill guide failed", e)
                _skillGuideState.value = AiResultState.Error(e.localizedMessage ?: "Could not generate skill guide.")
            }
        }
    }
}
