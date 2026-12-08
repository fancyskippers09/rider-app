package com.fancyskippers.riderapp.util;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Persists user-uploaded ride screenshots in app-private storage so they survive
 * gallery deletions and load safely without OOMs.
 */
public final class ScreenshotStorage {

    private static final String DIR_NAME = "screenshots";
    private static final int MAX_STORED_DIM = 1600;

    private ScreenshotStorage() {
    }

    public static String saveFromUri(Context context, Uri sourceUri) {
        if (context == null || sourceUri == null) {
            return "";
        }
        Bitmap decoded = decodeSampledFromUri(context.getContentResolver(), sourceUri, MAX_STORED_DIM);
        if (decoded == null) {
            return "";
        }
        File dir = new File(context.getFilesDir(), DIR_NAME);
        if (!dir.exists() && !dir.mkdirs()) {
            decoded.recycle();
            return "";
        }
        String fileName = "ride_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
        File outFile = new File(dir, fileName);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            return outFile.getAbsolutePath();
        } catch (IOException e) {
            return "";
        } finally {
            decoded.recycle();
        }
    }

    public static Bitmap loadBitmap(String path, int maxDim) {
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        File file = new File(path);
        if (!file.exists()) {
            return null;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim);
        return BitmapFactory.decodeFile(path, opts);
    }

    public static void deleteIfOwned(Context context, String path) {
        if (context == null || path == null || path.trim().isEmpty()) {
            return;
        }
        File dir = new File(context.getFilesDir(), DIR_NAME);
        File target = new File(path);
        if (target.exists() && target.getAbsolutePath().startsWith(dir.getAbsolutePath())) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
        }
    }

    private static Bitmap decodeSampledFromUri(ContentResolver resolver, Uri uri, int maxDim) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) {
                return null;
            }
            BitmapFactory.decodeStream(is, null, bounds);
        } catch (IOException | SecurityException e) {
            return null;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim);
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) {
                return null;
            }
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    private static int calculateInSampleSize(int width, int height, int maxDim) {
        int sample = 1;
        int longest = Math.max(width, height);
        while (longest / sample > maxDim) {
            sample *= 2;
        }
        return Math.max(1, sample);
    }
}
