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
package io.github.adrianer.trekepisodeguide.ui.events;

/**
 * Posted when the detail pager has selected another episode. It is sticky so
 * that a list fragment which is created later can catch up with the pager.
 */
public final class EpisodePageSelectedEvent {

    private final int episodeId;

    public EpisodePageSelectedEvent(int episodeId) {
        this.episodeId = episodeId;
    }

    public int getEpisodeId() {
        return this.episodeId;
    }

}
