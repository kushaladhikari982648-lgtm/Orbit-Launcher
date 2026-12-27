package git.artdeell.mojo.orbit.ui

// Jetpack Compose Material 3 twin of the Orbit glass UI.
// Every composable here mirrors design-mockups/01-dashboard-home.jpg .. 09-profile-editor.jpg
// (and the remaining screens in OrbitScreens.kt) token for token: same wallpaper art,
// violet glass panels, cyan-to-violet gradient buttons, pill dock and right icon rail.
// See docs/ORBIT_UI.md for how to enable the Kotlin/Compose build and the
// fragment-by-fragment mapping to the existing View screens.

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import git.artdeell.mojo.R

object OrbitColors {
    val Cyan = Color(0xFF38E1FF)
    val CyanSoft = Color(0xFF7FE9FF)
    val Violet = Color(0xFFA65CFF)
    val Indigo = Color(0xFF6A7CFF)
    val DeepBg = Color(0xFF17122B)
    val PanelStart = Color(0xA6483568)
    val PanelMid = Color(0xB2332D55)
    val PanelEnd = Color(0xA61D2A4A)
    val ChipStart = Color(0xB82C3654)
    val ChipEnd = Color(0xA6202A44)
    val TextMuted = Color(0xFFAFC6E8)
    val Border = Color(0x59FFFFFF)
    val Gradient = Brush.horizontalGradient(listOf(Color(0xFF45D8F7), Color(0xFF6A7CFF), Color(0xFFA65CFF)))
    val GlassBrush = Brush.linearGradient(listOf(PanelStart, PanelMid, PanelEnd))
    val ChipBrush = Brush.linearGradient(listOf(ChipStart, ChipEnd))
}

private val OrbitDarkColors = darkColorScheme(
    primary = OrbitColors.Cyan,
    secondary = OrbitColors.Violet,
    background = OrbitColors.DeepBg,
    surface = Color(0xFF232038),
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun OrbitTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OrbitDarkColors, content = content)
}

/** Full-bleed sunset-islands wallpaper used behind every screen. */
@Composable
fun OrbitWallpaper(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.orbit_wallpaper),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize()
    )
}

/** Translucent violet glass panel with the pale mockup border. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerDp: Int = 28,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerDp.dp)
    Box(
        modifier
            .clip(shape)
            .background(OrbitColors.GlassBrush)
            .border(1.dp, OrbitColors.Border, shape)
            .padding(20.dp)
    ) { content() }
}

/** Cyan-to-violet gradient pill button (Download / Install / Save). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OrbitColors.Gradient)
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun OrbitWordmark(centered: Boolean = false) {
    Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            "ORBIT", color = Color.White, fontSize = 27.sp, fontFamily = FontFamily.Black,
            letterSpacing = 0.06.sp
        )
        Text(
            "LAUNCHER", color = OrbitColors.CyanSoft, fontSize = 9.sp,
            fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, letterSpacing = 0.52.sp
        )
    }
}

/** Small dark glass status chip (Vulkan / RAM 3072 MB / Fabric). */
@Composable
fun OrbitChip(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .clip(shape)
            .background(OrbitColors.ChipBrush)
            .border(1.dp, OrbitColors.Border, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
    }
}

/** Large glowing circular play button from the bottom dock. */
@Composable
fun PlayFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF3ED6FF), Color(0xFF6D6BFF), Color(0xFFB45CFF))
                )
            )
            .border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.orbit_ic_play), contentDescription = "Play", tint = Color.White, modifier = Modifier.size(36.dp))
    }
}

/** One circle of the vertical right-hand icon rail. */
@Composable
fun RailIcon(iconRes: Int, description: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(OrbitColors.ChipBrush)
            .border(if (selected) 2.dp else 1.dp, if (selected) OrbitColors.Cyan else OrbitColors.Border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Square glass chip used for the gear and search dock buttons. */
@Composable
fun DockChip(iconRes: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .size(54.dp)
            .clip(shape)
            .background(OrbitColors.ChipBrush)
            .border(1.dp, OrbitColors.Border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = description, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

/** Bottom-centre pill dock: account chip, play FAB, settings, search. */
@Composable
fun OrbitDock(
    accountName: String,
    accountVersion: String,
    onPlay: () -> Unit,
    onAccount: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(40.dp)
    Row(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xD9262B4A), Color(0xCC2E274F), Color(0xD91F2A4A))))
            .border(1.dp, Color.White.copy(alpha = 0.45f), shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(OrbitColors.ChipBrush)
                .border(1.dp, OrbitColors.Border, RoundedCornerShape(16.dp))
                .clickable(onClick = onAccount)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_px_accounts), contentDescription = null, tint = Color(0xFFFFA94D), modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(9.dp))
            Column {
                Text(accountName, color = Color.White, fontSize = 14.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                Text(accountVersion, color = OrbitColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.SansSerif)
            }
            Spacer(Modifier.width(8.dp))
            Icon(painterResource(R.drawable.orbit_ic_chevron_down), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        PlayFab(onPlay)
        Spacer(Modifier.width(12.dp))
        DockChip(R.drawable.ic_sharp_settings_24, "Settings", onSettings)
        Spacer(Modifier.width(12.dp))
        DockChip(R.drawable.orbit_ic_search, "Profiles", onSearch)
    }
}
