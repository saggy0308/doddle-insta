package com.doodle.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doodle.core.datastore.SecureKeyStore
import com.doodle.core.datastore.SettingsRepository
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.AnthropicModel
import com.doodle.core.model.DoodleSettings
import com.doodle.feature.capture.CaptureController
import com.doodle.feature.capture.ScreenCaptureService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val secureKeyStore: SecureKeyStore,
    private val captureController: CaptureController,
) : ViewModel() {

    val settings: StateFlow<DoodleSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, DoodleSettings())

    private val _apiKeyPresent = MutableStateFlow(secureKeyStore.hasApiKey())
    val apiKeyPresent: StateFlow<Boolean> = _apiKeyPresent.asStateFlow()

    val isCaptureReady: Boolean get() = captureController.isReady

    fun setApiKey(key: String) {
        secureKeyStore.setApiKey(key)
        _apiKeyPresent.value = secureKeyStore.hasApiKey()
    }

    fun clearApiKey() {
        secureKeyStore.clearApiKey()
        _apiKeyPresent.value = false
    }

    fun setProvider(type: AiProviderType) = viewModelScope.launch { settingsRepository.setProvider(type) }
    fun setModel(model: AnthropicModel) = viewModelScope.launch { settingsRepository.setModel(model) }
    fun setCacheEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setCacheEnabled(enabled) }
    fun setTriggerWindow(ms: Long) = viewModelScope.launch { settingsRepository.setTriggerWindow(ms) }
    fun setDefaultSpeed(value: Float) = viewModelScope.launch { settingsRepository.setDefaultSpeed(value) }
    fun setDefaultStrokeWidth(value: Float) = viewModelScope.launch { settingsRepository.setDefaultStrokeWidth(value) }

    /** Start the foreground capture service with the granted consent result. */
    fun startCapture(resultCode: Int, data: Intent) {
        ContextCompat.startForegroundService(
            context,
            ScreenCaptureService.startIntent(context, resultCode, data),
        )
    }

    fun stopCapture() {
        context.startService(ScreenCaptureService.stopIntent(context))
    }
}
