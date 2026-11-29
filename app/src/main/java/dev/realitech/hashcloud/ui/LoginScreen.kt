package dev.realitech.hashcloud.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import dev.realitech.hashcloud.R

@Composable
fun LoginScreen(
    onSignIn: () -> Unit,
    onNeedConsent: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    var terms by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(1.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CloudLogo(Modifier.size(180.dp))
        Spacer(Modifier.height(40.dp))
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.welcome_to))
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.wordmark)) }
            },
            fontSize = 26.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.continue_with_google), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(40.dp))

        Column(Modifier.widthIn(max = 320.dp)) {
            ConsentRow(terms, { terms = it }, stringResource(R.string.terms_of_use), onOpenTerms)
            ConsentRow(privacy, { privacy = it }, stringResource(R.string.privacy_policy), onOpenPrivacy)
        }
        Spacer(Modifier.height(24.dp))
        }

        Surface(
            onClick = { if (terms && privacy) onSignIn() else onNeedConsent() },
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(52.dp),
            shape = RoundedCornerShape(4.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFDADCE0)),
            shadowElevation = 2.dp,
        ) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                Image(painterResource(R.drawable.ic_google), null, Modifier.align(Alignment.CenterStart).size(22.dp))
                Text(
                    stringResource(R.string.sign_in),
                    Modifier.align(Alignment.Center),
                    color = Color(0xFF5F6368),
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                )
            }
        }
    }
    }
}

@Composable
private fun ConsentRow(checked: Boolean, onChecked: (Boolean) -> Unit, label: String, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked,
            onChecked,
            colors = CheckboxDefaults.colors(checkedColor = Yellow, checkmarkColor = Ink, uncheckedColor = Track),
        )
        TextButton(onOpen, Modifier.weight(1f)) {
            Text(label, color = YellowText, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Shown instead of Google sign-in when the build has no OAuth client ID. */
@Composable
fun LocalProfileDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.local_profile_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.local_profile_body))
                OutlinedTextField(
                    name,
                    { name = it.take(40) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.name_hint)) },
                    colors = fieldColors(),
                )
            }
        },
        confirmButton = {
            DialogButton(stringResource(R.string.sign_in), { onConfirm(name) }, enabled = name.isNotBlank())
        },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
