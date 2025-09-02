/*
 * Header.java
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

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A representation of an HTTP header.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Header {

    private static final Pattern COMMA_SPLIT_PATTERN = Pattern.compile("\\s*,\\s*");

    private final String name;
    private final String lowerCaseName;
    private final String value;

    /**
     * Creates a new header.
     *
     * @param name The header name.
     * @param value The header value.
     * @throws NullPointerException If the given header name or value is {@code null}.
     */
    public Header(String name, String value) {
        this.name = Objects.requireNonNull(name);
        this.value = Objects.requireNonNull(value);

        this.lowerCaseName = name.toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the header name.
     *
     * @return The header name.
     */
    public String name() {
        return name;
    }

    /**
     * Returns the header value.
     *
     * @return The header value.
     */
    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || o.getClass() != getClass()) {
            return false;
        }
        Header other = (Header) o;
        return lowerCaseName.equals(other.lowerCaseName)
                && value.equals(other.value);
    }

    @Override
    public int hashCode() {
        int result = 17;
        result = 31 * result + lowerCaseName.hashCode();
        result = 31 * result + value.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return name + ": " + value;
    }

    /**
     * Splits a possibly comma-separated header value into its separate parts. Each part will not start or end with whitespace.
     *
     * @param value The header value to split.
     * @return A stream with the separate header value parts.
     */
    public static Stream<String> splitValue(String value) {
        Objects.requireNonNull(value);
        return COMMA_SPLIT_PATTERN.splitAsStream(value);
    }
}
