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
package io.github.adrianer.trekepisodeguide.ui.gallery;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.ProgressBar;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.ui.AbstractTrekFragment;
import io.github.adrianer.trekepisodeguide.util.StringUtils;
import io.github.adrianer.trekepisodeguide.util.TrekImageLoader;

public class ImageGalleryItemFragment extends AbstractTrekFragment {

    public static final String IMAGE_URL_EXTRA = "ImageGalleryItemFragment.IMAGE_URL_EXTRA";

    private String urlToDownLoad;

    private ImageView imageView;
    private ProgressBar progressBar;
    private View placeholderView;

    public ImageGalleryItemFragment() {

    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getArguments() != null && getArguments().containsKey(IMAGE_URL_EXTRA)) {
            this.urlToDownLoad = getArguments().getString(IMAGE_URL_EXTRA);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedState) {
        View view = inflater.inflate(R.layout.image_gallery_item_fragment, null);

        this.imageView = (ImageView) view.findViewById(R.id.image_view);
        this.progressBar = (ProgressBar) view.findViewById(R.id.progress_bar);
        this.placeholderView = (View) view.findViewById(R.id.placeholder_view);

        this.downloadToImageViewInBackground();

        return view;
    }

    private void downloadToImageViewInBackground() {
        if (StringUtils.isEmpty(urlToDownLoad)) {
            progressBar.setVisibility(View.GONE);
            placeholderView.setVisibility(View.VISIBLE);
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        placeholderView.setVisibility(View.GONE);
        imageView.setImageDrawable(null);

        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        final int smallerSize = Math.min(displayMetrics.heightPixels, displayMetrics.widthPixels);

        TrekImageLoader.get(getActivity()).load(urlToDownLoad, smallerSize, smallerSize,
                TrekImageLoader.ScaleType.FIT_CENTER, new TrekImageLoader.Callback() {
                    @Override
                    public void onImageLoaded(Bitmap bitmap) {
                        imageView.setImageBitmap(bitmap);
                        progressBar.setVisibility(View.GONE);
                        placeholderView.setVisibility(View.GONE);
                        fadeInThumbnail();
                    }

                    @Override
                    public void onImageFailed() {
                        imageView.setImageDrawable(null);
                        progressBar.setVisibility(View.GONE);
                        placeholderView.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void fadeInThumbnail() {
        Activity activity = getActivity();
        if (activity != null) {
            Animation fadeInAnimation = AnimationUtils.loadAnimation(activity, R.anim.fade_in);
            imageView.startAnimation(fadeInAnimation);
        }
    }

}
