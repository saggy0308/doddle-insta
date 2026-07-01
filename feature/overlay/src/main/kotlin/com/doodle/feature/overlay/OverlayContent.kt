package com.doodle.feature.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doodle.core.designsystem.DoodleTheme
import com.doodle.core.designsystem.LabeledSlider
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.SessionState
import com.doodle.feature.session.DoodleSessionManager

/** Root of the overlay: observes session state and renders the matching panel. */
@Composable
fun OverlayRoot(sessionManager: DoodleSessionManager) {
    val state by sessionManager.state.collectAsState()
    DoodleTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val s = state) {
                is SessionState.Preview -> PreviewScreen(s, sessionManager)
                is SessionState.AwaitingInput -> BottomPanel {
                    InputPanel(
                        onSubmit = { prompt -> sessionManager.submitInput(prompt, reference = null) },
                        onCancel = sessionManager::cancel,
                    )
                }
                is SessionState.Capturing,
                SessionState.Analyzing,
                -> BottomPanel { StatusPanel("Reading the screen…") }
                is SessionState.Generating -> BottomPanel {
                    StatusPanel("Generating doodle… (take ${s.attempt})")
                }
                is SessionState.Drawing -> BottomPanel { DrawingPanel(s.progress) }
                SessionState.Done -> BottomPanel { StatusPanel("Done ✏️") }
                is SessionState.Error -> BottomPanel {
                    ErrorPanel(
                        message = s.message,
                        retryable = s.retryable,
                        onRetry = sessionManager::retry,
                        onCancel = sessionManager::cancel,
                    )
                }
                SessionState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun PreviewScreen(state: SessionState.Preview, sm: DoodleSessionManager) {
    val region = state.analysis.effectiveRegion()
    PreviewCanvas(
        plan = state.plan,
        transform = state.transform,
        region = region,
        strokeColor = MaterialTheme.colorScheme.primary,
        onOffsetDelta = { dx, dy ->
            sm.updateTransform(
                state.transform.copy(
                    offsetXFraction = (state.transform.offsetXFraction + dx).coerceIn(DoodleTransform.OFFSET_RANGE),
                    offsetYFraction = (state.transform.offsetYFraction + dy).coerceIn(DoodleTransform.OFFSET_RANGE),
                ),
            )
        },
    )
    BottomPanel {
        PreviewControls(
            transform = state.transform,
            onTransform = sm::updateTransform,
            onRegenerate = sm::regenerate,
            onApprove = sm::approve,
            onCancel = sm::cancel,
        )
    }
}

/** A bottom-aligned translucent card holding the active panel. */
@Composable
private fun BottomPanel(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
private fun InputPanel(onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Text("What should I doodle?", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text("e.g. a tiny dragon around the last message") },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { if (text.isNotBlank()) onSubmit(text.trim()) },
            modifier = Modifier.weight(1f),
        ) { Text("Generate") }
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun PreviewControls(
    transform: DoodleTransform,
    onTransform: (DoodleTransform) -> Unit,
    onRegenerate: () -> Unit,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
) {
    Text("Adjust & approve", style = MaterialTheme.typography.titleMedium)
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        LabeledSlider(
            label = "Size",
            value = transform.scale,
            valueRange = DoodleTransform.SCALE_RANGE,
            onValueChange = { onTransform(transform.copy(scale = it)) },
        )
        LabeledSlider(
            label = "Rotation",
            value = transform.rotationDegrees,
            valueRange = DoodleTransform.ROTATION_RANGE,
            onValueChange = { onTransform(transform.copy(rotationDegrees = it)) },
            valueFormatter = { "${it.toInt()}°" },
        )
        LabeledSlider(
            label = "Thickness",
            value = transform.strokeWidthMultiplier,
            valueRange = DoodleTransform.STROKE_WIDTH_RANGE,
            onValueChange = { onTransform(transform.copy(strokeWidthMultiplier = it)) },
        )
        LabeledSlider(
            label = "Speed",
            value = transform.speedMultiplier,
            valueRange = DoodleTransform.SPEED_RANGE,
            onValueChange = { onTransform(transform.copy(speedMultiplier = it)) },
        )
    }
    Text(
        "Tip: drag the doodle to reposition it.",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 4.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        OutlinedButton(onClick = onRegenerate) { Text("Regenerate") }
        Button(onClick = onApprove, modifier = Modifier.weight(1f)) { Text("Draw it") }
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun StatusPanel(message: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.width(24.dp))
        Text(message, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun DrawingPanel(progress: Float) {
    Text("Drawing…", style = MaterialTheme.typography.titleMedium)
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    )
}

@Composable
private fun ErrorPanel(
    message: String,
    retryable: Boolean,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    Text("Something went wrong", style = MaterialTheme.typography.titleMedium)
    Text(message, modifier = Modifier.padding(vertical = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (retryable) {
            Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Retry") }
        }
        OutlinedButton(onClick = onCancel) { Text("Dismiss") }
    }
}
