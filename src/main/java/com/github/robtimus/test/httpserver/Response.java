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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * A representation of an HTTP response.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public interface Response {

    /**
     * Sets the status code.
     *
     * @param statusCode The status code to set.
     * @return This object.
     */
    Response setStatusCode(int statusCode);

    /**
     * Returns the status code.
     *
     * @return The status code; 200 if not {@linkplain #setStatusCode(int) set} yet.
     */
    int statusCode();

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
    Response setBody(Body body);

    /**
     * Sets the response body.
     *
     * @implSpec This method calls {@link #setBody(Body)} with the result of calling {@link Body.Builder#build() bodyBuilder.build()}.
     * @param bodyBuilder The response body builder for the body to set.
     * @return This object.
     * @throws NullPointerException If the given response body builder is {@code null}.
     */
    default Response setBody(Body.Builder bodyBuilder) {
        return setBody(bodyBuilder.build());
    }

    /**
     * Removes the response body.
     *
     * @implSpec This method calls {@link #setBody(Body)} with a {@code null} body.
     * @return This object.
     */
    default Response removeBody() {
        return setBody((Body) null);
    }

    /**
     * Returns the response body.
     *
     * @return An {@link Optional} describing the response body, or {@link Optional#empty()} if no response body is present.
     */
    Optional<Body> body();

    /**
     * A representation of a response body.
     *
     * @author Rob Spoor
     */
    sealed interface Body permits RawContentBody, ProvidedBody {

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

        /**
         * Writes the content for the body to an {@link OutputStream}.
         *
         * @param outputStream The {@link OutputStream} to write to.
         * @throws NullPointerException If the given {@link OutputStream} is {@code null}.
         * @throws IOException If an I/O error occurs.
         */
        void writeTo(OutputStream outputStream) throws IOException;

        /**
         * Creates a response body builder with the content taken from a string.
         * The content type's charset, if available, will be used to convert the string to bytes.
         * If the content type has no charset, UTF-8 will be used.
         *
         * @param content The string containing the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given content or content type is {@code null}.
         */
        static Builder fromString(String content, ContentType contentType) {
            Charset charset = contentType.charset().orElse(UTF_8);
            byte[] contentBytes = content.getBytes(charset);

            return fromSharedBytes(contentBytes, Optional.of(contentType));
        }

        /**
         * Creates a response body builder with the content taken from zero or more bytes.
         *
         * @param content An array containing the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given content or content type is {@code null}.
         */
        static Builder fromBytes(byte[] content, ContentType contentType) {
            byte[] contentCopy = content.clone();

            return fromSharedBytes(contentCopy, Optional.of(contentType));
        }

        /**
         * Creates a response body builder with the content taken from a resource.
         *
         * @param c The class to use for loading the resource.
         * @param resource The name of the resource.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given class, resource name or content type is {@code null}.
         * @throws FileNotFoundException If the resource could not be found.
         * @throws IOException If an I/O error occurs.
         */
        static Builder fromResource(Class<?> c, String resource, ContentType contentType) throws IOException {
            try (InputStream inputStream = c.getResourceAsStream(resource)) {
                if (inputStream == null) {
                    throw new FileNotFoundException("Could not find resource '%s' for %s".formatted(resource, c));
                }
                return fromInputStream(inputStream, contentType);
            }
        }

        /**
         * Creates a response body builder with the content taken from an {@link InputStream}.
         * The returned response body builder has no ties to the given {@link InputStream}, which should be closed after this method returns.
         *
         * @param inputStream An {@link InputStream} containing the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given {@link InputStream} or content type is {@code null}.
         * @throws IOException If an I/O error occurs.
         */
        static Builder fromInputStream(InputStream inputStream, ContentType contentType) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            inputStream.transferTo(outputStream);
            return fromSharedBytes(outputStream.toByteArray(), Optional.of(contentType));
        }

        private static Builder fromSharedBytes(byte[] content, Optional<ContentType> contentType) {
            Charset defaultCharset = contentType
                    .flatMap(ContentType::charset)
                    .orElse(UTF_8);
            RawContent rawContent = RawContent.fromBytes(content, defaultCharset);

            return new Builder((contentLength, contentEncoding, transferEncoding) -> new RawContentBody(rawContent,
                                                                                                        contentType,
                                                                                                        contentLength,
                                                                                                        contentEncoding,
                                                                                                        transferEncoding))
                    .withContentLength(content.length);
        }

        /**
         * Creates a response body builder with the content provided by a {@link ContentProvider}.
         *
         * @param contentProvider The {@link ContentProvider} that will provide the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given {@link ContentProvider} or content type is {@code null}.
         */
        static Builder providedBy(ContentProvider contentProvider, ContentType contentType) {
            Objects.requireNonNull(contentProvider);

            Optional<ContentType> optionalContentType = Optional.of(contentType);

            return new Builder((contentLength, contentEncoding, transferEncoding) -> new ProvidedBody(contentProvider,
                                                                                                      optionalContentType,
                                                                                                      contentLength,
                                                                                                      contentEncoding,
                                                                                                      transferEncoding));
        }

        /**
         * Returns a response body based on a raw request body.
         *
         * @param rawReqestBody The raw request body to base the response body on.
         * @return A response body based on a raw request body.
         * @throws NullPointerException If the given raw request body is {@code null}.
         */
        static Body fromRawRequestBody(Request.RawBody rawReqestBody) {
            return new RawContentBody(rawReqestBody.content(),
                                      rawReqestBody.contentType(),
                                      rawReqestBody.contentLength(),
                                      rawReqestBody.contentEncoding(),
                                      rawReqestBody.transferEncoding());
        }

        /**
         * Creates a body with as body the reason phrase for an HTTP status code.
         *
         * @param statusCode The HTTP status code for which to use the reason phrase as body.
         * @return An {@link Optional} describing the created body,
         *         or {@link Optional#empty()} if the reason phrase for the given status code could not be determined.
         */
        static Optional<Body> forStatusCode(int statusCode) {
            return StatusCode.reasonPhrase(statusCode)
                    .map(reason -> fromString(reason, ContentType.TEXT_PLAIN))
                    .map(Builder::build);
        }

        /**
         * A provider for the content of a body.
         *
         * @author Rob Spoor
         */
        @FunctionalInterface
        interface ContentProvider {

            /**
             * Writes the content to an {@link OutputStream}.
             *
             * @param outputStream The {@link OutputStream} to write the content to.
             * @throws IOException If an I/O error occurs.
             */
            void writeTo(OutputStream outputStream) throws IOException;
        }

        /**
         * A builder for response bodies. It allows specifying optional values like the content length and content encoding.
         *
         * @author Rob Spoor
         */
        final class Builder {

            private final Factory factory;
            private OptionalLong contentLength;
            private Optional<String> contentEncoding;
            private Optional<String> transferEncoding;

            private Builder(Factory factory) {
                this.factory = factory;
                this.contentLength = OptionalLong.empty();
                this.contentEncoding = Optional.empty();
                this.transferEncoding = Optional.empty();
            }

            /**
             * Sets the content length for created response bodies.
             *
             * @param contentLength The content length for created response bodies.
             * @return This object.
             * @throws IllegalArgumentException If the given content length is negative.
             */
            public Builder withContentLength(long contentLength) {
                if (contentLength < 0) {
                    throw new IllegalArgumentException(contentLength + " < 0");
                }
                this.contentLength = OptionalLong.of(contentLength);
                return this;
            }

            /**
             * Removes the content length for created response bodies.
             *
             * @return This object.
             */
            public Builder withoutContentLength() {
                this.contentLength = OptionalLong.empty();
                return this;
            }

            /**
             * Sets the content encoding for created response bodies.
             *
             * @param contentEncoding The content encoding for created response bodies.
             * @return This object.
             * @throws NullPointerException If the given content encoding is {@code null}.
             */
            public Builder withContentEncoding(String contentEncoding) {
                this.contentEncoding = Optional.of(contentEncoding);
                return this;
            }

            /**
             * Removes the content encoding for created response bodies.
             *
             * @return This object.
             */
            public Builder withoutContentEncoding() {
                this.contentEncoding = Optional.empty();
                return this;
            }

            /**
             * Sets the transfer encoding for created response bodies.
             *
             * @param transferEncoding The transfer encoding for created response bodies.
             * @return This object.
             * @throws NullPointerException If the given transfer encoding is {@code null}.
             */
            public Builder withTransferEncoding(String transferEncoding) {
                this.transferEncoding = Optional.of(transferEncoding);
                return this;
            }

            /**
             * Removes the transfer encoding for created response bodies.
             *
             * @return This object.
             */
            public Builder withoutTransferEncoding() {
                this.transferEncoding = Optional.empty();
                return this;
            }

            /**
             * Sets the transfer encoding for created response bodies to {@code chunked}.
             *
             * @return This object.
             */
            public Builder chunked() {
                return withTransferEncoding("chunked");
            }

            /**
             * Creates a new body with the setting from this builder.
             *
             * @return The created body.
             */
            public Body build() {
                return factory.create(contentLength, contentEncoding, transferEncoding);
            }

            private interface Factory {

                Body create(OptionalLong contentLength,
                            Optional<String> contentEncoding,
                            Optional<String> transferEncoding);
            }
        }
    }
}
