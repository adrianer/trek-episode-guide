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
package io.github.adrianer.trekepisodeguide.ui.settings;

import java.util.Set;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.CheckBox;
import android.widget.Toast;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.model.SeriesFilter;
import io.github.adrianer.trekepisodeguide.ui.AbstractTrekActivity;

public class SeriesSettingsActivity extends AbstractTrekActivity {

    private CheckBox[] checkBoxes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.setContentView(R.layout.series_settings_activity);

        getActionBar().setTitle(R.string.series_settings_title);
        getActionBar().setDisplayShowTitleEnabled(true);
        getActionBar().setDisplayHomeAsUpEnabled(true);

        int[] checkBoxIds = {
                R.id.series_tos,
                R.id.series_tas,
                R.id.series_tng,
                R.id.series_ds9,
                R.id.series_voy,
                R.id.series_ent,
                R.id.series_dis,
                R.id.series_pic,
                R.id.series_ld,
                R.id.series_pro,
                R.id.series_snw,
                R.id.series_sa
        };

        Set<String> enabledSeries = SeriesFilter.getEnabledSeries(this);
        this.checkBoxes = new CheckBox[checkBoxIds.length];

        for (int i = 0; i < checkBoxIds.length; i++) {
            final int index = i;

            CheckBox checkBox = (CheckBox) findViewById(checkBoxIds[i]);
            checkBox.setChecked(enabledSeries.contains(SeriesFilter.SERIES_CODES[i]));
            checkBox.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    onSeriesCheckBoxClicked(index);
                }
            });
            this.checkBoxes[i] = checkBox;
        }
    }

    private void onSeriesCheckBoxClicked(int index) {
        CheckBox checkBox = this.checkBoxes[index];

        if (!checkBox.isChecked() && this.countEnabledSeries() == 0) {
            checkBox.setChecked(true);
            Toast.makeText(this, R.string.series_settings_requires_one,
                    Toast.LENGTH_SHORT).show();
            return;
        }

        SeriesFilter.setEnabled(this, SeriesFilter.SERIES_CODES[index], checkBox.isChecked());
        getTrekService().setEnabledSeries(SeriesFilter.getEnabledSeries(this));
    }

    private int countEnabledSeries() {
        int count = 0;
        for (CheckBox checkBox : this.checkBoxes) {
            if (checkBox.isChecked()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

}
