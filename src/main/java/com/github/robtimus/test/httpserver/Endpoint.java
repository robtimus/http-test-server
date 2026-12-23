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

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * An endpoint for an {@link HttpTestServer}.
 *
 * @author Rob Spoor
 * @param pathPattern The {@linkplain #pathPattern() path pattern} for the new endpoint.
 * @param requestHandler The {@linkplain #requestHandler() request handler} for the new endpoint.
 */
@SuppressWarnings("nls")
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

    /**
     * A utility class for creating {@linkplain Endpoint#pathPattern() path patterns}.
     *
     * @author Rob Spoor
     */
    public static final class PathPattern {

        private static final String DEFAULT_PARAMETER_REGEX = "[^/]+";

        private PathPattern() {
        }

        /**
         * Creates a {@linkplain Endpoint#pathPattern() path pattern} from a parameterized path.
         * This method is equivalent to calling {@link #ofParameterizedPath(String, Map)} with no parameter regex overrides.
         *
         * @param parameterizedPath The parameterized path from which to create a path pattern.
         * @return A path pattern created from the given parameterized path.
         * @throws NullPointerException If the given parameterized path is {@code null}.
         * @throws IllegalArgumentException If the given parameterized path does not have the correct format.
         * @throws PatternSyntaxException If any parameter name is not valid for use as capturing group names.
         */
        public static Pattern ofParameterizedPath(String parameterizedPath) {
            return ofParameterizedPath(parameterizedPath, Map.of());
        }

        /**
         * Creates a {@linkplain Endpoint#pathPattern() path pattern} from a parameterized path. This path should be a literal path with parameters
         * marked by occurrences of <code>{<em>name</em>}</code>. Each of these parameters will be turned into a named-capturing group in the
         * resulting path pattern, and their values can be read using {@link Request.Path#parameter(String)}.
         * <p>
         * By default, each parameter will be restricted using regex <code>[^/]+</code>. This can be overridden by providing a map entry for each
         * parameter that needs an overridden restricting regex.
         *
         * @param parameterizedPath The parameterized path from which to create a path pattern.
         * @param parameterRegexes A mapping of parameter names to a regex for these parameters.
         * @return A path pattern created from the given parameterized path.
         * @throws NullPointerException If the given parameterized path or map is {@code null}.
         * @throws IllegalArgumentException If the given parameterized path does not have the correct format.
         * @throws PatternSyntaxException If any parameter name is not valid for use as capturing group names,
         *                                or if any parameter regex override is invalid.
         */
        public static Pattern ofParameterizedPath(String parameterizedPath, Map<String, String> parameterRegexes) {
            StringBuilder regex = new StringBuilder();
            int index = 0;
            int indexOfCurlyOpen = parameterizedPath.indexOf('{', index);
            while (indexOfCurlyOpen != -1) {
                int indexOfCurlyClose = parameterizedPath.indexOf('}', indexOfCurlyOpen + 1);
                if (indexOfCurlyClose == -1) {
                    throw new IllegalArgumentException("Unterminated parameter found at index %d".formatted(indexOfCurlyOpen));
                }
                String parameterName = parameterizedPath.substring(indexOfCurlyOpen + 1, indexOfCurlyClose);
                String parameterRegex = getParameterRegex(parameterRegexes, parameterName);

                appendLiteral(regex, parameterizedPath, index, indexOfCurlyOpen);
                regex.append("(?<").append(parameterName).append('>').append(parameterRegex).append(')'); //$NON-NLS-1$

                index = indexOfCurlyClose + 1;
                indexOfCurlyOpen = parameterizedPath.indexOf('{', index);
            }
            appendLiteral(regex, parameterizedPath, index, parameterizedPath.length());

            return Pattern.compile(regex.toString());
        }

        private static String getParameterRegex(Map<String, String> parameterRegexes, String parameterName) {
            String parameterRegex = parameterRegexes.get(parameterName);
            if (parameterRegex == null) {
                return DEFAULT_PARAMETER_REGEX;
            }
            // Compile the parameter regex to ensure it's valid, and will not attempt to interfere with the built regex
            Pattern.compile(parameterRegex);
            return parameterRegex;
        }

        private static void appendLiteral(StringBuilder regex, String parameterizedPath, int start, int end) {
            // The following is based on Pattern.quote but will use the existing StringBuilder.
            // It will also omit unnecessary quoted empty strings (\Q\E).
            int indexOfQuoteEnd = parameterizedPath.indexOf("\\E", start);
            if (indexOfQuoteEnd == -1 || indexOfQuoteEnd >= end) {
                appendSafeLiteral(regex, parameterizedPath, start, end);
                return;
            }

            int index = start;
            do {
                appendSafeLiteral(regex, parameterizedPath, index, indexOfQuoteEnd).append("\\\\E");
                index = indexOfQuoteEnd + 2;
                indexOfQuoteEnd = parameterizedPath.indexOf("\\E", index);
            } while (indexOfQuoteEnd != -1 && indexOfQuoteEnd < end);

            appendSafeLiteral(regex, parameterizedPath, index, end);
        }

        private static StringBuilder appendSafeLiteral(StringBuilder regex, String parameterizedPath, int start, int end) {
            if (start < end) {
                regex.append("\\Q").append(parameterizedPath, start, end).append("\\E");
            }
            return regex;
        }
    }
}
