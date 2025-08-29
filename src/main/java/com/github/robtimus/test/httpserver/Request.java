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

import java.io.IOException;
import java.net.URI;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A representation of an HTTP request.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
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
    sealed interface Body permits RawBody, UrlEncodedFormBody, MultipartFormDataBody {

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
    final class RawBody implements Body {

        private final RawContent content;
        private final BodyMetadata metadata;

        RawBody(RawContent content,
                Optional<ContentType> contentType,
                OptionalLong contentLength,
                Optional<String> contentEncoding,
                Optional<String> transferEncoding) {

            this.content = content;
            this.metadata = new BodyMetadata(contentType, contentLength, contentEncoding, transferEncoding);
        }

        /**
         * Returns the raw, unprocessed content.
         *
         * @return The raw, unprocessed content.
         */
        public RawContent content() {
            return content;
        }

        @Override
        public Optional<ContentType> contentType() {
            return metadata.contentType();
        }

        @Override
        public OptionalLong contentLength() {
            return metadata.contentLength();
        }

        @Override
        public Optional<String> contentEncoding() {
            return metadata.contentEncoding();
        }

        @Override
        public Optional<String> transferEncoding() {
            return metadata.transferEncoding();
        }

        @Override
        public String toString() {
            return metadata.toString();
        }
    }

    /**
     * A representation of an {@code application/x-www-form-urlencoded} body.
     *
     * @author Rob Spoor
     */
    final class UrlEncodedFormBody implements Body {

        private final Parameters parameters;
        private final RawContent rawContent;
        private final BodyMetadata metadata;

        UrlEncodedFormBody(RawContent rawContent,
                           Optional<ContentType> contentType,
                           OptionalLong contentLength,
                           Optional<String> contentEncoding,
                           Optional<String> transferEncoding) throws IOException {

            this.rawContent = rawContent;
            this.parameters = Parameters.parse(rawContent.asString());
            this.metadata = new BodyMetadata(contentType, contentLength, contentEncoding, transferEncoding);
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
         * Returns this body as raw content.
         *
         * @return This body as raw content.
         */
        public RawContent asRawContent() {
            return rawContent;
        }

        @Override
        public Optional<ContentType> contentType() {
            return metadata.contentType();
        }

        @Override
        public OptionalLong contentLength() {
            return metadata.contentLength();
        }

        @Override
        public Optional<String> contentEncoding() {
            return metadata.contentEncoding();
        }

        @Override
        public Optional<String> transferEncoding() {
            return metadata.transferEncoding();
        }

        @Override
        public String toString() {
            return metadata.toString() + ", parameters=" + parameters;
        }
    }

    /**
     * A representation of a {@code multipart/form-data} body.
     *
     * @author Rob Spoor
     */
    final class MultipartFormDataBody implements Body {

        private final Parts parts;
        private final BodyMetadata metadata;

        MultipartFormDataBody(List<Part> parts,
                              Optional<ContentType> contentType,
                              OptionalLong contentLength,
                              Optional<String> contentEncoding,
                              Optional<String> transferEncoding) {

            this.parts = new Parts(parts);
            this.metadata = new BodyMetadata(contentType, contentLength, contentEncoding, transferEncoding);
        }

        /**
         * Returns the parts.
         *
         * @return The parts.
         */
        public Parts parts() {
            return parts;
        }

        @Override
        public Optional<ContentType> contentType() {
            return metadata.contentType();
        }

        @Override
        public OptionalLong contentLength() {
            return metadata.contentLength();
        }

        @Override
        public Optional<String> contentEncoding() {
            return metadata.contentEncoding();
        }

        @Override
        public Optional<String> transferEncoding() {
            return metadata.transferEncoding();
        }

        @Override
        public String toString() {
            return metadata.toString() + ", parts=" + parts;
        }

        /**
         * A representation of zero or more parts of a {@code multipart/form-data} body.
         *
         * @author Rob Spoor
         */
        public static final class Parts implements Iterable<Part> {

            private final List<Part> partList;
            private final Map<String, List<Part>> partMap;

            private Parts(List<Part> parts) {
                this.partList = parts;
                this.partMap = parts.stream().collect(Collectors.groupingBy(Part::name, LinkedHashMap::new, Collectors.toList()));
            }

            /**
             * Returns the number of parts.
             *
             * @return The number of parts.
             */
            public int partCount() {
                return partList.size();
            }

            /**
             * Returns all part names.
             *
             * @return A possibly empty stream with all part names.
             */
            public Stream<String> names() {
                return partMap.keySet().stream();
            }

            /**
             * Returns the first occurrence of a specific part.
             *
             * @param name The name of the part to return the first occurrence of.
             * @return An {@link Optional} describing the first occurrence of the given part,
             *         or {@link Optional#empty()} if the given part is not present.
             */
            public Optional<Part> firstPart(String name) {
                List<Part> parts = partMap.get(name);
                return parts == null ? Optional.empty() : Optional.of(parts.get(0));
            }

            /*
             * For headers, lastValue makes sense in case of chained headers like X-Forwarded-For.
             * For parts, usually only the first or all occurrences are needed, not the last one.
             * Therefore, this interface will not get a lastOccurrence method.
             */

            /**
             * Returns all occurrences of a specific part.
             *
             * @param name The name of the part to return all occurrences of.
             * @return A possibly empty stream with all occurrences of the given part.
             */
            public Stream<Part> parts(String name) {
                return partMap.getOrDefault(name, List.of())
                        .stream();
            }

            /**
             * Returns an iterator over all parts. This iterator does not support {@link Iterator#remove()}.
             *
             * @return An iterator over all parts.
             */
            @Override
            public Iterator<Part> iterator() {
                return new Iterator<>() {
                    private final Iterator<Part> iterator = partList.iterator();

                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }

                    @Override
                    public Part next() {
                        return iterator.next();
                    }
                };
            }

            /**
             * Returns all parts.
             *
             * @return A possibly empty stream with all parts.
             */
            public Stream<Part> stream() {
                return partList.stream();
            }

            @Override
            public void forEach(Consumer<? super Part> action) {
                Objects.requireNonNull(action);
                partList.forEach(action);
            }

            @Override
            public String toString() {
                return partList.toString();
            }
        }

        /**
         * A representation of a single part of a {@code multipart/form-data} body.
         *
         * @author Rob Spoor
         */
        public static final class Part {

            private final String name;
            private final RawContent content;
            private final Optional<String> fileName;
            private final Optional<ContentType> contentType;
            private final Headers headers;

            Part(String name, RawContent content, Optional<String> fileName, Optional<ContentType> contentType, Headers headers) {
                this.name = name;
                this.content = content;
                this.fileName = fileName;
                this.contentType = contentType;
                this.headers = headers;
            }

            /**
             * Returns the part's name.
             *
             * @return The part's name.
             */
            public String name() {
                return name;
            }

            /**
             * Returns the part's raw, unprocessed content.
             *
             * @return The part's raw, unprocessed content.
             */
            public RawContent content() {
                return content;
            }

            /**
             * Returns the part's file name.
             *
             * @return An {@link Optional} describing the part's file name, or {@link Optional#empty()} if no file name is available.
             */
            public Optional<String> fileName() {
                return fileName;
            }

            /**
             * Returns the part's content type.
             *
             * @return An {@link Optional} describing the part's content type, or {@link Optional#empty()} if no content type is available.
             */
            public Optional<ContentType> contentType() {
                return contentType;
            }

            /**
             * Returns the part's headers.
             *
             * @return The part's headers.
             */
            public Headers headers() {
                return headers;
            }

            @Override
            public String toString() {
                return Stream.of(
                        fileName.map("fileName=%s"::formatted)
                                .stream(),
                        contentType.map("contentType=%s"::formatted)
                                .stream())
                        .flatMap(Function.identity())
                        .collect(Collectors.joining(", ", name + '[', "]"));
            }
        }
    }
}
