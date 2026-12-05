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
package io.github.adrianer.trekepisodeguide;

import android.app.Application;

import io.github.adrianer.trekepisodeguide.model.EpisodeContentRepository;
import io.github.adrianer.trekepisodeguide.model.EpisodeRepository;
import io.github.adrianer.trekepisodeguide.model.SeriesFilter;
import io.github.adrianer.trekepisodeguide.model.TrekService;

public class TrekApplication extends Application {

    public static final String LOG_TAG = "Trek";

    private TrekService trekService;

    private EpisodeContentRepository episodeContentRepository;

    @Override
    public void onCreate() {
        super.onCreate();

        EpisodeRepository episodeRepository = new EpisodeRepository(this);
        this.trekService = new TrekService(episodeRepository);
        this.trekService.setEnabledSeries(SeriesFilter.getEnabledSeries(this));
        this.episodeContentRepository = new EpisodeContentRepository(this);
    }

    public TrekService getTrekService() {
        return trekService;
    }

    public EpisodeContentRepository getEpisodeContentRepository() {
        return episodeContentRepository;
    }

}
