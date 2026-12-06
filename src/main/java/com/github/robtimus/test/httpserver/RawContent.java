/*
 * RawContent.java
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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * A representation of raw, unprocessed content.
 *
 * @author Rob Spoor
 */
public abstract sealed class RawContent {

    private final Charset defaultCharset;

    private RawContent(Charset defaultCharset) {
        this.defaultCharset = Objects.requireNonNull(defaultCharset);
    }

    /**
     * Returns the content as an {@link InputStream}.
     *
     * @return The content as an {@link InputStream}.
     * @throws IOException If an I/O error occurs.
     */
    public abstract InputStream stream() throws IOException;

    /**
     * Returns the content as base64.
     *
     * @param encoder The base64 encoder to use.
     * @return The content as base64.
     * @throws NullPointerException If the given base64 encoder is {@code null}.
     * @throws IOException If an I/O error occurs.
     */
    public abstract String asBase64(Base64.Encoder encoder) throws IOException;

    /**
     * Converts the content and returns the result.
     *
     * @param <R> The type of the conversion result.
     * @param <X> The type of exception that can be thrown.
     * @param converter The {@link Converter} to use for converting the content.
     * @return The converted content.
     * @throws NullPointerException If the given {@link Converter} is {@code null}.
     * @throws X If the content could not be converted.
     * @throws IOException If an I/O error occurs.
     */
    public abstract <R, X extends Exception> R converted(Converter<? extends R, X> converter) throws X, IOException;

    /**
     * Returns the content as a string. It will use a context-specific default charset if available, otherwise UTF-8.
     *
     * @return The content as a string.
     * @throws IOException If an I/O error occurs.
     */
    public final String asString() throws IOException {
        return asString(defaultCharset);
    }

    /**
     * Returns the content as a string.
     *
     * @param charset The charset to use.
     * @return The content as a string.
     * @throws NullPointerException If the given charset is {@code null}.
     * @throws IOException If an I/O error occurs.
     */
    public abstract String asString(Charset charset) throws IOException;

    /**
     * Returns the size of the content in bytes.
     *
     * @return An {@link OptionalLong} describing the size of the content in bytes, or {@link OptionalLong#empty()} if the size is not available.
     * @throws IOException If an I/O error occurs.
     */
    public abstract OptionalLong byteSize() throws IOException;

    abstract void writeTo(OutputStream outputStream) throws IOException;

    /**
     * A converter for the content of a {@link RawContent} object.
     *
     * @author Rob Spoor
     * @param <R> The type of the conversion result.
     * @param <X> The type of exception that can be thrown.
     */
    @FunctionalInterface
    public interface Converter<R, X extends Exception> {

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

    static RawContent fromBytes(byte[] content, Charset defaultCharset) {
        return new InMemory(content, defaultCharset);
    }

    static RawContent fromString(String s, Charset charset) {
        return fromBytes(s.getBytes(charset), charset);
    }

    private static final class InMemory extends RawContent {

        private final byte[] content;
        private final OptionalLong byteSize;

        private InMemory(byte[] content, Charset defaultCharset) {
            super(defaultCharset);
            this.content = content;
            this.byteSize = OptionalLong.of(content.length);
        }

        @Override
        public InputStream stream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public String asBase64(Base64.Encoder encoder) {
            return encoder.encodeToString(content);
        }

        @Override
        public <R, X extends Exception> R converted(Converter<? extends R, X> converter) throws X {
            return converter.convert(new ByteArrayInputStream(content));
        }

        @Override
        public String asString(Charset charset) {
            return new String(content, charset);
        }

        @Override
        public OptionalLong byteSize() {
            return byteSize;
        }

        @Override
        void writeTo(OutputStream outputStream) throws IOException {
            outputStream.write(content);
        }
    }
}
