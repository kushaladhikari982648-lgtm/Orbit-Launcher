import git.artdeell.mojo.game.RefreshRatePolicy;

public class RefreshRatePolicyTest {
    private static void expect(int expected, int actual) {
        if (expected != actual) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        int[] ids = {1, 2, 3, 4, 5};
        int[] widths = {1080, 1080, 720, 2400, 1080};
        int[] heights = {2400, 2400, 1600, 1080, 2400};
        float[] rates = {60, 90, 144, 120, Float.NaN};
        expect(4, RefreshRatePolicy.highestMatchingMode(1080, 2400, ids, widths, heights, rates));
        expect(3, RefreshRatePolicy.highestMatchingMode(720, 1600, ids, widths, heights, rates));
        expect(0, RefreshRatePolicy.highestMatchingMode(1, 1, ids, widths, heights, rates));
        expect(0, RefreshRatePolicy.highestMatchingMode(0, 2400, ids, widths, heights, rates));
        expect(0, RefreshRatePolicy.highestMatchingMode(1080, 2400, ids, widths, heights, new float[]{60}));
        expect(0, RefreshRatePolicy.highestMatchingMode(1080, 2400, null, widths, heights, rates));
    }
}
