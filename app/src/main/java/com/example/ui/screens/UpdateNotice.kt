package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.ZenSoftButton
import com.example.ui.theme.ZenTheme
import com.example.updates.AndroidRelease
import com.example.updates.UpdateStatus
import com.example.updates.UpdateViewModel

@Composable
internal fun UpdateNotice(release: AndroidRelease) {
    val context = LocalContext.current
    ZenSoftButton(
        onClick = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.page)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.update_no_browser, Toast.LENGTH_LONG).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.update_no_browser, Toast.LENGTH_LONG).show()
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("open_android_release")
    ) {
        Text(
            text = stringResource(R.string.update_available, release.version),
            style = MaterialTheme.typography.bodyMedium,
            color = ZenTheme.palette.accent
        )
    }
}

@Composable
internal fun UpdatePreferences(updates: UpdateViewModel) {
    val palette = ZenTheme.palette
    val status = updates.status
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        PreferenceSwitchItem(
            label = stringResource(R.string.update_automatically),
            checked = updates.automatic,
            onCheckedChange = updates::setAutomaticChecks,
            switchTag = "automatic_update_checks"
        )
        Text(
            text = stringResource(R.string.update_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        if (status is UpdateStatus.Available) {
            UpdateNotice(status.release)
        } else if (status != UpdateStatus.Idle) {
            Text(
                text = stringResource(
                    when (status) {
                        UpdateStatus.Checking -> R.string.update_checking
                        UpdateStatus.Current -> R.string.update_current
                        else -> R.string.update_unavailable
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (status != UpdateStatus.Checking) {
            ZenSoftButton(
                onClick = updates::checkNow,
                modifier = Modifier.fillMaxWidth().testTag("check_android_updates")
            ) {
                Text(
                    text = stringResource(R.string.update_check),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text
                )
            }
        }
    }
}
