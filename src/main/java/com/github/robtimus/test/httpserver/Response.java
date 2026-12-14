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
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;
import org.eclipse.jetty.http.HttpFields;
import org.eclipse.jetty.http.HttpHeader;

/**
 * A representation of an HTTP response.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Response {

    private final org.eclipse.jetty.server.Request jettyRequest;
    private final org.eclipse.jetty.server.Response jettyResponse;
    private final StatusCode defaultStatusCode;
    private final Headers headers;
    private Optional<Body> body;

    Response(org.eclipse.jetty.server.Request jettyRequest, org.eclipse.jetty.server.Response jettyResponse, StatusCode defaultStatusCode) {
        this.jettyRequest = jettyRequest;
        this.jettyResponse = jettyResponse;
        this.defaultStatusCode = defaultStatusCode;
        this.headers = new Headers(jettyResponse.getHeaders());
        this.body = Optional.empty();

        setStatusCode(defaultStatusCode);
    }

    /**
     * Sets the status code.
     *
     * @param statusCode The status code to set.
     * @return This object.
     */
    public Response setStatusCode(int statusCode) {
        jettyResponse.setStatus(statusCode);
        return this;
    }

    /**
     * Sets the status code.
     *
     * @param statusCode The status code to set.
     * @return This object.
     * @throws NullPointerException If the given status code is {@code null}.
     */
    public Response setStatusCode(StatusCode statusCode) {
        return setStatusCode(statusCode.value());
    }

    /**
     * Returns the status code.
     *
     * @return The status code; 200 if not {@linkplain #setStatusCode(int) set} yet.
     */
    public int statusCode() {
        return jettyResponse.getStatus();
    }

    /**
     * Adds a response header.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    public Response addHeader(String name, String value) {
        jettyResponse.getHeaders().add(name, value);
        return this;
    }

    /**
     * Adds a response header.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    public Response addHeader(String name, int value) {
        return addHeader(name, Integer.toString(value));
    }

    /**
     * Adds a response header.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    public Response addHeader(String name, long value) {
        return addHeader(name, Long.toString(value));
    }

    /**
     * Adds a response header.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    public Response addHeader(String name, ZonedDateTime value) {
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
    public Response setHeader(String name, String value) {
        jettyResponse.getHeaders().put(name, value);
        return this;
    }

    /**
     * Adds a response header. Unlike {@link #addHeader(String, int)}, this method will ensure there will be exactly one value for the given header
     * after this method completes successfully.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    public Response setHeader(String name, int value) {
        return setHeader(name, Integer.toString(value));
    }

    /**
     * Adds a response header. Unlike {@link #addHeader(String, long)}, this method will ensure there will be exactly one value for the given header
     * after this method completes successfully.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name is {@code null}.
     */
    public Response setHeader(String name, long value) {
        return setHeader(name, Long.toString(value));
    }

    /**
     * Adds a response header. Unlike {@link #addHeader(String, ZonedDateTime)}, this method will ensure there will be exactly one value for the given
     * header after this method completes successfully.
     *
     * @param name The header name.
     * @param value The header value.
     * @return This object.
     * @throws NullPointerException If the given name or value is {@code null}.
     */
    public Response setHeader(String name, ZonedDateTime value) {
        return setHeader(name, DateTimeFormatter.RFC_1123_DATE_TIME.format(value));
    }

    /**
     * Removes all response headers with the given name.
     *
     * @apiNote Deleting the {@code Date} header is not possible. Attempting to delete it will instead default back to its original value.
     * @param name The name of the response headers to remove.
     * @return This object.
     */
    public Response removeHeaders(String name) {
        jettyResponse.getHeaders().remove(name);
        return this;
    }

    /**
     * Removes all response headers.
     *
     * @apiNote Deleting the {@code Date} header is not possible. Attempting to delete it will instead default back to its original value.
     * @return This object.
     */
    public Response removeHeaders() {
        jettyResponse.getHeaders().clear();
        return this;
    }

    /**
     * Adds a cookie. This will also add an {@code Expires} header with the epoch as value, unless an {@code Expires} header is already present.
     *
     * @param cookie The cookie to add.
     * @return This object.
     * @throws NullPointerException If the given cookie is {@code null}.
     */
    public Response addCookie(Cookie cookie) {
        Objects.requireNonNull(cookie);

        // Jetty's Response.addCookie method ignores any custom Expires value; add a header manually
        HttpFields.Mutable jettyHeaders = jettyResponse.getHeaders();
        jettyHeaders.add(HttpHeader.SET_COOKIE, cookie.toString());

        if (!jettyHeaders.contains(HttpHeader.EXPIRES)) {
            jettyHeaders.add(HttpHeader.EXPIRES, DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.EPOCH.atZone(ZoneOffset.UTC)));
        }
        return this;
    }

    /**
     * Adds a cookie. This will also add an {@code Expires} header with the epoch as value, unless an {@code Expires} header is already present.
     *
     * @param cookieBuilder The cookie builder for the cookie to add.
     * @return This object.
     * @throws NullPointerException If the given cookie builder is {@code null}.
     */
    public Response addCookie(Cookie.Builder cookieBuilder) {
        return addCookie(cookieBuilder.build());
    }

    /**
     * Returns the response headers.
     *
     * @return The response headers.
     */
    public Headers headers() {
        return headers;
    }

    /**
     * Sets the response body.
     *
     * @param body The response body to set.
     * @return This object.
     */
    public Response setBody(Body body) {
        this.body = Optional.ofNullable(body);
        return this;
    }

    /**
     * Sets the response body.
     *
     * @param bodyBuilder The response body builder for the body to set.
     * @return This object.
     * @throws NullPointerException If the given response body builder is {@code null}.
     */
    public Response setBody(Body.Builder bodyBuilder) {
        return setBody(bodyBuilder.build());
    }

    /**
     * Removes the response body.
     *
     * @return This object.
     */
    public Response removeBody() {
        return setBody((Body) null);
    }

    /**
     * Returns the response body.
     *
     * @return An {@link Optional} describing the response body, or {@link Optional#empty()} if no response body is present.
     */
    public Optional<Body> body() {
        return body;
    }

    /**
     * Resets the response to its original state.
     */
    public void reset() {
        setStatusCode(defaultStatusCode);
        removeHeaders();
        removeBody();
    }

    @Override
    public String toString() {
        // This uses Response.Body.toString if a body has been set
        return jettyResponse.getStatus() + body.map(": %s"::formatted).orElse("");
    }

    void flush() throws IOException {
        Body currentBody = body.orElse(null);
        if (currentBody != null) {
            HttpFields.Mutable responseHeaders = jettyResponse.getHeaders();
            currentBody.contentType().ifPresent(contentType -> responseHeaders.put(HttpHeader.CONTENT_TYPE, contentType.toString()));
            currentBody.contentLength().ifPresent(contentLength -> responseHeaders.put(HttpHeader.CONTENT_LENGTH, Long.toString(contentLength)));
            currentBody.contentEncoding().ifPresent(contentEncoding -> responseHeaders.put(HttpHeader.CONTENT_ENCODING, contentEncoding));
            currentBody.transferEncoding().ifPresent(transferEncoding -> responseHeaders.put(HttpHeader.TRANSFER_ENCODING, transferEncoding));
            try (OutputStream outputStream = org.eclipse.jetty.server.Response.asBufferedOutputStream(jettyRequest, jettyResponse)) {
                currentBody.writeTo(outputStream);
                outputStream.flush();
            }
        }
    }

    /**
     * A representation of a response body.
     *
     * @author Rob Spoor
     */
    public abstract static sealed class Body {

        private final Optional<ContentType> contentType;
        private final OptionalLong contentLength;
        private final Optional<String> contentEncoding;
        private final Optional<String> transferEncoding;

        Body(Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, Optional<String> transferEncoding) {
            this.contentType = contentType;
            this.contentLength = contentLength;
            this.contentEncoding = contentEncoding;
            this.transferEncoding = transferEncoding;
        }

        /**
         * Returns the content type.
         *
         * @return An {@link Optional} describing the content type, or {@link Optional#empty()} if no content type is available.
         */
        public Optional<ContentType> contentType() {
            return contentType;
        }

        /**
         * Returns the content length.
         *
         * @return An {@link OptionalLong} describing the content length, or {@link OptionalLong#empty()} if no content length is available.
         */
        public OptionalLong contentLength() {
            return contentLength;
        }

        /**
         * Returns the content encoding.
         *
         * @return An {@link Optional} describing the content encoding, or {@link Optional#empty()} if no content encoding is available.
         */
        public Optional<String> contentEncoding() {
            return contentEncoding;
        }

        /**
         * Returns the transfer encoding.
         *
         * @return An {@link Optional} describing the transfer encoding, or {@link Optional#empty()} if no transfer encoding is available.
         */
        public Optional<String> transferEncoding() {
            return transferEncoding;
        }

        /**
         * Writes the content for the body to an {@link OutputStream}.
         *
         * @param outputStream The {@link OutputStream} to write to.
         * @throws NullPointerException If the given {@link OutputStream} is {@code null}.
         * @throws IOException If an I/O error occurs.
         */
        public abstract void writeTo(OutputStream outputStream) throws IOException;

        /**
         * Returns a new response body that encodes the content of this response body.
         * It will have the same {@linkplain #contentType() ContentEncoder type} and {@linkplain #transferEncoding() transfer encoding},
         * but its {@linkplain #contentLength() content length} is {@linkplain ContentEncoder#encodedContentLength(long) determined} by the given
         * content encoder, and its {@linkplain #contentEncoding() content encoding} will be non-empty and end with the given content encoder's
         * {@linkplain ContentEncoder#encoding() encoding}.
         *
         * @param contentEncoder The {@link ContentEncoder} to use.
         * @return A new response body that encodes the content of this response body.
         * @throws NullPointerException If the given {@link ContentEncoder} is {@code null}.
         */
        public Body encodeWith(ContentEncoder contentEncoder) {
            Objects.requireNonNull(contentEncoder);

            return new EncodedBody(this, contentEncoder);
        }

        @Override
        public String toString() {
            return "contentType=" + contentType().map(ContentType::toString).orElse("<unknown>")
                    + ", contentLength=" + (contentLength().isPresent() ? Long.toString(contentLength().getAsLong()) : "<unknown>");
        }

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
        public static Builder fromString(String content, ContentType contentType) {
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
        public static Builder fromBytes(byte[] content, ContentType contentType) {
            byte[] contentCopy = content.clone();

            return fromSharedBytes(contentCopy, Optional.of(contentType));
        }

        /**
         * Creates a response body builder with the content taken from a resource.
         *
         * @apiNote The resource's content is loaded into memory in order to determine the content length for bodies.
         * @param c The class to use for loading the resource.
         * @param resource The name of the resource.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given class, resource name or content type is {@code null}.
         * @throws FileNotFoundException If the resource could not be found.
         * @throws IOException If an I/O error occurs.
         */
        public static Builder fromResource(Class<?> c, String resource, ContentType contentType) throws IOException {
            try (InputStream inputStream = c.getResourceAsStream(resource)) {
                if (inputStream == null) {
                    throw new FileNotFoundException("Could not find resource '%s' for %s".formatted(resource, c));
                }
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                inputStream.transferTo(outputStream);
                return fromSharedBytes(outputStream.toByteArray(), Optional.of(contentType));
            }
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
         * Creates a response body builder with the content taken from a file.
         *
         * @apiNote The file's size is read when this method is called. If the file's contents are modified afterwards this will not reflect in any
         *          response body created by the returned builder.
         * @param file The file.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given file or content type is {@code null}.
         * @throws NoSuchFileException If the file does not exist.
         * @throws IOException If the file's size cannot be determined.
         */
        public static Builder fromFile(Path file, ContentType contentType) throws IOException {
            Objects.requireNonNull(file);
            Objects.requireNonNull(contentType);

            ContentProvider contentProvider = outputStream -> Files.copy(file, outputStream);

            long size = Files.size(file);

            return providedBy(contentProvider, contentType)
                    .withContentLength(size);
        }

        /**
         * Creates a response body builder with the content provided by a {@link ContentProvider}.
         *
         * @param contentProvider The {@link ContentProvider} that will provide the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given {@link ContentProvider} or content type is {@code null}.
         */
        public static Builder providedBy(ContentProvider contentProvider, ContentType contentType) {
            Objects.requireNonNull(contentProvider);

            Optional<ContentType> optionalContentType = Optional.of(contentType);

            return new Builder((contentLength, contentEncoding, transferEncoding) -> new ProvidedBody(contentProvider,
                                                                                                      optionalContentType,
                                                                                                      contentLength,
                                                                                                      contentEncoding,
                                                                                                      transferEncoding));
        }

        /**
         * Creates a response body builder with the content provided by an {@link InputStream}.
         * This method is an alias for {@link #providedBy(ContentProvider, ContentType)} to prevent any possible ambiguity when using lambdas or
         * method references.
         *
         * @param contentProvider The {@link ContentProvider} that will provide the content for bodies created by the created response body builder.
         * @param contentType The content type for bodies created by the created response body builder.
         * @return The created response body builder.
         * @throws NullPointerException If the given {@link ContentProvider} or content type is {@code null}.
         */
        public static Builder providedByInputStream(ContentProvider.AsInputStream contentProvider, ContentType contentType) {
            return providedBy(contentProvider, contentType);
        }

        /**
         * Returns a response body builder based on a raw request body. This will copy the request's {@linkplain Request.RawBody#content() content},
         * {@linkplain Request.RawBody#contentType() content type}, {@linkplain Request.RawBody#contentLength() content length} and
         * {@linkplain Request.RawBody#contentEncoding() content encoding}, but not the
         * {@linkplain Request.RawBody#transferEncoding() transfer encoding}.
         *
         * @param rawReqestBody The raw request body to base the response body on.
         * @return A response body based on a raw request body.
         * @throws NullPointerException If the given raw request body is {@code null}.
         */
        public static Builder fromRawRequestBody(Request.RawBody rawReqestBody) {
            Objects.requireNonNull(rawReqestBody);

            return new Builder((contentLength, contentEncoding, transferEncoding) -> new RawContentBody(rawReqestBody.content(),
                                                                                                        rawReqestBody.contentType(),
                                                                                                        contentLength,
                                                                                                        contentEncoding,
                                                                                                        transferEncoding))
                    .withContentLength(rawReqestBody.contentLength())
                    .withContentEncoding(rawReqestBody.contentEncoding());
        }

        /**
         * Creates a body with as body the reason phrase for an HTTP status code.
         *
         * @param statusCode The HTTP status code for which to use the reason phrase as body.
         * @return An {@link Optional} describing the created body,
         *         or {@link Optional#empty()} if the reason phrase for the given status code could not be determined.
         */
        public static Optional<Body> forStatusCode(int statusCode) {
            return StatusCode.ofValue(statusCode)
                    .map(Body::forStatusCode);
        }

        /**
         * Creates a body with as body the reason phrase for an HTTP status code.
         *
         * @param statusCode The HTTP status code for which to use the reason phrase as body.
         * @return The created body.
         */
        public static Body forStatusCode(StatusCode statusCode) {
            return fromString(statusCode.reasonPhrase(), ContentType.TEXT_PLAIN)
                    .build();
        }

        /**
         * A provider for the content of a body.
         *
         * @author Rob Spoor
         */
        @FunctionalInterface
        public interface ContentProvider {

            /**
             * Writes the content to an {@link OutputStream}.
             *
             * @param outputStream The {@link OutputStream} to write the content to.
             * @throws IOException If an I/O error occurs.
             */
            void writeTo(OutputStream outputStream) throws IOException;

            /**
             * A provider for the content of a body as an {@link InputStream}.
             *
             * @author Rob Spoor
             */
            @FunctionalInterface
            interface AsInputStream extends ContentProvider {

                /**
                 * Creates a new {@link InputStream}.
                 *
                 * @return The created {@link InputStream}.
                 * @throws IOException If an I/O error occurs.
                 */
                InputStream openStream() throws IOException;

                /**
                 * {@inheritDoc}
                 *
                 * @implSpec This implementation will call {@link #openStream()}, transfer the contents to the given {@link OutputStream}, and close
                 *           the created {@link InputStream}.
                 */
                @Override
                default void writeTo(OutputStream outputStream) throws IOException {
                    try (InputStream inputStream = openStream()) {
                        inputStream.transferTo(outputStream);
                    }
                }
            }
        }

        /**
         * An object for encoding content of response bodies.
         *
         * @author Rob Spoor
         */
        public abstract static class ContentEncoder {

            /** A content encoder that encodes using {@code gzip}. */
            public static final ContentEncoder GZIP = new ContentEncoder("gzip") {

                @Override
                public OutputStream encode(OutputStream outputStream) throws IOException {
                    return new GZIPOutputStream(outputStream);
                }

                @Override
                public OptionalLong encodedContentLength(long contentLength) {
                    return OptionalLong.empty();
                }
            };

            /** A content encoder that encodes using the {@code deflate} compression algorithm. */
            public static final ContentEncoder DEFLATE = new ContentEncoder("deflate") {

                @Override
                public OutputStream encode(OutputStream outputStream) throws IOException {
                    return new DeflaterOutputStream(outputStream);
                }

                @Override
                public OptionalLong encodedContentLength(long contentLength) {
                    return OptionalLong.empty();
                }
            };

            private final String encoding;

            /**
             * Creates a new content encoder.
             *
             * @param encoding The encoding to use for {@link Body#contentEncoding()}.
             * @throws NullPointerException If the given encoding is {@code null}.
             * @throws IllegalArgumentException If the given encoding is {@linkplain String#isBlank() blank}.
             */
            protected ContentEncoder(String encoding) {
                if (encoding.isBlank()) {
                    throw new IllegalArgumentException("Encoding is blank");
                }
                this.encoding = encoding;
            }

            /**
             * Returns the encoding to use for {@link Body#contentEncoding()}.
             *
             * @return The encoding to use for {@link Body#contentEncoding()}.
             */
            public String encoding() {
                return encoding;
            }

            /**
             * Wraps an {@link OutputStream} for encoding data.
             * <p>
             * The returned {@link OutputStream} should close the given {@link OutputStream} when it is closed.
             *
             * @param outputStream The {@link OutputStream} to wrap.
             * @return A wrapper around the given {@link OutputStream} that encodes data written to it.
             * @throws NullPointerException If the given {@link OutputStream} is {@code null}.
             * @throws IOException If an I/O error occurs.
             */
            public abstract OutputStream encode(OutputStream outputStream) throws IOException;

            /**
             * Calculates the new content length after encoding if possible.
             * Most content encoders will simply return {@link OptionalLong#empty()}, but for some algorithms the length can be calculated based on
             * the original content length. For instance, a Base64 content encoder could return {@code ceiling(contentLength * 4 / 3)}.
             *
             * @param contentLength The original, non-negative content length.
             * @return An {@link OptionalLong} describing the content length after encoding,
             *         or {@link OptionalLong#empty()} if it could not be determined without actually encoding any content.
             */
            public abstract OptionalLong encodedContentLength(long contentLength);
        }

        /**
         * A builder for response bodies. It allows specifying optional values like the content length and content encoding.
         *
         * @author Rob Spoor
         */
        public static final class Builder {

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

            private Builder withContentLength(OptionalLong contentLength) {
                this.contentLength = contentLength;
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

            private Builder withContentEncoding(Optional<String> contentEncoding) {
                this.contentEncoding = contentEncoding;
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

    static final class RawContentBody extends Body {

        private final RawContent content;

        RawContentBody(RawContent content,
                       Optional<ContentType> contentType,
                       OptionalLong contentLength,
                       Optional<String> contentEncoding,
                       Optional<String> transferEncoding) {

            super(contentType, contentLength, contentEncoding, transferEncoding);
            this.content = content;
        }

        @Override
        public void writeTo(OutputStream outputStream) throws IOException {
            content.writeTo(outputStream);
        }
    }

    private static final class ProvidedBody extends Body {

        private final ContentProvider contentProvider;

        ProvidedBody(ContentProvider contentProvider,
                Optional<ContentType> contentType,
                OptionalLong contentLength,
                Optional<String> contentEncoding,
                Optional<String> transferEncoding) {

            super(contentType, contentLength, contentEncoding, transferEncoding);
            this.contentProvider = contentProvider;
        }

        @Override
        public void writeTo(OutputStream outputStream) throws IOException {
            // The output stream is not owned by us, so we should not let the content provider potentially close it
            try (OutputStream noCloseOutputStream = new NoCloseOutputStreamWrapper(outputStream)) {
                contentProvider.writeTo(noCloseOutputStream);
            }
        }
    }

    private static final class EncodedBody extends Body {

        private final Body delegate;
        private final ContentEncoder contentEncoder;

        private EncodedBody(Body delegate, ContentEncoder contentEncoder) {
            super(delegate.contentType,
                    contentLength(delegate, contentEncoder),
                    contentEncoding(delegate, contentEncoder),
                    delegate.transferEncoding);

            this.delegate = delegate;
            this.contentEncoder = contentEncoder;
        }

        private static OptionalLong contentLength(Body delegate, ContentEncoder contentEncoder) {
            return delegate.contentLength.isPresent()
                    ? contentEncoder.encodedContentLength(delegate.contentLength.getAsLong())
                    : OptionalLong.empty();
        }

        private static Optional<String> contentEncoding(Body delegate, ContentEncoder contentEncoder) {
            return delegate.contentEncoding
                    .map(encoding -> encoding + ", " + contentEncoder.encoding)
                    .or(() -> Optional.of(contentEncoder.encoding));
        }

        @Override
        public void writeTo(OutputStream outputStream) throws IOException {
            // The output stream is not owned by us, so we should not let the content provider potentially close it
            try (OutputStream noCloseOutputStream = new NoCloseOutputStreamWrapper(outputStream);
                    OutputStream encoderOutputStream = contentEncoder.encode(noCloseOutputStream)) {

                delegate.writeTo(encoderOutputStream);
            }
        }
    }
}
