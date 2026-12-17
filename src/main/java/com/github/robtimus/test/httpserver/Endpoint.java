/*
 * Endpoint.java
 * Copyright 2025 Rob Spoor
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.github.robtimus.test.httpserver;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * An endpoint for an {@link HttpTestServer}.
 *
 * @author Rob Spoor
 * @param pathPattern The {@linkplain #pathPattern() path pattern} for the new endpoint.
 * @param requestHandler The {@linkplain #requestHandler() request handler} for the new endpoint.
 */
public record Endpoint(Pattern pathPattern, RequestHandler requestHandler) {

    /**
     * Creates a new endpoint.
     *
     * @param pathPattern The {@linkplain #pathPattern() path pattern} for the new endpoint.
     * @param requestHandler The {@linkplain #requestHandler() request handler} for the new endpoint.
     */
    public Endpoint {
        Objects.requireNonNull(pathPattern);
        Objects.requireNonNull(requestHandler);
    }

    /**
     * An object containing additional configuration for {@link Endpoint} instances.
     *
     * @author Rob Spoor
     */
    public static final class Config {

        /**
         * The minimum priority for use with {@link #priority(int)}.
         * This constant can be used to configure priorities slightly higher than the minimum, e.g. {@code MIN_PRIORITY + 10}.
         */
        public static final int MIN_PRIORITY = Integer.MIN_VALUE;

        /**
         * The maximum priority for use with {@link #priority(int)}.
         * This constant can be used to configure priorities slightly lower than the maximum, e.g. {@code MAX_PRIORITY - 10}.
         */
        public static final int MAX_PRIORITY = Integer.MAX_VALUE;

        /**
         * The default priority for use with {@link #priority(int)}.
         * This constant can be used to configure priorities slightly higher or lower than the default, e.g. {@code DEFAULT_PRIORITY + 10}.
         */
        public static final int DEFAULT_PRIORITY = 0;

        private int priority = DEFAULT_PRIORITY;

        Config() {
        }

        int priority() {
            return priority;
        }

        /**
         * Sets the priority for the endpoint. This value is used in case a request's path matches the
         * {@linkplain Endpoint#pathPattern() path pattern} of multiple endpoints.
         *
         * @param priority The priority to set. Higher values mean higher priorities.
         * @return This object.
         * @see HttpTestServer#addEndpoint(Endpoint, Consumer)
         */
        public Config priority(int priority) {
            this.priority = priority;
            return this;
        }

        /**
         * Sets the {@linkplain #priority(int) priority} for the endpoint to {@link #MIN_PRIORITY}.
         *
         * @return This object.
         */
        public Config minPriority() {
            return priority(MIN_PRIORITY);
        }

        /**
         * Sets the {@linkplain #priority(int) priority} for the endpoint to {@link #MAX_PRIORITY}.
         *
         * @return This object.
         */
        public Config maxPriority() {
            return priority(MAX_PRIORITY);
        }
    }
}
