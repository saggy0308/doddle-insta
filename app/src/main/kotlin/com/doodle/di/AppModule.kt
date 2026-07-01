package com.doodle.di

import android.content.Context
import com.doodle.core.common.DefaultDispatcherProvider
import com.doodle.core.common.DispatcherProvider
import com.doodle.core.database.DoodleCacheDao
import com.doodle.core.database.DoodleDatabase
import com.doodle.core.database.HistoryDao
import com.doodle.core.datastore.SecureKeyStore
import com.doodle.core.datastore.SettingsRepository
import com.doodle.core.model.AiProviderType
import com.doodle.feature.ai.AiDoodleProvider
import com.doodle.feature.ai.AiDoodleRepository
import com.doodle.feature.ai.AnthropicCredentials
import com.doodle.feature.ai.AnthropicProvider
import com.doodle.feature.ai.DoodleJson
import com.doodle.feature.ai.FakeAiDoodleProvider
import com.doodle.feature.capture.CaptureController
import com.doodle.feature.gesture.DoodleGestureBuilder
import com.doodle.feature.gesture.GestureExecutorHolder
import com.doodle.feature.overlay.OverlayHost
import com.doodle.feature.session.DoodleSessionManager
import com.doodle.feature.vision.OcrAnalyzer
import com.doodle.feature.vision.ScreenAnalyzer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun dispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

    @Provides
    @Singleton
    fun appScope(dispatchers: DispatcherProvider): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatchers.default)

    @Provides
    @Singleton
    fun json(): Json = DoodleJson

    @Provides
    @Singleton
    fun okHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    // --- Storage ---

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): DoodleDatabase =
        DoodleDatabase.build(context)

    @Provides
    fun cacheDao(db: DoodleDatabase): DoodleCacheDao = db.cacheDao()

    @Provides
    fun historyDao(db: DoodleDatabase): HistoryDao = db.historyDao()

    @Provides
    @Singleton
    fun settingsRepository(@ApplicationContext context: Context): SettingsRepository =
        SettingsRepository(context)

    @Provides
    @Singleton
    fun secureKeyStore(@ApplicationContext context: Context): SecureKeyStore =
        SecureKeyStore(context)

    // --- Capture / gesture ---

    @Provides
    @Singleton
    fun captureController(): CaptureController = CaptureController()

    @Provides
    @Singleton
    fun gestureExecutorHolder(): GestureExecutorHolder = GestureExecutorHolder()

    @Provides
    @Singleton
    fun gestureBuilder(): DoodleGestureBuilder = DoodleGestureBuilder()

    // --- Vision ---

    @Provides
    @Singleton
    fun screenAnalyzer(): ScreenAnalyzer = ScreenAnalyzer(OcrAnalyzer())

    // --- AI providers ---

    @Provides
    @Singleton
    fun anthropicProvider(
        client: OkHttpClient,
        secureKeyStore: SecureKeyStore,
        settingsRepository: SettingsRepository,
    ): AnthropicProvider = AnthropicProvider(
        client = client,
        credentialsProvider = {
            val key = secureKeyStore.getApiKey()
            if (key.isNullOrBlank()) {
                null
            } else {
                AnthropicCredentials(key, settingsRepository.settings.first().anthropicModel.id)
            }
        },
    )

    @Provides
    @Singleton
    fun aiProviders(anthropic: AnthropicProvider): Map<AiProviderType, AiDoodleProvider> = mapOf(
        AiProviderType.ANTHROPIC to anthropic,
        AiProviderType.FAKE to FakeAiDoodleProvider(),
    )

    @Provides
    @Singleton
    fun aiRepository(
        providers: Map<AiProviderType, AiDoodleProvider>,
        cacheDao: DoodleCacheDao,
        json: Json,
    ): AiDoodleRepository = AiDoodleRepository(providers, cacheDao, json)

    // --- Orchestration ---

    @Provides
    @Singleton
    fun sessionManager(
        captureController: CaptureController,
        screenAnalyzer: ScreenAnalyzer,
        aiRepository: AiDoodleRepository,
        gestureBuilder: DoodleGestureBuilder,
        executorHolder: GestureExecutorHolder,
        settingsRepository: SettingsRepository,
        dispatchers: DispatcherProvider,
        appScope: CoroutineScope,
    ): DoodleSessionManager = DoodleSessionManager(
        captureController = captureController,
        screenAnalyzer = screenAnalyzer,
        aiRepository = aiRepository,
        gestureBuilder = gestureBuilder,
        executorHolder = executorHolder,
        settingsRepository = settingsRepository,
        dispatchers = dispatchers,
        appScope = appScope,
    )

    @Provides
    @Singleton
    fun overlayHost(
        @ApplicationContext context: Context,
        sessionManager: DoodleSessionManager,
    ): OverlayHost = OverlayHost(context, sessionManager)
}
