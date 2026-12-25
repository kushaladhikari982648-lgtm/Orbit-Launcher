package git.artdeell.mojo.views;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;

import java.io.IOException;

/** A video composited with the launcher views rather than behind an opaque window surface. */
public class LauncherBackgroundVideo extends TextureView implements TextureView.SurfaceTextureListener {
    private MediaPlayer player;
    private Surface surface;
    private Uri source;
    private Runnable errorListener;

    public LauncherBackgroundVideo(Context context, AttributeSet attrs) {
        super(context, attrs);
        setSurfaceTextureListener(this);
    }

    public void setErrorListener(Runnable listener) { errorListener = listener; }

    public void play(Uri uri) {
        if (uri.equals(source) && player != null) return;
        releasePlayer();
        source = uri;
        if (isAvailable()) prepare();
    }

    public void stop() {
        source = null;
        releasePlayer();
    }

    private void prepare() {
        if (source == null || !isAvailable() || player != null) return;
        try {
            surface = new Surface(getSurfaceTexture());
            MediaPlayer next = new MediaPlayer();
            player = next;
            next.setSurface(surface);
            next.setDataSource(getContext(), source);
            next.setLooping(true);
            next.setVolume(0f, 0f);
            next.setOnPreparedListener(p -> { if (p == player) p.start(); });
            next.setOnErrorListener((p, what, extra) -> {
                if (p == player) fail(new IOException("MediaPlayer error " + what + "/" + extra));
                return true;
            });
            next.prepareAsync();
        } catch (IOException | RuntimeException e) {
            fail(e);
        }
    }

    private void fail(Exception e) {
        Log.w("LauncherBackground", "Unable to play launcher background", e);
        stop();
        if (errorListener != null) errorListener.run();
    }

    private void releasePlayer() {
        if (player != null) { player.release(); player = null; }
        if (surface != null) { surface.release(); surface = null; }
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) { prepare(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) { }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) { releasePlayer(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture) { }
    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }
}
