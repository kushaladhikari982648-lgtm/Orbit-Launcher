# VulkanMod on Android (LWJGL 3.3.3 component)

## The report

```
Info: VulkanMod detected in .../versions/Vulkan Droid; enabling LWJGL 3.4.1 Vulkan runtime
...
[Render thread/INFO]: Backend library: LWJGL version 3.4.1-snapshot
[Render thread/INFO]: == VulkanMod ==
[Render thread/INFO]: Selecting Platform: ANDROID

java.lang.NoSuchFieldError: Class org.lwjgl.vulkan.VkApplicationInfo does not have member field
    'sun.misc.Unsafe UNSAFE'
  at org.lwjgl.vulkan.VkApplicationInfo.nsType(VkApplicationInfo.java:382)
  at org.lwjgl.vulkan.VkApplicationInfo.sType(VkApplicationInfo.java:181)
  at net.vulkanmod.vulkan.Vulkan.createInstance(Vulkan.java:214)
```

## Why it happened

`VulkanMod 0.6.6` is built against **LWJGL 3.3.3** and ships that binding as a Fabric nested jar
(`META-INF/jars/lwjgl-vulkan-3.3.3.jar`, plus `lwjgl-vma`/`lwjgl-shaderc`). Fabric loads a mod's nested
jars from a **child** class loader, so VulkanMod's binding classes win over everything on `-cp` - the
line numbers in the stack trace (382 / 181) are 3.3.3's, not the launcher's. The classes those bindings
**inherit from** are not nested, though: `Struct` and `Pointer.Default` come from the launcher's LWJGL.

| LWJGL | `Pointer.Default` | Generated structs |
|---|---|---|
| 3.3.0 - 3.3.4 | `protected static final sun.misc.Unsafe UNSAFE` | `UNSAFE.getInt(null, struct + off)` |
| 3.3.5, 3.3.6, 3.4.x | no such field | `MemoryUtil.memGetInt(struct + off)` |

Mixing the two is exactly the error: 3.3.3's `nsType` looks up a field that 3.3.6/3.4.1 removed.

The launcher's previous "VulkanMod support" (`SdlSupport.hasVulkanMod` → LWJGL 3.4.1 + `POJAV_VULKAN_MOD=1`)
was therefore the cause, not the fix: it is what replaced the generation VulkanMod needs. Amethyst works
around the same problem by rewriting VulkanMod's jar with its Android **3.3.3** builds
(`scripts/patch_vulkanmod.sh`); MojoLauncher still crashes on it (MojoLauncher issue #333).

## What the launcher does now

VulkanMod launches run on a real **LWJGL 3.3.3 Android component** instead of the 3.3.6/3.4.1 default.

- `components/lwjgl3-333/` (assets) - the 3.3.3 jars: `lwjgl.jar`, `lwjgl-3.3.3-merged-modules.jar`,
  `lwjgl-vulkan.jar`, `lwjgl-vma.jar`, `lwjgl-shaderc.jar`, `lwjgl-spvc.jar`, `lwjgl-lwjglx.jar`, the other
  GL bindings, `native-manifest.json` and a `version` file hashed over all jars + the natives AAR. Same
  jars Amethyst ships for the same purpose.
- `libs/lwjgl-3.3.3-natives-release.aar` - the matching Android natives
  (`liblwjgl`, `liblwjgl_opengl`, `liblwjgl_stb`, `liblwjgl_tinyfd`, `liblwjgl_nanovg`, `libfreetype`,
  `liblwjgl_vma`, `libshaderc`) for all four ABIs. They are unpacked to
  `DIR_DATA/lwjgl-3.3.3-natives/<bundle>/<abi>` - **not** next to the 3.4.1 ones, whose file names are
  identical.
- `VulkanModSupport` (pure policy, JVM-testable) decides per launch:
  - no VulkanMod → nothing changes (`NONE`);
  - the bundled generation matches VulkanMod's → launch as before (`BUNDLED_OK`);
  - otherwise the launch takes the 3.3.3 component (`LWJGL_333`);
  - SDL3 profiles (Minecraft 26.3+, which VulkanMod cannot drive) and a missing/damaged component are
    refused with a dialog *before* the JVM starts, instead of a crash inside Minecraft (`INCOMPATIBLE`).
- `SdlSupport.prepareVulkanMod()` reads the installed VulkanMod jar (both `META-INF/jars` and flattened
  LWJGL jars are recognised), validates the component and its native hashes, and sets
  `vulkanModLwjgl`. `LaunchArgs` then uses `getVulkanModClassPath()` (launcher GLFW stub first, then the
  3.3.3 core/merged/module jars), `JREUtils` pins `org.lwjgl.*` library paths to the 3.3.3 natives and
  points `POJAV_LWJGL_NATIVES_DIR` at them, and `UnpackComponentsTask` installs the component at startup
  like the other two LWJGL sets.
- `tools/check_modern_apk.py` now also asserts, for every ABI in the APK, that the 3.3.3 natives are the
  right ELF architecture, that `lwjgl3-333` ships `Pointer$Default` **with** the `UNSAFE` field and
  `VkApplicationInfo` (so it cannot silently regress to a 3.3.5+ jar).

## Which Minecraft versions this covers

VulkanMod ships one build per Minecraft version, and every release from 0.5.x on nests **LWJGL 3.3.3**
(0.4.x nested 3.3.2, which the same 3.3.3 component cannot serve):

| VulkanMod | Minecraft | Bundled LWJGL of that profile | Result |
|---|---|---|---|
| 0.4.x | 1.16.5 - 1.20.x | 3.2.x - 3.3.x | refused: nests 3.3.2, no matching component |
| 0.5.0 - 0.5.5 | 1.17 - 1.21.1 | 3.3.1 - 3.3.3 | 3.3.3 component (compatible 3.3.x) |
| 0.5.7 - 0.6.6 | 1.21.2 - 1.21.11 | 3.3.3 | 3.3.3 component, the reported case |

26.1/26.2 profiles link against LWJGL 3.4 classes, so nothing in this table reaches them: those launches are
refused with an explanation instead of being forced onto 3.3.3. 26.3+ is SDL3, also refused.

## The reported device

Xiaomi Redmi Note 5 Pro, **armeabi-v7a**, Android 9, 800 MB heap, LTW, Minecraft 1.21.10 + Fabric
0.19.3 + VulkanMod 0.6.6. The 3.3.3 natives include `armeabi-v7a`, and VulkanMod 1.21.10 needs LWJGL
3.3.3, so the profile now matches. What the log also shows, and what this change does **not** fix:

- `Runtime 'Internal-8' is absent ... using Internal-21` - unrelated to VulkanMod.
- `Java Version: 21.0.1-internal` with `-XX:+NeverActAsServerClassMachine` on a 32-bit device; fine for
  VulkanMod but the 800 MB heap is tight for a Vulkan mod.
- The profile uses `vulkandreno 1.0.0` + `not-enough-vulkan` + `fpsdisplay`, i.e. a Vulkan stack the mod
  itself does not own. Those are the player's mods, not something the launcher changes.

## Not claimed

No phone was used. This fixes the crash's cause (the classpath generation) and the packaging is checked
against real ELF headers and class files in the test suite, but VulkanMod itself was not run: driver-side
Vulkan issues (Adreno 5xx on Android 9), the launcher's `libvulkan.so` redirection and mod-side bugs are
outside what these tests can prove. If the same profile still fails, the log now says which generation
was used and why, and any remaining failure is no longer this `NoSuchFieldError`.
