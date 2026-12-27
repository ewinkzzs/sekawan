package com.museai.container.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.museai.container.R
import com.museai.container.tr

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Image(
            painterResource(R.drawable.ic_muse_mascots),
            contentDescription = null,
            modifier = Modifier.size(width = 200.dp, height = 102.dp)
        )
        Text(
            tr("Sekawan terkunci", "Sekawan is locked"),
            style = MaterialTheme.typography.headlineSmall,
            color = MuseColors.TextPrimary
        )
        Text(
            tr("Buka dengan sidik jari, wajah, atau PIN HP.", "Unlock with your fingerprint, face, or phone PIN."),
            style = MaterialTheme.typography.bodyMedium,
            color = MuseColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        PillButton(onClick = onUnlock, modifier = Modifier.padding(top = 12.dp)) {
            Icon(Icons.Rounded.Fingerprint, null)
            Text(tr("Buka kunci", "Unlock"), style = MaterialTheme.typography.labelLarge)
        }
    }
}
