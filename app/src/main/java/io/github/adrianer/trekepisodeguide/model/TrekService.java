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
package io.github.adrianer.trekepisodeguide.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import android.util.Log;

import io.github.adrianer.trekepisodeguide.TrekApplication;

public class TrekService {

    private static final String TAG = TrekApplication.LOG_TAG;

    private static final String NUMBERS_SECTION = "0-9";
    private static final String UNKNOWN_SECTION = "UNKNOWN";

    private final EpisodeRepository episodeRepository;

    private List<Episode> allEpisodes;

    private List<Episode> filteredEpisodes;

    private Set<String> enabledSeries = new HashSet<String>(Arrays.asList(SeriesFilter.SERIES_CODES));

    private List<Episode> allEpisodesOrderedByTitle;

    private List<Episode> allEpisodesOrderedByStardate;

    private List<Episode> allEpisodesOrderedByAirdate;

    private Map<String, List<Episode>> episodesGroupedByTitle;

    private Map<String, List<Episode>> episodesGroupedByStardate;

    private Map<String, List<Episode>> episodesGroupedByAirdate;

    private Map<String, Integer> episodeIdsByCode;

    public TrekService(EpisodeRepository episodeRepository) {
        this.episodeRepository = episodeRepository;
    }

    public synchronized boolean hasLoadedEpisodes() {
        return this.allEpisodes != null && !this.allEpisodes.isEmpty();
    }

    /**
     * Loads the episode catalogue. This is intentionally synchronous because
     * callers run it from a background thread (see SplashActivity).
     */
    public synchronized void loadAllEpisodes() throws Exception {
        this.invalidateEpisodes();

        this.allEpisodes = this.episodeRepository.loadEpisodes();

        if (this.allEpisodes == null) {
            this.allEpisodes = new ArrayList<Episode>();
        }

        this.rebuildCaches();

        Log.i(TAG, "Loaded " + this.allEpisodes.size() + " episodes from the bundled catalogue, "
                + this.filteredEpisodes.size() + " enabled by the series filter");
    }

    /**
     * Applies a new series selection and rebuilds all derived lists. The full
     * catalogue stays in memory; only the visible subset is sorted and grouped.
     */
    public synchronized void setEnabledSeries(Set<String> enabledSeries) {
        this.enabledSeries = enabledSeries == null
                ? new HashSet<String>()
                : new HashSet<String>(enabledSeries);

        if (this.allEpisodes != null) {
            this.rebuildCaches();
        }
    }

    public synchronized Set<String> getEnabledSeries() {
        return new HashSet<String>(this.enabledSeries);
    }

    private void rebuildCaches() {
        this.filteredEpisodes = new ArrayList<Episode>();
        this.episodeIdsByCode = new HashMap<String, Integer>();

        for (Episode episode : this.allEpisodes) {
            if (this.enabledSeries.contains(episode.getSeries())) {
                this.filteredEpisodes.add(episode);
                this.episodeIdsByCode.put(episode.getCode(), episode.getId());
            }
        }

        this.allEpisodesOrderedByTitle = null;
        this.allEpisodesOrderedByStardate = null;
        this.allEpisodesOrderedByAirdate = null;

        this.episodesGroupedByTitle = null;
        this.episodesGroupedByStardate = null;
        this.episodesGroupedByAirdate = null;

        if (!this.filteredEpisodes.isEmpty()) {
            this.sortEpisodesByTitle();
            this.sortEpisodesByStardate();
            this.sortEpisodesByAirdate();

            this.groupEpisodesOrderedByTitle(this.allEpisodesOrderedByTitle);
            this.groupEpisodesOrderedByStardate(this.allEpisodesOrderedByStardate);
            this.groupEpisodesOrderedByAirdate(this.allEpisodesOrderedByAirdate);
        }
    }

    private synchronized void ensureLoaded() {
        if (this.allEpisodes == null) {
            try {
                this.loadAllEpisodes();
            } catch (Exception exception) {
                Log.e(TAG, "Could not load the bundled episode catalogue", exception);
                this.invalidateEpisodes();
                this.allEpisodes = new ArrayList<Episode>();
                this.filteredEpisodes = new ArrayList<Episode>();
                this.episodeIdsByCode = new HashMap<String, Integer>();
            }
        }
    }

    private void invalidateEpisodes() {
        this.allEpisodes = null;
        this.filteredEpisodes = null;

        this.allEpisodesOrderedByTitle = null;
        this.allEpisodesOrderedByStardate = null;
        this.allEpisodesOrderedByAirdate = null;

        this.episodesGroupedByTitle = null;
        this.episodesGroupedByStardate = null;
        this.episodesGroupedByAirdate = null;
    }

    public synchronized int findIndexForEpisodeId(EpisodeListOrder listOrder, int id) {
        List<Episode> episodes = this.getAllEpisodes(listOrder);

        for (int i = 0; i < episodes.size(); i++) {
            Episode episode = episodes.get(i);
            if (id == episode.getId()) {
                return i;
            }
        }

        return 0;
    }

    public synchronized Integer findIdForEpisodeCode(String code) {
        this.ensureLoaded();
        if (this.episodeIdsByCode == null) {
            return null;
        }
        return this.episodeIdsByCode.get(code);
    }

    public synchronized List<Episode> getAllEpisodes(EpisodeListOrder listOrder) {
        this.ensureLoaded();

        if (listOrder == EpisodeListOrder.STARDATE) {
            return this.sortEpisodesByStardate();
        }

        if (listOrder == EpisodeListOrder.AIRDATE) {
            return this.sortEpisodesByAirdate();
        }

        return this.sortEpisodesByTitle();
    }

    public synchronized Map<String, List<Episode>> getAllEpisodesGroupedByListOrder(EpisodeListOrder listOrder) {
        List<Episode> episodes = this.getAllEpisodes(listOrder);

        if (listOrder == EpisodeListOrder.STARDATE) {
            return this.groupEpisodesOrderedByStardate(episodes);
        }

        if (listOrder == EpisodeListOrder.AIRDATE) {
            return this.groupEpisodesOrderedByAirdate(episodes);
        }

        return this.groupEpisodesOrderedByTitle(episodes);
    }

    private List<Episode> sortEpisodesByTitle() {
        if (this.allEpisodesOrderedByTitle != null) {
            return this.allEpisodesOrderedByTitle;
        }

        this.allEpisodesOrderedByTitle = new ArrayList<Episode>(this.filteredEpisodes);

        Collections.sort(this.allEpisodesOrderedByTitle, new Comparator<Episode>() {
            public int compare(Episode lhs, Episode rhs) {
                return lhs.getTitleSort().compareToIgnoreCase(rhs.getTitleSort());
            }
        });

        return this.allEpisodesOrderedByTitle;
    }

    private List<Episode> sortEpisodesByStardate() {
        if (this.allEpisodesOrderedByStardate != null) {
            return this.allEpisodesOrderedByStardate;
        }

        this.allEpisodesOrderedByStardate = new ArrayList<Episode>(this.filteredEpisodes);

        Collections.sort(this.allEpisodesOrderedByStardate, new Comparator<Episode>() {
            public int compare(Episode lhs, Episode rhs) {
                int lhsGroup = stardateGroup(lhs);
                int rhsGroup = stardateGroup(rhs);
                if (lhsGroup != rhsGroup) {
                    return lhsGroup < rhsGroup ? -1 : 1;
                }
                if (lhsGroup == 1) {
                    int compared = Integer.compare(lhs.getYear(), rhs.getYear());
                    if (compared != 0) {
                        return compared;
                    }
                    Float lhsStardate = lhs.getStardateSort();
                    Float rhsStardate = rhs.getStardateSort();
                    if (lhsStardate != null && rhsStardate != null) {
                        compared = Float.compare(lhsStardate, rhsStardate);
                        if (compared != 0) {
                            return compared;
                        }
                    }
                    return lhs.getTitleSort().compareToIgnoreCase(rhs.getTitleSort());
                }
                if (lhsGroup == 2) {
                    return Float.compare(lhs.getStardateSort(), rhs.getStardateSort());
                }
                return lhs.getTitleSort().compareToIgnoreCase(rhs.getTitleSort());
            }
        });

        return this.allEpisodesOrderedByStardate;
    }

    private List<Episode> sortEpisodesByAirdate() {
        if (this.allEpisodesOrderedByAirdate != null) {
            return this.allEpisodesOrderedByAirdate;
        }

        this.allEpisodesOrderedByAirdate = new ArrayList<Episode>(this.filteredEpisodes);

        Collections.sort(this.allEpisodesOrderedByAirdate, new Comparator<Episode>() {
            public int compare(Episode lhs, Episode rhs) {
                return Long.compare(airdateSortKey(lhs), airdateSortKey(rhs));
            }
        });

        return this.allEpisodesOrderedByAirdate;
    }

    private static int stardateGroup(Episode episode) {
        if (episode.hasUsableStardate()) {
            return 2;
        }
        Integer year = episode.getYear();
        if (year != null && year > 0) {
            return 1;
        }
        return 3;
    }

    public static String getStardateSectionLabel(Episode episode) {
        if (episode.hasUsableStardate()) {
            int bucket = ((int) (episode.getStardateSort() / 1000f)) * 1000;
            return String.valueOf(bucket);
        }
        Integer year = episode.getYear();
        if (year != null && year > 0) {
            return "Y" + year;
        }
        return "UNKNOWN";
    }

    private static long airdateSortKey(Episode episode) {
        Long airdate = episode.getAirdateSort();
        // Dates before 1970 have negative epoch milliseconds. Only zero means
        // "unknown" in the generated catalogue.
        if (airdate == null || airdate == 0L) {
            return Long.MAX_VALUE;
        }
        return airdate;
    }

    private Map<String, List<Episode>> groupEpisodesOrderedByTitle(List<Episode> episodes) {
        if (this.episodesGroupedByTitle != null) {
            return this.episodesGroupedByTitle;
        }

        Map<String, List<Episode>> episodesOrderedByTitle = new LinkedHashMap<String, List<Episode>>();

        for (Episode episode : episodes) {
            String section;

            if (episode.getTitleFirstLetterIsANumber()) {
                section = NUMBERS_SECTION;
            } else {
                section = episode.getTitleFirstLetter();
            }

            this.addEpisodeToSection(episodesOrderedByTitle, episode, section);
        }

        this.episodesGroupedByTitle = episodesOrderedByTitle;

        return episodesOrderedByTitle;
    }

    private Map<String, List<Episode>> groupEpisodesOrderedByStardate(List<Episode> episodes) {
        if (this.episodesGroupedByStardate != null) {
            return this.episodesGroupedByStardate;
        }

        Map<String, List<Episode>> episodesOrderedByStardate = new LinkedHashMap<String, List<Episode>>();

        for (Episode episode : episodes) {
            this.addEpisodeToSection(episodesOrderedByStardate, episode,
                    getStardateSectionLabel(episode));
        }

        this.episodesGroupedByStardate = episodesOrderedByStardate;

        return episodesOrderedByStardate;
    }

    private Map<String, List<Episode>> groupEpisodesOrderedByAirdate(List<Episode> episodes) {
        if (this.episodesGroupedByAirdate != null) {
            return this.episodesGroupedByAirdate;
        }

        Map<String, List<Episode>> episodesOrderedByAirdate = new LinkedHashMap<String, List<Episode>>();

        for (Episode episode : episodes) {
            this.addEpisodeToSection(episodesOrderedByAirdate, episode, episode.getAirdateSection());
        }

        this.episodesGroupedByAirdate = episodesOrderedByAirdate;

        return episodesOrderedByAirdate;
    }

    private void addEpisodeToSection(Map<String, List<Episode>> episodesGroupedBySection,
                                     Episode episode, String section) {
        if (section == null || section.length() == 0) {
            section = UNKNOWN_SECTION;
        }

        List<Episode> episodesWithSection = episodesGroupedBySection.get(section);
        if (episodesWithSection == null) {
            episodesWithSection = new ArrayList<Episode>();
            episodesGroupedBySection.put(section, episodesWithSection);
        }
        episodesWithSection.add(episode);
    }

}
