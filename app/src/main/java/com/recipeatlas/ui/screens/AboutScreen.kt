package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.recipeatlas.BuildConfig
import com.recipeatlas.R
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.art.DishArt

@Composable
fun AboutScreen(nav: Nav) {
    Scaffold(topBar = { BackTopBar(stringResource(R.string.about), nav.back) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DishArt("recipe-atlas", "plate", emptyList(), "main", Modifier.size(120.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.version_x, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.about_body), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.about_licenses), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
