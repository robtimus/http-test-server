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

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import javax.net.ServerSocketFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import org.apache.hc.core5.function.Callback;
import org.apache.hc.core5.function.Supplier;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ExceptionListener;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.HttpMessage;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.impl.DefaultConnectionReuseStrategy;
import org.apache.hc.core5.http.impl.HttpProcessors;
import org.apache.hc.core5.http.impl.bootstrap.HttpServer;
import org.apache.hc.core5.http.impl.io.DefaultBHttpServerConnection;
import org.apache.hc.core5.http.impl.io.HttpService;
import org.apache.hc.core5.http.impl.routing.RequestRouter;
import org.apache.hc.core5.http.io.HttpConnectionFactory;
import org.apache.hc.core5.http.io.HttpRequestHandler;
import org.apache.hc.core5.http.io.HttpServerRequestHandler;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.http.io.support.BasicHttpServerExpectationDecorator;
import org.apache.hc.core5.http.io.support.BasicHttpServerRequestHandler;
import org.apache.hc.core5.http.protocol.HttpContext;
import org.apache.hc.core5.http.protocol.UriPatternType;
import org.apache.hc.core5.net.URIAuthority;
import org.apache.hc.core5.net.URIBuilder;

/**
 * An HTTP server that can be used in unit tests.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpTestServer implements Closeable {

    private static final Options DEFAULT_OPTIONS = new Options();

    private final HttpServer httpServer;
    private final DelegatingRequestHandler delegatingRequestHandler;
    private final URI baseUri;

    private HttpTestServer(HttpServer httpServer, DelegatingRequestHandler delegatingRequestHandler, URI baseUri) {
        this.httpServer = httpServer;
        this.delegatingRequestHandler = delegatingRequestHandler;
        this.baseUri = baseUri;
    }

    /**
     * Starts a new HTTP test server.
     *
     * @return The started HTTP test server.
     * @throws IOException If the HTTP test server could not be started.
     */
    public static HttpTestServer start() throws IOException {
        return start(null);
    }

    /**
     * Starts a new HTTP test server.
     *
     * @param options Optional options for configuring the HTTP test server.
     * @return The started HTTP test server.
     * @throws IOException If the HTTP test server could not be started.
     */
    @SuppressWarnings("resource")
    public static HttpTestServer start(Options options) throws IOException {
        DelegatingRequestHandler requestHandler = new DelegatingRequestHandler();
        RequestRouter<HttpRequestHandler> handlerMapper = RequestRouter.<HttpRequestHandler>builder(UriPatternType.URI_PATTERN)
                .addRoute(RequestRouter.LOCAL_AUTHORITY, "*", requestHandler)
                .resolveAuthority(RequestRouter.LOCAL_AUTHORITY_RESOLVER)
                .build();
        HttpServerRequestHandler serverRequestHandler = new BasicHttpServerRequestHandler(handlerMapper);

        HttpService httpService = new HttpService(
                HttpProcessors.server(),
                new BasicHttpServerExpectationDecorator(serverRequestHandler),
                DefaultConnectionReuseStrategy.INSTANCE,
                null);

        Options optionsToUse = options != null ? options : DEFAULT_OPTIONS;

        int port = optionsToUse.port;
        InetAddress ifAddress = null;
        SocketConfig socketConfig = null;
        ServerSocketFactory serverSocketFactory = null;
        HttpConnectionFactory<? extends DefaultBHttpServerConnection> connectionFactory = null;
        SSLContext sslContext = null;
        Callback<SSLParameters> sslSetupHandler = null;
        ExceptionListener exceptionListener = new LoggingExceptionListener();

        HttpServer httpServer = new HttpServer(
                port,
                httpService,
                ifAddress,
                socketConfig,
                serverSocketFactory,
                connectionFactory,
                sslContext,
                sslSetupHandler,
                exceptionListener);

        httpServer.start();

        URI uri = createUri("http", RequestRouter.LOCAL_AUTHORITY.getHostName(), httpServer.getLocalPort());

        return new HttpTestServer(httpServer, requestHandler, uri);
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

        delegatingRequestHandler.addEndpoint(endpoint);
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
        delegatingRequestHandler.clearEndpoints();
    }

    /**
     * Sets an error handler for a specific error type.
     * <p>
     * By default, if no error handler is set, any exception thrown from a {@link RequestHandler} will cause the connection to the client to be
     * reset. By setting an error handler this can be prevented, and a proper error response can be returned.
     * <p>
     * If the error handler itself throws an error, the connection to the client will still be reset.
     *
     * @param <X> The error type.
     * @param errorType The error type.
     * @param errorHandler The error handler for the given error type.
     * @throws NullPointerException If the given error type or error handler is {@code null}.
     */
    public <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler) {
        Objects.requireNonNull(errorType);
        Objects.requireNonNull(errorHandler);

        delegatingRequestHandler.setErrorHandler(errorType, errorHandler);
    }

    /**
     * Clears all error handlers.
     */
    public void clearErrorHandlers() {
        delegatingRequestHandler.clearErrorHandlers();
    }

    @Override
    public void close() throws IOException {
        httpServer.close();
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

    private static final class DelegatingRequestHandler implements HttpRequestHandler {

        private final List<Endpoint> endpoints = new ArrayList<>();
        private final Map<Class<? extends Throwable>, ErrorHandler<?>> errorHandlers = new HashMap<>();

        @Override
        public void handle(ClassicHttpRequest httpRequest, ClassicHttpResponse httpResponse, HttpContext context) throws HttpException, IOException {
            String path = httpRequest.getPath();
            int indexOfQueryParams = path.indexOf('?');
            if (indexOfQueryParams != -1) {
                path = path.substring(0, indexOfQueryParams);
            }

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
                httpResponse.setCode(StatusCode.NOT_IMPLEMENTED);
                return;
            }
            Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);
            Response response = new ClassicHttpResponseWrapper(httpResponse);
            try {
                requestHandler.handle(request, response);
            } catch (OutOfMemoryError e) {
                throw e;
            } catch (Error | RuntimeException | IOException e) { // NOSONAR
                ErrorHandler<Throwable> errorHandler = findErrorHandler(e);
                if (errorHandler == null) {
                    throw e;
                }
                errorHandler.handle(e, request, response);
            }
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

    private static String emptyIfNull(String s) {
        return s != null ? s : "";
    }

    static final class ClassicHttpRequestWrapper implements Request {

        private final ClassicHttpRequest request;
        private final PathMatchResult pathMatchResult;

        private final URI uri;
        private final String path;
        private final Parameters queryParameters;
        private final Headers headers;
        private final Optional<Body> body;

        ClassicHttpRequestWrapper(ClassicHttpRequest request, PathMatchResult pathMatchResult) throws IOException {
            this.request = request;
            this.pathMatchResult = pathMatchResult;

            this.uri = extractUri(request);
            URIBuilder uriBuilder = new URIBuilder(uri);
            this.path = emptyIfNull(uriBuilder.getPath());
            this.queryParameters = new NameValuePairParameters(uriBuilder.getQueryParams());
            this.headers = new HttpMessageHeaders(request);
            @SuppressWarnings("resource")
            HttpEntity entity = request.getEntity();
            this.body = Optional.ofNullable(toBody(entity));
        }

        static URI extractUri(ClassicHttpRequest request) {
            try {
                return request.getUri();
            } catch (URISyntaxException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public String method() {
            return request.getMethod();
        }

        @Override
        public URI uri() {
            return this.uri;
        }

        @Override
        public Optional<String> scheme() {
            return Optional.ofNullable(request.getScheme());
        }

        @Override
        public Optional<String> userInfo() {
            return Optional.ofNullable(request.getAuthority())
                    .map(URIAuthority::getUserInfo);
        }

        @Override
        public Optional<String> hostName() {
            return Optional.ofNullable(request.getAuthority())
                    .map(URIAuthority::getHostName);
        }

        @Override
        public OptionalInt port() {
            URIAuthority authority = request.getAuthority();
            int port = authority != null ? authority.getPort() : -1;
            return port != -1 ? OptionalInt.of(port) : OptionalInt.empty();
        }

        @Override
        public String path() {
            return path;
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

        private Body toBody(HttpEntity entity) throws IOException {
            if (entity == null) {
                return null;
            }

            byte[] content = getContent(entity);
            Optional<ContentType> contentType = Optional.ofNullable(entity.getContentType()).map(ContentType::parseLenient);
            OptionalLong contentLength = getContentLength(entity);
            Optional<String> contentEncoding = Optional.ofNullable(entity.getContentEncoding());
            boolean chunked = entity.isChunked();

            return new Body(content, contentType, contentLength, contentEncoding, chunked);
        }

        private byte[] getContent(HttpEntity entity) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            entity.writeTo(outputStream);
            return outputStream.toByteArray();
        }

        private OptionalLong getContentLength(HttpEntity entity) {
            long contentLength = entity.getContentLength();
            return contentLength <= 0 ? OptionalLong.empty() : OptionalLong.of(contentLength);
        }
    }

    static final class ClassicHttpResponseWrapper implements Response {

        private static final org.apache.hc.core5.http.Header[] NO_HEADERS = {};

        private final ClassicHttpResponse response;
        private final Headers headers;
        private Optional<Body> body;

        ClassicHttpResponseWrapper(ClassicHttpResponse response) {
            this.response = response;
            this.headers = new HttpMessageHeaders(response);
            this.body = Optional.empty();
        }

        @Override
        public Response statusCode(int statusCode, String reasonPhrase) {
            response.setCode(statusCode);
            response.setReasonPhrase(Optional.ofNullable(reasonPhrase)
                    .filter(Predicate.not(String::isBlank))
                    .or(() -> StatusCode.reasonPhrase(statusCode))
                    .orElse(null));
            return this;
        }

        @Override
        public int statusCode() {
            return response.getCode();
        }

        @Override
        public Optional<String> reasonPhrase() {
            return Optional.ofNullable(response.getReasonPhrase());
        }

        @Override
        public Response addHeader(String name, String value) {
            response.addHeader(name, value);
            return this;
        }

        @Override
        public Response setHeader(String name, String value) {
            boolean foundMatch = false;
            // response.setHeader overwrites the first but leaves all other occurrences intact
            // Therefore, first remove all but the first, then call response.setHeader
            for (Iterator<org.apache.hc.core5.http.Header> iterator = response.headerIterator(); iterator.hasNext(); ) {
                if (iterator.next().getName().equalsIgnoreCase(name)) {
                    if (foundMatch) {
                        iterator.remove();
                    } else {
                        foundMatch = true;
                    }
                }
            }
            response.setHeader(name, value);
            return this;
        }

        @Override
        public Response removeHeaders(String name) {
            response.removeHeaders(name);
            return this;
        }

        @Override
        public Response removeHeaders() {
            response.setHeaders(NO_HEADERS);
            return this;
        }

        @Override
        public Headers headers() {
            return headers;
        }

        @Override
        @SuppressWarnings("resource")
        public Response body(Body body) {
            HttpEntity entity = body != null ? new BodyHttpEntity(body) : null;
            response.setEntity(entity);
            this.body = Optional.ofNullable(body);
            return this;
        }

        @Override
        public Optional<Body> body() {
            return body;
        }
    }

    private static final class NameValuePairParameters implements Parameters {

        private final List<NameValuePair> nameValuePairs;

        private NameValuePairParameters(List<NameValuePair> nameValuePairs) {
            this.nameValuePairs = nameValuePairs;
        }

        @Override
        public int parameterCount() {
            return nameValuePairs.size();
        }

        @Override
        public Stream<String> names() {
            return nameValuePairs()
                    .map(NameValuePair::getName)
                    .distinct();
        }

        @Override
        public boolean contains(String name) {
            return nameValuePairs().anyMatch(nameValuePair -> nameValuePair.getName().equals(name));
        }

        @Override
        public Optional<String> firstValue(String name) {
            return values(name)
                    .filter(Objects::nonNull)
                    .findFirst();
        }

        @Override
        public Stream<String> values(String name) {
            return nameValuePairs(name)
                    .map(NameValuePair::getValue);
        }

        @Override
        public Iterator<Parameter> iterator() {
            return new Iterator<>() {
                private final Iterator<NameValuePair> iterator = nameValuePairs.iterator();

                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public Parameter next() {
                    return toParameter(iterator.next());
                }
            };
        }

        @Override
        public void forEach(BiConsumer<? super String, ? super Optional<String>> action) {
            Objects.requireNonNull(action);
            for (NameValuePair nameValuePair : nameValuePairs) {
                action.accept(nameValuePair.getName(), Optional.ofNullable(nameValuePair.getValue()));
            }
        }

        @Override
        public void forEach(Consumer<? super Parameter> action) {
            Objects.requireNonNull(action);
            for (NameValuePair nameValuePair : nameValuePairs) {
                action.accept(toParameter(nameValuePair));
            }
        }

        @Override
        public Stream<Parameter> stream() {
            return nameValuePairs().map(this::toParameter);
        }

        private Stream<NameValuePair> nameValuePairs() {
            return nameValuePairs.stream();
        }

        private Stream<NameValuePair> nameValuePairs(String name) {
            return nameValuePairs.stream()
                    .filter(nameValuePair -> nameValuePair.getName().equals(name));
        }

        private Parameter toParameter(NameValuePair nameValuePair) {
            return new Parameter(nameValuePair.getName(), nameValuePair.getValue());
        }
    }

    private static final class HttpMessageHeaders implements Headers {

        private final HttpMessage message;

        private HttpMessageHeaders(HttpMessage message) {
            this.message = message;
        }

        @Override
        public int headerCount() {
            int count = 0;
            for (Iterator<?> iterator = message.headerIterator(); iterator.hasNext(); ) {
                iterator.next();
                count++;
            }
            return count;
        }

        @Override
        public Stream<String> names() {
            final Set<String> seenHeaders = Collections.synchronizedSet(new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
            return messageHeaders()
                    .map(org.apache.hc.core5.http.Header::getName)
                    .filter(seenHeaders::add);
        }

        @Override
        public Optional<String> firstValue(String name) {
            return Optional.ofNullable(message.getFirstHeader(name))
                    .map(header -> emptyIfNull(header.getValue()));
        }

        @Override
        public Optional<String> lastValue(String name) {
            return Optional.ofNullable(message.getLastHeader(name))
                    .map(header -> emptyIfNull(header.getValue()));
        }

        @Override
        public Stream<String> values(String name) {
            return messageHeaders()
                    .filter(header -> header.getName().equalsIgnoreCase(name))
                    .map(header -> emptyIfNull(header.getValue()));
        }

        @Override
        public Iterator<Header> iterator() {
            return new Iterator<>() {
                private final Iterator<org.apache.hc.core5.http.Header> iterator = message.headerIterator();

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
            for (Iterator<org.apache.hc.core5.http.Header> iterator = message.headerIterator(); iterator.hasNext(); ) {
                org.apache.hc.core5.http.Header header = iterator.next();
                action.accept(header.getName(), emptyIfNull(header.getValue()));
            }
        }

        @Override
        public void forEach(Consumer<? super Header> action) {
            Objects.requireNonNull(action);
            for (Iterator<org.apache.hc.core5.http.Header> iterator = message.headerIterator(); iterator.hasNext(); ) {
                action.accept(toHeader(iterator.next()));
            }
        }

        @Override
        public Stream<Header> stream() {
            return messageHeaders().map(this::toHeader);
        }

        private Stream<org.apache.hc.core5.http.Header> messageHeaders() {
            Spliterator<org.apache.hc.core5.http.Header> spliterator = Spliterators.spliteratorUnknownSize(message.headerIterator(),
                    Spliterator.IMMUTABLE | Spliterator.NONNULL);
            return StreamSupport.stream(spliterator, false);
        }

        private Header toHeader(org.apache.hc.core5.http.Header header) {
            return new Header(header.getName(), emptyIfNull(header.getValue()));
        }
    }

    static final class BodyHttpEntity implements HttpEntity {

        private final Body body;

        private BodyHttpEntity(Body body) {
            this.body = body;
        }

        @Override
        public long getContentLength() {
            return body.contentLength().orElse(0);
        }

        @Override
        public String getContentType() {
            return body.contentType()
                    .map(ContentType::toString)
                    .orElse(null);
        }

        @Override
        public String getContentEncoding() {
            return body.contentEncoding().orElse(null);
        }

        @Override
        public boolean isChunked() {
            return body.isChunked();
        }

        @Override
        public Set<String> getTrailerNames() {
            return Set.of();
        }

        @Override
        public void close() {
            // does nothing
        }

        @Override
        public boolean isRepeatable() {
            return true;
        }

        @Override
        public InputStream getContent() throws IOException {
            return body.content();
        }

        @Override
        public void writeTo(OutputStream outStream) throws IOException {
            body.writeTo(outStream);
        }

        @Override
        public boolean isStreaming() {
            return false;
        }

        @Override
        public Supplier<List<? extends org.apache.hc.core5.http.Header>> getTrailers() {
            return null;
        }
    }
}
