package com.movtery.zalithlauncher.launch;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Why a VulkanMod launch crashed, and which LWJGL the launch has to use instead.
 *
 * <h2>The crash</h2>
 * <pre>
 * java.lang.NoSuchFieldError: Class org.lwjgl.vulkan.VkApplicationInfo does not have member field
 *     'sun.misc.Unsafe UNSAFE'
 *   at org.lwjgl.vulkan.VkApplicationInfo.nsType(VkApplicationInfo.java:382)
 *   at net.vulkanmod.vulkan.Vulkan.createInstance(Vulkan.java:214)
 * </pre>
 * VulkanMod is built against LWJGL <b>3.3.3</b> and ships that binding as a Fabric nested jar
 * ({@code META-INF/jars/lwjgl-vulkan-3.3.3.jar}). Fabric loads a mod's nested jars from its own child class
 * loader, so VulkanMod's binding classes win over the launcher's classpath - the line numbers in the trace are
 * 3.3.3's. The classes those bindings <em>inherit from</em> are not nested: {@code Struct} and
 * {@code Pointer.Default} come from the launcher's LWJGL, and the two generations disagree:
 * <pre>
 * 3.3.0 - 3.3.4: Pointer.Default has "protected static final sun.misc.Unsafe UNSAFE", structs use UNSAFE.getInt
 * 3.3.5, 3.3.6, 3.4.x: no such field, structs use MemoryUtil.memGetInt
 * </pre>
 * So the launcher's LWJGL 3.3.6/3.4.1 substitution for VulkanMod was itself the bug: it is what removed the field
 * VulkanMod's own binding still reads. MojoLauncher hits the same crash (issue #333) and Amethyst works around it
 * by rewriting VulkanMod's nested jars with its Android LWJGL build ({@code scripts/patch_vulkanmod.sh}).
 *
 * <h2>The fix used here</h2>
 * A VulkanMod launch runs on the launcher's own LWJGL <b>3.3.3</b> component - the generation VulkanMod is built
 * against - instead of the 3.3.6/3.4.1 default. Those jars and Android natives are shipped next to the existing
 * components (see {@code SdlSupport.COMPONENT_333}); the GLFW stub and linker hook stay in place. When that
 * component cannot be used for a profile, the launch stops with {@link #failureMessage} instead of crashing
 * inside Minecraft.
 *
 * <p>Pure policy (no Android, no file I/O beyond the passed {@link ZipFile}), unit tested on a plain JVM.
 */
public final class VulkanModSupport {
    private VulkanModSupport() {}

    /** Fabric Loader's location for jars nested inside a mod. */
    public static final String NESTED_JAR_PREFIX = "META-INF/jars/";
    /** LWJGL ships its bindings as {@code org.lwjgl:<module>}. */
    public static final String LWJGL_GROUP = "org.lwjgl";
    public static final String VULKAN_MODULE = "lwjgl-vulkan";
    public static final String VMA_MODULE = "lwjgl-vma";
    public static final String SHADERC_MODULE = "lwjgl-shaderc";

    /** Last LWJGL release whose Vulkan structs read the {@code UNSAFE} field (3.3.0 - 3.3.4). */
    static final int UNSAFE_LAST_MINOR = 3;
    static final int UNSAFE_LAST_PATCH = 4;
    /** The generations this launcher bundles: 3.3.6 for 1.13 - 26.2, 3.4.1 for 26.2+ / SDL. */
    public static final String BUNDLED_LEGACY = "3.3.6";
    public static final String BUNDLED_MODERN = "3.4.1";
    /** The launcher's VulkanMod component: the generation VulkanMod itself is built against. */
    public static final String BUNDLED_333 = "3.3.3";

    public enum Runtime {
        /** No VulkanMod installed: nothing to decide. */
        NONE,
        /** VulkanMod's generation matches the bundled LWJGL: launch exactly as configured. */
        BUNDLED_OK,
        /** The launch runs on the launcher's LWJGL 3.3.3 component instead of the bundled generation. */
        LWJGL_333,
        /** No usable LWJGL generation exists; the caller must stop with {@link #failureMessage(Plan)}. */
        INCOMPATIBLE
    }

    /** One LWJGL artifact found in a mod jar. */
    public static final class NestedLwjgl {
        public final String path;
        public final String module;
        /** Normalized {@code "3.3.3"}, or "" when the name carries no parsable version. */
        public final String version;

        NestedLwjgl(String path, String module, String version) {
            this.path = path;
            this.module = module;
            this.version = version;
        }

        @Override
        public String toString() {
            return module + (version.isEmpty() ? "" : ":" + version);
        }
    }

    /** What {@link #scanMod} found in one jar. */
    public static final class Scan {
        public boolean isVulkanMod;
        /** Normalized LWJGL version of the nested {@code lwjgl-vulkan} ("" when it nests none). */
        public String vulkanVersion = "";
        public final List<NestedLwjgl> nested = new ArrayList<>();
    }

    /** The decision for one launch. */
    public static final class Plan {
        public final Runtime runtime;
        /** One-line explanation for the launcher log. */
        public final String reason;
        /** VulkanMod's LWJGL version ("" when unknown). */
        public final String modVersion;
        /** The LWJGL version the launch will actually use ("" when none is usable). */
        public final String lwjglVersion;

        Plan(Runtime runtime, String reason, String modVersion, String lwjglVersion) {
            this.runtime = runtime;
            this.reason = reason;
            this.modVersion = modVersion;
            this.lwjglVersion = lwjglVersion;
        }
    }

    /**
     * @param hasVulkanMod   a VulkanMod jar is installed for this profile
     * @param modVersion     the LWJGL version VulkanMod nests ("" when it nests none)
     * @param bundledVersion the LWJGL version the launcher would use by default
     * @param profileVersion the LWJGL version the version metadata asks for ("" when unknown)
     * @param component333   the launcher's own LWJGL 3.3.3 component is installed
     * @param sdl            the profile runs on SDL3 (Minecraft 26.3+), which VulkanMod cannot drive
     */
    public static Plan plan(boolean hasVulkanMod, String modVersion, String bundledVersion,
                            String profileVersion, boolean component333, boolean sdl) {
        String bundled = normalizeVersion(bundledVersion);
        if (!hasVulkanMod) {
            return new Plan(Runtime.NONE, "VulkanMod is not installed", "", bundled);
        }
        String mod = normalizeVersion(modVersion);
        if (mod.isEmpty()) {
            return new Plan(Runtime.INCOMPATIBLE,
                    "VulkanMod was found but its LWJGL Vulkan binding could not be identified "
                            + "(expected META-INF/jars/lwjgl-vulkan-<version>.jar)", "", "");
        }
        if (sdl) {
            return new Plan(Runtime.INCOMPATIBLE,
                    "Minecraft 26.3+ creates its window through SDL3, which VulkanMod cannot drive", mod, "");
        }
        int[] profile = parse(profileVersion);
        if (profile != null && needsLwjgl34(profile)) {
            // The game itself links against LWJGL 3.4 classes (Vulkan/VMA/SPVC/shaderc bindings, changed
            // TinyFileDialogs signatures); putting the 3.3.3 jars first would break the game, not only the mod.
            return new Plan(Runtime.INCOMPATIBLE,
                    "Minecraft on LWJGL " + normalizeVersion(profileVersion) + " needs LWJGL 3.4, but VulkanMod "
                            + "is built against LWJGL " + mod + " and has no release for this version", mod, "");
        }
        if (compatible(mod, bundled)) {
            return new Plan(Runtime.BUNDLED_OK,
                    "VulkanMod runs on the bundled LWJGL " + bundled, mod, bundled);
        }
        if (component333 && compatible(mod, BUNDLED_333)) {
            return new Plan(Runtime.LWJGL_333,
                    "VulkanMod bundles LWJGL " + mod + ", so the launch uses the launcher's LWJGL "
                            + BUNDLED_333 + " component instead of " + bundled, mod, BUNDLED_333);
        }
        String why = component333
                ? "the launcher's " + BUNDLED_333 + " component is a different LWJGL generation"
                : "the launcher's " + BUNDLED_333 + " component is not installed";
        return new Plan(Runtime.INCOMPATIBLE,
                "VulkanMod bundles LWJGL " + mod + ", the launcher would run " + bundled + " and " + why,
                mod, "");
    }

    private static boolean needsLwjgl34(int[] version) {
        return version[0] > 3 || (version[0] == 3 && version[1] >= 4);
    }

    /** Do a VulkanMod binding and a classpath generation agree on how Vulkan structs are accessed? */
    public static boolean compatible(String modVersion, String otherVersion) {
        int[] mod = parse(modVersion);
        int[] other = parse(otherVersion);
        if (mod == null || other == null) return false;
        // Generated structs changed their method set between minor releases (3.2 "wrap" vs 3.3 "create"), so a
        // shared major.minor is required; inside 3.3.x the UNSAFE field appears and disappears again at 3.3.5.
        return mod[0] == other[0] && mod[1] == other[1] && usesUnsafeField(mod) == usesUnsafeField(other);
    }

    /**
     * Whether this LWJGL version's generated Vulkan structs read the {@code sun.misc.Unsafe UNSAFE} field of
     * {@code Pointer.Default}: true for 3.3.0 - 3.3.4, false from 3.3.5 on (and for 4.x).
     */
    public static boolean usesUnsafeField(String version) {
        int[] v = parse(version);
        if (v == null || v[0] != 3) return false;
        if (v[1] != UNSAFE_LAST_MINOR) return v[1] < UNSAFE_LAST_MINOR;
        return v[2] <= UNSAFE_LAST_PATCH;
    }

    private static boolean usesUnsafeField(int[] v) {
        if (v[0] != 3) return false;
        if (v[1] != UNSAFE_LAST_MINOR) return v[1] < UNSAFE_LAST_MINOR;
        return v[2] <= UNSAFE_LAST_PATCH;
    }

    /** {@code "3.4.1-snapshot"} -> {@code "3.4.1"}; unparsable or empty -> {@code ""}. */
    public static String normalizeVersion(String version) {
        int[] parsed = parse(version);
        return parsed == null ? "" : parsed[0] + "." + parsed[1] + "." + parsed[2];
    }

    static int[] parse(String version) {
        if (version == null) return null;
        String cleaned = version.trim();
        if (cleaned.isEmpty()) return null;
        String[] parts = cleaned.split("[.\\-+_]");
        if (parts.length < 2) return null;
        int[] out = new int[3];
        try {
            out[0] = Integer.parseInt(parts[0]);
            out[1] = Integer.parseInt(parts[1]);
            out[2] = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    /**
     * Reads one installed mod jar: is it VulkanMod, and which LWJGL artifacts does it nest?
     * Both Fabric's {@code META-INF/jars} layout and LWJGL jars flattened into the root are recognised.
     */
    public static Scan scanMod(ZipFile jar, String fileName) {
        Scan scan = new Scan();
        if (fileName != null && fileName.toLowerCase(Locale.ROOT).contains("vulkanmod")) {
            scan.isVulkanMod = true;
        }
        Enumeration<? extends ZipEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) continue;
            String name = entry.getName();
            // The same marker classes SdlSupport.hasVulkanMod looks for.
            if (name.equals("net/vulkanmod/Initializer.class")
                    || name.equals("net/vulkanmod/vulkan/Vulkan.class")
                    || name.equals("vulkanmod.mixins.json")) {
                scan.isVulkanMod = true;
            }
            if (!name.endsWith(".jar")) continue;
            String bare = name.startsWith(NESTED_JAR_PREFIX)
                    ? name.substring(NESTED_JAR_PREFIX.length())
                    : name;
            NestedLwjgl nested = nestedLwjgl(name, bare);
            if (nested == null) continue;
            scan.nested.add(nested);
            if (VULKAN_MODULE.equals(nested.module) && scan.vulkanVersion.isEmpty()) {
                scan.vulkanVersion = nested.version;
            }
        }
        return scan;
    }

    /**
     * {@code "META-INF/jars/lwjgl-vulkan-3.3.3.jar"} -> {@code lwjgl-vulkan} + {@code 3.3.3};
     * {@code "lwjgl-vma-3.3.3-natives-linux.jar"} -> {@code lwjgl-vma} + {@code 3.3.3}; other jars -> null.
     */
    public static NestedLwjgl nestedLwjgl(String path, String bareName) {
        // The Maven group is "org.lwjgl", but the jar files are named after the module only:
        // "lwjgl-vulkan-3.3.3.jar", "lwjgl-vma-3.3.3-natives-linux.jar".
        if (!bareName.startsWith("lwjgl-") || !bareName.endsWith(".jar")) return null;
        String base = bareName.substring(0, bareName.length() - ".jar".length());
        // Drop a natives classifier so "lwjgl-vma-3.3.3-natives-linux" parses like "lwjgl-vma-3.3.3".
        int natives = base.indexOf("-natives-");
        if (natives > 0) base = base.substring(0, natives);
        // The module name never contains a dot; the version is the first dotted token from the right, so
        // "lwjgl-vulkan-3.3.3-snapshot" is module "lwjgl-vulkan" + version "3.3.3-snapshot" (not "3" + "3.3.3").
        String[] parts = base.split("-");
        for (int i = parts.length - 1; i >= 1; i--) {
            if (!parts[i].matches("\\d+\\.\\d+.*")) continue;
            String version = join(parts, i, parts.length);
            if (parse(version) == null) continue;
            return new NestedLwjgl(path, join(parts, 0, i), normalizeVersion(version));
        }
        return new NestedLwjgl(path, base, "");
    }

    private static String join(String[] parts, int from, int to) {
        StringBuilder builder = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (builder.length() > 0) builder.append('-');
            builder.append(parts[i]);
        }
        return builder.toString();
    }

    /** One-line log entry for the launch. */
    public static String describe(Plan plan) {
        switch (plan.runtime) {
            case NONE:
                return "VulkanMod: not installed";
            case INCOMPATIBLE:
                return "VulkanMod: unusable - " + plan.reason;
            case BUNDLED_OK:
            case LWJGL_333:
            default:
                return "VulkanMod: " + plan.reason;
        }
    }

    /** What the player is told instead of a crash inside Minecraft. */
    public static String failureMessage(Plan plan) {
        if (plan.runtime == Runtime.NONE || plan.runtime == Runtime.BUNDLED_OK
                || plan.runtime == Runtime.LWJGL_333) {
            return describe(plan);
        }
        return "VulkanMod cannot start this profile: " + plan.reason + ". "
                + "VulkanMod is built against LWJGL " + BUNDLED_333 + " and shares its parent classes with the "
                + "launcher's LWJGL; mixing generations is the 'NoSuchFieldError: sun.misc.Unsafe UNSAFE' crash. "
                + "Restart the launcher so its " + BUNDLED_333 + " component is unpacked, or launch this profile "
                + "without VulkanMod.";
    }
}
