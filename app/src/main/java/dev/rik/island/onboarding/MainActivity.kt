package dev.rik.island.onboarding

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rik.island.data.IslandNotification
import dev.rik.island.data.IslandRepository
import dev.rik.island.settings.IslandSettings
import dev.rik.island.ui.IslandTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { IslandTheme { HomeScreen() } }
    }
}

@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    var status by remember { mutableStateOf(context.readPermissionStatus()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = context.readPermissionStatus() }
    val prefs by IslandSettings.state.collectAsStateWithLifecycle()

    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Island", style = MaterialTheme.typography.headlineLarge)

            SectionTitle("Setup")
            PermissionCard(
                title = "Notification access",
                body = "Lets the island show your notifications. Nothing leaves your phone.",
                granted = status.notificationAccess,
                onGrant = { context.startActivity(context.notificationAccessIntent()) },
            )
            PermissionCard(
                title = "Accessibility service",
                body = "Draws the island over the status bar. If the switch is greyed out: " +
                    "App info → ⋮ → Allow restricted settings, then try again.",
                granted = status.accessibility,
                onGrant = { context.startActivity(accessibilityIntent()) },
                secondaryLabel = "App info",
                onSecondary = { context.startActivity(context.appInfoIntent()) },
            )
            PermissionCard(
                title = "Unrestricted battery",
                body = "Recommended on Motorola so the system doesn't stop the island.",
                granted = status.batteryUnrestricted,
                onGrant = { context.startActivity(context.batteryExemptionIntent()) },
            )

            SectionTitle("Island")
            SettingSwitch("Show island", prefs.enabled) { on -> IslandSettings.update { it.copy(enabled = on) } }
            SettingSwitch("Music in island", prefs.musicEnabled) { on -> IslandSettings.update { it.copy(musicEnabled = on) } }
            SettingSwitch("Charging & battery alerts", prefs.batteryAlertsEnabled) { on ->
                IslandSettings.update { it.copy(batteryAlertsEnabled = on) }
            }
            SettingSwitch(
                "Show notification content on lock screen",
                prefs.showContentWhenLocked,
            ) { on -> IslandSettings.update { it.copy(showContentWhenLocked = on) } }
            SettingSlider("Auto-collapse", "${prefs.autoCollapseSeconds} s", prefs.autoCollapseSeconds.toFloat(), 2f..10f, steps = 7) { v ->
                IslandSettings.update { it.copy(autoCollapseSeconds = v.roundToInt()) }
            }
            SettingSlider("Animation speed", "%.1f×".format(prefs.animationSpeed), prefs.animationSpeed, 0.5f..2f) { v ->
                IslandSettings.update { it.copy(animationSpeed = v) }
            }
            SettingSlider("Width", "%.0f%%".format(prefs.widthScale * 100), prefs.widthScale, 0.7f..1.5f) { v ->
                IslandSettings.update { it.copy(widthScale = v) }
            }
            SettingSlider("Height", "%.0f%%".format(prefs.heightScale * 100), prefs.heightScale, 0.8f..1.4f) { v ->
                IslandSettings.update { it.copy(heightScale = v) }
            }
            SettingSlider("Horizontal position", "%.0f dp".format(prefs.offsetXDp), prefs.offsetXDp, -40f..40f) { v ->
                IslandSettings.update { it.copy(offsetXDp = v) }
            }
            SettingSlider("Vertical position", "%.0f dp".format(prefs.offsetYDp), prefs.offsetYDp, -20f..20f) { v ->
                IslandSettings.update { it.copy(offsetYDp = v) }
            }

            Button(
                onClick = { IslandRepository.show(previewNotification(context)) },
                enabled = status.accessibility && prefs.enabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Preview notification") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionCard(
    title: String,
    body: String,
    granted: Boolean,
    onGrant: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (granted) "✓  $title" else title, style = MaterialTheme.typography.titleSmall)
            if (!granted) {
                Text(body, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onGrant) { Text("Grant") }
                    if (secondaryLabel != null) OutlinedButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
            }
        }
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column {
        Row {
            Text(label, Modifier.weight(1f))
            Text(valueText, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value, onChange, valueRange = range, steps = steps)
    }
}

private fun previewNotification(context: Context) = IslandNotification(
    key = "island-preview",
    packageName = context.packageName,
    appName = "Island",
    title = "Preview",
    text = "This is how notifications will look around your camera. Tap to expand, swipe to dismiss.",
    icon = context.packageManager.getApplicationIcon(context.packageName).toBitmap(128, 128),
    contentIntent = null,
    autoCancel = false,
    isPrivate = false,
)
