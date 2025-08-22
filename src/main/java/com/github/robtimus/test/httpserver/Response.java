/*
 * Response.java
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

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * A representation of an HTTP response.
 *
 * @author Rob Spoor
 */
public interface Response {

    /**
     * Sets the status code. This method will also set the reason phrase, if available.
     *
     * @implSpec This method calls {@link #statusCode(int, String)} with the given status code and a {@code null} reason phrase.
     * @param statusCode The status code to set.
     * @return This object.
     */
    default Response statusCode(int statusCode) {
        String reasonPhrase = StatusCode.reasonPhrase(statusCode).orElse(null);
        return statusCode(statusCode, reasonPhrase);
    }

    /**
     * Sets the status code and the reason phrase.
     *
     * @param statusCode The status code to set.
     * @param reasonPhrase The reason phrase to set.
     *                     If {@code null} or {@link String#isBlank() blank}, a default reason phrase will be used, if available.
     * @return This object.
     * @see StatusCode#reasonPhrase(int)
     */
    Response statusCode(int statusCode, String reasonPhrase);

    /**
     * Returns the status code.
     *
     * @return The status code; 200 if not {@linkplain #statusCode(int) set} yet.
     */
    int statusCode();

    /**
     * Returns the reason phrase.
     *
     * @return An {@link Optional} describing the reason phrase, or {@link Optional#empty()} if not set yet.
     */
    Optional<String> reasonPhrase();

    /**
     * Adds a response header.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    Response addHeader(String name, String value);

    /**
     * Adds a response header.
     *
     * @implSpec This method uses {@link Integer#toString(int)} to turn the value to a string, then calls {@link #addHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    default Response addHeader(String name, int value) {
        return addHeader(name, Integer.toString(value));
    }

    /**
     * Adds a response header.
     *
     * @implSpec This method uses {@link Long#toString(long)} to turn the value to a string, then calls {@link #addHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    default Response addHeader(String name, long value) {
        return addHeader(name, Long.toString(value));
    }

    /**
     * Adds a response header.
     *
     * @implSpec This method uses {@link DateTimeFormatter#RFC_1123_DATE_TIME} to turn the value to a string, then calls
     *           {@link #addHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    default Response addHeader(String name, ZonedDateTime value) {
        return addHeader(name, DateTimeFormatter.RFC_1123_DATE_TIME.format(value));
    }

    /**
     * Sets a response header. Unlike {@link #addHeader(String, String)}, this method will ensure there will be exactly one value for the given header
     * after this method completes successfully.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    Response setHeader(String name, String value);

    /**
     * Adds a response header. Unlike {@link #addHeader(String, int)}, this method will ensure there will be exactly one value for the given header
     * after this method completes successfully.
     *
     * @implSpec This method uses {@link Integer#toString(int)} to turn the value to a string, then calls {@link #setHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    default Response setHeader(String name, int value) {
        return setHeader(name, Integer.toString(value));
    }

    /**
     * Adds a response header. Unlike {@link #addHeader(String, long)}, this method will ensure there will be exactly one value for the given header
     * after this method completes successfully.
     *
     * @implSpec This method uses {@link Long#toString(long)} to turn the value to a string, then calls {@link #setHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    default Response setHeader(String name, long value) {
        return setHeader(name, Long.toString(value));
    }

    /**
     * Adds a response header. Unlike {@link #addHeader(String, ZonedDateTime)}, this method will ensure there will be exactly one value for the given
     * header after this method completes successfully.
     *
     * @implSpec This method uses {@link DateTimeFormatter#RFC_1123_DATE_TIME} to turn the value to a string, then calls
     *           {@link #setHeader(String, String)}.
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    default Response setHeader(String name, ZonedDateTime value) {
        return setHeader(name, DateTimeFormatter.RFC_1123_DATE_TIME.format(value));
    }

    /**
     * Removes all response headers with the given name.
     *
     * @param name The name of the response headers to remove.
     * @return This object.
     */
    Response removeHeaders(String name);

    /**
     * Removes all response headers.
     *
     * @return This object.
     */
    Response removeHeaders();

    /**
     * Returns the response headers.
     *
     * @return The response headers.
     */
    Headers headers();

    /**
     * Sets the response body.
     *
     * @param body The response body to set.
     * @return This object.
     */
    Response body(Body body);

    /**
     * Returns the response body.
     *
     * @return An {@link Optional} describing the response body, or {@link Optional#empty()} if no response body is present.
     */
    Optional<Body> body();
}
