package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.network.ConnectivityStatus

/** Home-menu shortcuts, not a claim that either service offers an in-app hosting API. */
@Composable
internal fun ServerHostingCard(modifier: Modifier = Modifier) {
    val online by ConnectivityStatus.online.collectAsStateWithLifecycle()
    // Home's URI handler uses the existing open-link confirmation and browser path.
    // No WebView, automatic sign-in, background requests or hosting-password collection.
    val uriHandler = LocalUriHandler.current

    BackgroundCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.servers_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.servers_summary), style = MaterialTheme.typography.bodyMedium)
            if (!online) {
                Text(
                    stringResource(R.string.servers_offline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ServerHost.entries.forEach { host ->
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = online,
                    onClick = { uriHandler.openUri(host.url) }
                ) {
                    Text(stringResource(R.string.servers_open_host, host.displayName))
                }
                // Addresses stay visible/copyable offline without contacting the provider.
                SelectionContainer {
                    Text(host.url, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(stringResource(R.string.servers_join_help), style = MaterialTheme.typography.bodySmall)
        }
    }
}
