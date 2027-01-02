package git.artdeell.mojo.authenticator.accounts;


import android.graphics.BitmapFactory;
import android.util.Log;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.JSONUtils;

import java.io.*;
import java.net.URL;

import android.graphics.Bitmap;

import androidx.annotation.Keep;

import com.google.gson.JsonParseException;

import org.apache.commons.io.IOUtils;

@Keep
public class Account {
    protected transient File mSaveLocation;
    public String accessToken = "0"; // access token
    public String profileId = "00000000-0000-0000-0000-000000000000"; // profile UUID, for obtaining skin
    public String username = "Steve";
    public AuthType authType = AuthType.LOCAL;
    public boolean isMicrosoft = false;
    public boolean skinCustom = false; // an offline skin file exists for this account
    public boolean skinSlim = false; // slim (Alex) arm model of the offline skin
    public String refreshToken = "0";
    public String xuid;
    public long expiresAt;
    private transient Bitmap mFaceCache;

    protected Account() {}

    public void updateSkinFace() {
        String skinFaceUrlTemplate = authType.skinUrl;
        if(skinFaceUrlTemplate == null) return;
        String skinFaceUrl = String.format(skinFaceUrlTemplate, username);
        try {
            Log.i("SkinLoader", "Updating skin face...");
            File skinFile = getSkinFaceFile();
            // Streaming it directly breaks on some devices
            byte[] skinBytes = IOUtils.toByteArray(new URL(skinFaceUrl));
            Bitmap skinBitmap = BitmapFactory.decodeByteArray(skinBytes, 0, skinBytes.length);
            if(skinBitmap == null) return;
            Bitmap skinFace = new SkinHeadRenderer().render(100, skinBitmap);
            skinBitmap.recycle();
            if(skinFace == null) return;
            try(FileOutputStream fileOutputStream = new FileOutputStream(skinFile)) {
                skinFace.compress(Bitmap.CompressFormat.WEBP, 90, fileOutputStream);
            }
            Log.i("SkinLoader", "Update skin face success");
        } catch (IOException e) {
            // Skin refresh limit, no internet connection, etc...
            // Simply ignore updating skin face
            Log.w("SkinLoader", "Could not update skin face", e);
        }
    }

    public boolean isLocal(){
        return accessToken.equals("0");
    }

    public Account toLocal() {
        Account localAccount = new Account();
        localAccount.username = this.username;
        localAccount.authType = AuthType.LOCAL;
        return localAccount;
    }

    public void save() throws IOException {
        if(mSaveLocation == null) throw new RuntimeException("Not supposed to save ephemeral account");
        FileUtils.ensureParentDirectory(mSaveLocation);
        JSONUtils.writeToFile(mSaveLocation, this);
    }

    public Account reload() {
        try {
            Account account = JSONUtils.readFromFile(mSaveLocation, Account.class);
            if(account == null) return null;
            account.mSaveLocation = mSaveLocation;
            return account;
        }catch (IOException | JsonParseException e) {
            return null;
        }
     }

    public Bitmap getSkinFace(){
        if(isLocal()) {
            if (!skinCustom) return null;
            File skinFaceFile = getSkinFaceFile();
            if(!skinFaceFile.exists()) return null;
            if(mFaceCache == null) {
                mFaceCache = BitmapFactory.decodeFile(skinFaceFile.getAbsolutePath());
            }
            return mFaceCache;
        }
        File skinFaceFile = getSkinFaceFile();
        if(!skinFaceFile.exists()) return null;
        if(mFaceCache == null) {
            mFaceCache = BitmapFactory.decodeFile(skinFaceFile.getAbsolutePath());
        }
        return mFaceCache;
    }

    private File getSkinFaceFile() {
        if (authType == AuthType.LOCAL) return new File(Tools.DIR_CACHE, "skin-face-local-" + username + ".webp");
        return new File(Tools.DIR_CACHE,  "skin-face-" + profileId +"-"+authType.name() + ".webp");
    }

    /** Offline skin file: stored next to the account JSON, served by the local Yggdrasil server. */
    public File skinFile() {
        if (mSaveLocation == null) return null;
        return new File(mSaveLocation.getParentFile(), mSaveLocation.getName() + ".skin.png");
    }

    public boolean hasOfflineSkin() {
        File file = skinFile();
        return skinCustom && file != null && file.isFile();
    }

    /** Vanilla's offline UUID derivation; worlds and LAN games keep the same player identity. */
    public String offlineUuid() {
        return git.artdeell.mojo.skin.OfflineYggdrasilServer.offlineUuid(username);
    }

    /**
     * Store the offline skin with the account and refresh the cached face.
     * The bytes must already be validated by SkinService.validate.
     */
    public void saveOfflineSkin(byte[] png, boolean slim) throws IOException {
        File file = skinFile();
        if (file == null) throw new IOException("This account is not saved on the device yet.");
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create the account folder.");
        File temp = File.createTempFile("orbit-skin-", ".tmp", parent);
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(png);
                out.getFD().sync();
            }
            try { android.system.Os.rename(temp.getAbsolutePath(), file.getAbsolutePath()); }
            catch (android.system.ErrnoException e) { throw new IOException("Cannot save the offline skin.", e); }
        } finally { if (temp.exists()) temp.delete(); }
        skinCustom = true;
        skinSlim = slim;
        mFaceCache = null;
        refreshOfflineSkinFace(png);
        save();
    }

    public void clearOfflineSkin() throws IOException {
        File file = skinFile();
        if (file != null && file.exists() && !file.delete()) throw new IOException("Cannot remove the offline skin.");
        skinCustom = false;
        skinSlim = false;
        mFaceCache = null;
        File face = getSkinFaceFile();
        if (face.exists()) face.delete();
        save();
    }

    private void refreshOfflineSkinFace(byte[] png) {
        try {
            Bitmap skinBitmap = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (skinBitmap == null) return;
            Bitmap face = new SkinHeadRenderer().render(100, skinBitmap);
            skinBitmap.recycle();
            if (face == null) return;
            try (FileOutputStream fileOutputStream = new FileOutputStream(getSkinFaceFile())) {
                face.compress(Bitmap.CompressFormat.WEBP, 90, fileOutputStream);
            }
        } catch (Exception e) {
            Log.w("SkinLoader", "Could not refresh the offline skin face", e);
        }
    }
}
