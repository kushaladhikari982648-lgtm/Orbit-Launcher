import com.movtery.zalithlauncher.launch.VulkanModSupport;

/**
 * The VulkanMod crash this exists for:
 * <pre>
 * java.lang.NoSuchFieldError: Class org.lwjgl.vulkan.VkApplicationInfo does not have member field
 *     'sun.misc.Unsafe UNSAFE'
 *   at VkApplicationInfo.nsType(VkApplicationInfo.java:382)   <- LWJGL 3.3.3 line number
 *   at net.vulkanmod.vulkan.Vulkan.createInstance(Vulkan.java:214)
 * </pre>
 * VulkanMod nests lwjgl-vulkan 3.3.3; 3.3.3 structs read the UNSAFE field that LWJGL removed in 3.3.5.
 */
public class VulkanModSupportTest {
    static int checks;

    static void check(boolean value, String what) {
        checks++;
        if (!value) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        // 1. The reported crash: VulkanMod 3.3.3 against the launcher's 3.4.1 bundle must never launch that way.
        check(VulkanModSupport.usesUnsafeField("3.3.3"), "3.3.3 reads UNSAFE");
        check(VulkanModSupport.usesUnsafeField("3.3.0"), "3.3.0 reads UNSAFE");
        check(VulkanModSupport.usesUnsafeField("3.3.4"), "3.3.4 still reads UNSAFE");
        check(!VulkanModSupport.usesUnsafeField("3.3.5"), "3.3.5 removed UNSAFE");
        check(!VulkanModSupport.usesUnsafeField("3.3.6"), "3.3.6 has no UNSAFE");
        check(!VulkanModSupport.usesUnsafeField("3.4.1"), "3.4.1 has no UNSAFE");
        check(!VulkanModSupport.usesUnsafeField("4.0.0"), "4.x has no UNSAFE");

        check(!VulkanModSupport.compatible("3.3.3", "3.4.1"), "3.3.3 mod on 3.4.1 is the crash");
        check(!VulkanModSupport.compatible("3.3.3", "3.3.6"), "3.3.3 mod on 3.3.6 is the crash");
        // Same generation: 3.3.0 - 3.3.4 all both declare and read the UNSAFE field.
        check(VulkanModSupport.compatible("3.3.3", "3.3.4"), "3.3.3 and 3.3.4 share the UNSAFE generation");
        check(!VulkanModSupport.compatible("3.2.3", "3.3.3"), "3.2 wrap() vs 3.3 create()");
        check(VulkanModSupport.compatible("3.3.3", "3.3.3"), "3.3.3 with 3.3.3");
        check(VulkanModSupport.compatible("3.3.1", "3.3.3"), "same 3.3.x UNSAFE generation");
        check(!VulkanModSupport.compatible("", "3.3.6"), "unknown mod version is never compatible");

        // 2. The reported profile: Minecraft 1.21.10, Fabric, VulkanMod 0.6.6, LTW renderer.
        VulkanModSupport.Plan fixed = VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.3.3", true, false);
        check(fixed.runtime == VulkanModSupport.Runtime.LWJGL_333, "VulkanMod launch takes the 3.3.3 component");
        check("3.3.3".equals(fixed.lwjglVersion), "the launch runs on 3.3.3");
        check(VulkanModSupport.describe(fixed).contains("3.3.3"), "the log names the generation");

        // A VulkanMod build whose generation already matches the bundled one needs no component at all.
        check(VulkanModSupport.plan(true, "3.3.3", "3.3.3", "3.3.3", true, false).runtime
                == VulkanModSupport.Runtime.BUNDLED_OK, "matching generation uses the bundled LWJGL");
        check(VulkanModSupport.plan(true, "3.3.3", "3.3.3", "3.3.3", false, false).runtime
                == VulkanModSupport.Runtime.BUNDLED_OK, "no component needed when it matches");

        // Component missing (first start after an update): refused, with an explanation, never a game crash.
        VulkanModSupport.Plan missing = VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.3.3", false, false);
        check(missing.runtime == VulkanModSupport.Runtime.INCOMPATIBLE, "missing component is refused");
        check(VulkanModSupport.failureMessage(missing).contains("3.3.3"), "message names the needed LWJGL");
        check(VulkanModSupport.failureMessage(missing).contains("UNSAFE"), "message names the crash it prevents");
        check(VulkanModSupport.describe(missing).startsWith("VulkanMod: unusable"), "log says unusable");

        // 26.3+ runs on SDL3, which VulkanMod cannot drive.
        check(VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.3.3", true, true).runtime
                == VulkanModSupport.Runtime.INCOMPATIBLE, "SDL3 profile is refused");
        check(VulkanModSupport.failureMessage(VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.3.3", true, true))
                .contains("SDL3"), "message explains SDL");

        // 26.x links against LWJGL 3.4 classes, so the 3.3.3 component must never be forced onto it.
        VulkanModSupport.Plan modern = VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.4.1", true, false);
        check(modern.runtime == VulkanModSupport.Runtime.INCOMPATIBLE, "a 3.4 profile is refused");
        check(VulkanModSupport.failureMessage(modern).contains("3.4"), "message explains the 3.4 requirement");
        check(VulkanModSupport.plan(true, "3.3.3", "3.4.1", "3.3.3", true, false).runtime
                == VulkanModSupport.Runtime.LWJGL_333, "a 3.3 profile still gets the component");

        // Nothing to do without the mod; a mod with no nested binding is refused rather than guessed.
        check(VulkanModSupport.plan(false, "", "3.3.6", "3.3.3", true, false).runtime
                == VulkanModSupport.Runtime.NONE, "no mod, no work");
        check(VulkanModSupport.plan(true, "", "3.3.6", "3.3.3", true, false).runtime
                == VulkanModSupport.Runtime.INCOMPATIBLE, "no nested binding is refused");

        // 3. Version parsing: the values the version JSONs and nested jar names actually use.
        check("3.4.1".equals(VulkanModSupport.normalizeVersion("3.4.1-snapshot")), "snapshot suffix");
        check("3.4.1".equals(VulkanModSupport.normalizeVersion("3.4.1-SNAPSHOT")), "upper-case suffix");
        check("3.3.0".equals(VulkanModSupport.normalizeVersion("3.3")), "two-part version");
        check("".equals(VulkanModSupport.normalizeVersion(null)), "null version");
        check("".equals(VulkanModSupport.normalizeVersion("snapshot")), "unparsable version");

        // 4. Nested jar names, exactly as Fabric stores them inside VulkanMod.
        VulkanModSupport.NestedLwjgl vk = VulkanModSupport.nestedLwjgl(
                "META-INF/jars/lwjgl-vulkan-3.3.3.jar", "lwjgl-vulkan-3.3.3.jar");
        check(vk != null && "lwjgl-vulkan".equals(vk.module), "module name");
        check(vk != null && "3.3.3".equals(vk.version), "module version");
        VulkanModSupport.NestedLwjgl nativeJar = VulkanModSupport.nestedLwjgl(
                "META-INF/jars/lwjgl-vma-3.3.3-natives-linux.jar", "lwjgl-vma-3.3.3-natives-linux.jar");
        check(nativeJar != null && "lwjgl-vma".equals(nativeJar.module), "natives classifier stripped");
        check(nativeJar != null && "3.3.3".equals(nativeJar.version), "natives version");
        VulkanModSupport.NestedLwjgl snapshot = VulkanModSupport.nestedLwjgl(
                "META-INF/jars/lwjgl-vulkan-3.3.3-snapshot.jar", "lwjgl-vulkan-3.3.3-snapshot.jar");
        check(snapshot != null && "3.3.3".equals(snapshot.version), "qualified version keeps its number");
        check(VulkanModSupport.nestedLwjgl("META-INF/jars/mixinextras-0.5.4.jar",
                "mixinextras-0.5.4.jar") == null, "non-LWJGL jars are ignored");
        check(VulkanModSupport.nestedLwjgl("META-INF/jars/fabric-api.jar", "fabric-api.jar") == null,
                "unversioned non-LWJGL jars are ignored");

        System.out.println("VulkanModSupportTest: " + checks + " checks passed");
    }
}
