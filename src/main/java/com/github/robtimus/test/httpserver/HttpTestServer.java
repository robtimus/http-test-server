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

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import javax.net.ssl.SSLContext;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.util.Callback;

/**
 * An HTTP server that can be used in unit tests.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpTestServer extends HttpServer {

    private static final Starter DEFAULT_STARTER = new Starter();

    private final DelegatingHandler delegatingHandler;
    private final URI baseUri;

    private HttpTestServer(Server server, DelegatingHandler delegatingHandler, URI baseUri, SSLContext sslContext) {
        super(server, sslContext);
        this.delegatingHandler = delegatingHandler;
        this.baseUri = baseUri;
    }

    /**
     * Starts a new HTTP test server with default options.
     *
     * @return The started HTTP test server.
     * @throws Exception If the HTTP test server could not be started.
     */
    public static HttpTestServer start() throws Exception {
        return DEFAULT_STARTER.start();
    }

    /**
     * Returns an object for starting {@code HttpTestServer} instances.
     *
     * @return A new starter with default settings.
     */
    public static Starter custom() {
        return new Starter();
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
     * This method is equivalent to calling {@link #addEndpoint(Endpoint, Consumer)} with an operation that does nothing.
     *
     * @param endpoint The endpoint to add.
     * @throws NullPointerException If the given endpoint is {@code null}.
     */
    public void addEndpoint(Endpoint endpoint) {
        Objects.requireNonNull(endpoint);

        delegatingHandler.addEndpoint(endpoint, new Endpoint.Config());
    }

    /**
     * Adds an endpoint.
     * This method is equivalent to calling {@link #addEndpoint(Endpoint)} using an {@link Endpoint} that wraps the given pattern and request handler.
     *
     * @param pathPattern The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @throws NullPointerException If the given path pattern or request handler is {@code null}.
     * @see #addEndpoint(Endpoint)
     * @see Endpoint
     */
    public void addEndpoint(Pattern pathPattern, RequestHandler requestHandler) {
        addEndpoint(new Endpoint(pathPattern, requestHandler));
    }

    /**
     * Adds an endpoint.
     * This method is equivalent to calling {@link #addEndpoint(Pattern, RequestHandler)} using a newly compiled {@link Pattern}.
     *
     * @param pathRegex The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint, as a regex.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @throws NullPointerException If the given path regex or request handler is {@code null}.
     * @throws PatternSyntaxException If the given path regex is invalid.
     * @see Endpoint
     */
    public void addEndpoint(String pathRegex, RequestHandler requestHandler) {
        addEndpoint(Pattern.compile(pathRegex), requestHandler);
    }

    /**
     * Adds an endpoint.
     * <p>
     * If a request's path matches the {@linkplain Endpoint#pathPattern() path pattern} of multiple endpoints, the
     * {@linkplain Endpoint.Config#priority(int) priority} of endpoints determines which endpoint's
     * {@linkplain Endpoint#requestHandler() request handler} will be called. If multiple endpoints have the same priority, the request handler of the
     * endpoint that was added first will be called.
     *
     * @param endpoint The endpoint to add.
     * @param configConfigurer An operation that can be used to further configure the endpoint.
     * @throws NullPointerException If the given endpoint or operation is {@code null}.
     */
    public void addEndpoint(Endpoint endpoint, Consumer<Endpoint.Config> configConfigurer) {
        Objects.requireNonNull(endpoint);
        Objects.requireNonNull(configConfigurer);

        Endpoint.Config config = new Endpoint.Config();
        configConfigurer.accept(config);

        delegatingHandler.addEndpoint(endpoint, config);
    }

    /**
     * Adds an endpoint.
     * This method is equivalent to calling {@link #addEndpoint(Endpoint, Consumer)} using an {@link Endpoint} that wraps the given pattern and
     * request handler.
     *
     * @param pathPattern The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @param configConfigurer An operation that can be used to further configure the endpoint.
     * @throws NullPointerException If the given path pattern, request handler or operation is {@code null}.
     * @see #addEndpoint(Endpoint)
     * @see Endpoint
     */
    public void addEndpoint(Pattern pathPattern, RequestHandler requestHandler, Consumer<Endpoint.Config> configConfigurer) {
        addEndpoint(new Endpoint(pathPattern, requestHandler), configConfigurer);
    }

    /**
     * Adds an endpoint.
     * This method is equivalent to calling {@link #addEndpoint(Pattern, RequestHandler, Consumer)} using a newly compiled {@link Pattern}.
     *
     * @param pathRegex The {@linkplain Endpoint#pathPattern() path pattern} for the endpoint, as a regex.
     * @param requestHandler The {@linkplain Endpoint#requestHandler() request handler} for the endpoint.
     * @param configConfigurer An operation that can be used to further configure the endpoint.
     * @throws NullPointerException If the given path regex, request handler or operation is {@code null}.
     * @throws PatternSyntaxException If the given path regex is invalid.
     * @see Endpoint
     */
    public void addEndpoint(String pathRegex, RequestHandler requestHandler, Consumer<Endpoint.Config> configConfigurer) {
        addEndpoint(Pattern.compile(pathRegex), requestHandler, configConfigurer);
    }

    /**
     * Clears all endpoints.
     */
    public void clearEndpoints() {
        delegatingHandler.clearEndpoints();
    }

    /**
     * Sets an error handler for a specific error type.
     * This method is equivalent to calling {@link #setErrorHandler(Class, ErrorHandler, Consumer)} with an operation that does nothing.
     *
     * @param <X> The error type.
     * @param errorType The error type.
     * @param errorHandler The error handler for the given error type.
     * @throws NullPointerException If the given error type or error handler is {@code null}.
     */
    public <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler) {
        Objects.requireNonNull(errorType);
        Objects.requireNonNull(errorHandler);

        delegatingHandler.setErrorHandler(errorType, errorHandler, new ErrorHandler.Config());
    }

    /**
     * Sets an error handler for a specific error type.
     * Before the error handler will be invoked, the current response will be {@linkplain Response#reset() reset} unless the given operation calls
     * {@link ErrorHandler.Config#resetResponse(boolean) config.resetResponse(false)} or
     * {@link ErrorHandler.Config#preserveResponse() config.preserveResponse()} (which are
     * identical calls).
     * <p>
     * By default, if no error handler is set, any exception thrown from a {@link RequestHandler} will cause a 500 response with no body will be
     * returned. Such a response will also be returned if the error handler itself throws an exception.
     *
     * @param <X> The error type.
     * @param errorType The error type.
     * @param errorHandler The error handler for the given error type.
     * @param configConfigurer An operation that can be used to further configure the error handler.
     * @throws NullPointerException If the given error type, error handler or operation is {@code null}.
     */
    public <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler,
                                                      Consumer<ErrorHandler.Config> configConfigurer) {
        Objects.requireNonNull(errorType);
        Objects.requireNonNull(errorHandler);
        Objects.requireNonNull(configConfigurer);

        ErrorHandler.Config config = new ErrorHandler.Config();
        configConfigurer.accept(config);

        delegatingHandler.setErrorHandler(errorType, errorHandler, config);
    }

    /**
     * Clears all error handlers.
     */
    public void clearErrorHandlers() {
        delegatingHandler.clearErrorHandlers();
    }

    /**
     * An object for starting configurable {@link HttpTestServer} instances with custom options.
     *
     * @author Rob Spoor
     */
    public static final class Starter extends HttpServer.Starter<HttpTestServer> {

        private RawContent.Storage rawContentStorage = RawContent.Storage.inMemory();

        private Starter() {
            super("http-test-server");
        }

        @Override
        public Starter withPort(int port) {
            super.withPort(port);
            return this;
        }

        @Override
        public Starter withHttps() {
            super.withHttps();
            return this;
        }

        @Override
        public Starter withHttps(HttpsConfig httpsConfig) {
            super.withHttps(httpsConfig);
            return this;
        }

        @Override
        public Starter withSupportedVersions(SupportedVersion firstVersion, SupportedVersion... additionalVersions) {
            super.withSupportedVersions(firstVersion, additionalVersions);
            return this;
        }

        /**
         * Sets a directory to store request bodies in. This can prevent large request bodies from being stored in memory.
         * <p>
         * Sizes are based on content lengths. If a request contains no content length and has a non-empty body, they're bodies will be stored in the
         * given directory.
         *
         * @param baseDir The base directory to store request bodies in. It must exist and be writable.
         * @param sizeThreshold The threshold for storing request bodies. If request bodies are smaller they will be stored in memory instead.
         *                      Use a negative value to store all request bodies in the given directory.
         * @return This object.
         */
        public Starter withRequestBodyStorage(Path baseDir, long sizeThreshold) {
            Objects.requireNonNull(baseDir);
            rawContentStorage = RawContent.Storage.withBaseDir(baseDir, sizeThreshold);
            return this;
        }

        /**
         * Starts a new HTTP test server with the settings from this starter.
         *
         * @return The started HTTP test server.
         * @throws Exception If the HTTP test server could not be started.
         */
        @Override
        public HttpTestServer start() throws Exception {
            DelegatingHandler handler = new DelegatingHandler(rawContentStorage);
            DefaultErrorHandler errorHandler = new DefaultErrorHandler();

            return super.start(handler, errorHandler, (server, uri, sslContext) -> new HttpTestServer(server, handler, uri, sslContext));
        }
    }

    private static final class DelegatingHandler extends Handler.Abstract {

        private final List<EndpointRegistration> endpoints = new ArrayList<>();
        private final Map<Class<? extends Throwable>, ErrorHandlerRegistration<?>> errorHandlers = new HashMap<>();
        private final RawContent.Storage rawContentStorage;

        private DelegatingHandler(RawContent.Storage rawContentStorage) {
            this.rawContentStorage = rawContentStorage;
        }

        @Override
        public boolean handle(org.eclipse.jetty.server.Request jettyRequest, org.eclipse.jetty.server.Response jettyResponse, Callback callback)
                throws Exception {

            String path = jettyRequest.getHttpURI().getPath();

            RequestHandler requestHandler = null;
            Request.Path requestPath = null;
            synchronized (endpoints) {
                for (EndpointRegistration endpoint : endpoints) {
                    Pattern pathPattern = endpoint.pathPattern();
                    Matcher matcher = pathPattern.matcher(path);
                    if (matcher.matches()) {
                        requestHandler = endpoint.requestHandler();
                        requestPath = new Request.Path(matcher);
                        break;
                    }
                }
            }
            if (requestHandler == null) {
                jettyResponse.setStatus(StatusCode.NOT_IMPLEMENTED.value());
                callback.succeeded();
                return true;
            }
            try (RawContent.Storage.Container rawContentStorageContainer = rawContentStorage.container()) {
                Request request = new Request(jettyRequest, requestPath, rawContentStorageContainer);
                Response response = new Response(jettyRequest, jettyResponse, StatusCode.OK);
                try {
                    requestHandler.handle(request, response);
                } catch (OutOfMemoryError e) {
                    throw e;
                } catch (Error | RuntimeException | IOException e) { // NOSONAR
                    ErrorHandlerRegistration<Throwable> errorHandler = findErrorHandler(e);
                    if (errorHandler == null) {
                        response.reset();
                        response.setStatusCode(StatusCode.INTERNAL_SERVER_ERROR);
                    } else {
                        if (errorHandler.resetResponse()) {
                            response.reset();
                        }
                        errorHandler.handle(e, request, response);
                    }
                }
                response.flush();
                callback.succeeded();
                return true;
            }
        }

        private void addEndpoint(Endpoint endpoint, Endpoint.Config config) {
            synchronized (endpoints) {
                // Use the endpoint size as id
                // Since the only modifications to endpoints is adding elements or clearing, any id in the list will be unique
                endpoints.add(new EndpointRegistration(endpoint, config, endpoints.size()));
                endpoints.sort(EndpointRegistration.COMPARATOR);
            }
        }

        private void clearEndpoints() {
            synchronized (endpoints) {
                endpoints.clear();
            }
        }

        private <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler, ErrorHandler.Config config) {
            synchronized (errorHandlers) {
                errorHandlers.put(errorType, new ErrorHandlerRegistration<>(errorHandler, config));
            }
        }

        @SuppressWarnings("unchecked")
        private ErrorHandlerRegistration<Throwable> findErrorHandler(Throwable throwable) {
            synchronized (errorHandlers) {
                Class<?> errorType = throwable.getClass();
                while (errorType != Object.class) {
                    ErrorHandlerRegistration<?> errorHandler = errorHandlers.get(errorType);
                    if (errorHandler != null) {
                        // The actual type may not be throwable, but setErrorHandler ensures that instances of errorType are accepted by errorHandler,
                        // and the loop ensures that throwable is such an instance.
                        return (ErrorHandlerRegistration<Throwable>) errorHandler;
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

        private record EndpointRegistration(Pattern pathPattern, RequestHandler requestHandler, int priority, int id) {

            private static final Comparator<EndpointRegistration> COMPARATOR = Comparator
                    // Higher priorities come first
                    .comparingInt(EndpointRegistration::priority).reversed()
                    .thenComparingInt(EndpointRegistration::id);

            private EndpointRegistration(Endpoint endpoint, Endpoint.Config config, int id) {
                this(endpoint.pathPattern(), endpoint.requestHandler(), config.priority(), id);
            }
        }

        private record ErrorHandlerRegistration<X extends Throwable>(ErrorHandler<X> handler, boolean resetResponse) implements ErrorHandler<X> {

            private ErrorHandlerRegistration(ErrorHandler<X> handler, ErrorHandler.Config config) {
                this(handler, config.resetResponse());
            }

            @Override
            public void handle(X throwable, Request request, Response response) {
                handler.handle(throwable, request, response);
            }
        }
    }

    private static final class DefaultErrorHandler extends Handler.Abstract {

        @Override
        public boolean handle(org.eclipse.jetty.server.Request request, org.eclipse.jetty.server.Response response, Callback callback)
                throws Exception {

            response.setStatus(StatusCode.INTERNAL_SERVER_ERROR.value());
            response.getHeaders().clear();

            callback.succeeded();
            return true;
        }
    }
}
