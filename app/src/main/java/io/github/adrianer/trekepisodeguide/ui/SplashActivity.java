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

import android.content.Intent;
import android.graphics.drawable.AnimationDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.TrekApplication;
import io.github.adrianer.trekepisodeguide.model.EpisodeListOrder;
import io.github.adrianer.trekepisodeguide.ui.detail.EpisodeDetailActivity;
import io.github.adrianer.trekepisodeguide.ui.list.EpisodeListActivity;
import io.github.adrianer.trekepisodeguide.util.TrekAsyncTask;

public class SplashActivity extends AbstractTrekActivity {

    private static final String TAG = TrekApplication.LOG_TAG;

    public static final String INITIAL_EPISODE_CODE_STRING_EXTRA = "SplashActivity.INITIAL_EPISODE_CODE_STRING_EXTRA";

    private static final int NUMBER_OF_SPLASH_IMAGES_ON_ANIMATION = 5;
    private static final int NUMBER_OF_LOOPS_ON_ANIMATION = 2;

    private static final String DATA_LOADED_BOOLEAN_EXTRA = "SplashActivity.DATA_LOADED_BOOLEAN_EXTRA";
    private static final String DATA_FAILED_BOOLEAN_EXTRA = "SplashActivity.DATA_FAILED_BOOLEAN_EXTRA";
    private static final String MINIMUM_DISPLAY_TIME_ELAPSED_BOOLEAN_EXTRA = "SplashActivity.MINIMUM_DISPLAY_TIME_ELAPSED_BOOLEAN_EXTRA";

    private int minimumTimeToDisplayInMilliseconds;

    private boolean dataLoaded = false;
    private boolean dataLoadFailed = false;
    private boolean minimumDisplayTimeElapsed = false;
    private boolean loading = false;
    private boolean navigated = false;

    private TextView noConnectionTextView;
    private TextView retryLaterTextView;

    private ImageView contentImageBackground;

    private Handler handler = new Handler();

    private LoadEpisodesAsyncTask loadEpisodesTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.setContentView(R.layout.splash_activity);

        int durationOfLoop = NUMBER_OF_SPLASH_IMAGES_ON_ANIMATION * getResources().getInteger(R.integer.splash_animation_duration);
        this.minimumTimeToDisplayInMilliseconds = durationOfLoop * NUMBER_OF_LOOPS_ON_ANIMATION;

        this.noConnectionTextView = (TextView) findViewById(R.id.no_connetion_text);
        this.retryLaterTextView = (TextView) findViewById(R.id.retry_later);

        this.contentImageBackground = (ImageView) findViewById(R.id.status_image_background);

        View.OnClickListener retryClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (!loading) {
                    startLoadingEpisodes();
                }
            }
        };
        this.noConnectionTextView.setOnClickListener(retryClickListener);
        this.retryLaterTextView.setOnClickListener(retryClickListener);

        if (savedInstanceState != null) {
            this.dataLoaded = savedInstanceState.getBoolean(DATA_LOADED_BOOLEAN_EXTRA, false);
            this.dataLoadFailed = savedInstanceState.getBoolean(DATA_FAILED_BOOLEAN_EXTRA, false);
            this.minimumDisplayTimeElapsed = savedInstanceState.getBoolean(MINIMUM_DISPLAY_TIME_ELAPSED_BOOLEAN_EXTRA, false);
        }

        if (this.dataLoadFailed) {
            this.showErrorScreen();
        } else {
            this.startLoadingEpisodes();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putBoolean(DATA_LOADED_BOOLEAN_EXTRA, this.dataLoaded);
        outState.putBoolean(DATA_FAILED_BOOLEAN_EXTRA, this.dataLoadFailed);
        outState.putBoolean(MINIMUM_DISPLAY_TIME_ELAPSED_BOOLEAN_EXTRA, this.minimumDisplayTimeElapsed);
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (this.dataLoadFailed && !this.loading) {
            this.startLoadingEpisodes();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        this.handler.removeCallbacksAndMessages(null);
        if (this.loadEpisodesTask != null) {
            this.loadEpisodesTask.cancel();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        this.startAnimation();
    }

    @Override
    protected void onPause() {
        super.onPause();
        this.stopAnimation();
    }

    @Override
    public void onBackPressed() {
        Intent intent = new Intent(this, HomeActivity.class);
        intent.putExtra(HomeActivity.SHOULD_CLOSE_APPLICATION_BOOLEAN_EXTRA, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        this.startActivity(intent);

        super.onBackPressed();
    }

    private void startAnimation() {
        AnimationDrawable drawable = (AnimationDrawable) contentImageBackground.getBackground();
        drawable.start();
    }

    private void stopAnimation() {
        AnimationDrawable drawable = (AnimationDrawable) contentImageBackground.getBackground();
        drawable.stop();
    }

    private void startLoadingEpisodes() {
        if (this.loading || this.navigated) {
            return;
        }

        this.dataLoadFailed = false;
        this.showSyncingScreen();

        if (!this.minimumDisplayTimeElapsed) {
            this.handler.removeCallbacks(this.minimumTimeWaiter);
            this.handler.postDelayed(this.minimumTimeWaiter, this.minimumTimeToDisplayInMilliseconds);
        }

        if (this.getTrekService().hasLoadedEpisodes()) {
            this.dataLoaded = true;
            this.maybeFinish();
            return;
        }

        this.loading = true;
        this.loadEpisodesTask = new LoadEpisodesAsyncTask();
        this.loadEpisodesTask.execute();
    }

    private void maybeFinish() {
        if (this.navigated || !this.dataLoaded || !this.minimumDisplayTimeElapsed) {
            return;
        }

        this.navigated = true;
        this.handler.removeCallbacks(this.minimumTimeWaiter);
        this.stopAnimation();

        String initialEpisodeCode = getIntent().getStringExtra(INITIAL_EPISODE_CODE_STRING_EXTRA);

        Integer initialEpisodeId = null;
        if (initialEpisodeCode != null) {
            initialEpisodeId = getTrekService().findIdForEpisodeCode(initialEpisodeCode);
        }

        if (initialEpisodeId == null) {
            Intent episodeListIntent = new Intent(this, EpisodeListActivity.class);
            this.startActivity(episodeListIntent);
        } else {
            if (this.isLargeScreen()) {
                Intent episodeListIntent = new Intent(this, EpisodeListActivity.class);
                episodeListIntent.putExtra(EpisodeListActivity.INITIAL_EPISODE_ID_INTEGER_EXTRA, initialEpisodeId);
                this.startActivity(episodeListIntent);
            } else {
                Intent episodeDetailIntent = new Intent(this, EpisodeDetailActivity.class);
                episodeDetailIntent.putExtra(EpisodeDetailActivity.EPISODE_ID_INTEGER_EXTRA, initialEpisodeId);
                episodeDetailIntent.putExtra(EpisodeDetailActivity.EPISODE_LIST_ORDER_EXTRA, EpisodeListOrder.TITLE);
                this.startActivity(episodeDetailIntent);
            }
        }
    }

    private void showSyncingScreen() {
        this.dataLoadFailed = false;

        this.noConnectionTextView.setVisibility(View.GONE);
        this.retryLaterTextView.setVisibility(View.GONE);

        this.contentImageBackground.setBackgroundResource(R.drawable.splash_syncing_animation);
        this.startAnimation();

        ProgressBar progressBar = (ProgressBar) findViewById(R.id.loading_progress);
        progressBar.setVisibility(View.VISIBLE);
    }

    private void showErrorScreen() {
        this.dataLoadFailed = true;

        if (this.isLargeScreen()) {
            this.noConnectionTextView.setText(R.string.no_connection_retry_later);
            this.noConnectionTextView.setVisibility(View.VISIBLE);
        } else {
            this.noConnectionTextView.setVisibility(View.VISIBLE);
            this.retryLaterTextView.setVisibility(View.VISIBLE);
        }

        this.contentImageBackground.setBackgroundResource(R.drawable.splash_error_animation);
        this.startAnimation();

        ProgressBar progressBar = (ProgressBar) findViewById(R.id.loading_progress);
        progressBar.setVisibility(View.GONE);
    }

    public void onClickVisitMemoryAlpha(View view) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://memory-alpha.fandom.com/wiki/Portal:Main"));
        this.startActivity(browserIntent);
    }

    public void onClickVisitStapi(View view) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://stapi.co"));
        this.startActivity(browserIntent);
    }

    public void onClickVisitTvmaze(View view) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tvmaze.com"));
        this.startActivity(browserIntent);
    }

    public void onClickVisitArcTouch(View view) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("http://arctouch.com"));
        this.startActivity(browserIntent);
    }

    private Runnable minimumTimeWaiter = new Runnable() {
        @Override
        public void run() {
            minimumDisplayTimeElapsed = true;
            maybeFinish();
        }
    };

    private class LoadEpisodesAsyncTask extends TrekAsyncTask<Void, Boolean> {

        @Override
        protected Boolean doInBackground(Void... params) throws Exception {
            getTrekService().loadAllEpisodes();
            return Boolean.TRUE;
        }

        @Override
        protected void onPostExecute(Boolean result) {
            loading = false;
            dataLoaded = Boolean.TRUE.equals(result);
            dataLoadFailed = !dataLoaded;

            if (!dataLoaded) {
                showErrorScreen();
                return;
            }

            showSyncingScreen();
            maybeFinish();
        }

        @Override
        protected void onError(Exception exception) {
            Log.e(TAG, "Could not load the bundled episode catalogue", exception);
            loading = false;
            dataLoaded = false;
            dataLoadFailed = true;
            showErrorScreen();
        }

    }

}
