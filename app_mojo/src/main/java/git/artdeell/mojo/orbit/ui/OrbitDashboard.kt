package git.artdeell.mojo.orbit.ui

// Compose twins of mockups 01.jpg (dashboard), 02.jpg (profiles), 03.jpg (mods),
// 04.jpg (modpacks), 06.jpg (tools) and 07.jpg (account sign-in).

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import git.artdeell.mojo.R

@Composable
fun OrbitScreenScaffold(
    railSelected: String,
    onRailVersions: () -> Unit,
    onRailMods: () -> Unit,
    onRailModpacks: () -> Unit,
    onRailTools: () -> Unit,
    onRailDiscord: () -> Unit,
    onRailSettings: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        OrbitWallpaper()
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OrbitWordmark()
                Spacer(Modifier.weight(1f))
            }
        }
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RailIcon(R.drawable.orbit_ic_cube, "Profiles", railSelected == "versions", onRailVersions)
            RailIcon(R.drawable.ic_px_folder, "Mods", railSelected == "mods", onRailMods)
            RailIcon(R.drawable.orbit_ic_layers, "Modpacks", railSelected == "modpacks", onRailModpacks)
            RailIcon(R.drawable.ic_px_runtime_mgr, "Tools", railSelected == "tools", onRailTools)
            RailIcon(R.drawable.ic_discord, "Discord", railSelected == "discord", onRailDiscord)
            RailIcon(R.drawable.ic_sharp_settings_24, "Settings", railSelected == "settings", onRailSettings)
        }
        content()
    }
}

/** Mockup 01: empty scenic centre, status chips and pill dock at the bottom. */
@Composable
fun OrbitDashboardScreen(
    accountName: String,
    accountVersion: String,
    renderer: String,
    ramMb: Int,
    loader: String,
    showTools: Boolean = false,
    onPlay: () -> Unit,
    onAccount: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onTool: (String) -> Unit = {}
) {
    Box(Modifier.fillMaxSize()) {
        OrbitWallpaper()
        if (showTools) {
            Box(Modifier.fillMaxSize().padding(26.dp)) {
                OrbitToolsContent(onTool)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrbitChip(renderer)
                OrbitChip("RAM $ramMb MB")
                OrbitChip(loader)
            }
            Spacer(Modifier.height(12.dp))
            OrbitDock(accountName, accountVersion, onPlay, onAccount, onSettings, onSearch)
        }
    }
}

data class OrbitTool(val iconRes: Int, val label: String)

fun orbitDefaultTools(): List<OrbitTool> = listOf(
    OrbitTool(R.drawable.orbit_tool_gamepad, "Custom controls"),
    OrbitTool(R.drawable.orbit_tool_folder, "Open game directory"),
    OrbitTool(R.drawable.orbit_tool_java_run, "Install .JAR"),
    OrbitTool(R.drawable.orbit_tool_sharelog, "Share logs"),
    OrbitTool(R.drawable.orbit_tool_image, "Launcher wallpaper"),
    OrbitTool(R.drawable.orbit_tool_book, "News"),
    OrbitTool(R.drawable.ic_px_runtime_mgr, "Runtime manager"),
    OrbitTool(R.drawable.ic_px_java, "Java installer")
)

/** Mockup 06: 4x2 grid of large glass tool tiles. */
@Composable
fun OrbitToolsContent(onTool: (String) -> Unit, modifier: Modifier = Modifier) {
    GlassPanel(modifier.fillMaxSize()) {
        Column {
            Text("TOOLS", color = Color.White, fontSize = 18.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, letterSpacing = 0.18.sp)
            Text("Everything for your game", color = OrbitColors.TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(orbitDefaultTools()) { tool ->
                    val shape = RoundedCornerShape(24.dp)
                    Column(
                        Modifier
                            .clip(shape)
                            .background(OrbitColors.GlassBrush)
                            .border(1.dp, OrbitColors.Border, shape)
                            .clickable { onTool(tool.label) }
                            .padding(16.dp)
                            .fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(painterResource(tool.iconRes), contentDescription = tool.label, tint = Color.Unspecified, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(tool.label, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

data class OrbitProfile(val name: String, val version: String, val loader: String, val selected: Boolean = false)

/** Mockup 02: profiles grid with search and add button. */
@Composable
fun OrbitProfilesScreen(
    profiles: List<OrbitProfile>,
    query: String,
    onQueryChange: (String) -> Unit,
    onAddProfile: () -> Unit,
    onPlayProfile: (OrbitProfile) -> Unit,
    onSelectProfile: (OrbitProfile) -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.widthIn(max = 940.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Profiles", color = Color.White, fontSize = 20.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    OutlinedTextField(
                        value = query, onValueChange = onQueryChange,
                        placeholder = { Text("Search profiles...", color = Color(0xFF8FA3C4)) },
                        shape = RoundedCornerShape(24.dp), singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OrbitColors.Cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            focusedContainerColor = Color(0xB3232B4A), unfocusedContainerColor = Color(0xB3232B4A),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.width(260.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    GradientButton("+ Add Profile", onAddProfile)
                }
                Spacer(Modifier.height(16.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(profiles) { profile ->
                        val shape = RoundedCornerShape(20.dp)
                        Row(
                            Modifier
                                .clip(shape)
                                .background(OrbitColors.GlassBrush)
                                .border(if (profile.selected) 2.dp else 1.dp, if (profile.selected) OrbitColors.Cyan else OrbitColors.Border, shape)
                                .clickable { onSelectProfile(profile) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(painterResource(R.drawable.ic_grass_block), null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(profile.name, color = Color.White, fontSize = 14.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${profile.version} · ${profile.loader}", color = OrbitColors.TextMuted, fontSize = 11.sp)
                            }
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .border(1.dp, OrbitColors.Border, CircleShape)
                                    .clickable { onPlayProfile(profile) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.orbit_ic_play), "Play", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

data class OrbitMod(val name: String, val author: String, val description: String, val iconRes: Int)
data class OrbitInstalledMod(val name: String, val enabled: Boolean)

/** Mockup 03: Modrinth browse grid (left) plus installed mods panel (right). */
@Composable
fun OrbitModsScreen(
    mods: List<OrbitMod>,
    installed: List<OrbitInstalledMod>,
    query: String,
    onQueryChange: (String) -> Unit,
    onDownload: (OrbitMod) -> Unit,
    onToggleInstalled: (OrbitInstalledMod, Boolean) -> Unit
) {
    Box(Modifier.fillMaxSize().padding(20.dp)) {
        Column(Modifier.fillMaxSize().padding(end = 300.dp)) {
            OutlinedTextField(
                value = query, onValueChange = onQueryChange,
                placeholder = { Text("Search mods...", color = Color(0xFF8FA3C4)) },
                shape = RoundedCornerShape(28.dp), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OrbitColors.Cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                    focusedContainerColor = Color(0xB3232B4A), unfocusedContainerColor = Color(0xB3232B4A),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth(0.72f)
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrbitChip("Filter: Modrinth")
                OrbitChip("Filter: Categories")
                OrbitChip("Filter: 1.21.1")
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(mods) { mod ->
                    val shape = RoundedCornerShape(24.dp)
                    Column(
                        Modifier.clip(shape).background(OrbitColors.GlassBrush)
                            .border(1.dp, OrbitColors.Border, shape).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(painterResource(mod.iconRes), null, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(mod.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("by ${mod.author}", color = OrbitColors.TextMuted, fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(mod.description, color = Color(0xFFC0C9D8), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.height(32.dp))
                        Spacer(Modifier.height(10.dp))
                        GradientButton("Download", { onDownload(mod) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        GlassPanel(Modifier.align(Alignment.TopEnd).width(272.dp).fillMaxWidth()) {
            Column {
                Text("Installed mods", color = Color.White, fontSize = 15.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                installed.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.name, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { onToggleInstalled(item, it) },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = Color(0xFF2FB4E8), checkedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF3A3F52), uncheckedThumbColor = Color(0xFFB8C2D8)
                            )
                        )
                        Text("⠿", color = OrbitColors.TextMuted, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

data class OrbitModpack(val name: String, val version: String, val artRes: Int)

/** Mockup 04: featured banner, pack grid and import-from-file pill. */
@Composable
fun OrbitModpacksScreen(
    featuredTitle: String,
    featuredArtRes: Int,
    packs: List<OrbitModpack>,
    onInstall: (OrbitModpack) -> Unit,
    onInstallFeatured: () -> Unit,
    onImport: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp)) {
        Column(Modifier.fillMaxSize()) {
            // Featured banner
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp))
                    .border(1.dp, OrbitColors.Border, RoundedCornerShape(28.dp))
            ) {
                Image(painterResource(featuredArtRes), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Column(Modifier.align(Alignment.CenterEnd).padding(end = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Featured Modpack", color = OrbitColors.TextMuted, fontSize = 11.sp, letterSpacing = 0.2.sp)
                    Text(featuredTitle, color = Color.White, fontSize = 28.sp, fontFamily = FontFamily.Black)
                    Spacer(Modifier.height(8.dp))
                    GradientButton("Install", onInstallFeatured)
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(packs) { pack ->
                    val shape = RoundedCornerShape(20.dp)
                    Row(
                        Modifier.clip(shape).background(OrbitColors.GlassBrush)
                            .border(1.dp, OrbitColors.Border, shape).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(painterResource(pack.artRes), null, contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pack.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pack.version, color = OrbitColors.TextMuted, fontSize = 10.sp)
                            Spacer(Modifier.height(6.dp))
                            GradientButton("Install", { onInstall(pack) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(
                    Modifier.clip(RoundedCornerShape(24.dp)).background(OrbitColors.ChipBrush)
                        .border(1.dp, OrbitColors.Border, RoundedCornerShape(24.dp))
                        .clickable(onClick = onImport).padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(R.drawable.ic_px_file_dl), null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import from file", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

/** Mockup 07: centred sign-in card with the grass block on top. */
@Composable
fun OrbitAccountScreen(
    onMicrosoft: () -> Unit,
    onElyBy: () -> Unit,
    onLocal: () -> Unit,
    onBack: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(400.dp)) {
            Image(painterResource(R.drawable.ic_grass_block), null, modifier = Modifier.size(68.dp).padding(top = 0.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sign in", color = Color.White, fontSize = 27.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(20.dp))
                    OrbitAuthChoice(R.drawable.ic_auth_ms, "Microsoft", onMicrosoft)
                    Spacer(Modifier.height(4.dp))
                    Text("Sign in with your Microsoft account.", color = Color(0xFF9FB4D8), fontSize = 10.sp)
                    Spacer(Modifier.height(14.dp))
                    OrbitAuthChoice(R.drawable.ic_auth_elyby, "Ely.by", onElyBy)
                    Spacer(Modifier.height(4.dp))
                    Text("Sign in through Ely.by.", color = Color(0xFF9FB4D8), fontSize = 10.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Local offline", color = OrbitColors.CyanSoft, fontSize = 13.sp,
                        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onLocal).padding(8.dp)
                    )
                    Text(
                        "Back", color = OrbitColors.TextMuted, fontSize = 12.sp,
                        modifier = Modifier.clickable(onClick = onBack).padding(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbitAuthChoice(iconRes: Int, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(shape).background(OrbitColors.ChipBrush)
            .border(1.dp, OrbitColors.Border, shape).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(iconRes), null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = Color.White, fontSize = 15.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
    }
}

@Preview(widthDp = 1280, heightDp = 720, showBackground = true)
@Composable
private fun DashboardPreview() {
    OrbitTheme {
        OrbitDashboardScreen(
            accountName = "Alex", accountVersion = "1.21.1",
            renderer = "Vulkan", ramMb = 3072, loader = "Fabric",
            onPlay = {}, onAccount = {}, onSettings = {}, onSearch = {}
        )
    }
}

@Preview(widthDp = 1280, heightDp = 720, showBackground = true)
@Composable
private fun ProfilesPreview() {
    var query by remember { mutableStateOf("") }
    OrbitTheme {
        Box(Modifier.fillMaxSize()) {
            OrbitWallpaper()
            OrbitProfilesScreen(
                profiles = listOf(
                    OrbitProfile("Vanilla World", "1.21", "Fabric"),
                    OrbitProfile("Modded Chaos", "1.20.1", "Forge"),
                    OrbitProfile("Create Adventure", "1.19.2", "Forge"),
                    OrbitProfile("Survival World", "1.21", "Fabric", selected = true),
                    OrbitProfile("Modded Chaos", "1.20.1", "Forge"),
                    OrbitProfile("Create Adventure", "1.19.2", "NeoForge")
                ),
                query = query, onQueryChange = { query = it },
                onAddProfile = {}, onPlayProfile = {}, onSelectProfile = {}
            )
        }
    }
}
