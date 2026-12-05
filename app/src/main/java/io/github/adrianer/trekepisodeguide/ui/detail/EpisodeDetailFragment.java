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

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.AnimationDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.TrekApplication;
import io.github.adrianer.trekepisodeguide.model.Episode;
import io.github.adrianer.trekepisodeguide.model.EpisodeContentRepository;
import io.github.adrianer.trekepisodeguide.ui.AbstractTrekFragment;
import io.github.adrianer.trekepisodeguide.ui.events.EpisodePageSelectedEvent;
import io.github.adrianer.trekepisodeguide.ui.gallery.ImageGalleryActivity;
import io.github.adrianer.trekepisodeguide.util.TrekEventBus;
import io.github.adrianer.trekepisodeguide.util.TrekImageLoader;

public class EpisodeDetailFragment extends AbstractTrekFragment {

    public static final String EPISODE_ID_EXTRA = "EpisodeDetailFragment.EPISODE_ID_EXTRA";
    public static final String EPISODE_SERIALIZABLE_EXTRA = "EpisodeDetailFragment.EPISODE_SERIALIZABLE_EXTRA";
    public static final String EPISODE_LAYOUT_EXTRA = "EpisodeDetailFragment.EPISODE_LAYOUT_EXTRA";

    private int episodeId;

    private Episode episode;
    private int episodeLayout;

    private View rootView;
    private TextView descriptionTextView;

    private TrekImageLoader imageLoader;
    private EpisodeContentRepository contentRepository;
    private List<String> imageUrls = new ArrayList<String>();

    private final TrekEventBus.Listener<EpisodePageSelectedEvent> episodePageSelectedListener =
            new TrekEventBus.Listener<EpisodePageSelectedEvent>() {
                @Override
                public void onEvent(EpisodePageSelectedEvent event) {
                    if (isLargeScreen() && rootView != null) {
                        if (event.getEpisodeId() == episode.getId()) {
                            startAnimations(rootView);
                        } else {
                            stopAnimations(rootView);
                        }
                    }
                }
            };

    public EpisodeDetailFragment() {

    }

    public int getEpisodeId() {
        return episodeId;
    }

    private boolean isFirstScreen() {
        return episodeLayout == R.layout.episode_details_first_fragment;
    }

    private boolean isSecondScreen() {
        return episodeLayout == R.layout.episode_details_second_fragment;
    }

    private boolean isThirdScreen() {
        return episodeLayout == R.layout.episode_details_third_fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        this.episodeId = getArguments().getInt(EPISODE_ID_EXTRA);
        this.episode = (Episode) getArguments().getSerializable(EPISODE_SERIALIZABLE_EXTRA);
        this.episodeLayout = getArguments().getInt(EPISODE_LAYOUT_EXTRA);
        this.imageLoader = TrekImageLoader.get(getActivity());
        this.contentRepository = ((TrekApplication) getActivity().getApplication())
                .getEpisodeContentRepository();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        this.rootView = inflater.inflate(episodeLayout, container, false);

        this.initViews();
        this.initThumbnails();

        return this.rootView;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TrekEventBus.getDefault().register(EpisodePageSelectedEvent.class, this.episodePageSelectedListener);
        this.loadRemoteContent();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        TrekEventBus.getDefault().unregister(EpisodePageSelectedEvent.class, this.episodePageSelectedListener);
        this.rootView = null;
        this.descriptionTextView = null;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!this.isLargeScreen() && this.rootView != null) {
            this.startAnimations(this.rootView);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (!this.isLargeScreen() && this.rootView != null) {
            this.stopAnimations(this.rootView);
        }
    }

    private void initViews() {
        this.descriptionTextView = (TextView) rootView.findViewById(R.id.description);
        this.descriptionTextView.setText(R.string.loading);

        TextView starDate = (TextView) rootView.findViewById(R.id.star_date);
        starDate.setText(episode.getStardateDisplay());

        if (this.isSecondScreen()) {
            TextView seriesNumber = (TextView) rootView.findViewById(R.id.series_number);
            TextView seasonNumber = (TextView) rootView.findViewById(R.id.season_number);
            TextView episodeNumber = (TextView) rootView.findViewById(R.id.episode_number);

            seriesNumber.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            seasonNumber.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            episodeNumber.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

            seriesNumber.setText(episode.getSeries());
            seasonNumber.setText(episode.getSeason());
            episodeNumber.setText(episode.getEpisode());
        } else {
            TextView seriesSeasonEpisodeNumber = (TextView) rootView.findViewById(R.id.series_season_episode_number);
            seriesSeasonEpisodeNumber.setText(episode.getCode());
        }

        TextView airDate = (TextView) rootView.findViewById(R.id.air_date);
        airDate.setText(episode.getAirdateDisplay());

        //disable hardware acceleration for scroll views with long texts to avoid slowness
        ScrollView scrollView = (ScrollView) rootView.findViewById(R.id.text_scroll_view);
        scrollView.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private void initThumbnails() {
        int[] imageResourcesIds = new int[]{R.id.thumbnail_first, R.id.thumbnail_second, R.id.thumbnail_third};
        int[] progressResourcesIds = new int[]{R.id.progress_first, R.id.progress_second, R.id.progress_third};
        int[] placeholderResourcesIds = new int[]{R.id.placeholder_first, R.id.placeholder_second, R.id.placeholder_third};
        int[] clickableContainer = new int[]{R.id.container_first, R.id.container_second, R.id.container_third};

        for (int i = 0; i < imageResourcesIds.length; i++) {
            ImageView imageView = (ImageView) rootView.findViewById(imageResourcesIds[i]);
            View inProgressView = rootView.findViewById(progressResourcesIds[i]);
            View placeholderView = rootView.findViewById(placeholderResourcesIds[i]);
            View container = rootView.findViewById(clickableContainer[i]);

            if (imageView != null) {
                imageView.setImageDrawable(null);
            }
            if (inProgressView != null) {
                inProgressView.setVisibility(View.GONE);
            }
            if (placeholderView != null) {
                placeholderView.setVisibility(View.VISIBLE);
            }
            if (container != null) {
                container.setTag(i);
                container.setOnClickListener(null);
                container.setClickable(false);
                container.setFocusable(false);
            }
        }
    }

    private void loadRemoteContent() {
        this.contentRepository.loadDescription(this.episode,
                new EpisodeContentRepository.DescriptionCallback() {
                    @Override
                    public void onDescription(String description) {
                        if (rootView == null || descriptionTextView == null) {
                            return;
                        }
                        if (description == null || description.length() == 0) {
                            descriptionTextView.setText(R.string.description_unavailable);
                        } else {
                            descriptionTextView.setText(description);
                        }
                    }

                    @Override
                    public void onError() {
                        if (rootView != null && descriptionTextView != null) {
                            descriptionTextView.setText(R.string.description_unavailable);
                        }
                    }
                });

        this.contentRepository.loadImageUrls(this.episode,
                new EpisodeContentRepository.ImageUrlsCallback() {
                    @Override
                    public void onImageUrls(List<String> loadedImageUrls) {
                        imageUrls = loadedImageUrls == null
                                ? new ArrayList<String>() : loadedImageUrls;
                        applyThumbnails();
                    }

                    @Override
                    public void onError() {
                        imageUrls = new ArrayList<String>();
                        applyThumbnails();
                    }
                });
    }

    private void applyThumbnails() {
        if (rootView == null) {
            return;
        }

        int[] imageResourcesIds = new int[]{R.id.thumbnail_first, R.id.thumbnail_second, R.id.thumbnail_third};
        int[] progressResourcesIds = new int[]{R.id.progress_first, R.id.progress_second, R.id.progress_third};
        int[] placeholderResourcesIds = new int[]{R.id.placeholder_first, R.id.placeholder_second, R.id.placeholder_third};
        int[] clickableContainer = new int[]{R.id.container_first, R.id.container_second, R.id.container_third};

        for (int i = 0; i < imageResourcesIds.length; i++) {
            ImageView imageView = (ImageView) rootView.findViewById(imageResourcesIds[i]);
            View inProgressView = rootView.findViewById(progressResourcesIds[i]);
            View placeholderView = rootView.findViewById(placeholderResourcesIds[i]);
            View container = rootView.findViewById(clickableContainer[i]);

            if (imageView == null || inProgressView == null || placeholderView == null) {
                continue;
            }

            if (i < imageUrls.size()) {
                this.loadThumbnail(imageUrls.get(i), imageView, inProgressView, placeholderView);
                if (container != null) {
                    container.setTag(i);
                    container.setClickable(true);
                    container.setFocusable(true);
                    container.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View view) {
                            Integer galleryIndex = (Integer) view.getTag();
                            openImageGalleryAtIndex(galleryIndex);
                        }
                    });
                }
            } else {
                imageView.setImageDrawable(null);
                inProgressView.setVisibility(View.GONE);
                placeholderView.setVisibility(View.VISIBLE);
                if (container != null) {
                    container.setOnClickListener(null);
                    container.setClickable(false);
                    container.setFocusable(false);
                }
            }
        }
    }

    private void loadThumbnail(String url, final ImageView imageView,
                               final View inProgressView, final View placeholderView) {
        if (url == null) {
            imageView.setImageDrawable(null);
            inProgressView.setVisibility(View.GONE);
            placeholderView.setVisibility(View.VISIBLE);
            return;
        }
        final String tag = url + "@200x150";
        imageView.setTag(tag);
        imageView.setImageDrawable(null);
        inProgressView.setVisibility(View.VISIBLE);
        placeholderView.setVisibility(View.GONE);

        this.imageLoader.load(url, 200, 150, TrekImageLoader.ScaleType.CENTER_CROP,
                new TrekImageLoader.Callback() {
                    @Override
                    public void onImageLoaded(Bitmap bitmap) {
                        if (tag.equals(imageView.getTag())) {
                            imageView.setImageBitmap(bitmap);
                            inProgressView.setVisibility(View.GONE);
                            placeholderView.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onImageFailed() {
                        if (tag.equals(imageView.getTag())) {
                            imageView.setImageDrawable(null);
                            inProgressView.setVisibility(View.GONE);
                            placeholderView.setVisibility(View.VISIBLE);
                        }
                    }
                });
    }

    private void startAnimations(View rootView) {
        if (this.isFirstScreen()) {
            this.startAnimationForView(rootView, R.id.first_screen_digits_animation);
            this.startAnimationForView(rootView, R.id.top_delimiter_animation);
            this.startAnimationForView(rootView, R.id.stardate_holder_animation);
            this.startAnimationForView(rootView, R.id.bottom_right_image_animation);
            this.startAnimationForView(rootView, R.id.globe_animation);
            this.startAnimationForView(rootView, R.id.first_screen_airdate_holder_animation);
        }

        if (this.isSecondScreen()) {
            this.startAnimationForView(rootView, R.id.season_number);
            this.startAnimationForView(rootView, R.id.episode_number);
            this.startAnimationForView(rootView, R.id.second_screen_bottom_digits);
            this.startAnimationForView(rootView, R.id.second_screen_radar);
            this.startAnimationForView(rootView, R.id.second_screen_tree_image);
        }

        if (this.isThirdScreen()) {
            this.startAnimationForView(rootView, R.id.third_screen_digits_animation);
            this.startAnimationForView(rootView, R.id.top_corner_animation);
            this.startAnimationForView(rootView, R.id.bottom_bar_chart_animation);
            this.startAnimationForView(rootView, R.id.third_screen_top_delimeter);
        }
    }

    private void stopAnimations(View rootView) {
        if (this.isFirstScreen()) {
            this.stopAnimationForView(rootView, R.id.first_screen_digits_animation);
            this.stopAnimationForView(rootView, R.id.top_delimiter_animation);
            this.stopAnimationForView(rootView, R.id.stardate_holder_animation);
            this.stopAnimationForView(rootView, R.id.bottom_right_image_animation);
            this.stopAnimationForView(rootView, R.id.globe_animation);
            this.stopAnimationForView(rootView, R.id.first_screen_airdate_holder_animation);
        }

        if (this.isSecondScreen()) {
            this.stopAnimationForView(rootView, R.id.season_number);
            this.stopAnimationForView(rootView, R.id.episode_number);
            this.stopAnimationForView(rootView, R.id.second_screen_bottom_digits);
            this.stopAnimationForView(rootView, R.id.second_screen_radar);
            this.stopAnimationForView(rootView, R.id.second_screen_tree_image);
        }

        if (this.isThirdScreen()) {
            this.stopAnimationForView(rootView, R.id.third_screen_digits_animation);
            this.stopAnimationForView(rootView, R.id.top_corner_animation);
            this.stopAnimationForView(rootView, R.id.bottom_bar_chart_animation);
            this.stopAnimationForView(rootView, R.id.third_screen_top_delimeter);
        }
    }

    private void startAnimationForView(View rootView, int id) {
        View view = rootView.findViewById(id);
        if (view == null || !(view.getBackground() instanceof AnimationDrawable)) {
            return;
        }
        AnimationDrawable drawable = (AnimationDrawable) view.getBackground();
        drawable.start();
    }

    private void stopAnimationForView(View rootView, int id) {
        View view = rootView.findViewById(id);
        if (view == null || !(view.getBackground() instanceof AnimationDrawable)) {
            return;
        }
        AnimationDrawable drawable = (AnimationDrawable) view.getBackground();
        drawable.stop();
    }

    public void openImageGalleryAtIndex(Integer galleryIndex) {
        if (galleryIndex != null) {
            Intent intent = new Intent(getActivity(), ImageGalleryActivity.class);
            intent.putExtra(ImageGalleryActivity.EPISODE_SERIALIZABLE_EXTRA, episode);
            intent.putExtra(ImageGalleryActivity.SELECTED_IMAGE_INDEX, galleryIndex);
            this.startActivity(intent);
        }
    }

}
