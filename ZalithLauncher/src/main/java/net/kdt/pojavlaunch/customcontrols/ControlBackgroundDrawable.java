package net.kdt.pojavlaunch.customcontrols;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.zalithlauncher.feature.log.Logging;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Background drawable for a custom control: a player-chosen image, clipped to the control's corner radius,
 * with the control's background colour painted over it (so the existing colour and alpha sliders keep working
 * as a tint) and its stroke drawn along the same outline.
 * <p>
 * Cost per control: one decoded bitmap shared through {@link #loadBitmap(String)}'s small LRU, and one canvas
 * draw per frame. The shader's matrix is only rebuilt when the bounds change, so moving or resizing a control
 * does not allocate in the draw path.
 */
public class ControlBackgroundDrawable extends Drawable {
    /** Decoded bitmaps kept in memory; a control layout rarely has more than a handful of images. */
    private static final int BITMAP_CACHE_SIZE = 12;
    private static final Map<String, Bitmap> BITMAP_CACHE =
            Collections.synchronizedMap(new LinkedHashMap<String, Bitmap>(BITMAP_CACHE_SIZE, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
                    return size() > BITMAP_CACHE_SIZE;
                }
            });

    private final Paint mImagePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint mTintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF mBounds = new RectF();
    private final RectF mStrokeBounds = new RectF();
    private final Matrix mShaderMatrix = new Matrix();

    private Bitmap mBitmap;
    private BitmapShader mShader;
    private float mCornerRadius;
    private int mTintColor;
    private int mStrokeColor;
    private float mStrokeWidth;

    public ControlBackgroundDrawable() {
        mImagePaint.setStyle(Paint.Style.FILL);
        mTintPaint.setStyle(Paint.Style.FILL);
        mStrokePaint.setStyle(Paint.Style.STROKE);
    }

    /**
     * Decode (and remember) the image at {@code path}. Returns null when the file is gone or not a bitmap, so
     * a layout that was copied without its images still renders with its plain colour.
     */
    public static Bitmap loadBitmap(String path) {
        if (path == null || path.isEmpty()) return null;
        Bitmap cached = BITMAP_CACHE.get(path);
        if (cached != null && !cached.isRecycled()) return cached;

        File file = new File(path);
        if (!file.isFile()) return null;
        Bitmap decoded = null;
        try {
            decoded = BitmapFactory.decodeFile(path);
        } catch (Throwable t) {
            Logging.e("ControlBackground", "Cannot decode " + path + ": " + t);
        }
        if (decoded != null) BITMAP_CACHE.put(path, decoded);
        return decoded;
    }

    /** Forget a cached image, e.g. after the file was replaced. */
    public static void evict(String path) {
        if (path != null) BITMAP_CACHE.remove(path);
    }

    public void setImageBitmap(@Nullable Bitmap bitmap) {
        if (mBitmap == bitmap) return;
        mBitmap = bitmap;
        mShader = null;
        invalidateSelf();
    }

    public void setTint(int color) {
        if (mTintColor == color) return;
        mTintColor = color;
        mTintPaint.setColor(color);
        invalidateSelf();
    }

    public void setStroke(int color, float widthPx) {
        if (mStrokeColor == color && mStrokeWidth == widthPx) return;
        mStrokeColor = color;
        mStrokeWidth = widthPx;
        mStrokePaint.setColor(color);
        mStrokePaint.setStrokeWidth(widthPx);
        invalidateSelf();
    }

    public void setCornerRadius(float radiusPx) {
        if (mCornerRadius == radiusPx) return;
        mCornerRadius = radiusPx;
        invalidateSelf();
    }

    public boolean hasImage() {
        return mBitmap != null && !mBitmap.isRecycled();
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        super.onBoundsChange(bounds);
        mBounds.set(bounds);
        mShader = null;
    }

    private boolean prepareShader() {
        if (!hasImage()) return false;
        if (mShader == null) {
            mShader = new BitmapShader(mBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        // Fill the control, keeping the image's aspect ratio (center crop) instead of stretching it.
        float width = Math.max(1f, getBounds().width());
        float height = Math.max(1f, getBounds().height());
        float scale = Math.max(width / mBitmap.getWidth(), height / mBitmap.getHeight());
        mShaderMatrix.setScale(scale, scale);
        mShaderMatrix.postTranslate((width - mBitmap.getWidth() * scale) / 2f,
                (height - mBitmap.getHeight() * scale) / 2f);
        mShader.setLocalMatrix(mShaderMatrix);
        mImagePaint.setShader(mShader);
        return true;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (getBounds().isEmpty()) return;
        float radius = Math.max(0f, mCornerRadius);

        if (prepareShader()) {
            canvas.drawRoundRect(mBounds, radius, radius, mImagePaint);
        }
        // The colour doubles as a tint over the image and as the whole background without one.
        if ((mTintColor >>> 24) != 0) {
            canvas.drawRoundRect(mBounds, radius, radius, mTintPaint);
        }
        if (mStrokeWidth > 0f && (mStrokeColor >>> 24) != 0) {
            float inset = mStrokeWidth / 2f;
            mStrokeBounds.set(mBounds);
            mStrokeBounds.inset(inset, inset);
            canvas.drawRoundRect(mStrokeBounds, radius, radius, mStrokePaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        mImagePaint.setAlpha(alpha);
        mTintPaint.setAlpha(alpha);
        mStrokePaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mImagePaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
