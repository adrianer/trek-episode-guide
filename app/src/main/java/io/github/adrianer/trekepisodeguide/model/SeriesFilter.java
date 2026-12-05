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

import java.util.HashSet;
import java.util.Set;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.adrianer.trekepisodeguide.R;

/**
 * Stores which series are visible in the episode list. All series are enabled
 * by default, matching the behaviour of the original app.
 */
public final class SeriesFilter {

    public static final String[] SERIES_CODES = {
            "TOS", "TAS", "TNG", "DS9", "VOY", "ENT",
            "DIS", "PIC", "LD", "PRO", "SNW", "SA"
    };

    public static final int[] SERIES_LABEL_RESOURCES = {
            R.string.series_tos,
            R.string.series_tas,
            R.string.series_tng,
            R.string.series_ds9,
            R.string.series_voy,
            R.string.series_ent,
            R.string.series_dis,
            R.string.series_pic,
            R.string.series_ld,
            R.string.series_pro,
            R.string.series_snw,
            R.string.series_sa
    };

    private static final String PREFERENCES_NAME = "trek_series_filter";
    private static final String KEY_PREFIX = "series_enabled_";

    private SeriesFilter() {
    }

    public static Set<String> getEnabledSeries(Context context) {
        SharedPreferences preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);

        Set<String> enabledSeries = new HashSet<String>();
        for (String seriesCode : SERIES_CODES) {
            if (preferences.getBoolean(KEY_PREFIX + seriesCode, true)) {
                enabledSeries.add(seriesCode);
            }
        }
        return enabledSeries;
    }

    public static void setEnabled(Context context, String seriesCode, boolean enabled) {
        SharedPreferences preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        preferences.edit().putBoolean(KEY_PREFIX + seriesCode, enabled).apply();
    }

}
