package git.artdeell.mojo.game;

/** Selects a faster mode without changing the display's physical resolution. */
public final class RefreshRatePolicy {
    private RefreshRatePolicy() { }

    public static int highestMatchingMode(int currentWidth, int currentHeight, int[] ids,
                                          int[] widths, int[] heights, float[] rates) {
        if (currentWidth <= 0 || currentHeight <= 0 || ids == null || widths == null || heights == null || rates == null
                || ids.length != widths.length || ids.length != heights.length || ids.length != rates.length) return 0;
        int bestId = 0;
        float bestRate = 0f;
        for (int i = 0; i < ids.length; i++) {
            boolean sameSize = (widths[i] == currentWidth && heights[i] == currentHeight)
                    || (widths[i] == currentHeight && heights[i] == currentWidth);
            if (sameSize && ids[i] > 0 && !Float.isNaN(rates[i]) && !Float.isInfinite(rates[i]) && rates[i] >= 30f && rates[i] <= 1000f && rates[i] > bestRate) {
                bestId = ids[i];
                bestRate = rates[i];
            }
        }
        return bestId;
    }
}
