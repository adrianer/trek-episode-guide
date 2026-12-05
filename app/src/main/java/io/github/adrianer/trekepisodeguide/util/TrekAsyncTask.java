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

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.os.Handler;
import android.os.Looper;

/**
 * Small replacement for the async task helper that used to come from the
 * AppGlu SDK. Background work is executed on a shared pool and the callbacks
 * are always delivered on the main thread.
 */
public abstract class TrekAsyncTask<Params, Result> {

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(
            Math.max(2, Runtime.getRuntime().availableProcessors()));

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile boolean cancelled;

    protected void onPreExecute() {
    }

    protected abstract Result doInBackground(Params... params) throws Exception;

    protected void onPostExecute(Result result) {
    }

    protected void onError(Exception exception) {
    }

    @SafeVarargs
    @SuppressWarnings("unchecked")
    public final void execute(final Params... params) {
        onPreExecute();

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Result result = doInBackground(params);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!cancelled) {
                                onPostExecute(result);
                            }
                        }
                    });
                } catch (final Exception exception) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!cancelled) {
                                onError(exception);
                            }
                        }
                    });
                }
            }
        });
    }

    public void cancel() {
        this.cancelled = true;
    }

}
