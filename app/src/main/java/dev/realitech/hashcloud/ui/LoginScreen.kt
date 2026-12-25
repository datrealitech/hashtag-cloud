package dev.realitech.hashcloud.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R

@Composable
fun LoginScreen(
    /** False while the build has no Google client ID; the button then starts a guest account. */
    google: Boolean,
    onSignIn: () -> Unit,
    onNeedConsent: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    var terms by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Wash)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                CloudLogo(Modifier.size(92.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.welcome_to))
                        append("\n")
                        withStyle(SpanStyle(color = Cobalt)) { append(stringResource(R.string.wordmark)) }
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 40.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-0.04).em,
                    color = Ink,
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.login_lead), color = Muted, fontSize = 17.sp, lineHeight = 26.sp)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecorChip(stringResource(R.string.login_chip_1), -5f, Pink)
                    DecorChip(stringResource(R.string.login_chip_2), 3f, Mint)
                    DecorChip(stringResource(R.string.login_chip_3), -2f, Mango)
                }
            }

            Column(Modifier.padding(top = 20.dp).widthIn(max = 480.dp)) {
                ConsentRow(terms, { terms = it }, stringResource(R.string.terms_of_use), onOpenTerms)
                ConsentRow(privacy, { privacy = it }, stringResource(R.string.privacy_policy), onOpenPrivacy)
                Spacer(Modifier.height(12.dp))
                PillButton(
                    stringResource(if (google) R.string.continue_with_google else R.string.continue_as_guest),
                    { if (terms && privacy) onSignIn() else onNeedConsent() },
                    Modifier.fillMaxWidth(),
                    container = Color.White,
                    content = Ink,
                    icon = {
                        if (google) Image(painterResource(R.drawable.ic_google), null, Modifier.size(22.dp))
                        else Icon(Icons.Filled.Person, null, Modifier.size(22.dp))
                    },
                )
            }
        }
    }
}

@Composable
private fun DecorChip(text: String, tilt: Float, shadow: Color) {
    Text(
        text,
        Modifier.graphicsLayer { rotationZ = tilt }.sticker(CircleShape, shadow = shadow)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        color = Ink,
    )
}

@Composable
private fun ConsentRow(checked: Boolean, onChecked: (Boolean) -> Unit, label: String, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val box = RoundedCornerShape(8.dp)
        Box(
            Modifier.size(44.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChecked)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(28.dp).sticker(box, fill = if (checked) Mango else Color.White, offset = 2.dp),
                contentAlignment = Alignment.Center,
            ) { if (checked) Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Ink) }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            color = Cobalt,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            textDecoration = TextDecoration.Underline,
        )
    }
}

/** Shown instead of Google sign-in when the build has no OAuth client ID. */
@Composable
fun LocalProfileDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    StickerDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.local_profile_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.local_profile_body), color = Muted)
                StickerField(name, { name = it.take(40) }, stringResource(R.string.name_hint))
            }
        },
        confirmButton = {
            DialogButton(stringResource(R.string.sign_in), { onConfirm(name) }, enabled = name.isNotBlank())
        },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
