package dev.realitech.hashcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.Hashtag
import dev.realitech.hashcloud.data.Member
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun MembersScreen(
    hashtag: Hashtag,
    userId: String,
    /** Null until the first load finishes. */
    members: List<Member>?,
    loadFailed: Boolean,
    busy: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRemove: (Member) -> Unit,
) {
    val owner = hashtag.ownerId == userId
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }
    val dates = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val zone = remember { ZoneId.systemDefault() }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(stringResource(R.string.members), onBack)
        if (busy && members != null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint, trackColor = Wash)
        when {
            members != null -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "title") { Headline("#${hashtag.name}", Modifier.padding(bottom = 6.dp), large = false) }
                items(members, key = { it.id }) { member ->
                    MemberRow(
                        member = member,
                        you = member.id == userId,
                        joined = dates.format(Instant.ofEpochMilli(member.joinedAt).atZone(zone)),
                        onRemove = if (owner && !member.owner && member.id != userId) ({ removingId = member.id }) else null,
                    )
                }
            }
            loadFailed -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Text(stringResource(R.string.members_load_failed), color = Muted)
                PillButton(stringResource(R.string.retry), onRetry)
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Cobalt)
            }
        }
    }

    members?.firstOrNull { it.id == removingId }?.let { member ->
        ConfirmDialog(
            title = stringResource(R.string.remove_member_title, member.name),
            body = stringResource(R.string.remove_member_body),
            confirm = stringResource(R.string.remove_member),
            onDismiss = { removingId = null },
            onConfirm = { removingId = null; onRemove(member) },
        )
    }
}

/** [onRemove] is null when this viewer may not remove the member. */
@Composable
private fun MemberRow(member: Member, you: Boolean, joined: String, onRemove: (() -> Unit)?) {
    Row(
        // Room for the hard shadow, which is drawn outside the layout bounds.
        Modifier.fillMaxWidth().padding(end = 3.dp, bottom = 3.dp)
            .sticker(CardShape, shadow = if (member.owner) Mango else stickerColor(member.id))
            .padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).sticker(CircleShape, fill = if (member.owner) Mango else Wash, offset = 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                member.name.trim().take(1).uppercase().ifEmpty { "#" },
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = Ink,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                if (you) stringResource(R.string.member_you, member.name) else member.name,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (member.owner) stringResource(R.string.member_owner) else stringResource(R.string.member_joined, joined),
                fontSize = 13.sp,
                fontWeight = if (member.owner) FontWeight.Bold else FontWeight.Normal,
                color = if (member.owner) Cobalt else Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onRemove != null) DialogButton(stringResource(R.string.remove_member), onRemove, color = Danger)
    }
}
