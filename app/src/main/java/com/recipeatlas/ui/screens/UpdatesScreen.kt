package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.data.update.UpdateResult
import com.recipeatlas.ui.Nav
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun UpdatesScreen(nav: Nav, settings: AppSettings) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val packs by c.content.packs.collectAsState(initial = emptyList())
    var checking by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

    Scaffold(topBar = { BackTopBar(stringResource(R.string.updates), nav.back) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.updates_explain), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.updates_last_check, if (settings.lastUpdateCheck == 0L) stringResource(R.string.updates_never) else fmt.format(Date(settings.lastUpdateCheck))),
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    checking = true
                    message = null
                    scope.launch {
                        message = when (val r = c.updater.check()) {
                            is UpdateResult.Installed -> r.packs.joinToString("\n") { (t, v) -> res.getString(R.string.updates_installed, t, v) }
                            UpdateResult.UpToDate -> res.getString(R.string.updates_up_to_date)
                            is UpdateResult.Failed -> res.getString(R.string.updates_failed)
                        }
                        checking = false
                    }
                },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(if (checking) R.string.updates_checking else R.string.updates_check), Modifier.padding(start = 8.dp))
            }
            message?.let { Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }

            Text(stringResource(R.string.updates_packs), Modifier.padding(start = 16.dp, top = 16.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            packs.sortedBy { it.id }.forEach { p ->
                ListItem(
                    headlineContent = { Text(p.title.ifBlank { p.id }) },
                    supportingContent = { if (p.notes.isNotBlank()) Text(p.notes) },
                    trailingContent = { Text(stringResource(R.string.pack_version, p.version), style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
    }
}
