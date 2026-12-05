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
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

/**
 * Persistent per-episode cache for remotely loaded descriptions and image
 * URLs. It deliberately does not expire entries: once content has been
 * downloaded for a user, reopening the episode should not hit the network
 * again.
 */
public class EpisodeContentCache extends SQLiteOpenHelper {

    private static final String TAG = "EpisodeContentCache";

    private static final String DATABASE_NAME = "episode-content.db";
    private static final int DATABASE_VERSION = 3;

    private static final String TABLE_CONTENT = "episode_content";
    private static final String COLUMN_CODE = "code";
    private static final String COLUMN_DESCRIPTION = "description";
    private static final String COLUMN_IMAGE_URLS = "image_urls";

    public EpisodeContentCache(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_CONTENT + " ("
                + COLUMN_CODE + " TEXT PRIMARY KEY, "
                + COLUMN_DESCRIPTION + " TEXT, "
                + COLUMN_IMAGE_URLS + " TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            // Older versions lost paragraph breaks and could include Memory
            // Alpha maintenance banners such as "Real World". Drop only the
            // descriptions so they are fetched again with proper formatting;
            // image URLs stay cached.
            db.execSQL("UPDATE " + TABLE_CONTENT
                    + " SET " + COLUMN_DESCRIPTION + " = NULL");
        }
    }

    /**
     * @return null when the description has never been cached; an empty string
     *         means the service was consulted and had no description.
     */
    public String getDescription(String code) {
        Cursor cursor = null;
        try {
            cursor = getReadableDatabase().query(TABLE_CONTENT,
                    new String[]{COLUMN_DESCRIPTION}, COLUMN_CODE + " = ?",
                    new String[]{code}, null, null, null);
            if (!cursor.moveToFirst()) {
                return null;
            }
            return cursor.isNull(0) ? null : cursor.getString(0);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    /**
     * @return null when image URLs have never been cached; an empty list means
     *         the service was consulted and had no image.
     */
    public List<String> getImageUrls(String code) {
        Cursor cursor = null;
        try {
            cursor = getReadableDatabase().query(TABLE_CONTENT,
                    new String[]{COLUMN_IMAGE_URLS}, COLUMN_CODE + " = ?",
                    new String[]{code}, null, null, null);
            if (!cursor.moveToFirst() || cursor.isNull(0)) {
                return null;
            }
            return decodeImageUrls(cursor.getString(0));
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    public void saveDescription(String code, String description) {
        ensureRow(code);
        ContentValues values = new ContentValues();
        values.put(COLUMN_DESCRIPTION, description);
        getWritableDatabase().update(TABLE_CONTENT, values, COLUMN_CODE + " = ?",
                new String[]{code});
    }

    public void saveImageUrls(String code, List<String> imageUrls) {
        ensureRow(code);
        ContentValues values = new ContentValues();
        values.put(COLUMN_IMAGE_URLS, encodeImageUrls(imageUrls));
        getWritableDatabase().update(TABLE_CONTENT, values, COLUMN_CODE + " = ?",
                new String[]{code});
    }

    private void ensureRow(String code) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_CODE, code);
        getWritableDatabase().insertWithOnConflict(TABLE_CONTENT, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    private static String encodeImageUrls(List<String> imageUrls) {
        JSONArray array = new JSONArray();
        if (imageUrls != null) {
            for (String imageUrl : imageUrls) {
                array.put(imageUrl);
            }
        }
        return array.toString();
    }

    private static List<String> decodeImageUrls(String json) {
        List<String> imageUrls = new ArrayList<String>();
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                String imageUrl = array.optString(i, null);
                if (imageUrl != null && imageUrl.length() > 0) {
                    imageUrls.add(imageUrl);
                }
            }
        } catch (JSONException exception) {
            Log.w(TAG, "Could not decode cached image URLs", exception);
        }
        return imageUrls;
    }

}
