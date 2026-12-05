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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import android.content.Context;
import android.text.Html;
import android.util.Log;

import io.github.adrianer.trekepisodeguide.util.HttpTextClient;
import io.github.adrianer.trekepisodeguide.util.StringUtils;

/**
 * TVMaze is used for episode images and as a short description fallback. Show
 * episode lists are stored in the app's private files directory, so a series
 * only needs to be downloaded once.
 */
public class TvmazeClient {

    private static final String TAG = "TvmazeClient";
    private static final String API_URL = "https://api.tvmaze.com/shows/";

    private static final Map<String, Integer> SHOW_IDS = new HashMap<String, Integer>();

    static {
        SHOW_IDS.put("TOS", 490);
        SHOW_IDS.put("TAS", 3513);
        SHOW_IDS.put("TNG", 491);
        SHOW_IDS.put("DS9", 493);
        SHOW_IDS.put("VOY", 492);
        SHOW_IDS.put("ENT", 714);
        SHOW_IDS.put("DIS", 7480);
        SHOW_IDS.put("PIC", 42193);
        SHOW_IDS.put("LD", 39323);
        SHOW_IDS.put("PRO", 49333);
        SHOW_IDS.put("SNW", 48090);
        SHOW_IDS.put("SA", 60302);
    }

    public static class EpisodeData {
        private final List<String> imageUrls;
        private final String summary;

        EpisodeData(List<String> imageUrls, String summary) {
            this.imageUrls = imageUrls;
            this.summary = summary;
        }

        public List<String> getImageUrls() {
            return imageUrls;
        }

        public String getSummary() {
            return summary;
        }
    }

    private final File cacheDirectory;
    private final Map<Integer, JSONArray> memoryCache = new HashMap<Integer, JSONArray>();

    public TvmazeClient(Context context) {
        this.cacheDirectory = new File(context.getFilesDir(), "tvmaze-shows");
        if (!this.cacheDirectory.exists()) {
            this.cacheDirectory.mkdirs();
        }
    }

    public EpisodeData fetchEpisodeData(Episode episode) {
        Integer showId = SHOW_IDS.get(episode.getSeries());
        if (showId == null) {
            return null;
        }

        JSONArray showEpisodes = loadShowEpisodes(showId);
        if (showEpisodes == null) {
            return null;
        }

        JSONObject tvmazeEpisode = findEpisode(showEpisodes, episode);
        if (tvmazeEpisode == null) {
            return new EpisodeData(new ArrayList<String>(), "");
        }

        List<String> imageUrls = new ArrayList<String>();
        JSONObject image = tvmazeEpisode.optJSONObject("image");
        if (image != null) {
            String imageUrl = image.optString("original", null);
            if (StringUtils.isEmpty(imageUrl)) {
                imageUrl = image.optString("medium", null);
            }
            if (StringUtils.isNotEmpty(imageUrl)) {
                imageUrls.add(imageUrl);
            }
        }

        return new EpisodeData(imageUrls, stripHtml(tvmazeEpisode.optString("summary", "")));
    }

    private JSONObject findEpisode(JSONArray showEpisodes, Episode episode) {
        String normalizedTitle = normalizeTitle(episode.getTitleDisplay());

        for (int i = 0; i < showEpisodes.length(); i++) {
            JSONObject candidate = showEpisodes.optJSONObject(i);
            if (candidate == null) {
                continue;
            }
            if (normalizedTitle.equals(normalizeTitle(candidate.optString("name", "")))) {
                return candidate;
            }
        }

        int season = parseInt(episode.getSeason(), -1);
        int number = parseInt(episode.getEpisode(), -1);
        for (int i = 0; i < showEpisodes.length(); i++) {
            JSONObject candidate = showEpisodes.optJSONObject(i);
            if (candidate == null) {
                continue;
            }
            if (candidate.optInt("season", -1) == season
                    && candidate.optInt("number", -1) == number) {
                return candidate;
            }
        }
        return null;
    }

    private synchronized JSONArray loadShowEpisodes(int showId) {
        JSONArray cached = this.memoryCache.get(showId);
        if (cached != null) {
            return cached;
        }

        File cacheFile = new File(this.cacheDirectory, "show-" + showId + ".json");
        if (cacheFile.isFile()) {
            String cachedJson = readFile(cacheFile);
            if (cachedJson != null) {
                try {
                    JSONArray array = new JSONArray(cachedJson);
                    this.memoryCache.put(showId, array);
                    return array;
                } catch (Exception exception) {
                    Log.w(TAG, "Could not parse cached TVMaze data for show " + showId,
                            exception);
                }
            }
        }

        try {
            String json = HttpTextClient.get(API_URL + showId + "/episodes");
            JSONArray array = new JSONArray(json);
            writeFile(cacheFile, json);
            this.memoryCache.put(showId, array);
            return array;
        } catch (Exception exception) {
            Log.w(TAG, "Could not load TVMaze episodes for show " + showId, exception);
            return null;
        }
    }

    private static String normalizeTitle(String title) {
        if (title == null) {
            return "";
        }
        return title.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "");
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception exception) {
            return fallback;
        }
    }

    private static String stripHtml(String value) {
        if (StringUtils.isEmpty(value)) {
            return "";
        }
        String text = value.replaceAll("<[^>]+>", " ");
        text = Html.fromHtml(text).toString();
        return text.replaceAll("\\s+", " ").trim();
    }

    private static String readFile(File file) {
        InputStream inputStream = null;
        try {
            inputStream = new FileInputStream(file);
            java.io.ByteArrayOutputStream outputStream = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, read);
            }
            return outputStream.toString("UTF-8");
        } catch (IOException exception) {
            Log.w(TAG, "Could not read cache file " + file, exception);
            return null;
        } finally {
            if (inputStream != null) {
                try {
                    inputStream.close();
                } catch (IOException ignored) {
                    // Nothing useful to do.
                }
            }
        }
    }

    private static void writeFile(File file, String content) {
        File temporaryFile = new File(file.getParentFile(), file.getName() + ".tmp");
        FileOutputStream outputStream = null;
        try {
            outputStream = new FileOutputStream(temporaryFile);
            outputStream.write(content.getBytes("UTF-8"));
            outputStream.flush();
            outputStream.close();
            outputStream = null;
            if (!temporaryFile.renameTo(file)) {
                file.delete();
                temporaryFile.renameTo(file);
            }
        } catch (IOException exception) {
            Log.w(TAG, "Could not write TVMaze cache file " + file, exception);
        } finally {
            if (outputStream != null) {
                try {
                    outputStream.close();
                } catch (IOException ignored) {
                    // Nothing useful to do.
                }
            }
            temporaryFile.delete();
        }
    }

}
