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
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jetty.http.HttpFields;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.MultiPart;
import org.eclipse.jetty.http.MultiPartCompliance;
import org.eclipse.jetty.http.MultiPartConfig;
import org.eclipse.jetty.http.MultiPartFormData;
import org.eclipse.jetty.io.Content;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

/**
 * A representation of an HTTP request.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Request extends AbstractRequest {

    private final Path path;
    private final Optional<Body> body;

    private Optional<Principal> principal;

    Request(org.eclipse.jetty.server.Request jettyRequest, Path path, RawContent.Storage.Container rawContentStorageContainer)
            throws IOException {

        super(jettyRequest);
        this.path = path;
        this.body = Optional.ofNullable(toBody(jettyRequest, rawContentStorageContainer));

        this.principal = Optional.empty();
    }

    /**
     * Returns the request's path.
     *
     * @return The request's path.
     */
    public Path path() {
        return path;
    }

    /**
     * Returns the request body.
     *
     * @return An {@link Optional} describing the request body, or {@link Optional#empty()} if no request body is present.
     */
    public Optional<Body> body() {
        return body;
    }

    /**
     * {@inheritDoc}
     * User authentication must be done through one of the following methods:
     * <ul>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler)}</li>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler, Supplier)}</li>
     *   <li>{@link RequestHandler.ChainBuilder#requireAuthorization(HttpAuthenticator)}</li>
     *   <li>{@link RequestHandler.ChainBuilder#requireAuthorization(HttpAuthenticator, Supplier)}</li>
     * </ul>
     *
     * @return {@inheritDoc}
     */
    @Override
    public Optional<Principal> principal() {
        return principal;
    }

    void setPrincipal(Principal principal) {
        this.principal = Optional.ofNullable(principal);
    }

    private static Body toBody(org.eclipse.jetty.server.Request jettyRequest, RawContent.Storage.Container rawContentStorageContainer)
            throws IOException {

        Optional<ContentType> contentType = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_TYPE))
                .map(ContentType::parseLenient);

        if (contentType.isPresent()) {
            ContentType contentTypeVale = contentType.get();
            if (contentTypeVale.matches(ContentType.APPLICATION_FORM_URLENCODED)) {
                return toUrlEncodedFormBody(jettyRequest, contentType, rawContentStorageContainer);
            }
            if (contentTypeVale.matches(ContentType.MULTIPART_FORM_DATA)) {
                return toMultipartFormDataBody(jettyRequest, contentType, rawContentStorageContainer);
            }
        }
        return toRawBody(jettyRequest, contentType, rawContentStorageContainer);
    }

    private static Body toUrlEncodedFormBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType,
                                             RawContent.Storage.Container rawContentStorageContainer) throws IOException {

        OptionalLong contentLength = getContentLength(jettyRequest);
        RawContent rawContent = toRawContent(jettyRequest, contentType, contentLength, rawContentStorageContainer);

        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.UrlEncodedFormBody(rawContent, contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static Body toMultipartFormDataBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType,
                                                RawContent.Storage.Container rawContentStorageContainer) throws IOException {

        OptionalLong contentLength = getContentLength(jettyRequest);
        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.MultipartFormDataBody(getParts(jettyRequest, contentType.orElseThrow(), rawContentStorageContainer),
                contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static Body toRawBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType,
                                  RawContent.Storage.Container rawContentStorageContainer) throws IOException {

        OptionalLong contentLength = getContentLength(jettyRequest);
        RawContent rawContent = toRawContent(jettyRequest, contentType, contentLength, rawContentStorageContainer);
        // For requests, RawContent instances always have a byte size
        long contentSize = rawContent.byteSize().orElseThrow();

        if (contentSize == 0 && contentType.isEmpty()) {
            return null;
        }

        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.RawBody(rawContent, contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static List<Request.MultipartFormDataBody.Part> getParts(org.eclipse.jetty.server.Request jettyRequest, ContentType contentType,
                                                                     RawContent.Storage.Container rawContentStorageContainer)
            throws IOException {

        MultiPartConfig multiPartConfig = rawContentStorageContainer.configure(new MultiPartConfig.Builder())
                .complianceMode(MultiPartCompliance.RFC7578)
                .build();

        try (MultiPartFormData.Parts parts = MultiPartFormData.getParts(jettyRequest, jettyRequest, contentType.toString(), multiPartConfig)) {
            List<Request.MultipartFormDataBody.Part> result = new ArrayList<>();
            for (MultiPart.Part part : parts) {
                String name = Objects.requireNonNull(part.getName(), "found a part with no name");
                Optional<String> fileName = Optional.ofNullable(part.getFileName());
                Optional<ContentType> partContentType = Optional.ofNullable(part.getHeaders().get(HttpHeader.CONTENT_TYPE))
                        .map(ContentType::parseLenient);
                OptionalLong contentLength = getContentLength(part.getHeaders());

                RawContent rawContent = toRawContent(part.getContentSource(), partContentType, contentLength, rawContentStorageContainer);
                Headers headers = new Headers(part.getHeaders());

                result.add(new Request.MultipartFormDataBody.Part(name, rawContent, fileName, partContentType, headers));
            }
            return result;
        }
    }

    private static OptionalLong getContentLength(org.eclipse.jetty.server.Request jettyRequest) {
        return getContentLength(jettyRequest.getHeaders());
    }

    private static OptionalLong getContentLength(HttpFields headers) {
        long contentLength = headers.getLongField(HttpHeader.CONTENT_LENGTH);
        return contentLength == -1 ? OptionalLong.empty() : OptionalLong.of(contentLength);
    }

    private static RawContent toRawContent(Content.Source source, Optional<ContentType> contentType, OptionalLong contentLength,
                                           RawContent.Storage.Container rawContentStorageContainer) throws IOException {

        Charset defaultCharset = contentType
                .flatMap(ContentType::charset)
                .orElse(UTF_8);
        try (InputStream inputStream = Content.Source.asInputStream(source)) {
            return rawContentStorageContainer.toRawContent(inputStream, defaultCharset, contentLength);
        }
    }

    /**
     * A representation of the path of an HTTP request.
     * This includes the result of matching the request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     * This allows retrieving values for any capturing groups defined in the path pattern without having to parse the path.
     * The raw matched path is available through {@link #toString()}.
     *
     * @author Rob Spoor
     */
    public static final class Path {

        private final Matcher matcher;

        Path(Matcher matcher) {
            this.matcher = matcher;
        }

        /*
         * This class is based on both Matcher and MatchResult.
         * Ideally, the matched* methods could have been replaced by MatchResult completely, but methods for working with named-capturing groups
         * haven't been added until Java 20. By creating a new class backed by a Matcher, these methods can still be exposed and used with earlier
         * Java versions without exposing a modifiable Matcher. Unfortunately, namedGroups() cannot be exposed, as that's not even available in
         * Matcher until Java 20.
         *
         * Although Matcher is technically modifiable, using it is safe since Matchers are used only once and will not be modified afterwards.
         * This class also has no start(), end() or group() methods since the entire path is matched.
         */

        /**
         * Returns the {@link Pattern} used for matching the path.
         *
         * @return The {@link Pattern} used for matching the path.
         */
        public Pattern matchedPattern() {
            return matcher.pattern();
        }

        /**
         * Returns the start index of the subsequence captured by the given group when matching the path.
         *
         * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
         * @return The index of the first character captured by the group, or -1 if the group did not match anything.
         * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
         * @see Matcher#start(int)
         */
        public int matchedStart(int group) {
            return matcher.start(group);
        }

        /**
         * Returns the start index of the subsequence captured by the given named-capturing group when matching the path.
         *
         * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
         * @return The index of the first character captured by the group, or -1 if the group did not match anything.
         * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
         * @see Matcher#start(String)
         */
        public int matchedStart(String name) {
            return matcher.start(name);
        }

        /**
         * Returns the offset after the last character of the subsequence captured by the given group when matching the path.
         *
         * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
         * @return The offset after the last character captured by the group, or -1 if the group did not match anything.
         * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
         * @see Matcher#end(int)
         */
        public int matchedEnd(int group) {
            return matcher.end(group);
        }

        /**
         * Returns the offset after the last character of the subsequence captured by the given named-capturing group when matching the path.
         *
         * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
         * @return The offset after the last character captured by the group, or -1 if the group did not match anything.
         * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
         * @see Matcher#end(String)
         */
        public int matchedEnd(String name) {
            return matcher.end(name);
        }

        /**
         * Returns the input subsequence captured by the given group when matching the path.
         * This method will URL-decode any captured subsequence.
         *
         * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
         * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
         * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
         * @see Matcher#group(int)
         */
        public String matchedGroup(int group) {
            return matchedGroup(group, MatchFormat.URL_DECODED);
        }

        /**
         * Returns the input subsequence captured by the given group when matching the path.
         *
         * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
         * @param format The format to use for the captured subsequence: raw or URL-decoded.
         * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
         * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
         * @throws NullPointerException If the given format is {@code null}.
         * @see Matcher#group(int)
         */
        public String matchedGroup(int group, MatchFormat format) {
            return transform(matcher.group(group), format);
        }

        /**
         * Returns the input subsequence captured by the given named-capturing group when matching the path.
         * This method will URL-decode any captured subsequence.
         *
         * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
         * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
         * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
         * @see Matcher#group(String)
         */
        public String matchedGroup(String name) {
            return matchedGroup(name, MatchFormat.URL_DECODED);
        }

        /**
         * Returns the input subsequence captured by the given named-capturing group when matching the path.
         *
         * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
         * @param format The format to use for the captured subsequence: raw or URL-decoded.
         * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
         * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
         * @throws NullPointerException If the given format is {@code null}.
         * @see Matcher#group(String)
         */
        public String matchedGroup(String name, MatchFormat format) {
            return transform(matcher.group(name), format);
        }

        /**
         * Returns the number of capturing groups in the {@link Pattern} used for matching the path.
         *
         * @return The number of capturing groups in the {@link Pattern} used for matching the path.
         */
        public int matchedGroupCount() {
            return matcher.groupCount();
        }

        /**
         * Returns this match result as a {@link MatchResult} instance. This can be used in APIs that accept {@link MatchResult}.
         *
         * @apiNote Any captured subsequence will be returned in raw, non-decoded format.
         * @return This match result as a {@link MatchResult} instance.
         */
        public MatchResult asMatchResult() {
            return matcher.toMatchResult();
        }

        /**
         * Returns the raw matched path.
         *
         * @return The raw matched path.
         */
        @Override
        public String toString() {
            return matcher.group();
        }

        private String transform(String rawValue, MatchFormat format) {
            if (rawValue == null) {
                return rawValue;
            }
            return switch (format) {
                case RAW -> rawValue;
                case URL_DECODED -> URLDecoder.decode(rawValue, UTF_8);
            };
        }

        /**
         * The possible way to format captured subsequences when calling {@link Path#matchedGroup(int, MatchFormat)} or
         * {@link Path#matchedGroup(String, MatchFormat)}.
         *
         * @author Rob Spoor
         */
        public enum MatchFormat {
            /** Indicates captured subsequences should be returned in their raw, non-decoded form. */
            RAW,
            /** Indicates captured subsequences should be URL-decoded. */
            URL_DECODED,
        }
    }

    /**
     * A representation of a request body.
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

        @Override
        public String toString() {
            return "contentType=" + contentType().map(ContentType::toString).orElse("<unknown>")
                    + ", contentLength=" + (contentLength().isPresent() ? Long.toString(contentLength().getAsLong()) : "<unknown>");
        }
    }

    /**
     * A representation of a raw, unprocessed request body.
     *
     * @author Rob Spoor
     */
    public static final class RawBody extends Body {

        private final RawContent content;

        RawBody(RawContent content,
                Optional<ContentType> contentType,
                OptionalLong contentLength,
                Optional<String> contentEncoding,
                Optional<String> transferEncoding) {

            super(contentType, contentLength, contentEncoding, transferEncoding);
            this.content = content;
        }

        /**
         * Returns the raw, unprocessed content.
         *
         * @return The raw, unprocessed content.
         */
        public RawContent content() {
            return content;
        }
    }

    /**
     * A representation of an {@code application/x-www-form-urlencoded} body.
     *
     * @author Rob Spoor
     */
    public static final class UrlEncodedFormBody extends Body {

        private final Parameters parameters;
        private final RawContent rawContent;

        UrlEncodedFormBody(RawContent rawContent,
                           Optional<ContentType> contentType,
                           OptionalLong contentLength,
                           Optional<String> contentEncoding,
                           Optional<String> transferEncoding) throws IOException {

            super(contentType, contentLength, contentEncoding, transferEncoding);
            this.rawContent = rawContent;
            this.parameters = Parameters.parse(rawContent.asString());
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
        public String toString() {
            return super.toString() + ", parameters=" + parameters;
        }
    }

    /**
     * A representation of a {@code multipart/form-data} body.
     *
     * @author Rob Spoor
     */
    public static final class MultipartFormDataBody extends Body {

        private final Parts parts;

        MultipartFormDataBody(List<Part> parts,
                              Optional<ContentType> contentType,
                              OptionalLong contentLength,
                              Optional<String> contentEncoding,
                              Optional<String> transferEncoding) {

            super(contentType, contentLength, contentEncoding, transferEncoding);
            this.parts = new Parts(parts);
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
        public String toString() {
            return super.toString() + ", parts=" + parts;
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
             * Therefore, this class will not get a lastOccurrence method.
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
