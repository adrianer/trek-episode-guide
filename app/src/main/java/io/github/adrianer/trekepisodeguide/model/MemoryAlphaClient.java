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

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

import android.util.Log;

import io.github.adrianer.trekepisodeguide.util.HttpTextClient;
import io.github.adrianer.trekepisodeguide.util.StringUtils;
import io.github.adrianer.trekepisodeguide.util.WikitextCleaner;

/**
 * Loads the full episode synopsis from Memory Alpha's MediaWiki API.
 */
public class MemoryAlphaClient {

    private static final String TAG = "MemoryAlphaClient";
    private static final String API_URL = "https://memory-alpha.fandom.com/api.php";

    public String fetchDescription(Episode episode) {
        try {
            String title = episode.getTitleDisplay();
            if (StringUtils.isEmpty(title)) {
                return null;
            }

            String content = fetchPageContent(title + " (episode)");
            if (content == null) {
                content = fetchPageContent(title);
            }

            if (content == null || !content.toLowerCase(Locale.US).contains("sidebar episode")) {
                String searchedTitle = searchEpisodePage(title, episode.getSeries());
                if (searchedTitle != null) {
                    content = fetchPageContent(searchedTitle);
                }
            }

            if (content == null || !content.toLowerCase(Locale.US).contains("sidebar episode")) {
                return null;
            }

            return WikitextCleaner.extractDescription(content);
        } catch (Exception exception) {
            Log.w(TAG, "Could not load Memory Alpha description for " + episode.getCode(),
                    exception);
            return null;
        }
    }

    private String fetchPageContent(String title) throws Exception {
        String url = API_URL + "?action=query&prop=revisions&rvprop=content&rvslots=main"
                + "&redirects=1&format=json&formatversion=2&titles="
                + URLEncoder.encode(title, "UTF-8");
        JSONObject response = new JSONObject(HttpTextClient.get(url));
        JSONArray pages = response.getJSONObject("query").optJSONArray("pages");
        if (pages == null || pages.length() == 0) {
            return null;
        }

        JSONObject page = pages.getJSONObject(0);
        if (page.optBoolean("missing", false)) {
            return null;
        }
        JSONArray revisions = page.optJSONArray("revisions");
        if (revisions == null || revisions.length() == 0) {
            return null;
        }
        JSONObject slots = revisions.getJSONObject(0).optJSONObject("slots");
        if (slots == null) {
            return null;
        }
        JSONObject main = slots.optJSONObject("main");
        if (main == null) {
            return null;
        }
        return main.optString("content", null);
    }

    private String searchEpisodePage(String title, String seriesCode) throws Exception {
        String url = API_URL + "?action=query&list=search&srlimit=10"
                + "&format=json&formatversion=2&srsearch="
                + URLEncoder.encode(title, "UTF-8");
        JSONObject response = new JSONObject(HttpTextClient.get(url));
        JSONArray results = response.getJSONObject("query").optJSONArray("search");
        if (results == null) {
            return null;
        }

        List<String> episodeTitles = new ArrayList<String>();
        for (int i = 0; i < results.length(); i++) {
            String resultTitle = results.getJSONObject(i).optString("title", "");
            if (resultTitle.contains("(episode)")) {
                episodeTitles.add(resultTitle);
            }
        }

        if (!StringUtils.isEmpty(seriesCode)) {
            String preferredSuffix = "(" + seriesCode + ")";
            for (String resultTitle : episodeTitles) {
                if (resultTitle.contains(preferredSuffix)) {
                    return resultTitle;
                }
            }
        }
        return episodeTitles.isEmpty() ? null : episodeTitles.get(0);
    }

}
