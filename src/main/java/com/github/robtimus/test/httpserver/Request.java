/*
 * Request.java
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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * A representation of an HTTP request.
 *
 * @author Rob Spoor
 */
public interface Request {

    /**
     * Returns the HTTP method.
     *
     * @return The HTTP method.
     */
    String method();

    /**
     * Returns the request URI.
     *
     * @return The request URI.
     */
    URI uri();

    /**
     * Returns the scheme.
     *
     * @return An {@link Optional} describing the scheme, or {@link Optional#empty()} if no scheme is present.
     */
    Optional<String> scheme();

    /**
     * Returns the host name.
     *
     * @return An {@link Optional} describing the host name, or {@link Optional#empty()} if no host name is present.
     */
    Optional<String> hostName();

    /**
     * Returns the port.
     *
     * @return An {@link OptionalInt} describing the port, or {@link OptionalInt#empty()} if no port is present.
     */
    OptionalInt port();

    /**
     * Returns the path.
     *
     * @return The path.
     */
    String path();

    /**
     * Returns the result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     * This result allows retrieving values for any capturing groups defined in the path pattern without having to parse the path.
     *
     * @return The result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     */
    PathMatchResult pathMatchResult();

    /**
     * Returns the query parameters.
     *
     * @return The query parameters.
     */
    Parameters queryParameters();

    /**
     * Returns the request headers.
     *
     * @return The request headers.
     */
    Headers headers();

    /**
     * Returns the request body.
     *
     * @return An {@link Optional} describing the request body, or {@link Optional#empty()} if no request body is present.
     */
    Optional<Body> body();

    /**
     * Returns the remote address of the client or last proxy that sent the request.
     *
     * @return An {@link Optional} describing the the remote address, or {@link Optional#empty()} if no remote address is present.
     */
    Optional<String> remoteAddress();

    /**
     * A representation of a request body.
     *
     * @author Rob Spoor
     */
    sealed interface Body permits RawBody, UrlEncodedFormBody {

        /**
         * Returns the content type.
         *
         * @return An {@link Optional} describing the content type, or {@link Optional#empty()} if no content type is available.
         */
        Optional<ContentType> contentType();

        /**
         * Returns the content length.
         *
         * @return An {@link OptionalLong} describing the content length, or {@link OptionalLong#empty()} if no content length is available.
         */
        OptionalLong contentLength();

        /**
         * Returns the content encoding.
         *
         * @return An {@link Optional} describing the content encoding, or {@link Optional#empty()} if no content encoding is available.
         */
        Optional<String> contentEncoding();

        /**
         * Returns the transfer encoding.
         *
         * @return An {@link Optional} describing the transfer encoding, or {@link Optional#empty()} if no transfer encoding is available.
         */
        Optional<String> transferEncoding();
    }

    /**
     * A representation of a raw, unprocessed request body.
     *
     * @author Rob Spoor
     */
    sealed interface RawBody extends Body permits InMemoryBody {

        /**
         * Returns the content.
         *
         * @return An input stream containing the content.
         * @throws IOException If an I/O error occurs.
         */
        InputStream content() throws IOException;

        /**
         * Returns the content as base64.
         *
         * @param encoder The base64 encoder to use.
         * @return The content as base64.
         * @throws NullPointerException If the given base64 encoder is {@code null}.
         * @throws IOException If an I/O error occurs.
         */
        String content(Base64.Encoder encoder) throws IOException;

        /**
         * Converts the content and returns the result.
         *
         * @implSpec This method calls {@link #content()}, then provides its result to the given {@link ContentConverter}.
         * @param <R> The type of the conversion result.
         * @param <X> The type of exception that can be thrown.
         * @param converter The {@link ContentConverter} to use for converting the content.
         * @return The converted content.
         * @throws NullPointerException If the given {@link ContentConverter} is {@code null}.
         * @throws IOException If an I/O error occurs.
         * @throws X If the content could not be converted.
         */
        default <R, X extends Exception> R content(ContentConverter<? extends R, X> converter) throws IOException, X {
            try (InputStream content = content()) {
                return converter.convert(content);
            }
        }

        /**
         * Returns the content as a string. It will use the content type's charset if available, otherwise UTF-8.
         *
         * @implSpec This method extracts the charset from the {@linkplain #contentType() content type}, defaulting to UTF-8,
         *           then calls {@link #contentString(Charset)}.
         * @return The content as a string.
         * @throws IOException If an I/O error occurs.
         */
        default String contentString() throws IOException {
            Charset charset = contentType()
                    .flatMap(ContentType::charset)
                    .orElse(UTF_8);
            return contentString(charset);
        }

        /**
         * Returns the content as a string.
         *
         * @param charset The charset to use.
         * @return The content as a string.
         * @throws NullPointerException If the given charset is {@code null}.
         * @throws IOException If an I/O error occurs.
         */
        String contentString(Charset charset) throws IOException;

        /**
         * A converter for the content of a request body.
         *
         * @author Rob Spoor
         * @param <R> The type of the conversion result.
         * @param <X> The type of exception that can be thrown.
         */
        @FunctionalInterface
        interface ContentConverter<R, X extends Exception> {

            /**
             * Converts the content of the given {@link InputStream}.
             *
             * @param inputStream The {@link InputStream} with the content to convert.
             * @return The conversion result.
             * @throws NullPointerException If the given {@link InputStream} is {@code null}.
             * @throws X If the content could not be converted.
             */
            R convert(InputStream inputStream) throws X;
        }
    }

    /**
     * A representation of an {@code application/x-www-form-urlencoded} body.
     *
     * @author Rob Spoor
     */
    final class UrlEncodedFormBody extends AbstractBody implements Body {

        private final Parameters parameters;
        private final InMemoryBody inMemoryBody;

        UrlEncodedFormBody(byte[] content,
                           Optional<ContentType> contentType,
                           OptionalLong contentLength,
                           Optional<String> contentEncoding,
                           Optional<String> transferEncoding) throws IOException {

            super(contentType, contentLength, contentEncoding, transferEncoding);

            this.inMemoryBody = new InMemoryBody(content, contentType, contentLength, contentEncoding, transferEncoding);

            this.parameters = Parameters.parse(inMemoryBody.contentString());
        }

        /**
         * Returns the form parameters.
         *
         * @return The form parameters.
         */
        public Parameters parameters() {
            return parameters;
        }

        /**
         * Returns this body as a raw body.
         *
         * @return This body as a raw body.
         */
        public RawBody asRawBody() {
            return inMemoryBody;
        }
    }
}
