import com.movtery.zalithlauncher.launch.ModernOptionsRepair;

/** Runs without Android: 26.3+ (SDL3) and Vulkan option repair, which the GLFW path never reached. */
public final class ModernOptionsRepairTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        String options = "fov:0.0\nmaxFps:60\nenableVsync:true\nrenderDistance:12\n";
        String raised = ModernOptionsRepair.repair(options, true);
        check(raised.contains("maxFps:260"), "a 60 FPS limit is lifted to unlimited: " + raised);
        check(raised.contains("renderDistance:12"), "unrelated keys survive");
        check(raised.contains("enableVsync:true"), "the game's V-Sync value is not rewritten");
        check(ModernOptionsRepair.parseLimit(raised) == 260, "limit read back");

        // Idempotent: a second launch must not keep rewriting the file.
        check(ModernOptionsRepair.repair(raised, true).equals(raised), "second repair is a no-op");
        // Already unlimited, nothing to do.
        check(ModernOptionsRepair.repair("maxFps:260\n", true).equals("maxFps:260\n"), "unlimited stays");
        // Force V-Sync on: the player's limit is theirs.
        check(ModernOptionsRepair.repair(options, false).equals(options), "force vsync keeps the limit");
        // Missing key: the game's default (60) would apply, so one is added.
        String added = ModernOptionsRepair.repair("fov:0.0\n", true);
        check(added.contains("maxFps:260"), "default limit replaced when the key is absent");
        // CRLF files keep their line endings, and the trailing newline is not doubled.
        String crlf = ModernOptionsRepair.repair("fov:0.0\r\nmaxFps:30\r\n", true);
        check(crlf.equals("fov:0.0\r\nmaxFps:260\r\n"), "CRLF preserved: " + crlf);
        // A limit above the slider (a hand-edited file) is left alone.
        check(ModernOptionsRepair.repair("maxFps:999\n", true).equals("maxFps:999\n"), "hand-edited value kept");
        check(ModernOptionsRepair.repair("maxFps:abc\n", true).equals("maxFps:abc\n"), "unparseable value kept");
        check(ModernOptionsRepair.parseLimit(null) == 0, "null content");
        check(ModernOptionsRepair.repair(null, false).isEmpty(), "null content repaired");
        System.out.println("PASS: 26.x options repair (limits, V-Sync, CRLF, idempotency)");
    }
}
