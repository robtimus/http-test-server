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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.Charset;
import java.security.Principal;
import java.util.ArrayList;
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
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.MultiPart;
import org.eclipse.jetty.http.MultiPartCompliance;
import org.eclipse.jetty.http.MultiPartConfig;
import org.eclipse.jetty.http.MultiPartFormData;
import org.eclipse.jetty.io.Content;
import org.eclipse.jetty.util.URIUtil;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

/**
 * A representation of an HTTP request.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Request {

    private static final MultiPartConfig MULTI_PART_CONFIG = new MultiPartConfig.Builder()
            .complianceMode(MultiPartCompliance.RFC7578)
            .build();

    private final org.eclipse.jetty.server.Request jettyRequest;
    private final PathMatchResult pathMatchResult;

    private final HttpVersion httpVersion;
    private final URI uri;
    private final Parameters queryParameters;
    private final Headers headers;
    private final Cookies cookies;
    private final Optional<Body> body;

    private Optional<Principal> principal;

    Request(org.eclipse.jetty.server.Request jettyRequest, PathMatchResult pathMatchResult) throws IOException {
        this.jettyRequest = jettyRequest;
        this.pathMatchResult = pathMatchResult;

        this.httpVersion = getHttpVersion(jettyRequest);
        this.uri = jettyRequest.getHttpURI().toURI();
        // Don't use Request.extractQueryParameters, as that a) combines parameters, and b) turns no values into empty values
        this.queryParameters = Parameters.parse(jettyRequest.getHttpURI().getQuery());
        this.headers = new Headers(jettyRequest.getHeaders());
        this.cookies = new Cookies(org.eclipse.jetty.server.Request.getCookies(jettyRequest));
        this.body = Optional.ofNullable(toBody(jettyRequest));

        this.principal = Optional.empty();
    }

    private static HttpVersion getHttpVersion(org.eclipse.jetty.server.Request jettyRequest) {
        int version = jettyRequest.getConnectionMetaData().getHttpVersion().getVersion();
        return new HttpVersion(version / 10, version % 10);
    }

    /**
     * Returns the HTTP version.
     *
     * @return The HTTP version.
     */
    public HttpVersion httpVersion() {
        return httpVersion;
    }

    /**
     * Returns the HTTP method.
     *
     * @return The HTTP method.
     */
    public String method() {
        return jettyRequest.getMethod();
    }

    /**
     * Returns the request URI.
     *
     * @return The request URI.
     */
    public URI uri() {
        return this.uri;
    }

    /**
     * Returns the scheme.
     *
     * @return An {@link Optional} describing the scheme, or {@link Optional#empty()} if no scheme is present.
     */
    public Optional<String> scheme() {
        return Optional.ofNullable(jettyRequest.getHttpURI().getScheme());
    }

    /**
     * Returns the host name.
     *
     * @return An {@link Optional} describing the host name, or {@link Optional#empty()} if no host name is present.
     */
    public Optional<String> hostName() {
        return Optional.ofNullable(jettyRequest.getHttpURI().getHost());
    }

    /**
     * Returns the port.
     *
     * @return An {@link OptionalInt} describing the port, or {@link OptionalInt#empty()} if no port is present.
     */
    public OptionalInt port() {
        return port(jettyRequest.getHttpURI().getPort());
    }

    static OptionalInt port(int port) {
        return port != URIUtil.UNDEFINED_PORT ? OptionalInt.of(port) : OptionalInt.empty();
    }

    /**
     * Returns the path.
     *
     * @return The path.
     */
    public String path() {
        return jettyRequest.getHttpURI().getPath();
    }

    /**
     * Returns the result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     * This result allows retrieving values for any capturing groups defined in the path pattern without having to parse the path.
     *
     * @return The result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     */
    public PathMatchResult pathMatchResult() {
        return pathMatchResult;
    }

    /**
     * Returns the query parameters.
     *
     * @return The query parameters.
     */
    public Parameters queryParameters() {
        return queryParameters;
    }

    /**
     * Returns the request headers.
     *
     * @return The request headers.
     */
    public Headers headers() {
        return headers;
    }

    /**
     * Returns the request cookies.
     *
     * @return The request cookies.
     */
    public Cookies cookies() {
        return cookies;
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
     * Returns a {@link Principal} representing the current authenticated user. User authentication must be done through one of the following methods:
     * <ul>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler)}</li>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler, Supplier)}</li>
     *   <li>{@link RequestHandler.ChainBuilder#requireAuthorization(HttpAuthenticator)}</li>
     *   <li>{@link RequestHandler.ChainBuilder#requireAuthorization(HttpAuthenticator, Supplier)}</li>
     * </ul>
     *
     * @return An {@link Optional} describing a {@link Principal} representing the current authenticated user,
     *         or {@link Optional#empty()} if no authenticated user was provided.
     */
    public Optional<Principal> principal() {
        return principal;
    }

    /**
     * Returns a {@link Principal} representing the current authenticated user of a specific type. Like for {@link #principal()},user authentication
     * must be done through one of the following methods:
     * <ul>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler)}</li>
     *   <li>{@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler, Supplier)}</li>
     * </ul>
     *
     * @param <P> The type of {@link Principal} to return.
     * @param principalType The type of {@link Principal} to return.
     * @return An {@link Optional} describing a {@link Principal} representing the current authenticated user of the given type,
     *         or {@link Optional#empty()} if no authenticated user was provided or it was not an instance of the given type.
     * @throws NullPointerException If the given type is {@code null}.
     */
    public <P extends Principal> Optional<P> principal(Class<P> principalType) {
        return principal()
                .filter(principalType::isInstance)
                .map(principalType::cast);
    }

    void setPrincipal(Principal principal) {
        this.principal = Optional.ofNullable(principal);
    }

    /**
     * Returns the remote address of the client or last proxy that sent the request.
     *
     * @return An {@link Optional} describing the the remote address, or {@link Optional#empty()} if no remote address is present.
     */
    public Optional<String> remoteAddress() {
        return Optional.of(org.eclipse.jetty.server.Request.getRemoteAddr(jettyRequest));
    }

    @Override
    public String toString() {
        return jettyRequest.getMethod() + " " + jettyRequest.getHttpURI();
    }

    private static Body toBody(org.eclipse.jetty.server.Request jettyRequest) throws IOException {
        Optional<ContentType> contentType = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_TYPE))
                .map(ContentType::parseLenient);

        if (contentType.isPresent()) {
            ContentType contentTypeVale = contentType.get();
            if (contentTypeVale.matches(ContentType.APPLICATION_FORM_URLENCODED)) {
                return toUrlEncodedFormBody(jettyRequest, contentType);
            }
            if (contentTypeVale.matches(ContentType.MULTIPART_FORM_DATA)) {
                return toMultipartFormDataBody(jettyRequest, contentType);
            }
        }
        return toRawBody(jettyRequest, contentType);
    }

    private static Body toUrlEncodedFormBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType)
            throws IOException {

        RawContent content = readRawContent(jettyRequest, contentType);
        OptionalLong contentLength = getContentLength(jettyRequest);
        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.UrlEncodedFormBody(content, contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static Body toMultipartFormDataBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType)
            throws IOException {

        OptionalLong contentLength = getContentLength(jettyRequest);
        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.MultipartFormDataBody(getParts(jettyRequest, contentType.orElseThrow()),
                contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static Body toRawBody(org.eclipse.jetty.server.Request jettyRequest, Optional<ContentType> contentType) throws IOException {
        byte[] content = readContent(jettyRequest);

        if (content.length == 0 && contentType.isEmpty()) {
            return null;
        }

        RawContent rawContent = toRawContent(content, contentType);
        OptionalLong contentLength = getContentLength(jettyRequest);
        Optional<String> contentEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.CONTENT_ENCODING));
        Optional<String> transferEncoding = Optional.ofNullable(jettyRequest.getHeaders().get(HttpHeader.TRANSFER_ENCODING));

        return new Request.RawBody(rawContent, contentType, contentLength, contentEncoding, transferEncoding);
    }

    private static List<Request.MultipartFormDataBody.Part> getParts(org.eclipse.jetty.server.Request jettyRequest, ContentType contentType)
            throws IOException {

        try (MultiPartFormData.Parts parts = MultiPartFormData.getParts(jettyRequest, jettyRequest, contentType.toString(), MULTI_PART_CONFIG)) {
            List<Request.MultipartFormDataBody.Part> result = new ArrayList<>();
            for (MultiPart.Part part : parts) {
                String name = Objects.requireNonNull(part.getName(), "found a part with no name");
                Optional<String> fileName = Optional.ofNullable(part.getFileName());
                Optional<ContentType> partContentType = Optional.ofNullable(part.getHeaders().get(HttpHeader.CONTENT_TYPE))
                        .map(ContentType::parseLenient);
                RawContent rawContent = readRawContent(part.getContentSource(), partContentType);
                Headers headers = new Headers(part.getHeaders());

                result.add(new Request.MultipartFormDataBody.Part(name, rawContent, fileName, partContentType, headers));
            }
            return result;
        }
    }

    private static OptionalLong getContentLength(org.eclipse.jetty.server.Request jettyRequest) {
        long contentLength = jettyRequest.getHeaders().getLongField(HttpHeader.CONTENT_LENGTH);
        return contentLength != -1 ? OptionalLong.of(contentLength) : OptionalLong.empty();
    }

    private static byte[] readContent(Content.Source source) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = Content.Source.asInputStream(source)) {
            inputStream.transferTo(outputStream);
        }
        return outputStream.toByteArray();
    }

    private static RawContent readRawContent(Content.Source source, Optional<ContentType> contentType) throws IOException {
        byte[] content = readContent(source);
        return toRawContent(content, contentType);
    }

    private static RawContent toRawContent(byte[] content, Optional<ContentType> contentType) {
        Charset defaultCharset = contentType
                .flatMap(ContentType::charset)
                .orElse(UTF_8);
        return RawContent.fromBytes(content, defaultCharset);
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
