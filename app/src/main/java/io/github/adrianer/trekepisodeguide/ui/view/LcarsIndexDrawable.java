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
package io.github.adrianer.trekepisodeguide.ui.view;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * Draws the yellow year column of the air-date index on top of the existing
 * LCARS scroll-index artwork. Years come from the actual catalogue, so the
 * index no longer stops at a hard-coded year.
 */
public class LcarsIndexDrawable extends Drawable {

    private static final int LCARS_YELLOW = 0xFFFFCB67;

    private static final float COLUMN_CLEAR_LEFT = 0.57f;
    private static final float TEXT_LEFT = 0.61f;
    private static final float TEXT_RIGHT = 0.94f;

    private final List<String> years;
    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public LcarsIndexDrawable(Context context, List<String> years) {
        this.years = years == null ? new ArrayList<String>() : new ArrayList<String>(years);

        this.blockPaint.setColor(LCARS_YELLOW);
        this.blockPaint.setStyle(Paint.Style.FILL);

        this.textPaint.setColor(LCARS_YELLOW);
        this.textPaint.setTextAlign(Paint.Align.CENTER);
        this.textPaint.setTypeface(Typeface.createFromAsset(context.getAssets(), "lcars.ttf"));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.isEmpty()) {
            return;
        }

        float width = bounds.width();
        float height = bounds.height();

        // Clear the old baked-in year column from the background artwork.
        this.blockPaint.setColor(0xFF000000);
        canvas.drawRect(bounds.left + width * COLUMN_CLEAR_LEFT, bounds.top,
                bounds.right, bounds.bottom, this.blockPaint);

        if (this.years.isEmpty()) {
            return;
        }

        float textLeft = bounds.left + width * TEXT_LEFT;
        float textRight = bounds.left + width * TEXT_RIGHT;
        float textWidthAvailable = textRight - textLeft;
        float rowHeight = height / this.years.size();

        for (int i = 0; i < this.years.size(); i++) {
            float top = bounds.top + i * rowHeight;
            float bottom = top + rowHeight;

            String year = this.years.get(i);
            float textSize = Math.max(6f, rowHeight * 0.72f);
            this.textPaint.setTextSize(textSize);
            float textWidth = this.textPaint.measureText(year);
            float maximumWidth = textWidthAvailable * 0.94f;
            if (textWidth > maximumWidth) {
                this.textPaint.setTextSize(textSize * maximumWidth / textWidth);
            }

            Paint.FontMetrics fontMetrics = this.textPaint.getFontMetrics();
            float textHeight = fontMetrics.descent - fontMetrics.ascent;
            float baseline = top + (rowHeight - textHeight) / 2f - fontMetrics.ascent;
            canvas.drawText(year, (textLeft + textRight) / 2f, baseline,
                    this.textPaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

}
