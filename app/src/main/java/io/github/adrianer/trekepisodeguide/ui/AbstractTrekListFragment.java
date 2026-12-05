/*******************************************************************************
 * Copyright 2013 AppGlu, Inc.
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
package io.github.adrianer.trekepisodeguide.ui;

import android.content.Context;

import androidx.fragment.app.ListFragment;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.TrekApplication;
import io.github.adrianer.trekepisodeguide.model.TrekService;

public class AbstractTrekListFragment extends ListFragment {

    private TrekService trekService;

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);

        TrekApplication trekApplication = (TrekApplication) context.getApplicationContext();
        this.trekService = trekApplication.getTrekService();
    }

    public TrekService getTrekService() {
        return this.trekService;
    }

    protected boolean isLargeScreen() {
        return getResources().getBoolean(R.bool.is_large_screen);
    }

}
