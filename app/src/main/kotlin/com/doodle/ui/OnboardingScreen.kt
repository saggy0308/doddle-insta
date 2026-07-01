package com.doodle.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.doodle.core.designsystem.LabeledSlider
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.AnthropicModel
import com.doodle.core.model.DoodleSettings
import com.doodle.core.model.DoodleTransform

@Composable
fun OnboardingScreen(
    viewModel: MainViewModel,
    onRequestOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestCapture: () -> Unit,
    onStopCapture: () -> Unit,
) {
    val settings by viewModel.settings.collectAsState()
    val apiKeyPresent by viewModel.apiKeyPresent.collectAsState()

    // Recompute permission status whenever the screen resumes (after returning
    // from a system settings screen).
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshKey by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val context = LocalContext.current
    val status = remember(refreshKey) {
        PermissionStatus(
            overlay = PermissionChecks.canDrawOverlays(context),
            accessibility = PermissionChecks.isAccessibilityEnabled(context),
            notifications = PermissionChecks.hasNotificationPermission(context),
            captureReady = viewModel.isCaptureReady,
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Doodle Assistant", style = MaterialTheme.typography.headlineSmall)

            LegalCard()

            SetupCard(
                status = status,
                onRequestOverlay = onRequestOverlay,
                onOpenAccessibility = onOpenAccessibility,
                onRequestNotifications = onRequestNotifications,
                onRequestCapture = onRequestCapture,
                onStopCapture = onStopCapture,
            )

            ApiKeyCard(
                apiKeyPresent = apiKeyPresent,
                onSave = viewModel::setApiKey,
                onClear = viewModel::clearApiKey,
            )

            AiSettingsCard(
                settings = settings,
                onProvider = viewModel::setProvider,
                onModel = viewModel::setModel,
                onCache = viewModel::setCacheEnabled,
            )

            BehaviorCard(
                settings = settings,
                onTriggerWindow = viewModel::setTriggerWindow,
                onSpeed = viewModel::setDefaultSpeed,
                onThickness = viewModel::setDefaultStrokeWidth,
            )

            HowToCard()
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun LegalCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Personal / educational use only", style = MaterialTheme.typography.titleMedium)
            Text(
                "Automating Instagram violates its Terms of Service and could get your account " +
                    "restricted. This app also can't be published on Google Play (accessibility " +
                    "automation policy). Use it on your own device at your own risk.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SetupCard(
    status: PermissionStatus,
    onRequestOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestCapture: () -> Unit,
    onStopCapture: () -> Unit,
) {
    SectionCard("Setup") {
        StatusRow(
            label = "Draw over other apps",
            granted = status.overlay,
            actionLabel = "Grant",
            onAction = onRequestOverlay,
        )
        StatusRow(
            label = "Accessibility service",
            granted = status.accessibility,
            actionLabel = "Open settings",
            onAction = onOpenAccessibility,
        )
        StatusRow(
            label = "Notifications",
            granted = status.notifications,
            actionLabel = "Allow",
            onAction = onRequestNotifications,
        )
        StatusRow(
            label = "Screen capture",
            granted = status.captureReady,
            actionLabel = if (status.captureReady) "Restart" else "Enable",
            onAction = onRequestCapture,
        )
        if (status.captureReady) {
            OutlinedButton(onClick = onStopCapture) { Text("Turn off screen capture") }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label)
            Text(
                if (granted) "Enabled" else "Not enabled",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        Button(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun ApiKeyCard(
    apiKeyPresent: Boolean,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
) {
    SectionCard("AI API key") {
        Text(
            if (apiKeyPresent) "A key is saved (stored encrypted)." else "No key saved yet.",
            style = MaterialTheme.typography.bodySmall,
        )
        var key by remember { mutableStateOf("") }
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Anthropic API key") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { if (key.isNotBlank()) { onSave(key.trim()); key = "" } },
                modifier = Modifier.weight(1f),
            ) { Text("Save key") }
            if (apiKeyPresent) OutlinedButton(onClick = onClear) { Text("Clear") }
        }
    }
}

@Composable
private fun AiSettingsCard(
    settings: DoodleSettings,
    onProvider: (AiProviderType) -> Unit,
    onModel: (AnthropicModel) -> Unit,
    onCache: (Boolean) -> Unit,
) {
    SectionCard("AI") {
        Text("Provider", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.providerType == AiProviderType.ANTHROPIC,
                onClick = { onProvider(AiProviderType.ANTHROPIC) },
                label = { Text("Claude (cloud)") },
            )
            FilterChip(
                selected = settings.providerType == AiProviderType.FAKE,
                onClick = { onProvider(AiProviderType.FAKE) },
                label = { Text("Offline demo") },
            )
        }
        if (settings.providerType == AiProviderType.ANTHROPIC) {
            Text("Model", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnthropicModel.entries.forEach { model ->
                    FilterChip(
                        selected = settings.anthropicModel == model,
                        onClick = { onModel(model) },
                        label = { Text(model.displayName) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Cache generated doodles")
            Switch(checked = settings.cacheEnabled, onCheckedChange = onCache)
        }
    }
}

@Composable
private fun BehaviorCard(
    settings: DoodleSettings,
    onTriggerWindow: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onThickness: (Float) -> Unit,
) {
    SectionCard("Behavior") {
        LabeledSlider(
            label = "Trigger window",
            value = settings.triggerWindowMs.toFloat(),
            valueRange = DoodleSettings.MIN_TRIGGER_WINDOW_MS.toFloat()..DoodleSettings.MAX_TRIGGER_WINDOW_MS.toFloat(),
            onValueChange = { onTriggerWindow(it.toLong()) },
            valueFormatter = { "${it.toInt()} ms" },
        )
        LabeledSlider(
            label = "Default speed",
            value = settings.defaultSpeedMultiplier,
            valueRange = DoodleTransform.SPEED_RANGE,
            onValueChange = onSpeed,
        )
        LabeledSlider(
            label = "Default thickness",
            value = settings.defaultStrokeWidthMultiplier,
            valueRange = DoodleTransform.STROKE_WIDTH_RANGE,
            onValueChange = onThickness,
        )
    }
}

@Composable
private fun HowToCard() {
    SectionCard("How to use") {
        Text(
            "1. Grant everything above and save your API key.\n" +
                "2. Open an Instagram chat and enter its drawing mode.\n" +
                "3. Press Volume Up three times quickly.\n" +
                "4. Type what to doodle, tweak it in the preview, then tap \"Draw it\".",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
