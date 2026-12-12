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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import org.eclipse.jetty.http.MultiPartConfig;

/**
 * A representation of raw, unprocessed content.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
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
    public String asBase64(Base64.Encoder encoder) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = stream();
                OutputStream base64Stream = encoder.wrap(outputStream)) {

            inputStream.transferTo(base64Stream);
        }
        return outputStream.toString(UTF_8);
    }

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
    public <R, X extends Exception> R converted(Converter<? extends R, X> converter) throws X, IOException {
        try (InputStream inputStream = stream()) {
            return converter.convert(inputStream);
        }
    }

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
    public String asString(Charset charset) throws IOException {
        Objects.requireNonNull(charset);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = stream()) {
            inputStream.transferTo(outputStream);
        }
        return outputStream.toString(charset);
    }

    /**
     * Returns the size of the content in bytes.
     *
     * @return An {@link OptionalLong} describing the size of the content in bytes, or {@link OptionalLong#empty()} if the size is not available.
     * @throws IOException If an I/O error occurs.
     */
    public abstract OptionalLong byteSize() throws IOException;

    void writeTo(OutputStream outputStream) throws IOException {
        try (InputStream inputStream = stream()) {
            inputStream.transferTo(outputStream);
        }
    }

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
        return new InMemoryContent(content, defaultCharset);
    }

    static RawContent fromString(String s, Charset charset) {
        return fromBytes(s.getBytes(charset), charset);
    }

    private static RawContent fromInputStream(InputStream inputStream, Charset defaultCharset) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        inputStream.transferTo(outputStream);
        return new InMemoryContent(outputStream.toByteArray(), defaultCharset);
    }

    sealed interface Storage {

        Container container();

        sealed interface Container extends Closeable {

            RawContent toRawContent(InputStream inputStream, Charset defaultCharset, OptionalLong contentLength) throws IOException;

            // This interface is not visible so there is no need to transitively require Jetty
            @SuppressWarnings("exports")
            MultiPartConfig.Builder configure(MultiPartConfig.Builder builder);
        }

        static Storage inMemory() {
            return InMemoryStorage.INSTANCE;
        }

        static Storage withBaseDir(Path baseDir, long sizeThreshold) {
            return new FileStorage(baseDir, sizeThreshold);
        }
    }

    private static final class InMemoryStorage implements Storage {

        private static final InMemoryStorage INSTANCE = new InMemoryStorage();

        private final Container container = new Container();

        @Override
        public Storage.Container container() {
            return container;
        }

        private static final class Container implements Storage.Container {

            @Override
            public RawContent toRawContent(InputStream inputStream, Charset defaultCharset, OptionalLong contentLength) throws IOException {
                return RawContent.fromInputStream(inputStream, defaultCharset);
            }

            @Override
            public MultiPartConfig.Builder configure(MultiPartConfig.Builder builder) {
                return builder.maxMemoryPartSize(Long.MAX_VALUE);
            }

            @Override
            public void close() {
                // Nothing needs to be done
            }
        }
    }

    private static final class FileStorage implements Storage {

        private final Path baseDir;
        private final long sizeThreshold;

        private FileStorage(Path baseDir, long sizeThreshold) {
            this.baseDir = baseDir;
            this.sizeThreshold = sizeThreshold;
        }

        @Override
        public Storage.Container container() {
            return new Container();
        }

        private final class Container implements Storage.Container {

            private final List<Path> files = new ArrayList<>();

            @Override
            public RawContent toRawContent(InputStream inputStream, Charset defaultCharset, OptionalLong contentLength) throws IOException {
                BufferedInputStream bufferedInputStream = new BufferedInputStream(inputStream);
                bufferedInputStream.mark(1);
                if (bufferedInputStream.read() == -1) {
                    return RawContent.fromBytes(new byte[0], defaultCharset);
                }
                bufferedInputStream.reset();

                long size = contentLength.orElse(Long.MAX_VALUE);
                if (size < sizeThreshold) {
                    return RawContent.fromInputStream(bufferedInputStream, defaultCharset);
                }
                Path file = Files.createTempFile(baseDir, "raw-content", "");
                files.add(file);
                Files.copy(bufferedInputStream, file, StandardCopyOption.REPLACE_EXISTING);
                return new FileContent(file, defaultCharset);
            }

            @Override
            public MultiPartConfig.Builder configure(MultiPartConfig.Builder builder) {
                return builder.maxMemoryPartSize(sizeThreshold)
                        .useFilesForPartsWithoutFileName(true)
                        .location(baseDir);
            }

            @Override
            public void close() throws IOException {
                FileAction.runFor(files, Files::delete);
                // Jetty will clean up its own files
            }
        }
    }

    private static final class InMemoryContent extends RawContent {

        private final byte[] content;
        private final OptionalLong byteSize;

        private InMemoryContent(byte[] content, Charset defaultCharset) {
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

    private static final class FileContent extends RawContent {

        private final Path file;

        private FileContent(Path file, Charset defaultCharset) {
            super(defaultCharset);
            this.file = file;
        }

        @Override
        public InputStream stream() throws IOException {
            return Files.newInputStream(file);
        }

        @Override
        public OptionalLong byteSize() throws IOException {
            return OptionalLong.of(Files.size(file));
        }
    }
}
