package dev.realitech.hashcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R

@Composable
fun PlusScreen(active: Boolean, price: String, onBack: () -> Unit, onSubscribe: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Wash)) {
        RoundIconButton(
            Icons.AutoMirrored.Filled.ArrowBack,
            stringResource(R.string.back),
            onBack,
            Modifier.padding(start = 16.dp, top = 12.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                CloudLogo(Modifier.size(64.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.wordmark))
                        withStyle(SpanStyle(color = Pink)) { append("+") }
                    },
                    fontSize = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.04).em,
                    color = Ink,
                )
            }
            Feature(Icons.Filled.SdCard, R.string.plus_storage_title, R.string.plus_storage_body)
            Feature(Icons.Filled.Speed, R.string.plus_speed_title, R.string.plus_speed_body)
            Feature(Icons.Filled.Security, R.string.plus_secure_title, R.string.plus_secure_body)
            Feature(Icons.Filled.AdsClick, R.string.plus_adfree_title, R.string.plus_adfree_body)
        }
        if (active) {
            Text(
                stringResource(R.string.plus_active),
                Modifier.fillMaxWidth().padding(24.dp),
                color = Mint,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        } else {
            PillButton(
                stringResource(R.string.subscribe_for, price),
                onSubscribe,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: Int, body: Int) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(46.dp).sticker(CircleShape, fill = Mango, offset = 2.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = Ink)
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(stringResource(title), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Ink)
            Text(stringResource(body), color = Muted, lineHeight = 24.sp)
        }
    }
}
