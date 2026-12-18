package com.arshad.royalwatersort.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshad.royalwatersort.BuildConfig
import com.arshad.royalwatersort.ui.components.BOTTLE_ASPECT
import com.arshad.royalwatersort.ui.components.BottleView
import com.arshad.royalwatersort.ui.components.RoyalButton
import com.arshad.royalwatersort.ui.components.RoyalDialog
import com.arshad.royalwatersort.ui.components.RoyalIcons
import com.arshad.royalwatersort.ui.theme.Royal

// ------------------------------------------------------------------ Settings

@Composable
fun SettingsDialog(
    soundOn: Boolean,
    vibrationOn: Boolean,
    onSound: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit,
    onHowToPlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    RoyalDialog(onDismiss = onDismiss, title = "Settings") {
        SettingRow("Sound Effects", soundOn, onSound)
        SettingRow("Vibration", vibrationOn, onVibration)
        Spacer(Modifier.height(14.dp))
        RoyalButton("HOW TO PLAY", onHowToPlay, gold = false, icon = Icons.Filled.Info, modifier = Modifier.fillMaxWidth(), fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        RoyalButton("CLOSE", onDismiss, modifier = Modifier.fillMaxWidth(), fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Royal Water Sort v${BuildConfig.VERSION_NAME}\nPlays offline • Ads by Google AdMob",
            color = Royal.Muted.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Royal.Ivory, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Royal.Deep,
                checkedTrackColor = Royal.Gold,
                uncheckedThumbColor = Royal.Muted,
                uncheckedTrackColor = Color.Black.copy(alpha = 0.4f),
            ),
        )
    }
}

// ------------------------------------------------------------------ How to play

@Composable
fun HowToPlayDialog(onDismiss: () -> Unit) {
    RoyalDialog(onDismiss = onDismiss, title = "How to Play", dismissOnOutside = false) {
        Column(
            Modifier
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Mini illustration: mixed bottle -> empty bottle -> crowned bottle
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
            ) {
                BottleView(listOf(1, 0, 1, 0), Modifier.size(28.dp, 28.dp * BOTTLE_ASPECT), isSelected = true)
                Text("➜", color = Royal.Gold, fontSize = 22.sp, modifier = Modifier.padding(bottom = 36.dp))
                BottleView(listOf(0, 0), Modifier.size(28.dp, 28.dp * BOTTLE_ASPECT))
                Text("➜", color = Royal.Gold, fontSize = 22.sp, modifier = Modifier.padding(bottom = 36.dp))
                BottleView(listOf(0, 0, 0, 0), Modifier.size(28.dp, 28.dp * BOTTLE_ASPECT), isComplete = true)
            }
            Step("1", "Tap a bottle to lift it.")
            Step("2", "Tap another bottle to pour. The top colors must match, or the bottle must be empty, and there must be space.")
            Step("3", "Fill each bottle with 4 layers of ONE color. It gets a royal crown 👑 and is locked as done.")
            Step("🔒", "Hard and Hardest levels have 2 locked empty bottles. Watch 1 ad to unlock the bottle you tapped. The other one stays locked.")
            Tool(RoyalIcons.Undo, "Undo", "Take back a move. 2 free per level, then watch an ad.")
            Tool(RoyalIcons.Hint, "Hint", "Shows a good next move. 2 free per level, then watch an ad.")
            Tool(Icons.Filled.Refresh, "Restart", "Start the level again.")
            Tool(RoyalIcons.Bottle, "+Bottle", "Watch an ad for 1 extra empty bottle (max 1 per level).")
        }
        Spacer(Modifier.height(14.dp))
        RoyalButton("LET'S PLAY!", onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Step(number: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(50))
                .background(Royal.goldBrush),
            contentAlignment = Alignment.Center,
        ) { Text(number, color = Royal.Deep, fontWeight = FontWeight.Black, fontSize = 13.sp) }
        Spacer(Modifier.width(10.dp))
        Text(text, color = Royal.Ivory, fontSize = 14.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = name, tint = Royal.Gold, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(name, color = Royal.Gold, fontWeight = FontWeight.Black, fontSize = 14.sp, modifier = Modifier.width(64.dp))
        Text(text, color = Royal.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}
