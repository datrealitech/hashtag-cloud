package dev.realitech.hashcloud.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R

@Composable
fun PlusScreen(active: Boolean, price: String, onBack: () -> Unit, onToggle: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        IconButton(onBack, Modifier.padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 32.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CloudLogo(Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.wordmark) + " +",
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                )
            }
            Feature(Icons.Filled.SdCard, R.string.plus_storage_title, R.string.plus_storage_body)
            Feature(Icons.Filled.Speed, R.string.plus_speed_title, R.string.plus_speed_body)
            Feature(Icons.Filled.Security, R.string.plus_secure_title, R.string.plus_secure_body)
            Feature(Icons.Filled.AdsClick, R.string.plus_adfree_title, R.string.plus_adfree_body)
        }
        if (active) {
            PillButton(
                stringResource(R.string.plus_cancel),
                { onToggle(false) },
                Modifier.fillMaxWidth().padding(16.dp),
                container = MaterialTheme.colorScheme.surfaceVariant,
            )
        } else {
            PillButton(
                stringResource(R.string.subscribe_for, price),
                { onToggle(true) },
                Modifier.fillMaxWidth().padding(16.dp),
                container = Green,
                content = Color.White,
            )
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: Int, body: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(36.dp), tint = Yellow)
        Spacer(Modifier.width(20.dp))
        Column {
            Text(stringResource(title), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(stringResource(body), color = Muted)
        }
    }
}
