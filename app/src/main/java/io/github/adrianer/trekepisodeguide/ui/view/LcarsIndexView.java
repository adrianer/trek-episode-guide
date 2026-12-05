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
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Full-height LCARS section index. It draws a label column over the existing
 * bar/ticks artwork and supports tapping and dragging to jump through the list.
 */
public class LcarsIndexView extends View {

    public interface OnLabelSelectedListener {
        void onLabelSelected(int index);
    }

    private final List<String> labels = new ArrayList<String>();
    private LcarsIndexDrawable labelsDrawable;
    private OnLabelSelectedListener listener;
    private int lastSelectedIndex = -1;
    private float scrollFraction;
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrowPath = new Path();

    public LcarsIndexView(Context context) {
        this(context, null);
    }

    public LcarsIndexView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LcarsIndexView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClickable(true);
        this.arrowPaint.setColor(0xFFF7971D);
        this.arrowPaint.setStyle(Paint.Style.FILL);
    }

    public void setLabels(List<String> labels) {
        this.labels.clear();
        if (labels != null) {
            this.labels.addAll(labels);
        }
        this.labelsDrawable = new LcarsIndexDrawable(getContext(), this.labels);
        this.lastSelectedIndex = -1;
        invalidate();
    }

    public void setOnLabelSelectedListener(OnLabelSelectedListener listener) {
        this.listener = listener;
    }

    public void setScrollFraction(float fraction) {
        this.scrollFraction = Math.max(0f, Math.min(1f, fraction));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (this.labelsDrawable != null) {
            this.labelsDrawable.setBounds(0, 0, getWidth(), getHeight());
            this.labelsDrawable.draw(canvas);
        }

        if (this.labels.isEmpty()) {
            return;
        }

        float arrowWidth = Math.max(8f, getWidth() * 0.22f);
        float arrowHeight = Math.max(10f, getHeight() * 0.026f);
        float left = getWidth() * 0.02f;
        float travel = Math.max(0f, getHeight() - arrowHeight);
        float top = this.scrollFraction * travel;

        this.arrowPath.reset();
        this.arrowPath.moveTo(left, top);
        this.arrowPath.lineTo(left, top + arrowHeight);
        this.arrowPath.lineTo(left + arrowWidth, top + arrowHeight / 2f);
        this.arrowPath.close();
        canvas.drawPath(this.arrowPath, this.arrowPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (this.labels.isEmpty()) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                int index = (int) (event.getY() * this.labels.size() / getHeight());
                index = Math.max(0, Math.min(this.labels.size() - 1, index));
                if (index != this.lastSelectedIndex) {
                    this.lastSelectedIndex = index;
                    if (this.listener != null) {
                        this.listener.onLabelSelected(index);
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                this.lastSelectedIndex = -1;
                return true;

            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

}
