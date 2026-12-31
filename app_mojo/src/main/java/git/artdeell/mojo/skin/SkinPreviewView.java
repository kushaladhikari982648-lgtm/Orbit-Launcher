package git.artdeell.mojo.skin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/**
 * Isometric full-body skin preview drawn on the launcher canvas from the
 * 64x64 (or legacy 64x32) skin texture. Each body part is a cube rendered
 * from its front, top and side faces with the hat layer on top; no GL
 * context or external library is needed. Legacy 64x32 skins reuse the
 * right-limb textures for the left limbs, mirroring the game's own rule.
 */
public class SkinPreviewView extends View {
    private Bitmap mSkin;
    private boolean mSlim;
    private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

    public SkinPreviewView(Context context) { super(context); }
    public SkinPreviewView(Context context, AttributeSet attrs) { super(context, attrs); }
    public SkinPreviewView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); }

    /** Decodes, validates and shows the skin. Throws on invalid PNGs. */
    public void setSkin(byte[] png, boolean slim) throws java.io.IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(png, 0, png.length, bounds);
        if (bounds.outWidth != 64 || (bounds.outHeight != 64 && bounds.outHeight != 32))
            throw new java.io.IOException("Skin must be a 64x64 or 64x32 PNG.");
        Bitmap bitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
        if (bitmap == null) throw new java.io.IOException("The PNG skin is invalid or damaged.");
        Bitmap old = mSkin;
        mSkin = bitmap;
        mSlim = slim;
        invalidate();
        if (old != null) old.recycle();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mSkin != null) { mSkin.recycle(); mSkin = null; }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mSkin == null) return;
        // Figure footprint in skin pixels: 18 wide with side faces, 34 tall
        // including the head top rise; padded and centred in the view.
        float s = Math.max(1f, Math.min(getWidth() / 18f, getHeight() / 34f));
        float x0 = (getWidth() - 16f * s) / 2f;
        float y0 = (getHeight() - 32f * s) / 2f + 2f * s;

        // Back faces first: side strips of head, torso, right arm and right leg,
        // then the head top, then all front faces, then the hat layer.
        side(canvas, 0, 8, 8, 8, x0, y0, 8, 8);                 // head side (depth 8)
        side(canvas, 16, 20, 4, 12, x0, y0 + 8 * s, 4, 12);     // torso side (depth 4)
        side(canvas, 40, 20, 4, 12, x0 - 4 * s, y0 + 8 * s, 4, 12); // right arm side
        side(canvas, 0, 20, 4, 12, x0, y0 + 20 * s, 4, 12);     // right leg side
        top(canvas, 8, 0, 8, 8, x0, y0, 8, 8);                  // head top (depth 8)

        front(canvas, 20, 20, 8, 12, x0, y0 + 8 * s);           // torso front
        front(canvas, 44, 20, 4, 12, x0 - 4 * s, y0 + 8 * s);   // right arm front
        front(canvas, 4, 20, 4, 12, x0, y0 + 20 * s);           // right leg front
        front(canvas, 20, 52, 4, 12, x0 + 4 * s, y0 + 20 * s);  // left leg front
        if (mSkin.getHeight() == 64) {
            front(canvas, mSlim ? 35 : 36, 52, mSlim ? 3 : 4, 12, x0 + 8 * s, y0 + 8 * s);
        } else {
            front(canvas, 44, 20, 4, 12, x0 + 8 * s, y0 + 8 * s);
        }
        front(canvas, 8, 8, 8, 8, x0, y0);                      // head front

        // Hat layer over the head cube, drawn last with its own alpha.
        side(canvas, 32, 8, 8, 8, x0, y0, 8, 8);
        top(canvas, 40, 0, 8, 8, x0, y0, 8, 8);
        front(canvas, 40, 8, 8, 8, x0, y0);
    }

    /** Flat front face quad. */
    private void front(Canvas canvas, int sx, int sy, int w, int h, float x, float y) {
        quad(canvas, sx, sy, w, h,
                x, y,
                x + w * s(), y,
                x + w * s(), y + h * s(),
                x, y + h * s());
    }

    /**
     * Side face drawn on the viewer's left: its back edge shifts up-left by
     * half the depth width, quarter as much vertically (classic 2:1 iso).
     */
    private void side(Canvas canvas, int sx, int sy, int w, int h, float x, float y, int depthW, int depthH) {
        float dx = depthW * s() * 0.5f, dy = depthW * s() * 0.25f;
        quad(canvas, sx, sy, w, h,
                x - dx, y - dy,
                x, y,
                x, y + h * s(),
                x - dx, y + h * s() - dy);
    }

    /** Top face leaning back-left from the front top edge. */
    private void top(Canvas canvas, int sx, int sy, int w, int h, float x, float y, int depthW, int depthH) {
        float dx = depthW * s() * 0.5f, dy = depthW * s() * 0.25f;
        quad(canvas, sx, sy, w, h,
                x - dx, y - dy,
                x, y,
                x + w * s(), y,
                x + w * s() - dx, y - dy);
    }

    private float s() {
        return Math.max(1f, Math.min(getWidth() / 18f, getHeight() / 34f));
    }

    /** Maps the source texture rect onto a destination quad via an affine matrix. */
    private void quad(Canvas canvas, int sx, int sy, int w, int h,
                      float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        if (mSkin == null || mSkin.isRecycled()) return;
        Matrix matrix = new Matrix();
        float[] src = {sx, sy, sx + w, sy, sx + w, sy + h, sx, sy + h};
        float[] dst = {x0, y0, x1, y1, x2, y2, x3, y3};
        try {
            // The preview quads are parallelograms, so the affine mapping always exists.
            if (!matrix.setPolyToPoly(src, 0, dst, 0, 4)) return;
            Path clip = new Path();
            clip.moveTo(x0, y0);
            clip.lineTo(x1, y1);
            clip.lineTo(x2, y2);
            clip.lineTo(x3, y3);
            clip.close();
            int save = canvas.save();
            canvas.clipPath(clip);
            canvas.concat(matrix);
            canvas.drawBitmap(mSkin, 0, 0, mPaint);
            canvas.restoreToCount(save);
        } catch (RuntimeException ignored) {
            // A malformed quad must never crash the launcher.
        }
    }
}
