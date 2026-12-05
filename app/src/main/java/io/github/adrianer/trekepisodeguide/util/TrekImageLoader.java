/*******************************************************************************
 * Copyright 2026 The Trek Episode Guide contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 ******************************************************************************/
package io.github.adrianer.trekepisodeguide.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;

/**
 * Dependency-free image loader with a memory cache and an on-disk cache inside
 * the application's private cache directory. It replaces AppGlu.storageApi().
 */
public final class TrekImageLoader {

    private static final String TAG = "TrekImageLoader";

    private static final long CACHE_TIME_TO_LIVE_MILLISECONDS = 30L * 24L * 60L * 60L * 1000L;
    private static final int CONNECT_TIMEOUT_MILLISECONDS = 15000;
    private static final int READ_TIMEOUT_MILLISECONDS = 20000;
    private static final int MAX_DOWNLOAD_BYTES = 20 * 1024 * 1024;

    public enum ScaleType {
        /** Scale the image so it fills the target, cropping the excess. */
        CENTER_CROP,
        /** Scale the image so it fits inside the target, preserving aspect ratio. */
        FIT_CENTER
    }

    public interface Callback {
        void onImageLoaded(Bitmap bitmap);

        void onImageFailed();
    }

    private static volatile TrekImageLoader instance;

    private final LruCache<String, Bitmap> memoryCache;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final File diskCacheDirectory;

    private TrekImageLoader(Context context) {
        Context applicationContext = context.getApplicationContext();

        int maxMemoryKb = (int) (Runtime.getRuntime().maxMemory() / 1024L);
        int cacheSizeKb = Math.max(4 * 1024, maxMemoryKb / 8);

        this.memoryCache = new LruCache<String, Bitmap>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap bitmap) {
                return Math.max(1, bitmap.getByteCount() / 1024);
            }
        };
        this.executor = Executors.newFixedThreadPool(4);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.diskCacheDirectory = new File(applicationContext.getCacheDir(), "episode-images");
        if (!this.diskCacheDirectory.exists()) {
            this.diskCacheDirectory.mkdirs();
        }
    }

    public static TrekImageLoader get(Context context) {
        if (instance == null) {
            synchronized (TrekImageLoader.class) {
                if (instance == null) {
                    instance = new TrekImageLoader(context);
                }
            }
        }
        return instance;
    }

    /**
     * Loads an image on a background thread. The callback is always invoked on
     * the main thread.
     */
    public void load(final String url, final int requestedWidth, final int requestedHeight,
                     final ScaleType scaleType, final Callback callback) {
        if (StringUtils.isEmpty(url) || requestedWidth <= 0 || requestedHeight <= 0) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onImageFailed();
                }
            });
            return;
        }

        final String key = cacheKey(url, requestedWidth, requestedHeight, scaleType);
        final Bitmap cachedBitmap = this.memoryCache.get(key);
        if (cachedBitmap != null && !cachedBitmap.isRecycled()) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onImageLoaded(cachedBitmap);
                }
            });
            return;
        }

        this.executor.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bitmap = loadFromDiskCache(key, requestedWidth, requestedHeight, scaleType);
                if (bitmap == null) {
                    bitmap = downloadAndDecode(url, key, requestedWidth, requestedHeight, scaleType);
                }

                if (bitmap == null) {
                    this.postFailure(callback);
                    return;
                }

                memoryCache.put(key, bitmap);
                this.postSuccess(callback, bitmap);
            }

            private void postSuccess(final Callback callback, final Bitmap bitmap) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onImageLoaded(bitmap);
                    }
                });
            }

            private void postFailure(final Callback callback) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onImageFailed();
                    }
                });
            }
        });
    }

    private Bitmap loadFromDiskCache(String key, int requestedWidth, int requestedHeight, ScaleType scaleType) {
        File cacheFile = new File(this.diskCacheDirectory, key);
        if (!cacheFile.isFile() || !isCacheFileValid(cacheFile)) {
            return null;
        }

        byte[] data = readFile(cacheFile);
        if (data == null) {
            return null;
        }
        return decode(data, requestedWidth, requestedHeight, scaleType);
    }

    private boolean isCacheFileValid(File cacheFile) {
        long age = System.currentTimeMillis() - cacheFile.lastModified();
        return age >= 0 && age <= CACHE_TIME_TO_LIVE_MILLISECONDS;
    }

    private Bitmap downloadAndDecode(String url, String key, int requestedWidth,
                                     int requestedHeight, ScaleType scaleType) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MILLISECONDS);
            connection.setReadTimeout(READ_TIMEOUT_MILLISECONDS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "TrekEpisodeGuide/2.0 (Android)");

            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                Log.w(TAG, "Image download failed with HTTP " + responseCode + ": " + url);
                return null;
            }

            byte[] data = readStream(connection.getInputStream(), MAX_DOWNLOAD_BYTES);
            if (data == null || data.length == 0) {
                return null;
            }

            Bitmap bitmap = decode(data, requestedWidth, requestedHeight, scaleType);
            if (bitmap != null) {
                writeFile(new File(this.diskCacheDirectory, key), data);
            }
            return bitmap;
        } catch (Exception exception) {
            Log.w(TAG, "Could not download image: " + url, exception);
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static Bitmap decode(byte[] data, int requestedWidth, int requestedHeight, ScaleType scaleType) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        int sampleSize = 1;
        while (bounds.outWidth / (sampleSize * 2) >= requestedWidth
                && bounds.outHeight / (sampleSize * 2) >= requestedHeight) {
            sampleSize *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;

        Bitmap decoded = BitmapFactory.decodeByteArray(data, 0, data.length, options);
        if (decoded == null) {
            return null;
        }

        return scale(decoded, requestedWidth, requestedHeight, scaleType);
    }

    private static Bitmap scale(Bitmap source, int requestedWidth, int requestedHeight, ScaleType scaleType) {
        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();

        if (sourceWidth <= 0 || sourceHeight <= 0) {
            return null;
        }

        if (scaleType == ScaleType.FIT_CENTER) {
            float scaleFactor = Math.min((float) requestedWidth / sourceWidth,
                    (float) requestedHeight / sourceHeight);
            if (scaleFactor >= 1f) {
                return source;
            }

            int width = Math.max(1, Math.round(sourceWidth * scaleFactor));
            int height = Math.max(1, Math.round(sourceHeight * scaleFactor));
            Bitmap scaled = Bitmap.createScaledBitmap(source, width, height, true);
            if (scaled != source) {
                source.recycle();
            }
            return scaled;
        }

        float scaleFactor = Math.max((float) requestedWidth / sourceWidth,
                (float) requestedHeight / sourceHeight);
        int scaledWidth = Math.max(requestedWidth, Math.round(sourceWidth * scaleFactor));
        int scaledHeight = Math.max(requestedHeight, Math.round(sourceHeight * scaleFactor));

        Bitmap scaled = Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true);
        if (scaled != source) {
            source.recycle();
        }

        int left = Math.max(0, (scaledWidth - requestedWidth) / 2);
        int top = Math.max(0, (scaledHeight - requestedHeight) / 2);
        Bitmap cropped = Bitmap.createBitmap(scaled, left, top,
                Math.min(requestedWidth, scaledWidth), Math.min(requestedHeight, scaledHeight));
        if (cropped != scaled) {
            scaled.recycle();
        }
        return cropped;
    }

    private static String cacheKey(String url, int width, int height, ScaleType scaleType) {
        String value = url + "|" + width + "x" + height + "|" + scaleType.name();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(value.getBytes("UTF-8"));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                builder.append(String.format("%02x", b & 0xff));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException | IOException exception) {
            throw new IllegalStateException("SHA-1 is required for the image cache", exception);
        }
    }

    private static byte[] readFile(File file) {
        InputStream inputStream = null;
        try {
            inputStream = new FileInputStream(file);
            return readStream(inputStream, MAX_DOWNLOAD_BYTES);
        } catch (IOException exception) {
            Log.w(TAG, "Could not read cached image " + file, exception);
            return null;
        } finally {
            closeQuietly(inputStream);
        }
    }

    private static byte[] readStream(InputStream inputStream, int maximumBytes) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maximumBytes) {
                throw new IOException("Image exceeds maximum size");
            }
            outputStream.write(buffer, 0, read);
        }
        return outputStream.toByteArray();
    }

    private static void writeFile(File file, byte[] data) {
        File temporaryFile = new File(file.getParentFile(), file.getName() + ".tmp");
        FileOutputStream outputStream = null;
        try {
            outputStream = new FileOutputStream(temporaryFile);
            outputStream.write(data);
            outputStream.flush();
            outputStream.close();
            outputStream = null;

            if (!temporaryFile.renameTo(file)) {
                file.delete();
                if (!temporaryFile.renameTo(file)) {
                    Log.w(TAG, "Could not move cached image into place: " + file);
                }
            }
        } catch (IOException exception) {
            Log.w(TAG, "Could not write cached image " + file, exception);
        } finally {
            closeQuietly(outputStream);
            temporaryFile.delete();
        }
    }

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
                // Nothing useful to do.
            }
        }
    }

}
