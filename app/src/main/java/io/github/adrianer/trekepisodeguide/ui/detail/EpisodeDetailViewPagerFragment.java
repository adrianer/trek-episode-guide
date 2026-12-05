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
package io.github.adrianer.trekepisodeguide.ui.detail;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.viewpager.widget.ViewPager;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.TrekApplication;
import io.github.adrianer.trekepisodeguide.model.Episode;
import io.github.adrianer.trekepisodeguide.model.EpisodeListOrder;
import io.github.adrianer.trekepisodeguide.ui.AbstractTrekFragment;
import io.github.adrianer.trekepisodeguide.ui.events.EpisodePageSelectedEvent;
import io.github.adrianer.trekepisodeguide.ui.events.EpisodeSelectedOnListEvent;
import io.github.adrianer.trekepisodeguide.ui.events.ListOrderChangedEvent;
import io.github.adrianer.trekepisodeguide.util.TrekAsyncTask;
import io.github.adrianer.trekepisodeguide.util.TrekEventBus;

public class EpisodeDetailViewPagerFragment extends AbstractTrekFragment {

    private static final String TAG = TrekApplication.LOG_TAG;

    public static final String LIKE_PREFERENCES_KEY = "EpisodeDetailViewPagerFragment.LIKE_PREFERENCES_KEY";

    public static final String EPISODE_ID_INTEGER_EXTRA = "EpisodeDetailViewPagerFragment.EPISODE_ID_INTEGER_EXTRA";
    public static final String EPISODE_LIST_ORDER_EXTRA = "EpisodeDetailViewPagerFragment.EPISODE_LIST_ORDER_EXTRA";
    public static final String LAYOUT_OFFSET_INTEGER_EXTRA = "EpisodeDetailViewPagerFragment.LAYOUT_OFFSET_INTEGER_EXTRA";

    private List<Episode> episodes;
    private ViewPager episodeDetailsViewPager;
    private EpisodeDetailsPagerAdapter episodeDetailsPagerAdapter;

    private int selectedEpisodeId;
    private EpisodeListOrder selectedListOrder;

    private TextView likeButton;
    private TextView episodeTitle;

    private View loadingLayout;
    private View emptyView;

    private SharedPreferences sharedPreferences;

    private final TrekEventBus.Listener<EpisodeSelectedOnListEvent> episodeSelectedOnListListener =
            new TrekEventBus.Listener<EpisodeSelectedOnListEvent>() {
                @Override
                public void onEvent(EpisodeSelectedOnListEvent event) {
                    int episodeId = event.getEpisodeId();
                    if (episodeId != 0) {
                        selectedEpisodeId = episodeId;
                        int selectedCurrentItem = getTrekService().findIndexForEpisodeId(selectedListOrder, selectedEpisodeId);
                        if (episodeDetailsViewPager.getCurrentItem() != selectedCurrentItem) {
                            episodeDetailsViewPager.setCurrentItem(selectedCurrentItem);
                        }
                    }
                }
            };

    private final TrekEventBus.Listener<ListOrderChangedEvent> listOrderChangedListener =
            new TrekEventBus.Listener<ListOrderChangedEvent>() {
                @Override
                public void onEvent(ListOrderChangedEvent event) {
                    selectedListOrder = event.getListOrder();
                    List<Episode> allEpisodes = getTrekService().getAllEpisodes(selectedListOrder);
                    updatePagerAdapterAndSelectItem(allEpisodes);
                }
            };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            this.selectedEpisodeId = getArguments().getInt(EPISODE_ID_INTEGER_EXTRA, 0);
            this.selectedListOrder = (EpisodeListOrder) getArguments().getSerializable(EPISODE_LIST_ORDER_EXTRA);
        } else {
            this.selectedEpisodeId = savedInstanceState.getInt(EPISODE_ID_INTEGER_EXTRA, 0);
            this.selectedListOrder = (EpisodeListOrder) savedInstanceState.getSerializable(EPISODE_LIST_ORDER_EXTRA);
        }

        if (this.selectedListOrder == null) {
            this.selectedListOrder = EpisodeListOrder.TITLE;
        }

        this.episodes = new ArrayList<Episode>();
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);

        this.sharedPreferences = context.getSharedPreferences(LIKE_PREFERENCES_KEY, Context.MODE_PRIVATE);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rootView = inflater.inflate(R.layout.episode_detail_view_pager_fragment, container, false);

        this.initActionBarItems();
        this.initViewPager(rootView, savedInstanceState);

        this.loadingLayout = rootView.findViewById(R.id.loading_layout);
        this.emptyView = rootView.findViewById(R.id.empty);

        return rootView;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TrekEventBus.getDefault().register(EpisodeSelectedOnListEvent.class, this.episodeSelectedOnListListener);
        TrekEventBus.getDefault().register(ListOrderChangedEvent.class, this.listOrderChangedListener);

        LoadEpisodesAsyncTask loadEpisodesTask = new LoadEpisodesAsyncTask();
        loadEpisodesTask.execute();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        TrekEventBus.getDefault().unregister(EpisodeSelectedOnListEvent.class, this.episodeSelectedOnListListener);
        TrekEventBus.getDefault().unregister(ListOrderChangedEvent.class, this.listOrderChangedListener);
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (outState == null) {
            return;
        }
        outState.putInt(EPISODE_ID_INTEGER_EXTRA, this.selectedEpisodeId);
        outState.putSerializable(EPISODE_LIST_ORDER_EXTRA, this.selectedListOrder);
        if (this.episodeDetailsPagerAdapter != null) {
            outState.putInt(LAYOUT_OFFSET_INTEGER_EXTRA, this.episodeDetailsPagerAdapter.getLayoutOffset());
        }
    }

    private void initActionBarItems() {
        View customActionContent = getActivity().getActionBar().getCustomView();
        this.likeButton = (TextView) customActionContent.findViewById(R.id.like_button);
        this.episodeTitle = (TextView) customActionContent.findViewById(R.id.episode_title);
    }

    private void initViewPager(View rootView, Bundle savedInstanceState) {
        this.episodeDetailsViewPager = (ViewPager) rootView.findViewById(R.id.episode_details_view_pager);
        this.episodeDetailsViewPager.setOffscreenPageLimit(1);
        this.episodeDetailsViewPager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            public void onPageSelected(int i) {
                onEpisodePageSelected();
            }
        });
        this.episodeDetailsPagerAdapter = new EpisodeDetailsPagerAdapter(getFragmentManager(), this.episodes);
        if (savedInstanceState != null) {
            this.episodeDetailsPagerAdapter.setLayoutOffset(savedInstanceState.getInt(LAYOUT_OFFSET_INTEGER_EXTRA));
        }
        this.episodeDetailsViewPager.setAdapter(episodeDetailsPagerAdapter);
    }

    private void updatePagerAdapterAndSelectItem(List<Episode> episodes) {
        this.episodes.clear();
        if (episodes != null) {
            this.episodes.addAll(episodes);
        }
        this.episodeDetailsPagerAdapter.notifyDataSetChanged();

        if (this.episodes.isEmpty()) {
            return;
        }

        int selectedCurrentItem = getTrekService().findIndexForEpisodeId(this.selectedListOrder, this.selectedEpisodeId);

        if (this.episodeDetailsViewPager.getCurrentItem() == selectedCurrentItem) {
            this.onEpisodePageSelected();
        } else {
            this.episodeDetailsViewPager.setCurrentItem(selectedCurrentItem);
        }
    }

    private void onEpisodePageSelected() {
        Episode episode = this.getCurrentEpisode();
        if (episode == null) {
            return;
        }

        this.selectedEpisodeId = episode.getId();

        this.setLikeButtonStatus(episode);
        this.episodeTitle.setText(episode.getTitleDisplay());
        this.episodeTitle.setSelected(true);

        if (this.isLargeScreen()) {
            this.postOnEpisodeSelectedEvent();
        }
    }

    public void postOnEpisodeSelectedEvent() {
        TrekEventBus.getDefault().postSticky(new EpisodePageSelectedEvent(this.selectedEpisodeId));
    }

    public void onLikedClick() {
        Episode episode = this.getCurrentEpisode();
        if (episode != null) {
            this.likePressedForEpisode(episode);
            this.setLikeButtonStatus(episode);
        }
    }

    public Episode getCurrentEpisode() {
        if (episodes == null || episodeDetailsViewPager == null || episodes.isEmpty()) {
            return null;
        }
        int currentItemIndex = episodeDetailsViewPager.getCurrentItem();
        if (currentItemIndex < 0 || currentItemIndex >= episodes.size()) {
            return null;
        }
        return episodes.get(currentItemIndex);
    }

    public void setLikeButtonStatus(Episode episode) {
        if (episode == null) {
            return;
        }
        if (this.isLikePressedForEpisode(episode)) {
            likeButton.setText(R.string.liked);
            likeButton.setEnabled(false);
            likeButton.setClickable(false);
        } else {
            likeButton.setText(R.string.like);
            likeButton.setEnabled(true);
            likeButton.setClickable(true);
        }
    }

    public boolean isLikePressedForEpisode(Episode episode) {
        String episodeCode = String.valueOf(episode.getCode());
        return this.sharedPreferences.getBoolean(episodeCode, false);
    }

    public boolean likePressedForEpisode(Episode episode) {
        SharedPreferences.Editor editor = this.sharedPreferences.edit();
        String episodeCode = String.valueOf(episode.getCode());
        editor.putBoolean(episodeCode, true);
        return editor.commit();
    }

    private void showLoadingView(boolean show, boolean empty) {
        if (getActivity() == null) {
            return;
        }

        this.likeButton.setVisibility(View.GONE);

        if (show) {
            loadingLayout.setVisibility(View.VISIBLE);
            this.episodeDetailsViewPager.setVisibility(View.GONE);
        } else {
            loadingLayout.setVisibility(View.GONE);
            this.episodeDetailsViewPager.setVisibility(View.VISIBLE);
        }

        if (empty) {
            emptyView.setVisibility(View.VISIBLE);
        } else {
            emptyView.setVisibility(View.GONE);
        }

        if (!show && !empty) {
            this.likeButton.setVisibility(View.VISIBLE);
        }
    }

    private class LoadEpisodesAsyncTask extends TrekAsyncTask<Void, List<Episode>> {

        @Override
        protected void onPreExecute() {
            showLoadingView(true, false);
        }

        @Override
        protected List<Episode> doInBackground(Void... params) throws Exception {
            return getTrekService().getAllEpisodes(selectedListOrder);
        }

        @Override
        protected void onPostExecute(List<Episode> result) {
            if (getActivity() == null) {
                return;
            }

            if (result == null || result.isEmpty()) {
                showLoadingView(false, true);
            } else {
                updatePagerAdapterAndSelectItem(result);
                showLoadingView(false, false);
            }
        }

        @Override
        protected void onError(Exception exception) {
            Log.e(TAG, "Could not load episodes for the detail pager", exception);
            showLoadingView(false, true);
        }

    }

}
