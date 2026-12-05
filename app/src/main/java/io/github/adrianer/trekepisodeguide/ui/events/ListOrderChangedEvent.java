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

import io.github.adrianer.trekepisodeguide.model.EpisodeListOrder;

/**
 * Posted after the list has been reloaded for another sort order.
 */
public final class ListOrderChangedEvent {

    private final EpisodeListOrder listOrder;

    public ListOrderChangedEvent(EpisodeListOrder listOrder) {
        this.listOrder = listOrder;
    }

    public EpisodeListOrder getListOrder() {
        return this.listOrder;
    }

}
