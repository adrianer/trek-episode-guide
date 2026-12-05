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
package io.github.adrianer.trekepisodeguide.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A deliberately tiny, process-local event bus. All callbacks are delivered on
 * the thread that posted the event (the app only posts from the main thread).
 * There is no reflection, no dependency on greenrobot EventBus and no implicit
 * lifecycle handling; listeners must unregister themselves.
 */
public final class TrekEventBus {

    public interface Listener<T> {
        void onEvent(T event);
    }

    private static final TrekEventBus INSTANCE = new TrekEventBus();

    private final Map<Class<?>, List<Listener<?>>> listeners = new HashMap<Class<?>, List<Listener<?>>>();
    private final Map<Class<?>, Object> stickyEvents = new HashMap<Class<?>, Object>();

    private TrekEventBus() {
    }

    public static TrekEventBus getDefault() {
        return INSTANCE;
    }

    public synchronized <T> void register(Class<T> eventType, Listener<T> listener) {
        List<Listener<?>> eventListeners = this.listeners.get(eventType);
        if (eventListeners == null) {
            eventListeners = new ArrayList<Listener<?>>();
            this.listeners.put(eventType, eventListeners);
        }
        if (!eventListeners.contains(listener)) {
            eventListeners.add(listener);
        }

        Object stickyEvent = this.stickyEvents.get(eventType);
        if (stickyEvent != null) {
            listener.onEvent(eventType.cast(stickyEvent));
        }
    }

    public synchronized <T> void unregister(Class<T> eventType, Listener<T> listener) {
        List<Listener<?>> eventListeners = this.listeners.get(eventType);
        if (eventListeners != null) {
            eventListeners.remove(listener);
            if (eventListeners.isEmpty()) {
                this.listeners.remove(eventType);
            }
        }
    }

    public void post(Object event) {
        List<Listener<?>> eventListeners;
        synchronized (this) {
            List<Listener<?>> registered = this.listeners.get(event.getClass());
            if (registered == null || registered.isEmpty()) {
                return;
            }
            eventListeners = new ArrayList<Listener<?>>(registered);
        }

        for (Listener<?> listener : eventListeners) {
            deliver(listener, event);
        }
    }

    public synchronized <T> void postSticky(T event) {
        this.stickyEvents.put(event.getClass(), event);
    }

    public synchronized <T> void removeStickyEvent(Class<T> eventType) {
        this.stickyEvents.remove(eventType);
    }

    @SuppressWarnings("unchecked")
    private static <T> void deliver(Listener<T> listener, Object event) {
        listener.onEvent((T) event);
    }

}
