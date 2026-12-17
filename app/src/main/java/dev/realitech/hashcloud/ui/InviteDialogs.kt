package dev.realitech.hashcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import dev.realitech.hashcloud.BuildConfig
import dev.realitech.hashcloud.Invite
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState
import kotlin.math.ceil
import kotlin.math.floor

// Light modules scanners need around a QR code.
private const val QUIET_ZONE = 4

/** The invite link of hashtag [name] as a QR code for someone nearby to scan. */
@Composable
fun InviteQrDialog(name: String, onDismiss: () -> Unit) {
    val matrix = remember(name) { qrMatrix(Invite.url(BuildConfig.LEGAL_BASE_URL, name)) }
    val label = stringResource(R.string.qr_description, name)
    StickerDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.show_qr),
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Canvas(
                    Modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp).aspectRatio(1f)
                        .sticker(CardShape, shadow = stickerColor(name)).clip(CardShape)
                        .semantics { contentDescription = label },
                ) {
                    val cells = matrix.width + 2 * QUIET_ZONE
                    val cell = size.minDimension / cells
                    for (y in 0 until matrix.height) {
                        for (x in 0 until matrix.width) {
                            if (!matrix[x, y]) continue
                            // Snapped to whole pixels so neighbouring modules leave no hairline gaps.
                            val left = floor((x + QUIET_ZONE) * cell)
                            val top = floor((y + QUIET_ZONE) * cell)
                            drawRect(
                                Ink,
                                Offset(left, top),
                                Size(ceil((x + QUIET_ZONE + 1) * cell) - left, ceil((y + QUIET_ZONE + 1) * cell) - top),
                            )
                        }
                    }
                }
                Text("#$name", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Ink, textAlign = TextAlign.Center)
                Text(stringResource(R.string.qr_hint), color = Muted, textAlign = TextAlign.Center)
            }
        },
        confirmButton = { DialogButton(stringResource(R.string.done), onDismiss) },
    )
}

/** Bare modules, without a margin: the canvas adds the quiet zone itself. */
private fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(
    text,
    BarcodeFormat.QR_CODE,
    0,
    0,
    mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M),
)

/** Asks where files shared from another app should go; [onPick] gets the hashtag's id. */
@Composable
fun ShareTargetDialog(count: Int, state: AppState, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    StickerDialog(
        onDismiss = onDismiss,
        title = pluralStringResource(R.plurals.add_shared_files, count, count),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.personal?.let { personal ->
                    OptionRow(Icons.Outlined.Lock, stringResource(R.string.personal_storage), Ink, Cobalt) { onPick(personal.id) }
                }
                for (hashtag in state.sharedHashtags) {
                    OptionRow(Icons.Filled.Tag, hashtag.name, shadow = stickerColor(hashtag.name)) { onPick(hashtag.id) }
                }
            }
        },
        confirmButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
