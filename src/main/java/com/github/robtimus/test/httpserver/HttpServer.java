/*
 * HttpServer.java
 * Copyright 2026 Rob Spoor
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

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.net.ssl.SSLContext;
import org.eclipse.jetty.alpn.server.ALPNServerConnectionFactory;
import org.eclipse.jetty.http2.server.HTTP2CServerConnectionFactory;
import org.eclipse.jetty.http2.server.HTTP2ServerConnectionFactory;
import org.eclipse.jetty.server.ConnectionFactory;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.SecureRequestCustomizer;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.SslConnectionFactory;
import org.eclipse.jetty.util.component.LifeCycle;
import org.eclipse.jetty.util.resource.Resource;
import org.eclipse.jetty.util.resource.ResourceFactory;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.eclipse.jetty.util.thread.QueuedThreadPool;

/**
 * The base class of all HTTP servers.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public abstract sealed class HttpServer implements AutoCloseable permits HttpTestServer, HttpTestProxy {

    private final Server server;
    private final Optional<SSLContext> sslContext;

    HttpServer(Server server, SSLContext sslContext) {
        this.server = server;
        this.sslContext = Optional.ofNullable(sslContext);
    }

    /**
     * Returns the SSL context.
     *
     * @return An {@link Optional} describing the SSL context, or {@link Optional#empty()} if HTTPS is not enabled.
     */
    public final Optional<SSLContext> sslContext() {
        return sslContext;
    }

    @Override
    public final void close() throws Exception {
        server.stop();
    }

    /**
     * An object for starting configurable HTTP servers with custom options.
     *
     * @author Rob Spoor
     * @param <S> The type of HTTP server to start.
     */
    public abstract static sealed class Starter<S extends HttpServer> permits HttpTestServer.Starter, HttpTestProxy.Starter {

        private final String threadPoolName;

        private int port;
        private HttpsConfig httpsConfig;
        private Set<SupportedVersion> supportedVersions;

        Starter(String threadPoolName) {
            this.threadPoolName = threadPoolName;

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
        public Starter<S> withPort(int port) {
            this.port = port;
            return this;
        }

        /**
         * Enables HTTPS, using a default {@link KeyStore} and {@link SSLContext}.
         *
         * @return This object.
         */
        public Starter<S> withHttps() {
            return withHttps(HttpsConfig.WithDefaultKeyStore.INSTANCE);
        }

        /**
         * Enables HTTPS.
         *
         * @param httpsConfig An object describing the HTTPS config to use.
         * @return This object.
         * @throws NullPointerException If the given {@link HttpsConfig} object is {@code null}.
         */
        public Starter<S> withHttps(HttpsConfig httpsConfig) {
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
        public Starter<S> withSupportedVersions(SupportedVersion firstVersion, SupportedVersion... additionalVersions) {
            this.supportedVersions = EnumSet.of(firstVersion, additionalVersions);
            return this;
        }

        /**
         * Starts a new HTTP server with the settings from this starter.
         *
         * @return The started HTTP server.
         * @throws Exception If the HTTP server could not be started.
         */
        @SuppressWarnings("squid:S112")
        public abstract S start() throws Exception;

        @SuppressWarnings("resource")
        final S start(Handler handler, Request.Handler errorHandler, Factory<S> factory) throws Exception {
            QueuedThreadPool threadPool = new QueuedThreadPool();
            threadPool.setName(threadPoolName);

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

            server.setHandler(handler);
            server.setErrorHandler(errorHandler);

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

            return factory.createServer(server, uri, sslContext);
        }

        private static ConnectionFactory[] getHttpConnectionFactories(Set<SupportedVersion> supportedVersions) {
            HttpConfiguration httpConfiguration = minimalHttpConfiguration();

            // For HTTP, HTTP/1.1 should come before HTTP/2,
            // see https://jetty.org/docs/jetty/12.1/programming-guide/server/http.html#connector-protocol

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

            HttpConfiguration httpsConfiguration = minimalHttpConfiguration();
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

        private static HttpConfiguration minimalHttpConfiguration() {
            HttpConfiguration httpConfiguration = new HttpConfiguration();
            httpConfiguration.setSendServerVersion(false);
            httpConfiguration.setSendXPoweredBy(false);
            httpConfiguration.setSendDateHeader(true);
            return httpConfiguration;
        }

        static URI createUri(String scheme, String hostname, int port) {
            try {
                return new URI(scheme, null, hostname, port, null, null, null);
            } catch (URISyntaxException e) {
                throw new IllegalStateException(e);
            }
        }

        interface Factory<S extends HttpServer> {

            S createServer(Server server, URI uri, SSLContext sslContext);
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

        /**
         * Returns a key store that can be used as trust store when {@link Starter#withHttps()} is used.
         * This method can be used instead of {@link HttpServer#sslContext()} with APIs that work with trust stores instead of directly with SSL
         * contexts.
         *
         * @return A key store that can be used as trust store when {@link Starter#withHttps()} is used.
         */
        public static KeyStore defaultTrustStore() {
            return WithDefaultKeyStore.INSTANCE.loadTrustStore();
        }

        abstract void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory);

        private static final class WithDefaultKeyStore extends HttpsConfig {

            private static final WithDefaultKeyStore INSTANCE = new WithDefaultKeyStore();

            @Override
            void configure(SslContextFactory.Server sslContextFactory, ResourceFactory resourceFactory) {
                URL keyStoreResourceUrl = HttpTestServer.class.getResource("localhost.p12");
                Resource keyStoreResource = resourceFactory.newMemoryResource(keyStoreResourceUrl);
                sslContextFactory.setKeyStoreResource(keyStoreResource);
                sslContextFactory.setKeyStorePassword("localhost");
            }

            private KeyStore loadTrustStore() {
                SslContextFactory.Server sslContextFactory = new SslContextFactory.Server();
                try (ResourceFactory.Closeable resourceFactory = ResourceFactory.closeable()) {
                    configure(sslContextFactory, resourceFactory);
                    LifeCycle.start(sslContextFactory);
                    return sslContextFactory.getTrustStore();
                } finally {
                    LifeCycle.stop(sslContextFactory);
                }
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
}
