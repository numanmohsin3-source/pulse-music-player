package com.pulsemusic.player.ui.components

import androidx.compose.foundation.layout.statusBarsPadding
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pulsemusic.player.data.AudioTrack
import com.pulsemusic.player.data.LastSession
import com.pulsemusic.player.ui.theme.PulseBg
import com.pulsemusic.player.ui.theme.PulseCyan
import com.pulsemusic.player.ui.theme.PulsePink
import com.pulsemusic.player.ui.theme.PulseSurface
import com.pulsemusic.player.ui.theme.PulseSurfaceAlt
import com.pulsemusic.player.ui.theme.PulseThemeOption
import com.pulsemusic.player.ui.theme.PulseThemeState

/** App brand bar with the theme button, shown above every tab. */
@Composable
fun PulseTopBar(onOpenThemes: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(PulseSurface, PulseBg)))
            .statusBarsPadding()
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(PulseCyan, PulsePink))),
            contentAlignment = Alignment.Center
        ) {
            Text("♪", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("MN Music", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                "${PulseThemeState.current.emoji} ${PulseThemeState.current.displayName}",
                color = PulseCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Surface(
            onClick = onOpenThemes,
            shape = RoundedCornerShape(50),
            color = PulseSurfaceAlt,
            border = BorderStroke(1.dp, PulseCyan.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Palette, contentDescription = "Theme", tint = PulseCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Theme", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ThemePickerDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = PulseSurface,
            border = BorderStroke(1.dp, PulseCyan.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Choose Theme", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("Whole app changes instantly", color = Color(0xFF94A3B8), fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PulseThemeOption.entries.forEach { option ->
                        val selected = PulseThemeState.current == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.horizontalGradient(listOf(option.glowTop, option.bg)))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) option.primary else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { PulseThemeState.set(option) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(option.emoji, fontSize = 24.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                option.displayName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            // Color preview dots
                            Box(Modifier.size(16.dp).clip(CircleShape).background(option.primary))
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(16.dp).clip(CircleShape).background(option.secondary))
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = option.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(PulseCyan, PulsePink)))
                        .clickable { onDismiss() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

/**
 * Shown on the player area when nothing is playing: the last song, the folder it was playing
 * from, where it stopped, and a button to continue from there.
 */
@Composable
fun ResumeLastPlayedBar(
    session: LastSession,
    track: AudioTrack?,
    loadAlbumArt: suspend (AudioTrack) -> Bitmap?,
    onResume: () -> Unit
) {
    val progress = if (session.durationMs > 0) (session.positionMs.toFloat() / session.durationMs).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .shadow(10.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(PulseSurfaceAlt, PulseSurface)))
            .border(1.dp, PulseCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .clickable(enabled = track != null, onClick = onResume)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (track != null) {
                TrackArtwork(track = track, loadAlbumArt = loadAlbumArt, size = 46.dp, cornerRadius = 12.dp)
            } else {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(PulseBg),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.History, contentDescription = null, tint = PulseCyan) }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = PulsePink, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "LAST PLAYED • ${session.timeAgo()}",
                        color = PulsePink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    session.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${session.sourceLabel.ifBlank { "📁 " + session.folderName }} • stopped at " +
                        AudioTrack.formatMillis(session.positionMs),
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onResume,
                enabled = track != null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PulseCyan, PulsePink)))
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(2.5.dp),
            color = PulseCyan,
            trackColor = Color.White.copy(alpha = 0.08f)
        )
    }
}
