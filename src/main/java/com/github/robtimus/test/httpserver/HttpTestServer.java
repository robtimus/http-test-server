/*
 * HttpTestServer.java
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
import java.io.OutputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jetty.http.HttpField;
import org.eclipse.jetty.http.HttpFields;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.MultiPart;
import org.eclipse.jetty.http.MultiPartCompliance;
import org.eclipse.jetty.http.MultiPartConfig;
import org.eclipse.jetty.http.MultiPartFormData;
import org.eclipse.jetty.io.Content;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.Callback;
import org.eclipse.jetty.util.URIUtil;
import org.eclipse.jetty.util.thread.QueuedThreadPool;

/**
 * An HTTP server that can be used in unit tests.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpTestServer implements AutoCloseable {

    private static final Options DEFAULT_OPTIONS = new Options();

    private final Server server;
    private final DelegatingHandler delegatingHandler;
    private final URI baseUri;

    private HttpTestServer(Server server, DelegatingHandler delegatingHandler, URI baseUri) {
        this.server = server;
        this.delegatingHandler = delegatingHandler;
        this.baseUri = baseUri;
    }

    /**
     * Starts a new HTTP test server.
     *
     * @return The started HTTP test server.
     * @throws Exception If the HTTP test server could not be started.
     */
    public static HttpTestServer start() throws Exception {
        return start(null);
    }

    /**
     * Starts a new HTTP test server.
     *
     * @param options Optional options for configuring the HTTP test server.
     * @return The started HTTP test server.
     * @throws Exception If the HTTP test server could not be started.
     */
    @SuppressWarnings("resource")
    public static HttpTestServer start(Options options) throws Exception {
        Options optionsToUse = options != null ? options : DEFAULT_OPTIONS;

        QueuedThreadPool threadPool = new QueuedThreadPool();
        threadPool.setName("http-test-server");

        Server server = new Server(threadPool);

        ServerConnector connector = new ServerConnector(server);
        if (optionsToUse.port != 0) {
            connector.setPort(optionsToUse.port);
        }
        server.addConnector(connector);

        DelegatingHandler requestHandler = new DelegatingHandler();
        server.setHandler(requestHandler);
        server.setErrorHandler(new DefaultErrorHandler());

        server.start();

        URI uri = createUri("http", "localhost", server.getURI().getPort());

        return new HttpTestServer(server, requestHandler, uri);
    }

    /**
     * Returns options for configuring {@link HttpTestServer} instances.
     *
     * @return A new {@link Options} instance with default settings.
     */
    public static Options options() {
        return new Options();
    }

    /**
     * Returns the base URI for the test server.
     *
     * @return The base URI for the test server.
     */
    public URI baseUri() {
        return baseUri;
    }

    /**
     * Adds an endpoint.
     * <p>
     * If a request's path matches the {@linkplain Endpoint#pathPattern() path pattern} of multiple endpoints, the first added endpoint's
     * {@linkplain Endpoint#requestHandler() request handler} will be called.
     *
     * @param endpoint The endpoint to add.
     * @throws NullPointerException If the given endpoint is {@code null}.
     */
    public void addEndpoint(Endpoint endpoint) {
        Objects.requireNonNull(endpoint);

        delegatingHandler.addEndpoint(endpoint);
    }

    /**
     * Adds an endpoint.
     *
     * @param pathPattern The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @throws NullPointerException If the given path pattern or request handler is {@code null}.
     * @see #addEndpoint(Endpoint)
     * @see Endpoint
     */
    public void addEndpoint(Pattern pathPattern, RequestHandler requestHandler) {
        addEndpoint(Endpoint.of(pathPattern, requestHandler));
    }

    /**
     * Adds an endpoint. This method is shorthand for calling {@link #addEndpoint(Pattern, RequestHandler)} using a newly compiled {@link Pattern}.
     *
     * @param pathRegex The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint, as a regex.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @throws NullPointerException If the given path regex or request handler is {@code null}.
     * @throws PatternSyntaxException If the given path regex is invalid.
     * @see Endpoint
     */
    public void addEndpoint(String pathRegex, RequestHandler requestHandler) {
        Objects.requireNonNull(pathRegex);
        Objects.requireNonNull(requestHandler);

        addEndpoint(Pattern.compile(pathRegex), requestHandler);
    }

    /**
     * Clears all endpoints.
     */
    public void clearEndpoints() {
        delegatingHandler.clearEndpoints();
    }

    /**
     * Sets an error handler for a specific error type.
     * <p>
     * By default, if no error handler is set, any exception thrown from a {@link RequestHandler} will cause a 500 response with no body will be
     * returned. Such a response will also be returned if the error handler itself throws an exception.
     *
     * @param <X> The error type.
     * @param errorType The error type.
     * @param errorHandler The error handler for the given error type.
     * @throws NullPointerException If the given error type or error handler is {@code null}.
     */
    public <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler) {
        Objects.requireNonNull(errorType);
        Objects.requireNonNull(errorHandler);

        delegatingHandler.setErrorHandler(errorType, errorHandler);
    }

    /**
     * Clears all error handlers.
     */
    public void clearErrorHandlers() {
        delegatingHandler.clearErrorHandlers();
    }

    @Override
    public void close() throws Exception {
        server.stop();
    }

    static URI createUri(String scheme, String hostname, int port) {
        try {
            return new URI(scheme, null, hostname, port, null, null, null);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Options for configuring {@link HttpTestServer} instances.
     *
     * @author Rob Spoor
     */
    public static final class Options {

        private int port;

        private Options() {
            this.port = 0;
        }

        /**
         * Sets the port to use.
         *
         * @param port The port to use; 0 for a random port.
         * @return This object.
         */
        public Options port(int port) {
            this.port = port;
            return this;
        }
    }

    private static final class DelegatingHandler extends Handler.Abstract {

        private final List<Endpoint> endpoints = new ArrayList<>();
        private final Map<Class<? extends Throwable>, ErrorHandler<?>> errorHandlers = new HashMap<>();

        @Override
        public boolean handle(org.eclipse.jetty.server.Request jettyRequest, org.eclipse.jetty.server.Response jettyResponse, Callback callback)
                throws Exception {

            String path = jettyRequest.getHttpURI().getPath();

            RequestHandler requestHandler = null;
            PathMatchResult pathMatchResult = null;
            synchronized (endpoints) {
                for (Endpoint endpoint : endpoints) {
                    Pattern pathPattern = endpoint.pathPattern();
                    Matcher matcher = pathPattern.matcher(path);
                    if (matcher.matches()) {
                        requestHandler = endpoint.requestHandler();
                        pathMatchResult = new PathMatchResult(matcher);
                        break;
                    }
                }
            }
            if (requestHandler == null) {
                jettyResponse.setStatus(StatusCode.NOT_IMPLEMENTED);
                callback.succeeded();
                return true;
            }
            JettyRequestWrapper request = new JettyRequestWrapper(jettyRequest, pathMatchResult);
            JettyResponseWrapper response = new JettyResponseWrapper(jettyResponse);
            try {
                response.setStatusCode(StatusCode.OK);
                requestHandler.handle(request, response);
            } catch (OutOfMemoryError e) {
                throw e;
            } catch (Error | RuntimeException | IOException e) { // NOSONAR
                ErrorHandler<Throwable> errorHandler = findErrorHandler(e);
                if (errorHandler == null) {
                    response.setStatusCode(StatusCode.INTERNAL_SERVER_ERROR);
                    response.removeHeaders();
                    response.removeBody();
                } else {
                    errorHandler.handle(e, request, response);
                }
            }
            response.flush(jettyRequest);
            callback.succeeded();
            return true;
        }

        private void addEndpoint(Endpoint endpoint) {
            synchronized (endpoints) {
                endpoints.add(endpoint);
            }
        }

        private void clearEndpoints() {
            synchronized (endpoints) {
                endpoints.clear();
            }
        }

        private <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler) {
            synchronized (errorHandlers) {
                errorHandlers.put(errorType, errorHandler);
            }
        }

        @SuppressWarnings("unchecked")
        private ErrorHandler<Throwable> findErrorHandler(Throwable throwable) {
            synchronized (errorHandlers) {
                Class<?> errorType = throwable.getClass();
                while (errorType != Object.class) {
                    ErrorHandler<?> errorHandler = errorHandlers.get(errorType);
                    if (errorHandler != null) {
                        // The actual type may not be throwable, but setErrorHandler ensures that instances of errorType are accepted by errorHandler,
                        // and the loop ensures that throwable is such an instance.
                        return (ErrorHandler<Throwable>) errorHandler;
                    }
                    errorType = errorType.getSuperclass();
                }
                return null;
            }
        }

        private void clearErrorHandlers() {
            synchronized (errorHandlers) {
                errorHandlers.clear();
            }
        }
    }

    private static final class DefaultErrorHandler extends Handler.Abstract {

        @Override
        public boolean handle(org.eclipse.jetty.server.Request request, org.eclipse.jetty.server.Response response, Callback callback)
                throws Exception {

            response.setStatus(StatusCode.INTERNAL_SERVER_ERROR);
            response.getHeaders().clear();

            callback.succeeded();
            return true;
        }
    }

    static final class JettyRequestWrapper implements Request {

        private static final MultiPartConfig MULTI_PART_CONFIG = new MultiPartConfig.Builder()
                .complianceMode(MultiPartCompliance.RFC7578)
                .build();

        private final org.eclipse.jetty.server.Request jettyRequest;
        private final PathMatchResult pathMatchResult;

        private final URI uri;
        private final Parameters queryParameters;
        private final Headers headers;
        private final Optional<Body> body;

        JettyRequestWrapper(org.eclipse.jetty.server.Request jettyRequest, PathMatchResult pathMatchResult) throws IOException {
            this.jettyRequest = jettyRequest;
            this.pathMatchResult = pathMatchResult;

            this.uri = jettyRequest.getHttpURI().toURI();
            // Don't use Request.extractQueryParameters, as that a) combines parameters, and b) turns no values into empty values
            this.queryParameters = Parameters.parse(jettyRequest.getHttpURI().getQuery());
            this.headers = new HttpFieldsHeaders(jettyRequest.getHeaders());
            this.body = Optional.ofNullable(toBody(jettyRequest));
        }

        @Override
        public String method() {
            return jettyRequest.getMethod();
        }

        @Override
        public URI uri() {
            return this.uri;
        }

        @Override
        public Optional<String> scheme() {
            return Optional.ofNullable(jettyRequest.getHttpURI().getScheme());
        }

        @Override
        public Optional<String> hostName() {
            return Optional.ofNullable(jettyRequest.getHttpURI().getHost());
        }

        @Override
        public OptionalInt port() {
            return port(jettyRequest.getHttpURI().getPort());
        }

        static OptionalInt port(int port) {
            return port != URIUtil.UNDEFINED_PORT ? OptionalInt.of(port) : OptionalInt.empty();
        }

        @Override
        public String path() {
            return jettyRequest.getHttpURI().getPath();
        }

        @Override
        public PathMatchResult pathMatchResult() {
            return pathMatchResult;
        }

        @Override
        public Parameters queryParameters() {
            return queryParameters;
        }

        @Override
        public Headers headers() {
            return headers;
        }

        @Override
        public Optional<Body> body() {
            return body;
        }

        @Override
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
                    Headers headers = new HttpFieldsHeaders(part.getHeaders());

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
    }

    static final class JettyResponseWrapper implements Response {

        private final org.eclipse.jetty.server.Response jettyResponse;
        private final Headers headers;
        private Optional<Body> body;

        JettyResponseWrapper(org.eclipse.jetty.server.Response jettyResponse) {
            this.jettyResponse = jettyResponse;
            this.headers = new HttpFieldsHeaders(jettyResponse.getHeaders());
            this.body = Optional.empty();
        }

        @Override
        public Response setStatusCode(int statusCode) {
            jettyResponse.setStatus(statusCode);
            return this;
        }

        @Override
        public int statusCode() {
            return jettyResponse.getStatus();
        }

        @Override
        public Response addHeader(String name, String value) {
            jettyResponse.getHeaders().add(name, value);
            return this;
        }

        @Override
        public Response setHeader(String name, String value) {
            jettyResponse.getHeaders().put(name, value);
            return this;
        }

        @Override
        public Response removeHeaders(String name) {
            jettyResponse.getHeaders().remove(name);
            return this;
        }

        @Override
        public Response removeHeaders() {
            jettyResponse.getHeaders().clear();
            return this;
        }

        @Override
        public Headers headers() {
            return headers;
        }

        @Override
        public Response setBody(Body body) {
            this.body = Optional.ofNullable(body);
            return this;
        }

        @Override
        public Optional<Body> body() {
            return body;
        }

        @Override
        public String toString() {
            // This uses AbstractBody.toString if a body has been set
            return jettyResponse.getStatus() + body.map(": %s"::formatted).orElse("");
        }

        private void flush(org.eclipse.jetty.server.Request jettyRequest) throws IOException {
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
    }

    private static final class HttpFieldsHeaders implements Headers {

        private final HttpFields fields;

        private HttpFieldsHeaders(HttpFields fields) {
            this.fields = fields;
        }

        @Override
        public int headerCount() {
            return fields.size();
        }

        @Override
        public Stream<String> names() {
            final Set<String> seenHeaders = Collections.synchronizedSet(new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
            return fields.stream()
                    .map(HttpField::getName)
                    .filter(seenHeaders::add);
        }

        @Override
        public Optional<String> firstValue(String name) {
            for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
                HttpField field = iterator.next();
                if (field.getName().equalsIgnoreCase(name)) {
                    return Optional.of(field.getValue());
                }
            }
            return Optional.empty();
        }

        @Override
        public Optional<String> lastValue(String name) {
            for (ListIterator<HttpField> iterator = fields.listIterator(fields.size()); iterator.hasPrevious(); ) {
                HttpField field = iterator.previous();
                if (field.getName().equalsIgnoreCase(name)) {
                    return Optional.of(field.getValue());
                }
            }
            return Optional.empty();
        }

        @Override
        public Stream<String> values(String name) {
            return fields.stream()
                    .filter(field -> field.getName().equalsIgnoreCase(name))
                    .map(HttpField::getValue);
        }

        @Override
        public Iterator<Header> iterator() {
            return new Iterator<>() {
                private final Iterator<HttpField> iterator = fields.iterator();

                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public Header next() {
                    return toHeader(iterator.next());
                }
            };
        }

        @Override
        public void forEach(BiConsumer<? super String, ? super String> action) {
            Objects.requireNonNull(action);
            for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
                HttpField field = iterator.next();
                action.accept(field.getName(), field.getValue());
            }
        }

        @Override
        public void forEach(Consumer<? super Header> action) {
            Objects.requireNonNull(action);
            for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
                action.accept(toHeader(iterator.next()));
            }
        }

        @Override
        public Stream<Header> stream() {
            return fields.stream()
                    .map(this::toHeader);
        }

        @Override
        public String toString() {
            return stream()
                    .map(Header::toString)
                    .collect(Collectors.joining(", ", "[", "]"));
        }

        private Header toHeader(HttpField field) {
            return new Header(field.getName(), field.getValue());
        }
    }
}
