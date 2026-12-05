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
package io.github.adrianer.trekepisodeguide.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import io.github.adrianer.trekepisodeguide.util.StringUtils;

/**
 * Loads episode descriptions and image URLs on demand and persists them in the
 * local episode cache. Concurrent requests for the same episode share one
 * network/cache lookup.
 */
public class EpisodeContentRepository {

    private static final String TAG = "EpisodeContentRepository";

    public interface DescriptionCallback {
        void onDescription(String description);

        void onError();
    }

    public interface ImageUrlsCallback {
        void onImageUrls(List<String> imageUrls);

        void onError();
    }

    private final EpisodeContentCache cache;
    private final MemoryAlphaClient memoryAlphaClient;
    private final TvmazeClient tvmazeClient;
    private final ExecutorService executor;
    private final Handler mainHandler;

    private final Map<String, List<DescriptionCallback>> descriptionRequests =
            new HashMap<String, List<DescriptionCallback>>();
    private final Map<String, List<ImageUrlsCallback>> imageRequests =
            new HashMap<String, List<ImageUrlsCallback>>();

    public EpisodeContentRepository(Context context) {
        this.cache = new EpisodeContentCache(context.getApplicationContext());
        this.memoryAlphaClient = new MemoryAlphaClient();
        this.tvmazeClient = new TvmazeClient(context.getApplicationContext());
        this.executor = Executors.newFixedThreadPool(4);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public void loadDescription(final Episode episode, DescriptionCallback callback) {
        String cachedDescription = this.cache.getDescription(episode.getCode());
        if (cachedDescription != null) {
            postDescription(callback, cachedDescription);
            return;
        }

        boolean startRequest;
        synchronized (this.descriptionRequests) {
            List<DescriptionCallback> callbacks = this.descriptionRequests.get(episode.getCode());
            startRequest = callbacks == null;
            if (startRequest) {
                callbacks = new ArrayList<DescriptionCallback>();
                this.descriptionRequests.put(episode.getCode(), callbacks);
            }
            callbacks.add(callback);
        }

        if (startRequest) {
            this.executor.execute(new Runnable() {
                @Override
                public void run() {
                    fetchDescription(episode);
                }
            });
        }
    }

    public void loadImageUrls(final Episode episode, ImageUrlsCallback callback) {
        List<String> cachedImageUrls = this.cache.getImageUrls(episode.getCode());
        if (cachedImageUrls != null) {
            postImageUrls(callback, cachedImageUrls);
            return;
        }

        boolean startRequest;
        synchronized (this.imageRequests) {
            List<ImageUrlsCallback> callbacks = this.imageRequests.get(episode.getCode());
            startRequest = callbacks == null;
            if (startRequest) {
                callbacks = new ArrayList<ImageUrlsCallback>();
                this.imageRequests.put(episode.getCode(), callbacks);
            }
            callbacks.add(callback);
        }

        if (startRequest) {
            this.executor.execute(new Runnable() {
                @Override
                public void run() {
                    fetchImageUrls(episode);
                }
            });
        }
    }

    private void fetchDescription(Episode episode) {
        String description = null;
        try {
            description = this.memoryAlphaClient.fetchDescription(episode);
        } catch (Exception exception) {
            Log.w(TAG, "Memory Alpha description lookup failed for " + episode.getCode(),
                    exception);
        }

        if (StringUtils.isEmpty(description)) {
            TvmazeClient.EpisodeData tvmazeData = this.tvmazeClient.fetchEpisodeData(episode);
            if (tvmazeData != null && StringUtils.isNotEmpty(tvmazeData.getSummary())) {
                description = tvmazeData.getSummary();
            }
        }

        if (description != null) {
            this.cache.saveDescription(episode.getCode(), description);
            completeDescription(episode.getCode(), description);
        } else {
            failDescription(episode.getCode());
        }
    }

    private void fetchImageUrls(Episode episode) {
        TvmazeClient.EpisodeData tvmazeData = this.tvmazeClient.fetchEpisodeData(episode);
        if (tvmazeData == null) {
            failImageUrls(episode.getCode());
            return;
        }

        List<String> imageUrls = tvmazeData.getImageUrls();
        this.cache.saveImageUrls(episode.getCode(), imageUrls);
        completeImageUrls(episode.getCode(), imageUrls);
    }

    private void completeDescription(String code, final String description) {
        List<DescriptionCallback> callbacks;
        synchronized (this.descriptionRequests) {
            callbacks = this.descriptionRequests.remove(code);
        }
        if (callbacks == null) {
            return;
        }
        for (final DescriptionCallback callback : callbacks) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onDescription(description);
                }
            });
        }
    }

    private void failDescription(String code) {
        List<DescriptionCallback> callbacks;
        synchronized (this.descriptionRequests) {
            callbacks = this.descriptionRequests.remove(code);
        }
        if (callbacks == null) {
            return;
        }
        for (final DescriptionCallback callback : callbacks) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onError();
                }
            });
        }
    }

    private void completeImageUrls(String code, final List<String> imageUrls) {
        List<ImageUrlsCallback> callbacks;
        synchronized (this.imageRequests) {
            callbacks = this.imageRequests.remove(code);
        }
        if (callbacks == null) {
            return;
        }
        for (final ImageUrlsCallback callback : callbacks) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onImageUrls(imageUrls);
                }
            });
        }
    }

    private void failImageUrls(String code) {
        List<ImageUrlsCallback> callbacks;
        synchronized (this.imageRequests) {
            callbacks = this.imageRequests.remove(code);
        }
        if (callbacks == null) {
            return;
        }
        for (final ImageUrlsCallback callback : callbacks) {
            this.mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onError();
                }
            });
        }
    }

    private void postDescription(final DescriptionCallback callback, final String description) {
        this.mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callback.onDescription(description);
            }
        });
    }

    private void postImageUrls(final ImageUrlsCallback callback, final List<String> imageUrls) {
        this.mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callback.onImageUrls(imageUrls);
            }
        });
    }

}
