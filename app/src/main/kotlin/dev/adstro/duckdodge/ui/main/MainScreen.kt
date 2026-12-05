/*
 * Copyright 2026 Adam Stroud
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.adstro.duckdodge.ui.main

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.adstro.duckdodge.DuckGuardService
import dev.adstro.duckdodge.NotificationMute
import dev.adstro.duckdodge.R
import dev.adstro.duckdodge.ui.theme.DuckDodgeTheme

@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  var hasAccess by remember { mutableStateOf(false) }
  LifecycleResumeEffect(Unit) {
    hasAccess = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    // Access revoked while the process was dead leaves no listener to restore the stream.
    if (!hasAccess) NotificationMute.reconcile(context, mediaPlaying = false)
    onPauseOrDispose {}
  }
  MainScreen(hasAccess = hasAccess, onOpenSettings = { context.openListenerSettings() }, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainScreen(hasAccess: Boolean, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
  Scaffold(modifier = modifier, topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) {
    innerPadding ->
    Column(
      modifier = Modifier.padding(innerPadding).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(stringResource(R.string.explanation), style = MaterialTheme.typography.bodyLarge)
      Text(
        stringResource(if (hasAccess) R.string.status_active else R.string.status_needs_access),
        style = MaterialTheme.typography.titleMedium,
      )
      if (hasAccess) {
        OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.manage_access)) }
      } else {
        Button(onClick = onOpenSettings) { Text(stringResource(R.string.grant_access)) }
      }
    }
  }
}

private fun Context.openListenerSettings() {
  val intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(
          Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
          ComponentName(this, DuckGuardService::class.java).flattenToString(),
        )
    } else {
      Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
  startActivity(intent)
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun MainScreenPreview() {
  DuckDodgeTheme { MainScreen(hasAccess = false, onOpenSettings = {}) }
}
