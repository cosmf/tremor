package io.github.cosmf.tremor.ui.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS
private const val PREFS = "permissions"
private const val KEY_ASKED = "notificationsAsked"

/**
 * The runtime-permission flow for POST_NOTIFICATIONS (Android 13+):
 *  1. Never asked: explain what the notification is for, and ask only when the user taps Allow.
 *  2. Refused once: Android lets the app ask again, so show the rationale (why it matters after a
 *     quake) with Allow again.
 *  3. Refused for good (asked before, and Android no longer shows the dialog): offer the system
 *     settings page instead, which is the only way back.
 * Refusing never breaks anything: the sync runs the same, only the notification is skipped.
 * "Not now" hides the card until the next app start, so the way back is always there.
 *
 * Platform glue, so it holds its own state; the screens it sits in stay stateless.
 */
@Composable
fun NotificationPermissionBanner(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return // granted at install time
    val context = LocalContext.current
    val activity = LocalActivity.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    var granted by remember { mutableStateOf(isGranted(context)) }
    var askedBefore by remember { mutableStateOf(prefs.getBoolean(KEY_ASKED, false)) }
    var showRationale by remember { mutableStateOf(shouldShowRationale(activity)) }
    var dismissed by rememberSaveable { mutableStateOf(false) }

    // Re-check whenever the screen resumes: the user may have changed it in the system settings.
    LifecycleResumeEffect(Unit) {
        granted = isGranted(context)
        showRationale = shouldShowRationale(activity)
        onPauseOrDispose { }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        granted = isGranted
        askedBefore = true
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
        showRationale = shouldShowRationale(activity)
    }

    if (granted || dismissed) return
    val blocked = askedBefore && !showRationale

    Card(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = when {
                    blocked -> "Notifications are off for Tremor"
                    showRationale -> "Why Tremor asks for notifications"
                    else -> "Know when Tremor has synced"
                },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = when {
                    blocked -> "Tremor keeps working without them, but it cannot tell you when a report " +
                        "you wrote offline got through. You can turn them on in the system settings."
                    showRationale -> "After a quake the network is often down. Tremor keeps your report and " +
                        "sends it later; a quiet notification is the only way to tell you it arrived."
                    else -> "Tremor refreshes earthquakes and sends your felt reports in the background. " +
                        "Allow a quiet notification when that is done?"
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (blocked) {
                    Button(onClick = { openNotificationSettings(context) }) { Text("Open settings") }
                } else {
                    Button(onClick = { launcher.launch(PERMISSION) }) { Text("Allow") }
                }
                TextButton(onClick = { dismissed = true }) { Text("Not now") }
            }
        }
    }
}

private fun isGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

private fun shouldShowRationale(activity: Activity?): Boolean =
    activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, PERMISSION)

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
