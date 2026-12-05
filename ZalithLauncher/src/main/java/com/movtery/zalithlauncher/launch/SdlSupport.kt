package com.movtery.zalithlauncher.launch

import com.movtery.zalithlauncher.renderer.RendererInterface
import com.movtery.zalithlauncher.renderer.renderers.LTWRenderer
import com.movtery.zalithlauncher.utils.path.PathManager
import net.kdt.pojavlaunch.JMinecraftVersionList
import java.io.File
import com.movtery.zalithlauncher.feature.update.UpdateUtils
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.utils.NativeLibraryInfo
import net.kdt.pojavlaunch.utils.NativeLaunchPolicy
import net.kdt.pojavlaunch.Logger

/**
 * Minecraft 26.3 and newer use SDL3 (through LWJGL 3.4.1) instead of GLFW for the window, the GL
 * context and input. For those versions the launcher:
 * - puts the official LWJGL 3.4.1 jars of the lwjgl3-sdl component on the classpath instead of its LWJGL
 *   3.3.6 + GLFW stub, preceded by lwjgl-sdl-patches.jar (module jre_lwjgl3sdl);
 * - loads the LWJGL 3.4.1 natives from a private directory (they would clash with the 3.3.x ones);
 * - lets SDL create its window on the game surface (org.libsdl.app, MinecraftGLSurface, CallbackBridge).
 * Ported from Amethyst-Android (https://github.com/AngelAuraMC/Amethyst-Android), whose LWJGL 3.4.1 and
 * SDL builds are used.
 */
object SdlSupport {
    const val COMPONENT = "lwjgl3-sdl"
    const val NATIVES_COMPONENT = "lwjgl-3.4.1-natives"
    const val BUNDLE_ID = "amethyst-3.4.1-jni-ccb9c7abe942cd40"
    const val ANDROID_CORE_JAR = "lwjgl-android-jni.jar"
    private const val PATCHES_JAR = "lwjgl-sdl-patches.jar"
    const val GLFW_STUB_JAR = "lwjgl-glfw-stub.jar"
    private const val EGL_FRONT_FOR_LTW = "libltw_sdl_egl.so"

    /** Whether the version uses SDL3 instead of GLFW (its libraries include LWJGL's SDL module). */
    @JvmStatic
    fun usesSdl(versionInfo: JMinecraftVersionList.Version?): Boolean = hasLibrary(versionInfo, "org.lwjgl:lwjgl-sdl:")

    /**
     * Whether the version still uses GLFW but is built against LWJGL 3.4 (Minecraft 26.1, 26.2 and the 26.3
     * snapshots before SDL3). 26.2 added a Vulkan renderer, and with it LWJGL's Vulkan, VMA, SPIRV-Cross and
     * shaderc bindings, referenced from 165 classes of the game (its native library bootstrap included): the
     * launcher's LWJGL 3.3.6 set doesn't have them, so 26.2 failed with NoClassDefFoundError. 26.1 calls a
     * TinyFileDialogs method whose signature changed in 3.4. These versions get the launcher's GLFW stub with the
     * official LWJGL 3.4.1 jars and natives of the lwjgl3-sdl component, which resolve all their LWJGL references.
     */
    @JvmStatic
    fun usesLwjgl341WithGlfw(versionInfo: JMinecraftVersionList.Version?): Boolean {
        if (usesSdl(versionInfo)) return false
        val version = versionInfo?.libraries?.firstOrNull { it?.name?.startsWith("org.lwjgl:lwjgl:") == true }
            ?.name?.split(':')?.getOrNull(2) ?: return false
        val numbers = version.split('.', '-').mapNotNull { it.toIntOrNull() }
        val major = numbers.getOrElse(0) { 0 }
        val minor = numbers.getOrElse(1) { 0 }
        return major > 3 || (major == 3 && minor >= 4)
    }

    /**
     * Detects whether VulkanMod (`net.vulkanmod`) is installed in the profile's `mods` directory
     * (or the default game home `mods` directory), so any Minecraft version (1.16.5 through 1.21.11 and 26.x)
     * automatically receives the LWJGL 3.4.1 Vulkan/VMA/Shaderc/SPVC jars and Android native libraries.
     */
    @JvmStatic
    fun hasVulkanMod(gameDir: File?): Boolean {
        val candidateDirs = linkedSetOf<File>()
        if (gameDir != null) {
            candidateDirs.add(File(gameDir, "mods"))
        }
        val defaultGameHome = runCatching {
            com.movtery.zalithlauncher.feature.customprofilepath.ProfilePathHome.getGameHome()
        }.getOrNull()
        if (!defaultGameHome.isNullOrEmpty()) {
            candidateDirs.add(File(defaultGameHome, "mods"))
        }
        for (modsDir in candidateDirs) {
            val jarFiles = modsDir.listFiles { f -> f.isFile && f.name.endsWith(".jar", ignoreCase = true) } ?: continue
            for (jar in jarFiles) {
                val lowerName = jar.name.lowercase()
                if (lowerName.contains("vulkanmod")) {
                    return true
                }
                val containsVulkanModEntry = runCatching {
                    java.util.zip.ZipFile(jar).use { zip ->
                        zip.getEntry("net/vulkanmod/Initializer.class") != null ||
                            zip.getEntry("net/vulkanmod/vulkan/Vulkan.class") != null ||
                            zip.getEntry("vulkanmod.mixins.json") != null
                    }
                }.getOrDefault(false)
                if (containsVulkanModEntry) {
                    return true
                }
            }
        }
        return false
    }

    @JvmStatic
    fun usesLwjgl341WithGlfw(versionInfo: JMinecraftVersionList.Version?, gameDir: File?): Boolean {
        if (usesSdl(versionInfo)) return false
        if (usesLwjgl341WithGlfw(versionInfo)) return true
        return hasVulkanMod(gameDir)
    }

    @JvmStatic
    fun validateRequestedVersion(version: JMinecraftVersionList.Version) {
        val requested = version.libraries?.firstOrNull { it?.name?.startsWith("org.lwjgl:lwjgl:") == true }
            ?.name?.split(':')?.getOrNull(2)
        if (usesSdl(version) || usesLwjgl341WithGlfw(version)) {
            check(NativeLaunchPolicy.supportsModern(requested)) {
                "No approved Android LWJGL bundle for $requested; refusing a legacy native fallback"
            }
            Logger.appendToLog("Native plan: requested LWJGL $requested -> Android 3.4.1 JNI bundle; backend=" +
                (if (usesSdl(version)) "sdl" else "glfw") + "; ABI=" + UpdateUtils.getArchModel())
        }
    }

    /** Set when a GLFW version on LWJGL 3.4.1 is started (see [usesLwjgl341WithGlfw]). */
    @JvmField
    @Volatile
    var lwjgl341Glfw = false

    /*
     * VulkanMod runs on its own LWJGL generation.
     *
     * VulkanMod is built against LWJGL 3.3.3 and nests that binding (META-INF/jars/lwjgl-vulkan-3.3.3.jar).
     * Fabric loads nested jars from a child class loader, so the binding wins, while the classes it inherits
     * from (Struct, Pointer.Default) came from the launcher's 3.3.6/3.4.1 - and 3.3.5 removed the
     * "protected static final sun.misc.Unsafe UNSAFE" field that the 3.3.3 structs read. That mix is the
     * reported crash:
     *   NoSuchFieldError: Class org.lwjgl.vulkan.VkApplicationInfo does not have member field
     *       'sun.misc.Unsafe UNSAFE'  ... VkApplicationInfo.nsType / Vulkan.createInstance
     * Amethyst solves it by rewriting the mod jar with its Android 3.3.3 build (scripts/patch_vulkanmod.sh);
     * here the launcher ships that same 3.3.3 component instead (components/lwjgl3-333) and runs VulkanMod
     * launches on it, so mod and LWJGL agree on the field.
     */
    const val COMPONENT_333 = "lwjgl3-333"
    const val NATIVES_COMPONENT_333 = "lwjgl-3.3.3-natives"

    /** Set when the launch uses the VulkanMod LWJGL 3.3.3 component (see [usesVulkanModLwjgl]). */
    @JvmField
    @Volatile
    var vulkanModLwjgl = false

    /** Plan for the current launch, for the log; null when no VulkanMod launch was prepared. */
    @JvmField
    @Volatile
    var vulkanModPlan: VulkanModSupport.Plan? = null

    /**
     * Decides which LWJGL a profile with VulkanMod must run, and validates that those jars and natives are
     * installed. Returns the plan (also stored in [vulkanModPlan]); throws with the user-facing reason when
     * the launch cannot work.
     */
    @JvmStatic
    fun prepareVulkanMod(versionInfo: JMinecraftVersionList.Version?, gameDir: File?): VulkanModSupport.Plan {
        val scan = scanVulkanMod(gameDir)
        val bundled = if (usesLwjgl341WithGlfw(versionInfo))
            VulkanModSupport.BUNDLED_MODERN else VulkanModSupport.BUNDLED_LEGACY
        val plan = VulkanModSupport.plan(
            scan != null, scan?.vulkanVersion ?: "", bundled, requestedLwjgl(versionInfo),
            component333Installed(versionInfo), usesSdl(versionInfo)
        )
        vulkanModPlan = plan
        Logger.appendToLog("Info: " + VulkanModSupport.describe(plan))
        // Java enum constants are not imported into Kotlin scope: compare against the qualified values.
        when (plan.runtime) {
            VulkanModSupport.Runtime.LWJGL_333 -> {
                validate333Installation()
                vulkanModLwjgl = true
            }
            VulkanModSupport.Runtime.INCOMPATIBLE ->
                throw IllegalStateException(VulkanModSupport.failureMessage(plan))
            else -> vulkanModLwjgl = false
        }
        return plan
    }

    /** The LWJGL version a version's own metadata asks for, normalized ("" when it names none). */
    @JvmStatic
    fun requestedLwjgl(versionInfo: JMinecraftVersionList.Version?): String {
        val name = versionInfo?.libraries?.firstOrNull { it?.name?.startsWith("org.lwjgl:lwjgl:") == true }?.name
            ?: return ""
        return VulkanModSupport.normalizeVersion(name.split(':').getOrNull(2))
    }

    /**
     * The 3.3.3 component is unpacked on the splash screen. A profile launched straight into (the launcher
     * restores the last game on start) cannot have it yet, so ask for an unpack and treat it as absent.
     */
    private fun component333Installed(versionInfo: JMinecraftVersionList.Version?): Boolean {
        if (usesSdl(versionInfo)) return false
        return File(getComponentDir333(), "lwjgl.jar").isFile
    }

    /**
     * The VulkanMod jar installed for this profile, or null. Both the profile's own `mods` directory and the
     * game home's shared `mods` directory are checked (Fabric puts downloaded mods in the latter before a
     * profile has ever been started).
     */
    @JvmStatic
    fun scanVulkanMod(gameDir: File?): VulkanModSupport.Scan? {
        val candidateDirs = linkedSetOf<File>()
        if (gameDir != null) candidateDirs.add(File(gameDir, "mods"))
        val defaultGameHome = runCatching {
            com.movtery.zalithlauncher.feature.customprofilepath.ProfilePathHome.getGameHome()
        }.getOrNull()
        if (!defaultGameHome.isNullOrEmpty()) candidateDirs.add(File(defaultGameHome, "mods"))
        for (modsDir in candidateDirs) {
            val jars = modsDir.listFiles { f -> f.isFile && f.name.endsWith(".jar", ignoreCase = true) }
                ?: continue
            for (jar in jars) {
                val scan = runCatching {
                    java.util.zip.ZipFile(jar).use { VulkanModSupport.scanMod(it, jar.name) }
                }.getOrNull() ?: continue
                if (scan.isVulkanMod) return scan
            }
        }
        return null
    }

    @JvmStatic
    fun getComponentDir333(): File = File(PathManager.DIR_GAME_HOME, COMPONENT_333)

    @JvmStatic
    fun getNativesDir333(): File = File(File(File(PathManager.DIR_DATA, NATIVES_COMPONENT_333),
        vulkanModBundleId()), checkNotNull(UpdateUtils.getArchModel()) { "Unknown running APK architecture" })

    private fun vulkanModBundleId(): String {
        val manifest = runCatching {
            org.json.JSONObject(File(getComponentDir333(), "native-manifest.json").readText())
        }.getOrNull() ?: return ""
        return manifest.optString("bundle", "")
    }

    /** Fails the launch early when the 3.3.3 jars or natives are missing, instead of inside the game. */
    @JvmStatic
    fun validate333Installation() {
        val jars = getComponentDir333().listFiles { f -> f.name.endsWith(".jar") }?.map { it.name } ?: emptyList()
        check(jars.contains("lwjgl.jar") && jars.contains("lwjgl-vulkan.jar") &&
            jars.contains("lwjgl-3.3.3-merged-modules.jar")) {
            "The $COMPONENT_333 component is incomplete; restart the launcher to unpack it again"
        }
        val manifest = runCatching {
            org.json.JSONObject(File(getComponentDir333(), "native-manifest.json").readText())
        }.getOrElse {
            throw IllegalStateException("The $COMPONENT_333 native manifest is missing; restart the launcher")
        }
        val abi = checkNotNull(UpdateUtils.getArchModel()) { "Unknown running APK architecture" }
        val entries = manifest.getJSONObject("natives").getJSONObject(abi)
        entries.keys().forEach { name ->
            val file = File(getNativesDir333(), name)
            check(NativeLibraryInfo.matches(file, Tools.DEVICE_ARCHITECTURE)) {
                "Missing or wrong-ABI VulkanMod LWJGL native $name; restart the launcher to repair its components"
            }
            check(sha256(file) == entries.getString(name)) {
                "Damaged VulkanMod LWJGL native $name; restart the launcher to repair its components"
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * The VulkanMod classpath: the launcher's GLFW stub first (exactly like [getGlfwClassPath], so windowing and
     * input keep going through the launcher's bridge instead of loading a desktop GLFW), then the 3.3.3 core, the
     * merged modules and the binding modules (vulkan, vma, shaderc, spvc).
     */
    @JvmStatic
    fun getVulkanModClassPath(): String {
        val dir = getComponentDir333()
        val core = File(dir, "lwjgl.jar")
        val merged = File(dir, "lwjgl-3.3.3-merged-modules.jar")
        val lwjglx = File(dir, "lwjgl-lwjglx.jar")
        listOf(core, merged, lwjglx).forEach {
            check(it.isFile) { "${it.name} is missing; restart the launcher to unpack $COMPONENT_333 again" }
        }
        val modules = dir.listFiles { f ->
            f.name.endsWith(".jar") && f.name != "lwjgl.jar" &&
                f.name != "lwjgl-3.3.3-merged-modules.jar" && !f.name.endsWith("lwjglx.jar")
        }?.sortedBy { it.name } ?: emptyList()
        val stub = File(File(PathManager.DIR_GAME_HOME, "lwjgl3"), GLFW_STUB_JAR)
        check(stub.isFile) { "$GLFW_STUB_JAR is missing; restart the launcher to unpack the LWJGL components" }
        val entries = mutableListOf(stub, core, merged)
        entries.addAll(modules)
        return entries.joinToString(":") { it.absolutePath }
    }

    /** JVM arguments pointing LWJGL 3.3.3 at the VulkanMod natives (same shape as [getJvmArgs]). */
    @JvmStatic
    fun getVulkanModJvmArgs(nativeLibDir: String): List<String> {
        val natives = getNativesDir333().absolutePath
        return listOf(
            "-Dorg.lwjgl.librarypath=$natives:$nativeLibDir",
            "-Dorg.lwjgl.libname=$natives/liblwjgl.so",
            "-Dorg.lwjgl.system.SharedLibraryExtractPath=$natives/extracted",
            "-Dorg.lwjgl.freetype.libname=$natives/libfreetype.so",
            "-Dorg.lwjgl.openal.libname=$nativeLibDir/libopenal.so",
            "-Dorg.lwjgl.vulkan.libname=libvulkan.so",
            "-Dorg.lwjgl.vma.libname=$natives/liblwjgl_vma.so",
            "-Dorg.lwjgl.shaderc.libname=$natives/libshaderc.so",
            "-Dorg.lwjgl.spvc.libname=$nativeLibDir/libspirv-cross-c-shared.so",
            "-Dorg.lwjgl.glfw.libname=$nativeLibDir/libpojavexec.so",
            // jemalloc is not shipped
            "-Dorg.lwjgl.system.allocator=system"
        )
    }

    private fun hasLibrary(versionInfo: JMinecraftVersionList.Version?, prefix: String): Boolean =
        versionInfo?.libraries?.any { it?.name?.startsWith(prefix) == true } == true

    @JvmStatic
    fun getComponentDir(): File = File(PathManager.DIR_GAME_HOME, COMPONENT)

    @JvmStatic
    fun getNativesDir(): File = File(File(File(PathManager.DIR_DATA, NATIVES_COMPONENT), BUNDLE_ID),
        checkNotNull(UpdateUtils.getArchModel()) { "Unknown running APK architecture" })

    @JvmStatic
    fun validateInstallation(nativeLibDir: String, usesSdl: Boolean) {
        if (usesSdl) getClassPath() else getGlfwClassPath()
        validateNativeHashes()
        val libraries = listOf("liblwjgl.so", "liblwjgl_opengl.so", "libfreetype.so", "liblwjgl_stb.so",
            "liblwjgl_tinyfd.so", "libshaderc.so", "liblwjgl_vma.so", "liblwjgl_spng.so", "liblwjgl_nanovg.so")
            .map { File(getNativesDir(), it) }.toMutableList()
        libraries.add(File(nativeLibDir, "libspirv-cross-c-shared.so"))
        if (usesSdl) {
            libraries.add(File(nativeLibDir, "libSDL3.so"))
            libraries.add(File(nativeLibDir, EGL_FRONT_FOR_LTW))
        }
        libraries.forEach { library ->
            check(NativeLibraryInfo.matches(library, Tools.DEVICE_ARCHITECTURE)) {
                "Missing, damaged or wrong-ABI native library: ${library.name}. Restart the launcher to repair its components."
            }
        }
    }

    @JvmStatic
    fun validateNativeHashes() {
        val manifest = org.json.JSONObject(File(getComponentDir(), "native-manifest.json").readText())
        check(manifest.getString("bundle") == BUNDLE_ID) { "LWJGL bundle manifest mismatch; restart to repair components" }
        val entries = manifest.getJSONObject("natives").getJSONObject(checkNotNull(UpdateUtils.getArchModel()))
        entries.keys().forEach { name ->
            val file = File(getNativesDir(), name)
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            check(actual == entries.getString(name)) { "Damaged/stale LWJGL native $name; restart to repair components" }
        }
    }

    /** The LWJGL 3.4.1 classpath; the patched classes must come before the official jars. */
    @JvmStatic
    fun getClassPath(): String {
        val jars = getComponentDir().listFiles { file -> file.name.endsWith(".jar") && file.name != "lwjgl.jar" }
            ?.sortedWith(compareBy({ it.name != PATCHES_JAR }, { it.name }))
            ?: emptyList()
        check(jars.any { it.name == PATCHES_JAR } && jars.any { it.name == "lwjgl-sdl.jar" } && jars.any { it.name == ANDROID_CORE_JAR }) {
            "The $COMPONENT component is incomplete, restart the launcher to unpack it again"
        }
        return jars.joinToString(":") { it.absolutePath }
    }

    /**
     * The classpath of GLFW versions on LWJGL 3.4.1: the launcher's GLFW stub (lwjgl-glfw-stub.jar of the lwjgl3
     * component, built by module jre_lwjgl3glfw) before the official LWJGL 3.4.1 jars, so that its GLFW classes
     * replace LWJGL's; without the SDL module and the SDL patches.
     */
    @JvmStatic
    fun getGlfwClassPath(): String {
        val lwjgl3Dir = File(PathManager.DIR_GAME_HOME, "lwjgl3")
        val stub = File(lwjgl3Dir, GLFW_STUB_JAR)
        check(stub.isFile) { "${stub.name} is missing, restart the launcher to unpack the LWJGL components again" }
        val jars = getComponentDir().listFiles { file ->
            file.name.endsWith(".jar") && file.name != "lwjgl.jar" && file.name != PATCHES_JAR && file.name != "lwjgl-sdl.jar"
        }?.sortedBy { it.name } ?: emptyList()
        check(jars.any { it.name == ANDROID_CORE_JAR }) {
            "The $COMPONENT component is incomplete, restart the launcher to unpack it again"
        }
        val legacyFallback = File(lwjgl3Dir, "lwjgl-glfw-classes.jar")
        val entries = if (legacyFallback.isFile) {
            listOf(stub) + jars + listOf(legacyFallback)
        } else {
            listOf(stub) + jars
        }
        return entries.joinToString(":") { it.absolutePath }
    }

    /** JVM arguments pointing LWJGL 3.4.1 at its own natives. */
    @JvmStatic
    fun getJvmArgs(nativeLibDir: String): List<String> {
        val natives = getNativesDir().absolutePath
        return listOf(
            "-Dorg.lwjgl.librarypath=$natives:$nativeLibDir",
            "-Dorg.lwjgl.libname=$natives/liblwjgl.so",
            "-Dorg.lwjgl.system.SharedLibraryExtractPath=$natives/extracted",
            "-Dorg.lwjgl.freetype.libname=$natives/libfreetype.so",
            "-Dorg.lwjgl.openal.libname=$nativeLibDir/libopenal.so",
            "-Dorg.lwjgl.vulkan.libname=libvulkan.so",
            "-Dorg.lwjgl.vma.libname=$natives/liblwjgl_vma.so",
            "-Dorg.lwjgl.shaderc.libname=$natives/libshaderc.so",
            "-Dorg.lwjgl.spvc.libname=$nativeLibDir/libspirv-cross-c-shared.so",
            "-Dorg.lwjgl.sdl.libname=$nativeLibDir/libSDL3.so",
            "-Dorg.lwjgl.glfw.libname=$nativeLibDir/libpojavexec.so",
            // jemalloc is not shipped
            "-Dorg.lwjgl.system.allocator=system"
        )
    }

    /**
     * Environment for SDL's EGL code: the renderer's GL library and, for GLES-based renderers (LTW, RustGL,
     * GL4ES, Krypton), the EGL front that translates desktop OpenGL context requests to OpenGL ES (see ltw_sdl_egl.c).
     */
    @JvmStatic
    @JvmOverloads
    fun getRendererEnv(renderer: RendererInterface, nativeLibDir: String, gameDir: File? = null): Map<String, String> {
        val rendererLib = "$nativeLibDir/${renderer.getRendererLibrary()}"
        val env = mutableMapOf(
            "SDL_OPENGL_LIBRARY" to rendererLib,
            "POJAV_GRAPHICS_BACKEND" to GraphicsBackend.resolveBackendForLaunch(gameDir),
            "POJAV_LWJGL_NATIVES_DIR" to getNativesDir().absolutePath,
            "VK_LAYER_PATH" to nativeLibDir,
            "POJAV_SDL_REUSE_WINDOW" to "1",
            "SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER" to "0",
            "SDL_ORIENTATIONS" to "LandscapeLeft LandscapeRight",
            "SDL_IOS_ORIENTATIONS" to "LandscapeLeft LandscapeRight"
        )
        val customEgl = renderer.getRendererEGL()
        if (renderer.getRendererId() == LTWRenderer.ID || customEgl == null || customEgl == "libEGL.so") {
            env["SDL_EGL_LIBRARY"] = "$nativeLibDir/$EGL_FRONT_FOR_LTW"
            env["LTW_SDL_EGL_LTW_LIBRARY"] = rendererLib
        } else {
            env["SDL_EGL_LIBRARY"] = "$nativeLibDir/$customEgl"
        }
        return env
    }
}
