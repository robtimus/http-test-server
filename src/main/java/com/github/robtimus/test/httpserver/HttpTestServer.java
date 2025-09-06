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
import java.net.URISyntaxException;
import java.net.URL;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import javax.net.ssl.SSLContext;
import org.eclipse.jetty.alpn.server.ALPNServerConnectionFactory;
import org.eclipse.jetty.http2.server.HTTP2CServerConnectionFactory;
import org.eclipse.jetty.http2.server.HTTP2ServerConnectionFactory;
import org.eclipse.jetty.server.ConnectionFactory;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.SecureRequestCustomizer;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.SslConnectionFactory;
import org.eclipse.jetty.util.Callback;
import org.eclipse.jetty.util.resource.Resource;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.eclipse.jetty.util.thread.QueuedThreadPool;

/**
 * An HTTP server that can be used in unit tests.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpTestServer implements AutoCloseable {

    private final Server server;
    private final DelegatingHandler delegatingHandler;
    private final URI baseUri;
    private final Optional<SSLContext> sslContext;

    private HttpTestServer(Server server, DelegatingHandler delegatingHandler, URI baseUri, SSLContext sslContext) {
        this.server = server;
        this.delegatingHandler = delegatingHandler;
        this.baseUri = baseUri;
        this.sslContext = Optional.ofNullable(sslContext);
    }

    /**
     * Starts a new HTTP test server with default options.
     *
     * @return The started HTTP test server.
     * @throws Exception If the HTTP test server could not be started.
     */
    public static HttpTestServer start() throws Exception {
        return start(null);
    }

    @SuppressWarnings("resource")
    private static HttpTestServer start(Starter starter) throws Exception {
        int port;
        HttpsConfig httpsConfig;
        Set<SupportedVersion> supportedVersions;

        if (starter == null) {
            port = 0;
            httpsConfig = null;
            supportedVersions = EnumSet.of(SupportedVersion.HTTP1);
        } else {
            port = starter.port;
            httpsConfig = starter.httpsConfig;
            supportedVersions = starter.supportedVersions;
        }

        QueuedThreadPool threadPool = new QueuedThreadPool();
        threadPool.setName("http-test-server");

        Server server = new Server(threadPool);

        SslContextFactory.Server sslContextFactory;
        ConnectionFactory[] connectionFactories;

        if (httpsConfig == null) {
            sslContextFactory = null;
            connectionFactories = getHttpConnectionFactories(supportedVersions);
        } else {
            sslContextFactory = new SslContextFactory.Server();
            ResourceFactory.LifeCycle resourceFactory = ResourceFactory.lifecycle();
            server.addBean(resourceFactory);

            httpsConfig.configure(sslContextFactory, resourceFactory);

            connectionFactories = getHttpsConnectionFactories(supportedVersions, sslContextFactory);
        }
        ServerConnector connector = new ServerConnector(server, connectionFactories);

        if (port != 0) {
            connector.setPort(port);
        }
        server.addConnector(connector);

        DelegatingHandler requestHandler = new DelegatingHandler();
        server.setHandler(requestHandler);
        server.setErrorHandler(new DefaultErrorHandler());

        server.start();

        String scheme;
        SSLContext sslContext;

        if (sslContextFactory == null) {
            scheme = "http";
            sslContext = null;
        } else {
            scheme = "https";
            sslContext = sslContextFactory.getSslContext();
        }

        URI uri = createUri(scheme, "localhost", server.getURI().getPort());

        return new HttpTestServer(server, requestHandler, uri, sslContext);
    }

    private static ConnectionFactory[] getHttpConnectionFactories(Set<SupportedVersion> supportedVersions) {
        HttpConfiguration httpConfiguration = new HttpConfiguration();

        // For HTTP, HTTP/1.1 should come before HTTP/2, see https://jetty.org/docs/jetty/12.1/programming-guide/server/http.html#connector-protocol

        List<ConnectionFactory> connectionFactories = new ArrayList<>(2);
        if (supportedVersions.contains(SupportedVersion.HTTP1)) {
            connectionFactories.add(new HttpConnectionFactory(httpConfiguration));
        }
        if (supportedVersions.contains(SupportedVersion.HTTP2)) {
            // Clear-text HTTP/2
            connectionFactories.add(new HTTP2CServerConnectionFactory(httpConfiguration));
        }
        return connectionFactories.toArray(ConnectionFactory[]::new);
    }

    private static ConnectionFactory[] getHttpsConnectionFactories(Set<SupportedVersion> supportedVersions,
                                                                   SslContextFactory.Server sslContextFactory) {

        HttpConfiguration httpsConfiguration = new HttpConfiguration();
        httpsConfiguration.addCustomizer(new SecureRequestCustomizer());

        List<ConnectionFactory> connectionFactories = new ArrayList<>(4);

        ALPNServerConnectionFactory alpn = new ALPNServerConnectionFactory();
        connectionFactories.add(alpn);

        // Prefer HTTP/2 over HTTP/1.1, like on https://jetty.org/docs/jetty/12.1/programming-guide/server/http.html#connector-protocol
        // Default to the lowest version if ALPN is not supported by the client

        if (supportedVersions.contains(SupportedVersion.HTTP2)) {
            HTTP2ServerConnectionFactory http2 = new HTTP2ServerConnectionFactory(httpsConfiguration);
            connectionFactories.add(http2);
            alpn.setDefaultProtocol(http2.getProtocol());
        }

        if (supportedVersions.contains(SupportedVersion.HTTP1)) {
            HttpConnectionFactory http1 = new HttpConnectionFactory(httpsConfiguration);
            connectionFactories.add(http1);
            alpn.setDefaultProtocol(http1.getProtocol());
        }

        SslConnectionFactory tls = new SslConnectionFactory(sslContextFactory, alpn.getProtocol());
        connectionFactories.add(0, tls);

        return connectionFactories.toArray(ConnectionFactory[]::new);
    }

    /**
     * Returns an object for starting {@link HttpTestServer} instances.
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
     * Returns the SSL context.
     *
     * @return An {@link Optional} describing the SSL context, or {@link Optional#empty()} if HTTPS is not enabled.
     */
    public Optional<SSLContext> sslContext() {
        return sslContext;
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
     * An object for starting configurable {@link HttpTestServer} instances with custom options.
     *
     * @author Rob Spoor
     */
    public static final class Starter {

        private int port;
        private HttpsConfig httpsConfig;
        private Set<SupportedVersion> supportedVersions;

        private Starter() {
            this.port = 0;
            this.httpsConfig = null;
            this.supportedVersions = EnumSet.of(SupportedVersion.HTTP1);
        }

        /**
         * Sets the port to use. The default is 0.
         *
         * @param port The port to use; 0 for a random port.
         * @return This object.
         */
        public Starter withPort(int port) {
            this.port = port;
            return this;
        }

        /**
         * Enables HTTPS, using a default {@link KeyStore} and {@link SSLContext}.
         *
         * @return This object.
         */
        public Starter withHttps() {
            return withHttps(new HttpsConfig.WithDefaultKeyStore());
        }

        /**
         * Enables HTTPS.
         *
         * @param httpsConfig An object describing the HTTPS config to use.
         * @return This object.
         * @throws NullPointerException If the given {@link HttpsConfig} object is {@code null}.
         */
        public Starter withHttps(HttpsConfig httpsConfig) {
            this.httpsConfig = Objects.requireNonNull(httpsConfig);
            return this;
        }

        /**
         * Sets the supported HTTP versions. The default is only HTTP/1.1.
         *
         * @param firstVersion The first version.
         * @param additionalVersions Zero or more additional versions.
         * @return This object.
         * @throws NullPointerException If any of the given versions is {@code null}.
         */
        public Starter withSupportedVersions(SupportedVersion firstVersion, SupportedVersion... additionalVersions) {
            this.supportedVersions = EnumSet.of(firstVersion, additionalVersions);
            return this;
        }

        /**
         * Starts a new HTTP test server with the settings from this starter.
         *
         * @return The started HTTP test server.
         * @throws Exception If the HTTP test server could not be started.
         */
        public HttpTestServer start() throws Exception {
            return HttpTestServer.start(this);
        }
    }

    /**
     * Configuration for HTTPS.
     *
     * @author Rob Spoor
     */
    public abstract static sealed class HttpsConfig {

        private HttpsConfig() {
        }

        /**
         * Returns an {@code HttpsConfig} object that uses a custom {@link KeyStore}.
         *
         * @param keyStore The {@link KeyStore} to use.
         * @param password The password to use to access keys in the {@link KeyStore}.
         * @return An {@code HttpsConfig} object that uses the given {@link KeyStore}.
         * @throws NullPointerException If the given {@link KeyStore} or password is {@code null}.
         */
        public static HttpsConfig usingKeyStore(KeyStore keyStore, String password) {
            Objects.requireNonNull(keyStore);
            Objects.requireNonNull(password);
            return new UsingKeyStore(keyStore, password);
        }

        /**
         * Returns an {@code HttpsConfig} object that uses a custom {@link SSLContext}.
         *
         * @param sslContext The {@link SSLContext} to use.
         * @return An {@code HttpsConfig} object that uses the given {@link SSLContext}.
         * @throws NullPointerException If the given {@link SSLContext} is {@code null}.
         */
        public static HttpsConfig usingSslContext(SSLContext sslContext) {
            Objects.requireNonNull(sslContext);
            return new UsingSslContext(sslContext);
        }

        abstract void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory);

        private static final class WithDefaultKeyStore extends HttpsConfig {

            @Override
            void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory) {
                URL keyStoreResourceUrl = HttpTestServer.class.getResource("localhost.p12");
                Resource keyStoreResource = resourceFactory.newMemoryResource(keyStoreResourceUrl);
                sslContextFactory.setKeyStoreResource(keyStoreResource);
                sslContextFactory.setKeyStorePassword("localhost");
            }

            // No need to override toString(), instances of this class are not available externally
        }

        private static final class UsingKeyStore extends HttpsConfig {

            private final KeyStore keyStore;
            private final String password;

            private UsingKeyStore(KeyStore keyStore, String password) {
                this.keyStore = keyStore;
                this.password = password;
            }

            @Override
            void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory) {
                sslContextFactory.setKeyStore(keyStore);
                sslContextFactory.setTrustStore(keyStore);
                sslContextFactory.setKeyManagerPassword(password);
            }

            @Override
            public String toString() {
                return HttpsConfig.class.getName() + "#usingKeyStore(" + keyStore + ", ***)";
            }
        }

        private static final class UsingSslContext extends HttpsConfig {

            private final SSLContext sslContext;

            private UsingSslContext(SSLContext sslContext) {
                this.sslContext = sslContext;
            }

            @Override
            void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory) {
                sslContextFactory.setSslContext(sslContext);
            }

            @Override
            public String toString() {
                return HttpsConfig.class.getName() + "#usingSslContext(" + sslContext + ")";
            }
        }
    }

    /**
     * The possible supported HTTP versions.
     *
     * @author Rob Spoor
     */
    public enum SupportedVersion {
        /** Represents HTTP/1.1. */
        HTTP1,

        /** Represents HTTP/2. */
        HTTP2,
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
            Request request = new Request(jettyRequest, pathMatchResult);
            Response response = new Response(jettyRequest, jettyResponse);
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
            response.flush();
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
}
