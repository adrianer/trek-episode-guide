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
package io.github.adrianer.trekepisodeguide.ui.list;

import java.util.List;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.adrianer.trekepisodeguide.R;
import io.github.adrianer.trekepisodeguide.TrekApplication;
import io.github.adrianer.trekepisodeguide.model.Episode;
import io.github.adrianer.trekepisodeguide.model.EpisodeContentRepository;
import io.github.adrianer.trekepisodeguide.model.EpisodeListOrder;
import io.github.adrianer.trekepisodeguide.util.StringUtils;
import io.github.adrianer.trekepisodeguide.util.TrekImageLoader;

public class EpisodeListAdapter extends ArrayAdapter<Episode> {

    private final LayoutInflater layoutInflater;
    private final TrekImageLoader imageLoader;
    private final EpisodeContentRepository contentRepository;

    private EpisodeListOrder listOrder;

    public EpisodeListAdapter(Context context, List<Episode> episodes, EpisodeListOrder listOrder) {
        super(context, R.layout.episode_list_item, episodes);
        this.layoutInflater = LayoutInflater.from(context);
        this.imageLoader = TrekImageLoader.get(context);
        this.contentRepository = ((TrekApplication) context.getApplicationContext())
                .getEpisodeContentRepository();

        this.listOrder = listOrder;
        if (this.listOrder == null) {
            this.listOrder = EpisodeListOrder.TITLE;
        }
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;

        if (convertView == null || convertView.getTag() == null) {
            holder = new ViewHolder();
            convertView = this.layoutInflater.inflate(R.layout.episode_list_item, parent, false);

            holder.thumbnail = (ImageView) convertView.findViewById(R.id.image);
            holder.progress = convertView.findViewById(R.id.progress);
            holder.placeholder = convertView.findViewById(R.id.placeholder);
            holder.title = (TextView) convertView.findViewById(R.id.title);
            holder.bubble = (TextView) convertView.findViewById(R.id.bubble);

            View thumbnailLayout = convertView.findViewById(R.id.thumbnail_layout);
            this.calculateListItemHeight(thumbnailLayout, parent);

            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        Episode episode = this.getItem(position);

        holder.thumbnail.setTag(episode.getCode());
        holder.thumbnail.setImageDrawable(null);
        holder.progress.setVisibility(View.VISIBLE);
        holder.placeholder.setVisibility(View.GONE);
        this.loadPreviewImage(episode, holder.thumbnail, holder.progress, holder.placeholder);

        holder.title.setText(episode.getTitleDisplay());

        if (listOrder == EpisodeListOrder.TITLE) {
            holder.bubble.setText(null);
            holder.bubble.setBackgroundDrawable(null);
        }

        if (listOrder == EpisodeListOrder.STARDATE) {
            holder.bubble.setText(episode.getStardateDisplay());
            holder.bubble.setBackgroundResource(R.drawable.star_date_shape);
        }

        if (listOrder == EpisodeListOrder.AIRDATE) {
            holder.bubble.setText(episode.getAirdateDisplay());
            holder.bubble.setBackgroundResource(R.drawable.air_date_shape);
        }

        return convertView;
    }

    private void calculateListItemHeight(View thumbnailLayout, ViewGroup parent) {
        float screenWidth = parent.getWidth();

        float left = getContext().getResources().getDimension(R.dimen.list_item_margin_left);
        float right = getContext().getResources().getDimension(R.dimen.list_item_margin_right);

        float thumbnailWidth = screenWidth - left - right;
        float thumbnailHeight = (thumbnailWidth * 3) / 4;

        thumbnailLayout.getLayoutParams().height = (int) thumbnailHeight;
    }

    private void loadPreviewImage(final Episode episode, final ImageView imageView,
                                  final View inProgressView, final View placeholderView) {
        final String requestTag = episode.getCode();
        this.contentRepository.loadImageUrls(episode, new EpisodeContentRepository.ImageUrlsCallback() {
            @Override
            public void onImageUrls(List<String> imageUrls) {
                if (!requestTag.equals(imageView.getTag())) {
                    return;
                }
                String url = imageUrls == null || imageUrls.isEmpty() ? null : imageUrls.get(0);
                loadThumbnail(url, imageView, inProgressView, placeholderView);
            }

            @Override
            public void onError() {
                if (requestTag.equals(imageView.getTag())) {
                    imageView.setImageDrawable(null);
                    inProgressView.setVisibility(View.GONE);
                    placeholderView.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void loadThumbnail(final String url, final ImageView imageView,
                               final View inProgressView, final View placeholderView) {
        final String tag = StringUtils.isEmpty(url) ? null : url + "@440x330";

        if (tag != null && tag.equals(imageView.getTag()) && imageView.getDrawable() != null) {
            return;
        }

        imageView.setTag(tag);

        if (StringUtils.isEmpty(url)) {
            imageView.setImageDrawable(null);
            inProgressView.setVisibility(View.GONE);
            placeholderView.setVisibility(View.VISIBLE);
            return;
        }

        imageView.setImageDrawable(null);
        inProgressView.setVisibility(View.VISIBLE);
        placeholderView.setVisibility(View.GONE);

        this.imageLoader.load(url, 440, 330, TrekImageLoader.ScaleType.CENTER_CROP,
                new TrekImageLoader.Callback() {
                    @Override
                    public void onImageLoaded(Bitmap bitmap) {
                        if (tag != null && tag.equals(imageView.getTag())) {
                            imageView.setImageBitmap(bitmap);
                            inProgressView.setVisibility(View.GONE);
                            placeholderView.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onImageFailed() {
                        if (tag != null && tag.equals(imageView.getTag())) {
                            imageView.setImageDrawable(null);
                            inProgressView.setVisibility(View.GONE);
                            placeholderView.setVisibility(View.VISIBLE);
                        }
                    }
                });
    }

    static class ViewHolder {
        ImageView thumbnail;
        View progress;
        View placeholder;
        TextView title;
        TextView bubble;
    }

}
