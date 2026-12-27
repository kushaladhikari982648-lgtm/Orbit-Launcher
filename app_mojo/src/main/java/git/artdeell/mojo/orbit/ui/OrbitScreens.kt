package git.artdeell.mojo.orbit.ui

// Compose twins of the remaining launcher screens:
//   mockup 05 settings, 08 installed-mods manager, 09 profile editor,
//   and the pending mockups 10 (mod version picker), 11 (sign-in details),
//   12 (loader installer), 13 (runtime/Java manager), 14 (launcher editor),
//   15 (game files, downloads and logs) and 16 (custom controls).
// Each composable takes plain state plus callbacks so it can be driven by the
// existing Java fragments through a ComposeView without changing their logic.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import git.artdeell.mojo.R

// ---------- shared bits ----------

@Composable
private fun SectionHeader(iconRes: Int, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(OrbitColors.ChipBrush)
                .border(1.dp, OrbitColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(iconRes), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 16.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, letterSpacing = 0.14.sp)
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(150.dp))
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = OrbitColors.Cyan,
                inactiveTrackColor = Color(0xFF4A4A66)
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Text(valueText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun OrbitSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(150.dp))
        Spacer(Modifier.weight(1f))
        Text(if (checked) "ON" else "OFF", color = if (checked) OrbitColors.CyanSoft else OrbitColors.TextMuted, fontSize = 11.sp)
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Color(0xFF2FB4E8), checkedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF3A3F52), uncheckedThumbColor = Color(0xFFB8C2D8)
            )
        )
    }
}

@Composable
private fun OrbitDropdown(selected: String, options: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected, onValueChange = {}, readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(16.dp), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = OrbitColors.Cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                focusedContainerColor = Color(0xB3232B4A), unfocusedContainerColor = Color(0xB3232B4A),
                focusedTextColor = Color.White, unfocusedTextColor = Color.White
            ),
            modifier = Modifier.menuAnchor()
        )
        androidx.compose.material3.ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
private fun OrbitField(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, color = OrbitColors.TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

// ---------- mockup 05: settings ----------

@Composable
fun OrbitSettingsScreen(
    panelOpacity: Float, onPanelOpacity: (Float) -> Unit,
    transparency: Float, onTransparency: (Float) -> Unit,
    language: String, onLanguage: (String) -> Unit,
    renderer: String, onRenderer: (String) -> Unit,
    resolutionScale: Float, onResolutionScale: (Float) -> Unit,
    fpsLimit: Int, onFpsLimit: (Int) -> Unit,
    handleSize: Float, onHandleSize: (Float) -> Unit,
    advancedTouch: Boolean, onAdvancedTouch: (Boolean) -> Unit,
    memoryMb: Int, onMemoryMb: (Int) -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SETTINGS", color = Color.White, fontSize = 16.sp, letterSpacing = 0.3.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            OrbitWordmark(centered = true)
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    SectionHeader(R.drawable.orbit_modern_settings, "LAUNCHER")
                    SliderRow("Panel Opacity", "${panelOpacity.toInt()}%", panelOpacity, 15f..100f, onPanelOpacity)
                    SliderRow("Transparency", "${transparency.toInt()}%", transparency, 0f..100f, onTransparency)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Language", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(150.dp))
                        OrbitDropdown(language, listOf("English (US)", "English (UK)", "Deutsch"), onLanguage, Modifier.weight(1f))
                    }
                }
            }
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    SectionHeader(R.drawable.ic_px_image_renderer, "VIDEO")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Renderer", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(150.dp))
                        OrbitDropdown(renderer, listOf("Vulkan", "OpenGL", "RustGL"), onRenderer, Modifier.weight(1f))
                    }
                    SliderRow("Resolution Scaler", "${resolutionScale.toInt()}%", resolutionScale, 25f..100f, onResolutionScale)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("FPS Limit", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(150.dp))
                        OrbitChip("−", Modifier.clickable { onFpsLimit(fpsLimit - 10) })
                        Spacer(Modifier.width(8.dp))
                        Text("$fpsLimit FPS", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(8.dp))
                        OrbitChip("+", Modifier.clickable { onFpsLimit(fpsLimit + 10) })
                    }
                }
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    SectionHeader(R.drawable.ic_px_gamepad, "CONTROLS")
                    SliderRow("Handle Size", if (handleSize < 0.5f) "Small" else if (handleSize < 1.5f) "Medium" else "Large", handleSize, 0f..2f, onHandleSize)
                    OrbitSwitchRow("Advanced Touch", advancedTouch, onAdvancedTouch)
                }
            }
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    SectionHeader(R.drawable.ic_px_java, "JAVA")
                    SliderRow("Memory Allocation", "$memoryMb MB", memoryMb.toFloat(), 0f..8192f) { onMemoryMb(it.toInt()) }
                    Row {
                        Text("0", color = OrbitColors.TextMuted, fontSize = 10.sp)
                        Spacer(Modifier.weight(1f))
                        Text("8192", color = OrbitColors.TextMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

// ---------- mockup 08: installed mods manager ----------

data class OrbitInstalledEntry(val name: String, val meta: String, val enabled: Boolean)

@Composable
fun OrbitInstalledModsScreen(
    profileName: String,
    entries: List<OrbitInstalledEntry>,
    selectedTab: String,
    onTab: (String) -> Unit,
    onToggle: (OrbitInstalledEntry, Boolean) -> Unit,
    onDeleteSelected: () -> Unit,
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.width(980.dp).fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Installed mods", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                        Text("Profile: $profileName", color = OrbitColors.TextMuted, fontSize = 11.sp)
                    }
                    listOf("Mods", "Resource packs", "Shaders").forEach { tab ->
                        val shape = RoundedCornerShape(20.dp)
                        Box(
                            Modifier.clip(shape)
                                .background(if (tab == selectedTab) OrbitColors.Gradient else androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                .border(1.dp, if (tab == selectedTab) OrbitColors.Cyan else OrbitColors.Border, shape)
                                .clickable { onTab(tab) }.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text(tab, color = Color.White, fontSize = 12.sp) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(300.dp)) {
                    items(entries) { entry ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(OrbitColors.ChipBrush)
                                .border(1.dp, OrbitColors.Border, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(painterResource(R.drawable.orbit_modern_mods), null, tint = Color.Unspecified, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(entry.meta, color = OrbitColors.TextMuted, fontSize = 11.sp)
                            }
                            Switch(
                                checked = entry.enabled, onCheckedChange = { onToggle(entry, it) },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = Color(0xFF2FB4E8), checkedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFF3A3F52), uncheckedThumbColor = Color(0xFFB8C2D8)
                                )
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("⠿", color = OrbitColors.TextMuted, fontSize = 16.sp)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton("Enable all", onEnableAll)
                    OrbitChip("Disable all", Modifier.clickable(onClick = onDisableAll))
                    Spacer(Modifier.weight(1f))
                    OrbitChip("Delete selected", Modifier.clickable(onClick = onDeleteSelected))
                }
            }
        }
    }
}

// ---------- mockup 09: profile editor ----------

@Composable
fun OrbitProfileEditorScreen(
    name: String, onName: (String) -> Unit,
    version: String, onVersion: (String) -> Unit,
    loaders: List<String>, selectedLoader: String, onLoader: (String) -> Unit,
    renderer: String, onRenderer: (String) -> Unit,
    runtime: String, onRuntime: (String) -> Unit,
    ramMb: Int, onRamMb: (Int) -> Unit,
    jvmArgs: String, onJvmArgs: (String) -> Unit,
    sharedData: Boolean, onSharedData: (Boolean) -> Unit,
    onSave: () -> Unit, onDelete: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.width(760.dp).fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_grass_block), null, tint = Color.Unspecified, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Edit profile", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OrbitField("Profile name", Modifier.weight(1f)) {
                        OutlinedTextField(name, onName, singleLine = true, shape = RoundedCornerShape(16.dp),
                            colors = OrbitFieldColors(), modifier = Modifier.fillMaxWidth())
                    }
                    OrbitField("Minecraft version", Modifier.weight(1f)) {
                        OrbitDropdown(version, listOf("1.21.1", "1.21", "1.20.1", "1.19.2"), onVersion, Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(10.dp))
                OrbitField("Loader") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        loaders.forEach { loader ->
                            if (loader == selectedLoader) GradientButton(loader, { onLoader(loader) })
                            else OrbitChip(loader, Modifier.clickable { onLoader(loader) })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OrbitField("Renderer", Modifier.weight(1f)) {
                        OrbitDropdown(renderer, listOf("Vulkan", "OpenGL", "RustGL"), onRenderer, Modifier.fillMaxWidth())
                    }
                    OrbitField("Java runtime", Modifier.weight(1f)) {
                        OrbitDropdown(runtime, listOf("Java 21", "Java 17", "Java 8"), onRuntime, Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(10.dp))
                SliderRow("Memory", "$ramMb MB", ramMb.toFloat(), 512f..8192f) { onRamMb(it.toInt()) }
                OrbitField("JVM arguments") {
                    OutlinedTextField(jvmArgs, onJvmArgs, singleLine = true, shape = RoundedCornerShape(16.dp),
                        colors = OrbitFieldColors(), modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                OrbitSwitchRow("Share game directory", sharedData, onSharedData)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.weight(1f))
                    OrbitChip("Delete profile", Modifier.clickable(onClick = onDelete))
                    GradientButton("Save", onSave)
                }
            }
        }
    }
}

@Composable
private fun OrbitFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = OrbitColors.Cyan, unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
    focusedContainerColor = Color(0xB3232B4A), unfocusedContainerColor = Color(0xB3232B4A),
    focusedTextColor = Color.White, unfocusedTextColor = Color.White
)

// ---------- mockup 10: mod version picker ----------

data class OrbitModVersion(val fileName: String, val date: String, val downloads: String, val compatible: Boolean, val needsDependencies: Boolean)
data class OrbitVersionGroup(val title: String, val versions: List<OrbitModVersion>)

@Composable
fun OrbitVersionPickerScreen(
    modName: String,
    iconRes: Int,
    groups: List<OrbitVersionGroup>,
    onDownload: (OrbitModVersion) -> Unit,
    onCancel: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.width(860.dp).fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(iconRes), null, tint = Color.Unspecified, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Choose a version · $modName", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(330.dp)) {
                    groups.forEach { group ->
                        var expanded by remember(group.title) { mutableStateOf(true) }
                        item {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(OrbitColors.ChipBrush)
                                    .clickable { expanded = !expanded }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(group.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Icon(painterResource(R.drawable.orbit_ic_chevron_down), null, tint = Color.White)
                            }
                        }
                        if (expanded) {
                            items(group.versions) { version ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                        .background(OrbitColors.ChipBrush)
                                        .border(1.dp, OrbitColors.Border, RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(version.fileName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${version.date} · ${version.downloads} downloads", color = OrbitColors.TextMuted, fontSize = 11.sp)
                                        if (version.needsDependencies) Text("Dependencies needed", color = Color(0xFFFFC857), fontSize = 11.sp)
                                    }
                                    if (version.compatible) {
                                        Text("Compatible", color = Color(0xFF7BE3A8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    GradientButton("Download", { onDownload(version) })
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.weight(1f))
                    OrbitChip("Cancel", Modifier.clickable(onClick = onCancel))
                }
            }
        }
    }
}

// ---------- mockup 11: sign-in details ----------

@Composable
fun OrbitSignInDetailsScreen(
    microsoftEmail: String, onMicrosoftEmail: (String) -> Unit,
    elyUsername: String, onElyUsername: (String) -> Unit,
    elyPassword: String, onElyPassword: (String) -> Unit,
    localUsername: String, onLocalUsername: (String) -> Unit,
    onMicrosoftNext: () -> Unit, onElyBySignIn: () -> Unit, onLocalContinue: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.width(920.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPanel(Modifier.weight(1f)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_auth_ms), null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Microsoft", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(microsoftEmail, onMicrosoftEmail, placeholder = { Text("Email", color = Color(0xFF8FA3C4)) },
                            singleLine = true, shape = RoundedCornerShape(24.dp), colors = OrbitFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        GradientButton("Next", onMicrosoftNext, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("Sign-in continues in your browser.", color = OrbitColors.TextMuted, fontSize = 11.sp)
                    }
                }
                GlassPanel(Modifier.weight(1f)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_grass_block), null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Local offline", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(localUsername, onLocalUsername, placeholder = { Text("3–16 letters, numbers or underscores", color = Color(0xFF8FA3C4)) },
                            singleLine = true, shape = RoundedCornerShape(24.dp), colors = OrbitFieldColors(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        GradientButton("Continue offline", onLocalContinue, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("Online servers may require an authenticated account.", color = OrbitColors.TextMuted, fontSize = 11.sp)
                    }
                }
            }
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_auth_elyby), null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Ely.by", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(16.dp))
                    OutlinedTextField(elyUsername, onElyUsername, placeholder = { Text("Username", color = Color(0xFF8FA3C4)) },
                        singleLine = true, shape = RoundedCornerShape(24.dp), colors = OrbitFieldColors(), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(elyPassword, onElyPassword, placeholder = { Text("Password", color = Color(0xFF8FA3C4)) },
                        singleLine = true, shape = RoundedCornerShape(24.dp), colors = OrbitFieldColors(), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    GradientButton("Sign in", onElyBySignIn)
                }
            }
        }
    }
}

// ---------- mockup 12: loader installer ----------

@Composable
fun OrbitLoaderInstallerScreen(
    loaders: List<String>,
    selectedLoader: String,
    onLoader: (String) -> Unit,
    versions: List<String>,
    selectedVersion: String,
    onVersion: (String) -> Unit,
    stableVersion: String,
    onInstall: (String) -> Unit,
    onCancel: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.width(840.dp).fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_fabric), null, tint = Color.Unspecified, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Install $selectedLoader", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    loaders.forEach { loader ->
                        if (loader == selectedLoader) GradientButton(loader, { onLoader(loader) })
                        else OrbitChip(loader, Modifier.clickable { onLoader(loader) })
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(260.dp)) {
                    items(versions) { version ->
                        val selected = version == selectedVersion
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).background(OrbitColors.ChipBrush)
                                .border(if (selected) 2.dp else 1.dp, if (selected) OrbitColors.Cyan else OrbitColors.Border, shape)
                                .clickable { onVersion(version) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected, onClick = { onVersion(version) },
                                colors = RadioButtonDefaults.colors(selectedColor = OrbitColors.Cyan, unselectedColor = OrbitColors.TextMuted)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(version, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("for Minecraft 1.21.1", color = OrbitColors.TextMuted, fontSize = 11.sp)
                            }
                            if (version == stableVersion) {
                                Text("Stable", color = Color(0xFF7BE3A8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.width(10.dp))
                            }
                            GradientButton("Install", { onInstall(version) })
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.weight(1f))
                    OrbitChip("Cancel", Modifier.clickable(onClick = onCancel))
                }
            }
        }
    }
}

// ---------- mockup 13: runtime / Java manager ----------

data class OrbitRuntime(val name: String, val detail: String, val installed: Boolean, val selected: Boolean = false)

@Composable
fun OrbitRuntimeManagerScreen(
    runtimes: List<OrbitRuntime>,
    storageText: String,
    onSelect: (OrbitRuntime) -> Unit,
    onDelete: (OrbitRuntime) -> Unit,
    onDownload: (OrbitRuntime) -> Unit,
    onInstallJava: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        GlassPanel(Modifier.width(820.dp).fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_px_java), null, tint = Color.Unspecified, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Runtime manager", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Text("Manage Java runtimes · $storageText", color = OrbitColors.TextMuted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(270.dp)) {
                    items(runtimes) { runtime ->
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape).background(OrbitColors.ChipBrush)
                                .border(if (runtime.selected) 2.dp else 1.dp, if (runtime.selected) OrbitColors.Cyan else OrbitColors.Border, shape)
                                .clickable { onSelect(runtime) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(runtime.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(runtime.detail, color = OrbitColors.TextMuted, fontSize = 11.sp)
                            }
                            if (runtime.installed) {
                                Text("Installed", color = Color(0xFF7BE3A8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.width(10.dp))
                                Icon(painterResource(R.drawable.ic_px_trash), "Delete", tint = Color.White,
                                    modifier = Modifier.size(22.dp).clickable { onDelete(runtime) })
                            } else {
                                GradientButton("Download", { onDownload(runtime) })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton("Install Java", onInstallJava)
                    OrbitChip("Refresh list", Modifier.clickable(onClick = onRefresh))
                }
            }
        }
    }
}

// ---------- mockup 14: launcher editor ----------

@Composable
fun OrbitLauncherEditorScreen(
    palette: List<String>,
    placed: List<Pair<String, Pair<Int, Int>>>,
    onAdd: (String) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.width(1040.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassPanel(Modifier.weight(1.6f).fillMaxHeight()) {
                Column {
                    Text("Dashboard preview", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    Text("Drag buttons to move them. Tap a button to rename or remove it.", color = OrbitColors.TextMuted, fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(OrbitColors.DeepBg).border(1.dp, OrbitColors.Border, RoundedCornerShape(20.dp))) {
                        placed.forEach { (label, pos) ->
                            Box(
                                Modifier.offset(x = pos.first.dp, y = pos.second.dp).clip(RoundedCornerShape(20.dp))
                                    .background(OrbitColors.ChipBrush)
                                    .border(1.5.dp, OrbitColors.Cyan, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) { Text(label, color = Color.White, fontSize = 12.sp) }
                        }
                    }
                }
            }
            GlassPanel(Modifier.weight(1f).fillMaxHeight()) {
                Column {
                    Text("Add a button", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(palette) { label ->
                            Row(
                                Modifier.clip(RoundedCornerShape(16.dp)).background(OrbitColors.ChipBrush)
                                    .border(1.dp, OrbitColors.Border, RoundedCornerShape(16.dp))
                                    .clickable { onAdd(label) }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text("+", color = OrbitColors.CyanSoft, fontSize = 16.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OrbitChip("Reset", Modifier.clickable(onClick = onReset))
                        GradientButton("Save layout", onSave)
                    }
                }
            }
        }
    }
}

// ---------- mockup 15: game files, downloads and logs ----------

data class OrbitFileEntry(val name: String, val detail: String, val isFolder: Boolean)

@Composable
fun OrbitFilesLogsScreen(
    currentPath: String,
    files: List<OrbitFileEntry>,
    downloadLabel: String,
    downloadProgress: Float,
    logLines: List<String>,
    onOpen: (OrbitFileEntry) -> Unit,
    onCreateFolder: () -> Unit,
    onSelectFolder: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.width(1040.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassPanel(Modifier.weight(1.7f).fillMaxHeight()) {
                Column {
                    Text("Game files", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text(currentPath, color = OrbitColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(files) { file ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OrbitColors.ChipBrush)
                                    .border(1.dp, OrbitColors.Border, RoundedCornerShape(16.dp))
                                    .clickable { onOpen(file) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(painterResource(if (file.isFolder) R.drawable.ic_px_folder else R.drawable.ic_px_file), null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(file.detail, color = OrbitColors.TextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OrbitChip("Create folder", Modifier.clickable(onClick = onCreateFolder))
                        GradientButton("Select folder", onSelectFolder)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Column {
                        Text("Downloads", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        Text(downloadLabel, color = OrbitColors.TextMuted, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { downloadProgress }, color = OrbitColors.Cyan,
                            trackColor = Color(0xFF4A4A66), modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                    }
                }
                GlassPanel(Modifier.fillMaxWidth().weight(1f)) {
                    Column {
                        Text("Logs", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        logLines.forEach { line ->
                            Text(line, color = Color(0xFFC0C9D8), fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

// ---------- mockup 16: custom controls ----------

@Composable
fun OrbitCustomControlsScreen(
    onSave: () -> Unit,
    onReset: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        OrbitWallpaper()
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Drag controls to place them. Tap a control to edit it.", color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrbitChip("Reset", Modifier.clickable(onClick = onReset))
                GradientButton("Save controls", onSave)
            }
        }
        // Decorative control-button preview matching the in-game editor layout.
        val buttons = listOf("Jump", "Attack", "Place", "Sneak", "Inventory", "Drop")
        buttons.forEachIndexed { index, label ->
            val x = if (index % 2 == 0) 36.dp else 900.dp
            val y = (90 + index * 62).dp
            Box(
                Modifier.offset(x = x, y = y).size(62.dp).clip(CircleShape)
                    .background(OrbitColors.ChipBrush)
                    .border(1.5.dp, OrbitColors.Cyan, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(label, color = Color.White, fontSize = 10.sp) }
        }
    }
}

@Preview(widthDp = 1280, heightDp = 720, showBackground = true)
@Composable
private fun SettingsPreview() {
    var opacity by remember { mutableStateOf(85f) }
    var touch by remember { mutableStateOf(true) }
    var memory by remember { mutableStateOf(4096) }
    OrbitTheme {
        Box(Modifier.fillMaxSize()) {
            OrbitWallpaper()
            OrbitSettingsScreen(
                panelOpacity = opacity, onPanelOpacity = { opacity = it },
                transparency = 60f, onTransparency = {},
                language = "English (US)", onLanguage = {},
                renderer = "Vulkan", onRenderer = {},
                resolutionScale = 100f, onResolutionScale = {},
                fpsLimit = 120, onFpsLimit = {},
                handleSize = 1f, onHandleSize = {},
                advancedTouch = touch, onAdvancedTouch = { touch = it },
                memoryMb = memory, onMemoryMb = { memory = it }
            )
        }
    }
}
