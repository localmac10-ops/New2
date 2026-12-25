package com.recipeatlas.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.BackupDoc
import com.recipeatlas.ui.Nav
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun BackupScreen(nav: Nav) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<BackupDoc?>(null) }
    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { c.backup.export(it) } }.isSuccess
            toast(res.getString(if (ok) R.string.backup_done else R.string.backup_failed))
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val doc = withContext(Dispatchers.IO) { runCatching { c.backup.read(ctx.contentResolver.openInputStream(uri)!!) }.getOrNull() }
            if (doc == null) toast(res.getString(R.string.backup_failed)) else pending = doc
        }
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.backup), nav.back) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.backup_explain), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.auto_backup_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { exporter.launch("recipe-atlas-${LocalDate.now()}.json") }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Download, null, Modifier.size(18.dp)); Text(stringResource(R.string.backup_export), Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Upload, null, Modifier.size(18.dp)); Text(stringResource(R.string.backup_import), Modifier.padding(start = 8.dp))
            }
        }
    }

    pending?.let { doc ->
        AlertDialog(
            onDismissRequest = { pending = null },
            text = { Text(stringResource(R.string.backup_restore_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        val n = runCatching { c.backup.restore(doc) }.getOrNull()
                        toast(if (n != null) res.getQuantityString(R.plurals.backup_restored, n, n) else res.getString(R.string.backup_failed))
                    }
                }) { Text(stringResource(R.string.backup_import)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
