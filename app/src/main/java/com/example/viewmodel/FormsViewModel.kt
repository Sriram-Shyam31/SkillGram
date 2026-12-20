package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.AiResultState
import com.example.data.CommunityRepository
import com.example.data.FormAnalysisResult
import com.example.data.GeminiAiRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FormsViewModel(
    private val aiRepository: GeminiAiRepository,
    private val communityRepository: CommunityRepository
) : ViewModel() {

    private val _pastedText = MutableStateFlow("")
    val pastedText: StateFlow<String> = _pastedText.asStateFlow()

    private val _photoUri = MutableStateFlow<Uri?>(null)
    val photoUri: StateFlow<Uri?> = _photoUri.asStateFlow()

    private val _analysisState = MutableStateFlow<AiResultState<FormAnalysisResult>>(AiResultState.Idle)
    val analysisState: StateFlow<AiResultState<FormAnalysisResult>> = _analysisState.asStateFlow()

    fun updatePastedText(value: String) {
        _pastedText.value = value
    }

    fun updatePhotoUri(uri: Uri?) {
        _photoUri.value = uri
    }

    fun toggleChecklistItem(itemId: Int) {
        val current = _analysisState.value
        if (current is AiResultState.Success) {
            val updatedList = current.data.checklist.map { item ->
                if (item.id == itemId) item.copy(checked = !item.checked) else item
            }
            _analysisState.value = AiResultState.Success(current.data.copy(checklist = updatedList))
        }
    }

    fun analyzeForm(photo: Bitmap?, language: AppLanguage, validationMessage: String) {
        val text = _pastedText.value.trim()
        if (text.isBlank() && photo == null) {
            _analysisState.value = AiResultState.Error(validationMessage)
            return
        }
        viewModelScope.launch {
            _analysisState.value = AiResultState.Loading
            try {
                val result = aiRepository.analyzeForm(text, photo, language)
                _analysisState.value = AiResultState.Success(result)
                communityRepository.incrementMetric(CommunityRepository.MetricField.FORMS_SIMPLIFIED)
            } catch (e: TimeoutCancellationException) {
                Log.e("FormsVM", "Form analysis timed out", e)
                _analysisState.value = AiResultState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FormsVM", "Form analysis failed", e)
                _analysisState.value = AiResultState.Error(e.localizedMessage ?: "Could not simplify this form.")
            }
        }
    }
}
