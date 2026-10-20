/*
 * HttpBinUris.java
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

package com.github.robtimus.test.httpserver.httpbin;

import static java.nio.charset.StandardCharsets.UTF_8;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import com.github.robtimus.test.httpserver.Header;
import com.github.robtimus.test.httpserver.Parameter;
import com.github.robtimus.test.httpserver.StatusCode;

/**
 * A factory for URIs to endpoints similar to those of <a href="https://httpbin.org/">https://httpbin.org/</a>.
 * URLs created by this class will match those used for endpoints returned by {@link HttpBinEndpoints}.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpBinUris {

    private static final Parameter[] NO_PARAMETERS = {};

    private HttpBinUris() {
    }

    // HTTP Methods

    /**
     * Returns a URI for {@link HttpBinEndpoints#delete()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#delete()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI delete(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/delete", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#get()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#get()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI get(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/get", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#patch()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#patch()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI patch(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/patch", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#post()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#post()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI post(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/post", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#put()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#put()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI put(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/put", parameters);
    }

    // Auth

    /**
     * Returns a URI for {@link HttpBinEndpoints#basicAuth()}.
     *
     * @param baseUri The base URI for the URI.
     * @param user The expected user name.
     * @param passwd The expected password.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#basicAuth()}.
     * @throws NullPointerException If the given base URI, user name or password is {@code null}.
     */
    public static URI basicAuth(URI baseUri, String user, String passwd) {
        Objects.requireNonNull(user);
        Objects.requireNonNull(passwd);
        return addPath(baseUri, "/basic-auth/" + user + "/" + passwd);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#bearer()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#bearer()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI bearer(URI baseUri) {
        return addPath(baseUri, "/bearer");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#hiddenBasicAuth()}.
     *
     * @param baseUri The base URI for the URI.
     * @param user The expected user name.
     * @param passwd The expected password.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#hiddenBasicAuth()}.
     * @throws NullPointerException If the given base URI, user name or password is {@code null}.
     */
    public static URI hiddenBasicAuth(URI baseUri, String user, String passwd) {
        Objects.requireNonNull(user);
        Objects.requireNonNull(passwd);
        return addPath(baseUri, "/hidden-basic-auth/" + user + "/" + passwd);
    }

    // Status codes

    /**
     * Returns a URI for {@link HttpBinEndpoints#status()}.
     *
     * @param baseUri The base URI for the URI.
     * @param code The status code to return.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#status()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI status(URI baseUri, int code) {
        return addPath(baseUri, "/status/" + code);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#status()}.
     *
     * @param baseUri The base URI for the URI.
     * @param code The status code to return.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#status()}.
     * @throws NullPointerException If the given base URI or status code is {@code null}.
     */
    public static URI status(URI baseUri, StatusCode code) {
        return status(baseUri, code.value());
    }

    // Request inspection

    /**
     * Returns a URI for {@link HttpBinEndpoints#headers()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#headers()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI headers(URI baseUri) {
        return addPath(baseUri, "/headers");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#ip()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#ip()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI ip(URI baseUri) {
        return addPath(baseUri, "/ip");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#userAgent()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#userAgent()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI userAgent(URI baseUri) {
        return addPath(baseUri, "/user-agent");
    }

    // Response inspection

    /**
     * Returns a URI for {@link HttpBinEndpoints#cache()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#cache()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI cache(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/cache", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#cacheControl()}.
     *
     * @param baseUri The base URI for the URI.
     * @param value The maximum cache-control age in seconds.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#cacheControl()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI cacheControl(URI baseUri, int value, Parameter... parameters) {
        return addPath(baseUri, "/cache/" + value, parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#eTag()}.
     *
     * @param baseUri The base URI for the URI.
     * @param eTag The ETag value to check against.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#eTag()}.
     * @throws NullPointerException If the given base URI or ETag value is {@code null}.
     */
    public static URI eTag(URI baseUri, String eTag, Parameter... parameters) {
        Objects.requireNonNull(eTag);
        return addPath(baseUri, "/etag/" + eTag, parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#responseHeaders()}.
     *
     * @param baseUri The base URI for the URI.
     * @param headers The headers to add as query parameters.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#responseHeaders()}.
     * @throws NullPointerException If the given base URI or any of the given headers is {@code null}.
     */
    public static URI responseHeaders(URI baseUri, Header... headers) {
        StringBuilder uri = new StringBuilder()
                .append(baseUri)
                .append("/response-headers");
        char separator = '?';
        for (Header header : headers) {
            uri.append(separator);
            uri.append(URLEncoder.encode(header.name(), UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(header.value(), UTF_8));
            separator = '&';
        }
        return URI.create(uri.toString());
    }

    // Response formats

    /**
     * Returns a URI for {@link HttpBinEndpoints#deflate()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#deflate()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI deflate(URI baseUri) {
        return addPath(baseUri, "/deflate");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#deny()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#deny()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI deny(URI baseUri) {
        return addPath(baseUri, "/deny");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#utf8Encoding()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#utf8Encoding()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI utf8Encoding(URI baseUri) {
        return addPath(baseUri, "/encoding/utf8");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#gzip()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#gzip()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI gzip(URI baseUri) {
        return addPath(baseUri, "/gzip");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#html()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#html()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI html(URI baseUri) {
        return addPath(baseUri, "/html");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#json()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#json()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI json(URI baseUri) {
        return addPath(baseUri, "/json");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#robotsTxt()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#robotsTxt()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI robotsTxt(URI baseUri) {
        return addPath(baseUri, "/robots.txt");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#xml()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#xml()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI xml(URI baseUri) {
        return addPath(baseUri, "/xml");
    }

    // Dynamic data

    /**
     * Returns a URI for {@link HttpBinEndpoints#base64()}.
     *
     * @param baseUri The base URI for the URI.
     * @param value The base64-encoded string to decode.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#base64()}.
     * @throws NullPointerException If the given base URI or base64-encoded value is {@code null}.
     */
    public static URI base64(URI baseUri, String value) {
        Objects.requireNonNull(value);
        return addPath(baseUri, "/base64/" + value);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#bytes()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of bytes to generate.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#bytes()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI bytes(URI baseUri, int n) {
        return addPath(baseUri, "/bytes/" + n);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#bytes()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of bytes to generate.
     * @param seed The seed for the random number generator.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#bytes()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI bytes(URI baseUri, int n, long seed) {
        return addPath(baseUri, "/bytes/" + n + "?seed=" + seed);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#delay()}.
     *
     * @param baseUri The base URI for the URI.
     * @param delay The delay in (possibly fractional) seconds.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#delay()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI delay(URI baseUri, double delay, Parameter... parameters) {
        return addPath(baseUri, "/delay/" + delay, parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#drip()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#drip()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI drip(URI baseUri) {
        return addPath(baseUri, "/drip");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#drip()}.
     *
     * @param baseUri The base URI for the URI.
     * @param options Additional options for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#drip()}.
     * @throws NullPointerException If the given base URI or options object is {@code null}.
     */
    public static URI drip(URI baseUri, DripOptions options) {
        StringBuilder uri = new StringBuilder()
                .append(baseUri)
                .append("/drip");

        char separator = '?';
        if (options.duration.isPresent()) {
            uri.append(separator).append("duration=").append(options.duration.getAsDouble());
            separator = '&';
        }
        if (options.numBytes.isPresent()) {
            uri.append(separator).append("numbytes=").append(options.numBytes.getAsInt());
            separator = '&';
        }
        if (options.code.isPresent()) {
            uri.append(separator).append("code=").append(options.code.getAsInt());
            separator = '&';
        }
        if (options.delay.isPresent()) {
            uri.append(separator).append("delay=").append(options.delay.getAsDouble());
        }
        return URI.create(uri.toString());
    }

    /**
     * Options for {@link HttpBinUris#drip(URI, DripOptions)}.
     *
     * @author Rob Spoor
     */
    public static final class DripOptions {

        private OptionalDouble duration = OptionalDouble.empty();
        private OptionalInt numBytes = OptionalInt.empty();
        private OptionalInt code = OptionalInt.empty();
        private OptionalDouble delay = OptionalDouble.empty();

        /**
         * Sets the amount of time in (possibly fractional) seconds over which to drip each byte.
         *
         * @param duration The amount of time over which to drip each byte.
         * @return This object.
         */
        public DripOptions withDuration(double duration) {
            this.duration = OptionalDouble.of(duration);
            return this;
        }

        /**
         * Sets the number of bytes to respond with.
         *
         * @param numBytes The number of bytes to respond with.
         * @return This object.
         */
        public DripOptions withNumBytes(int numBytes) {
            this.numBytes = OptionalInt.of(numBytes);
            return this;
        }

        /**
         * Sets the status code that will be returned.
         *
         * @param code The status code that will be returned
         * @return This object.
         */
        public DripOptions withCode(int code) {
            this.code = OptionalInt.of(code);
            return this;
        }

        /**
         * Sets the amount of time in (possibly fractional) seconds to delay before responding.
         *
         * @param delay The amount of time to delay before responding.
         * @return This object.
         */
        public DripOptions withDelay(double delay) {
            this.delay = OptionalDouble.of(delay);
            return this;
        }
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#links()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of links to generate.
     * @param offset The offset of the current page inside the links.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#links()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI links(URI baseUri, int n, int offset) {
        return addPath(baseUri, "/links/" + n + "/" + offset);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#range()}.
     *
     * @param baseUri The base URI for the URI.
     * @param numBytes The number of bytes to return.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#range()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI range(URI baseUri, int numBytes) {
        return addPath(baseUri, "/range/" + numBytes);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#range()}.
     *
     * @param baseUri The base URI for the URI.
     * @param numBytes The number of bytes to return.
     * @param chunkSize The chunk size.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#range()}.
     * @throws NullPointerException If the given base URI or options object is {@code null}.
     */
    public static URI range(URI baseUri, int numBytes, long chunkSize) {
        return addPath(baseUri, "/range/" + numBytes + "?chunk_size=" + chunkSize);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#streamBytes()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of JSON responses to return.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#streamBytes()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI streamBytes(URI baseUri, int n) {
        return addPath(baseUri, "/stream-bytes/" + n);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#streamBytes()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of JSON responses to return.
     * @param options Additional options for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#streamBytes()}.
     * @throws NullPointerException If the given base URI or options object is {@code null}.
     */
    public static URI streamBytes(URI baseUri, int n, StreamBytesOptions options) {
        StringBuilder uri = new StringBuilder()
                .append(baseUri)
                .append("/stream-bytes/").append(n);

        char separator = '?';
        if (options.seed.isPresent()) {
            uri.append(separator).append("seed=").append(options.seed.getAsLong());
            separator = '&';
        }
        if (options.chunkSize.isPresent()) {
            uri.append(separator).append("chunk_size=").append(options.chunkSize.getAsInt());
        }
        return URI.create(uri.toString());
    }

    /**
     * Options for {@link HttpBinUris#streamBytes(URI, int, StreamBytesOptions)}.
     *
     * @author Rob Spoor
     */
    public static final class StreamBytesOptions {

        private OptionalLong seed = OptionalLong.empty();
        private OptionalInt chunkSize = OptionalInt.empty();

        /**
         * Sets the seed for the random number generator.
         *
         * @param seed The seed for the random number generator.
         * @return This object.
         */
        public StreamBytesOptions withSeed(long seed) {
            this.seed = OptionalLong.of(seed);
            return this;
        }

        /**
         * Sets the chunk size.
         *
         * @param chunkSize The chunk size.
         * @return This object.
         */
        public StreamBytesOptions withChunkSize(int chunkSize) {
            this.chunkSize = OptionalInt.of(chunkSize);
            return this;
        }
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#stream()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of JSON responses to return.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#stream()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI stream(URI baseUri, int n, Parameter... parameters) {
        return addPath(baseUri, "/stream/" + n, parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#uuid()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#uuid()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI uuid(URI baseUri) {
        return addPath(baseUri, "/uuid");
    }

    // Cookies

    /**
     * Returns a URI for {@link HttpBinEndpoints#cookies()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#cookies()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI cookies(URI baseUri) {
        return addPath(baseUri, "/cookies");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#deleteCookies()}.
     *
     * @param baseUri The base URI for the URI.
     * @param names The names of the cookies to delete.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#deleteCookies()}.
     * @throws NullPointerException If the given base URI, the set or any of its elements is {@code null}.
     */
    public static URI deleteCookies(URI baseUri, Set<String> names) {
        List<Parameter> parameters = names.stream()
                .map(name -> new Parameter(name, null))
                .toList();

        return addPath(baseUri, "/cookies/delete", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#setCookies()}.
     *
     * @param baseUri The base URI for the URI.
     * @param cookies The cookies to set, as a map where the keys are the cookie names and the values are the matching cookie values.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#setCookies()}.
     * @throws NullPointerException If the given base URI, the map or any of its keys is {@code null}.
     */
    public static URI setCookies(URI baseUri, Map<String, String> cookies) {
        List<Parameter> parameters = cookies.entrySet()
                .stream()
                .map(e -> new Parameter(e.getKey(), e.getValue()))
                .toList();
        return addPath(baseUri, "/cookies/set", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#setCookie()}.
     *
     * @param baseUri The base URI for the URI.
     * @param name The name for the cookie.
     * @param value The value for the cookie.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#setCookie()}.
     * @throws NullPointerException If the given base URI, name or value is {@code null}.
     */
    public static URI setCookie(URI baseUri, String name, String value) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(value);
        return addPath(baseUri, "/cookies/set/" + name + "/" + value);
    }

    // Images

    /**
     * Returns a URI for {@link HttpBinEndpoints#image()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#image()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI image(URI baseUri) {
        return addPath(baseUri, "/image");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#jpegImage()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#jpegImage()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI jpegImage(URI baseUri) {
        return addPath(baseUri, "/image/jpeg");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#pngImage()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#pngImage()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI pngImage(URI baseUri) {
        return addPath(baseUri, "/image/png");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#svgImage()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#svgImage()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI svgImage(URI baseUri) {
        return addPath(baseUri, "/image/svg");
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#webpImage()}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#webpImage()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI webpImage(URI baseUri) {
        return addPath(baseUri, "/image/webp");
    }

    // Redirects

    /**
     * Returns a URI for {@link HttpBinEndpoints#absoluteRedirect()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of redirects.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#absoluteRedirect()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI absoluteRedirect(URI baseUri, int n) {
        return addPath(baseUri, "/absolute-redirect/" + n);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#redirectTo()}.
     *
     * @param baseUri The base URI for the URI.
     * @param url The URL to redirect to.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#redirectTo()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI redirectTo(URI baseUri, String url) {
        return redirectTo(baseUri, new Parameter("url", url));
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#redirectTo()}.
     *
     * @param baseUri The base URI for the URI.
     * @param url The URL to redirect to.
     * @param statusCode The status code to use.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#redirectTo()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI redirectTo(URI baseUri, String url, int statusCode) {
        return redirectTo(baseUri, new Parameter("url", url), new Parameter("status_code", Integer.toString(statusCode)));
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#redirectTo()}. The URL to redirect to should be sent as parameter {@code url} in an
     * {@code application/x-www-form-urlencoded} body. The status code to use, if applicable, should be sent as parameter {@code status_code}.
     *
     * @param baseUri The base URI for the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#redirectTo()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI redirectTo(URI baseUri) {
        return redirectTo(baseUri, NO_PARAMETERS);
    }

    private static URI redirectTo(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/redirect-to", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#redirect()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of redirects.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#redirect()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI redirect(URI baseUri, int n) {
        return addPath(baseUri, "/redirect/" + n);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#redirect()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of redirects.
     * @param absolute {@code true} to use absolute redirects, or {@code false} to use relative redirects.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#redirect()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI redirect(URI baseUri, int n, boolean absolute) {
        return addPath(baseUri, "/redirect/" + n + "?absolute=" + absolute);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#relativeRedirect()}.
     *
     * @param baseUri The base URI for the URI.
     * @param n The number of redirects.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#relativeRedirect()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI relativeRedirect(URI baseUri, int n) {
        return addPath(baseUri, "/relative-redirect/" + n);
    }

    // Anything

    /**
     * Returns a URI for {@link HttpBinEndpoints#anything()}.
     *
     * @param baseUri The base URI for the URI.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#anything()}.
     * @throws NullPointerException If the given base URI is {@code null}.
     */
    public static URI anything(URI baseUri, Parameter... parameters) {
        return addPath(baseUri, "/anything", parameters);
    }

    /**
     * Returns a URI for {@link HttpBinEndpoints#anything()}.
     *
     * @param baseUri The base URI for the URI.
     * @param anything The suffix for the URI path.
     * @param parameters Any query parameter to add to the URI.
     * @return A URI relative to the base URI for {@link HttpBinEndpoints#anything()}.
     * @throws NullPointerException If the given base URI or path suffix is {@code null}.
     */
    public static URI anything(URI baseUri, String anything, Parameter... parameters) {
        Objects.requireNonNull(anything);
        return addPath(baseUri, "/anything/" + anything, parameters);
    }

    // utility methods

    private static URI addPath(URI baseUri, String path) {
        Objects.requireNonNull(baseUri);
        return URI.create(baseUri + path);
    }

    private static URI addPath(URI baseUri, String path, Parameter... parameters) {
        return addPath(baseUri, path, Arrays.asList(parameters));
    }

    private static URI addPath(URI baseUri, String path, List<Parameter> parameters) {
        Objects.requireNonNull(baseUri);
        StringBuilder uri = new StringBuilder()
                .append(baseUri)
                .append(path);
        addParameters(uri, parameters);
        return URI.create(uri.toString());
    }

    private static void addParameters(StringBuilder uri, List<Parameter> parameters) {
        char separator = '?';
        for (Parameter parameter : parameters) {
            uri.append(separator);
            uri.append(URLEncoder.encode(parameter.name(), UTF_8));
            parameter.value().ifPresent(value -> uri.append('=').append(URLEncoder.encode(value, UTF_8)));
            separator = '&';
        }
    }
}
