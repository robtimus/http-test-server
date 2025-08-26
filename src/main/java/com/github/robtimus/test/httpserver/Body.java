/*
 * Body.java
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
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * A representation of a request or response body.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public abstract sealed class Body permits InMemoryBody, ProvidedBody {

    private final Optional<ContentType> contentType;
    private final OptionalLong contentLength;
    private final Optional<String> contentEncoding;
    private final boolean chunked;

    Body(Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, boolean chunked) {
        this.contentType = contentType;
        this.contentLength = contentLength;
        this.contentEncoding = contentEncoding;
        this.chunked = chunked;
    }

    /**
     * Returns the content.
     *
     * @return An input stream containing the content.
     * @throws IOException If an I/O error occurs.
     */
    public abstract InputStream content() throws IOException;

    /**
     * Returns the content as base64.
     *
     * @param encoder The base64 encoder to use.
     * @return The content as base64.
     * @throws NullPointerException If the given base64 encoder is {@code null}.
     * @throws IOException If an I/O error occurs.
     */
    public abstract String content(Base64.Encoder encoder) throws IOException;

    /**
     * Converts the content and returns the result.
     *
     * @param <R> The type of the conversion result.
     * @param <X> The type of exception that can be thrown.
     * @param converter The {@link ContentConverter} to use for converting the content.
     * @return The converted content.
     * @throws NullPointerException If the given {@link ContentConverter} is {@code null}.
     * @throws IOException If an I/O error occurs.
     * @throws X If the content could not be converted.
     */
    public <R, X extends Exception> R content(ContentConverter<? extends R, X> converter) throws IOException, X {
        try (InputStream content = content()) {
            return converter.convert(content);
        }
    }

    /**
     * Returns the content as a string. It will use the content type's charset if available, otherwise UTF-8.
     *
     * @return The content as a string.
     * @throws IOException If an I/O error occurs.
     */
    public String contentString() throws IOException {
        Charset charset = contentType.flatMap(ContentType::charset)
                .orElse(UTF_8);
        return contentString(charset);
    }

    abstract String contentString(Charset charset) throws IOException;

    abstract void writeTo(OutputStream outputStream) throws IOException;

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
     * Returns whether the transfer encoding should be set to {@code chunked}.
     *
     * @return {@code true} if the transfer encoding should be set to {@code chunked}, or {@code false} otherwise.
     */
    public boolean isChunked() {
        return chunked;
    }

    /**
     * Creates a new body with the same settings as this object but a different content length.
     *
     * @param contentLength The content length for the new body.
     * @return The created body.
     * @throws IllegalArgumentException If the given content length is negative.
     */
    public Body withContentLength(long contentLength) {
        if (contentLength < 0) {
            throw new IllegalArgumentException(contentLength + " < 0");
        }
        return copy(contentType, OptionalLong.of(contentLength), contentEncoding, chunked);
    }

    /**
     * Creates a new body with the same settings as this object but no content length.
     *
     * @return The created body.
     */
    public Body withoutContentLength() {
        return copy(contentType, OptionalLong.empty(), contentEncoding, chunked);
    }

    /**
     * Creates a new body with the same settings as this object but a different content encoding.
     *
     * @param contentEncoding The content encoding for the new body.
     * @return The created body.
     * @throws NullPointerException If the given content encoding is {@code null}.
     */
    public Body withContentEncoding(String contentEncoding) {
        return copy(contentType, contentLength, Optional.of(contentEncoding), chunked);
    }

    /**
     * Creates a new body with the same settings as this object but no content encoding.
     *
     * @return The created body.
     */
    public Body withoutContentEncoding() {
        return copy(contentType, contentLength, Optional.empty(), chunked);
    }

    /**
     * Creates a new body with the same settings as this object but a different value for {@link #isChunked()}.
     *
     * @param chunked The value for {@link #isChunked()}.
     * @return The created body.
     */
    public Body chunked(boolean chunked) {
        return copy(contentType, contentLength, contentEncoding, chunked);
    }

    abstract Body copy(Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, boolean chunked);

    /**
     * Creates a body with the content taken from a string. The content type's charset, if available, will be used to convert the string to bytes.
     * If the content type has no charset, UTF-8 will be used.
     *
     * @param content The string containing the content for the body.
     * @param contentType The content type for the body.
     * @return The created body.
     * @throws NullPointerException If the given content or content type is {@code null}.
     */
    public static Body fromString(String content, ContentType contentType) {
        Charset charset = contentType.charset().orElse(UTF_8);
        byte[] contentBytes = content.getBytes(charset);

        return fromSharedBytes(contentBytes, contentType);
    }

    /**
     * Creates a body with the content taken from zero or more bytes.
     *
     * @param content An array containing the content for the body.
     * @param contentType The content type for the body.
     * @return The created body.
     * @throws NullPointerException If the given content or content type is {@code null}.
     */
    public static Body fromBytes(byte[] content, ContentType contentType) {
        byte[] contentCopy = content.clone();
        Objects.requireNonNull(contentType);

        return fromSharedBytes(contentCopy, contentType);
    }

    /**
     * Creates a body with the content taken from a resource.
     *
     * @param c The class to use for loading the resource.
     * @param resource The name of the resource.
     * @param contentType The content type for the body.
     * @return The created body.
     * @throws NullPointerException If the given class, resource name or content type is {@code null}.
     * @throws FileNotFoundException If the resource could not be found.
     * @throws IOException If an I/O error occurs.
     */
    public static Body fromResource(Class<?> c, String resource, ContentType contentType) throws IOException {
        try (InputStream inputStream = c.getResourceAsStream(resource)) {
            if (inputStream == null) {
                throw new FileNotFoundException(String.format("Could not find resource '%s' for %s", resource, c));
            }
            return fromInputStream(inputStream, contentType);
        }
    }

    /**
     * Creates a body with the content taken from an {@link InputStream}.
     * The returned body has no ties to the given {@link InputStream}, which should be closed after this method returns.
     *
     * @param inputStream An {@link InputStream} containing the content for the body.
     * @param contentType The content type for the body.
     * @return The created body.
     * @throws NullPointerException If the given {@link InputStream} or content type is {@code null}.
     * @throws IOException If an I/O error occurs.
     */
    public static Body fromInputStream(InputStream inputStream, ContentType contentType) throws IOException {
        Objects.requireNonNull(contentType);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        inputStream.transferTo(outputStream);
        return fromSharedBytes(outputStream.toByteArray(), contentType);
    }

    /**
     * Creates a body with the content provided by a {@link ContentProvider}.
     *
     * @param contentProvider The {@link ContentProvider} that will provide the content for the body.
     * @param contentType The content type for the body.
     * @return The created body.
     * @throws NullPointerException If the given {@link ContentProvider} or content type is {@code null}.
     */
    public static Body providedBy(ContentProvider contentProvider, ContentType contentType) {
        Objects.requireNonNull(contentProvider);
        Objects.requireNonNull(contentType);

        return new ProvidedBody(contentProvider, Optional.ofNullable(contentType), OptionalLong.empty(), Optional.empty(), false);
    }

    /**
     * Creates a body with as body the reason phrase for an HTTP status code.
     *
     * @param statusCode The HTTP status code for which to use the reason phrase as body.
     * @return An {@link Optional} describing the created body,
     *         or {@link Optional#empty()} if the reason phrase for the given status code could not be determined.
     */
    public static Optional<Body> forStatusCode(int statusCode) {
        return StatusCode.reasonPhrase(statusCode)
                .map(reason -> fromString(reason, ContentType.TEXT_PLAIN));
    }

    private static Body fromSharedBytes(byte[] content, ContentType contentType) {
        return new InMemoryBody(content, Optional.of(contentType), OptionalLong.of(content.length), Optional.empty(), false);
    }

    /**
     * A converter for the content of a body.
     *
     * @author Rob Spoor
     * @param <R> The type of the conversion result.
     * @param <X> The type of exception that can be thrown.
     */
    @FunctionalInterface
    public interface ContentConverter<R, X extends Exception> {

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
    }
}
