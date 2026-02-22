/*
 * HttpTestProxy.java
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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.net.URI;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import javax.net.ssl.SSLContext;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpStatus;
import org.eclipse.jetty.http.HttpURI;
import org.eclipse.jetty.proxy.ProxyHandler;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.handler.ConnectHandler;
import org.eclipse.jetty.util.Callback;

/**
 * An HTTP proxy that can be used in unit tests.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpTestProxy extends HttpServer {

    private static final Starter DEFAULT_STARTER = new Starter();

    private final URI proxyUri;

    private HttpTestProxy(Server server, URI proxyUri, SSLContext sslContext) {
        super(server, sslContext);
        this.proxyUri = proxyUri;
    }

    /**
     * Starts a new HTTP test proxy with default options.
     *
     * @return The started HTTP test proxy.
     * @throws Exception If the HTTP test proxy could not be started.
     */
    public static HttpTestProxy start() throws Exception {
        return DEFAULT_STARTER.start();
    }

    /**
     * Returns an object for starting {@code HttpTestProxy} instances.
     *
     * @return A new starter with default settings.
     */
    public static Starter custom() {
        return new Starter();
    }

    /**
     * Returns the URI for the test proxy.
     *
     * @return The URI for the test proxy.
     */
    public URI proxyUri() {
        return proxyUri;
    }

    /**
     * An object for starting configurable {@link HttpTestProxy} instances with custom options.
     *
     * @author Rob Spoor
     */
    public static final class Starter extends HttpServer.Starter<HttpTestProxy> {

        private boolean useForwardedHeader = false;
        private Authenticator authenticator = Authenticator.notAllowed();

        private Starter() {
            super("http-test-proxy");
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
         * Enables or disables sending the
         * <a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Forwarded">{@code Forwarded}</a> header.
         * If enabled, the {@code Forwarded} header will be sent, otherwise {@code X-Forwarded-*} headers like {@code X-Forwarded-For} will be sent.
         * The default is {@code false}
         *
         * @param useForwardedHeader {@code true} to enable sending the {@code Forwarded} header, or {@code false} otherwise.
         * @return This object.
         */
        public Starter withFowardedHeader(boolean useForwardedHeader) {
            this.useForwardedHeader = useForwardedHeader;
            return this;
        }

        /**
         * Sets the authenticator to use. The default is {@link Authenticator#notAllowed()}.
         *
         * @param authenticator The authenticator to use.
         * @return This object.
         * @throws NullPointerException If the given authenticator is {@code null}.
         */
        public Starter withAuthenticator(Authenticator authenticator) {
            this.authenticator = Objects.requireNonNull(authenticator);
            return this;
        }

        @Override
        public HttpTestProxy start() throws Exception {
            AuthenticatingConnectHandler connectHandler = new AuthenticatingConnectHandler(authenticator);

            AuthenticatingProxyHandler proxyHandler = new AuthenticatingProxyHandler(useForwardedHeader, authenticator);
            connectHandler.setHandler(proxyHandler);

            return super.start(connectHandler, null, HttpTestProxy::new);
        }
    }

    /**
     * An authenticator of Proxy-Authorization header values.
     *
     * @author Rob Spoor
     */
    @FunctionalInterface
    public interface Authenticator {

        /**
         * Authenticates the value of a Proxy-Authorization header.
         *
         * @param authorization The possibly {@code null} value of a Proxy-Authorization header.
         * @return {@code true} If the value is valid, or {@code false} otherwise.
         */
        boolean authenticate(String authorization);

        /**
         * Factory method for turning {@link Basic}-shaped lambdas into {@code Basics}.
         *
         * @param authenticator The lambda to return as {@link Basic}.
         * @return The given lambda as {@link Basic}.
         * @throws NullPointerException If the given authenticator is {@code null}.
         */
        static Basic basic(Basic authenticator) {
            return Objects.requireNonNull(authenticator);
        }

        /**
         * Factory method for turning {@link Bearer}-shaped lambdas into {@code Bearers}.
         *
         * @param authenticator The lambda to return as {@link Bearer}.
         * @return The given lambda as {@link Bearer}.
         * @throws NullPointerException If the given authenticator is {@code null}.
         */
        static Bearer bearer(Bearer authenticator) {
            return Objects.requireNonNull(authenticator);
        }

        /**
         * Returns an authenticator that delegates to this authenticator if a Proxy-Authorization header is found.
         * Otherwise it will not fail authentication.
         *
         * @return An authenticator that delegates to another authenticator if a Proxy-Authorization header is found,
         *         or returns {@code true} otherwise.
         */
        default Authenticator optional() {
            return optional(this);
        }

        /**
         * Returns an authenticator that delegates to another authenticator if a Proxy-Authorization header is found.
         * Otherwise it will not fail authentication.
         *
         * @param authenticator The authenticator to delegate to if a Proxy-Authorization header is found.
         * @return An authenticator that delegates to another authenticator if a Proxy-Authorization header is found,
         *         or returns {@code true} otherwise.
         * @throws NullPointerException If the given authenticator is {@code null}.
         */
        static Authenticator optional(Authenticator authenticator) {
            Objects.requireNonNull(authenticator);

            return auth -> auth == null || authenticator.authenticate(auth);
        }

        /**
         * Returns an authenticator that does not allow any Proxy-Authorization headers.
         *
         * @return An authenticator that does not allow any Proxy-Authorization headers.
         */
        static Authenticator notAllowed() {
            return Objects::isNull;
        }

        /**
         * An authenticator of Proxy-Authorization header values that requires basic authentication.
         *
         * @author Rob Spoor
         */
        @FunctionalInterface
        interface Basic extends Authenticator {

            @Override
            default boolean authenticate(String authorization) {
                if (authorization == null || !authorization.regionMatches(true, 0, "Basic ", 0, 6)) {
                    return false;
                }
                String credentials = new String(Base64.getDecoder().decode(authorization.substring(6).strip()), UTF_8);

                int index = credentials.indexOf(':');
                if (index == -1) {
                    return false;
                }
                String username = credentials.substring(0, index);
                String password = credentials.substring(index + 1);
                return authenticateUsernamePassword(username, password);
            }

            /**
             * Authenticates the username and password as retrieved from a Proxy-Authorization header value.
             *
             * @param username The username to authenticate.
             * @param password The password to authenticate.
             * @return {@code true} If the username and password combination is valid, or {@code false} otherwise.
             */
            boolean authenticateUsernamePassword(String username, String password);

            /**
             * Returns a basic authenticator that only allows a single username and password combination.
             *
             * @param username The username to allow.
             * @param password The password for the given username.
             * @return A basic authenticator that only allows the given username and password combination.
             * @throws NullPointerException If the given username or password is {@code null}.
             */
            static Basic withCredentials(String username, String password) {
                Objects.requireNonNull(username);
                Objects.requireNonNull(password);

                return (u, p) -> username.equals(u) && password.equals(p);
            }

            /**
             * Returns a basic authenticator that only allows username and password combinations for which a given map contains an entry.
             * The map determines whether the username lookup is case sensitive or not.
             *
             * @param credentials A map with the username and password combinations to allow.
             * @return A basic authenticator that only allows username and password combinations for which the given map contains an entry.
             * @throws NullPointerException If the given map is {@code null}.
             */
            static Basic withCredentials(Map<String, String> credentials) {
                Objects.requireNonNull(credentials);

                return withPasswordLookup(credentials::get);
            }

            /**
             * Returns a basic authenticator that only allows usernames for which a given function provides a matching password.
             *
             * @param passwordLookup A function that takes a given username and returns the expected password,
             *                       or {@code null} if the username is invalid.
             * @return A basic authenticator that only allows usernames for which the given function provides a matching password.
             * @throws NullPointerException If the given function is {@code null}.
             */
            static Basic withPasswordLookup(Function<? super String, String> passwordLookup) {
                Objects.requireNonNull(passwordLookup);

                return (u, p) -> {
                    String password = passwordLookup.apply(u);
                    return password != null && password.equals(p);
                };
            }
        }

        /**
         * An authenticator of Proxy-Authorization header values that requires bearer token authentication.
         *
         * @author Rob Spoor
         */
        @FunctionalInterface
        interface Bearer extends Authenticator {

            @Override
            default boolean authenticate(String authorization) {
                if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
                    return false;
                }
                String token = authorization.substring(7).strip();
                return authenticateToken(token);
            }

            /**
             * Authenticates the bearer token as retrieved from a Proxy-Authorization header value.
             *
             * @param token The bearer token to authenticate.
             * @return {@code true} If the bearer token is valid, or {@code false} otherwise.
             */
            boolean authenticateToken(String token);

            /**
             * Returns a bearer token authenticator that only allows a single token.
             *
             * @param token The token to allow.
             * @return A bearer token authenticator that only allows the given token.
             * @throws NullPointerException If the given token is {@code null}.
             */
            static Bearer withToken(String token) {
                Objects.requireNonNull(token);

                return token::equals;
            }
        }
    }

    private static final class AuthenticatingConnectHandler extends ConnectHandler {

        private final Authenticator authenticator;

        private AuthenticatingConnectHandler(Authenticator authenticator) {
            this.authenticator = authenticator;
        }

        @Override
        protected boolean handleAuthentication(Request request, Response response, String address) {
            String authorization = request.getHeaders().get(HttpHeader.PROXY_AUTHORIZATION);
            return authenticator.authenticate(authorization);
        }
    }

    private static final class AuthenticatingProxyHandler extends ProxyHandler {

        private final boolean useForwardedHeader;
        private final Authenticator authenticator;

        private AuthenticatingProxyHandler(boolean useForwardedHeader, Authenticator authenticator) {
            this.useForwardedHeader = useForwardedHeader;
            this.authenticator = authenticator;
        }

        @Override
        public boolean handle(Request clientToProxyRequest, Response proxyToClientResponse, Callback proxyToClientCallback) {
            String proxyAuthorization = clientToProxyRequest.getHeaders().get(HttpHeader.PROXY_AUTHORIZATION);
            if (!authenticator.authenticate(proxyAuthorization)) {
                proxyToClientResponse.setStatus(HttpStatus.PROXY_AUTHENTICATION_REQUIRED_407);
                proxyToClientCallback.succeeded();
                return true;
            }
            return super.handle(clientToProxyRequest, proxyToClientResponse, proxyToClientCallback);
        }

        @Override
        protected HttpURI rewriteHttpURI(Request clientToProxyRequest) {
            return clientToProxyRequest.getHttpURI();
        }

        @Override
        protected void addForwardedHeader(Request clientToProxyRequest, org.eclipse.jetty.client.Request proxyToServerRequest) {
            if (useForwardedHeader) {
                super.addForwardedHeader(clientToProxyRequest, proxyToServerRequest);
            } else {
                proxyToServerRequest.headers(headers -> headers.add(HttpHeader.X_FORWARDED_FOR, Request.getRemoteAddr(clientToProxyRequest)));
                proxyToServerRequest.headers(headers -> headers.add(HttpHeader.X_FORWARDED_PROTO, clientToProxyRequest.getHttpURI().getScheme()));
                String hostHeader = clientToProxyRequest.getHeaders().get(HttpHeader.HOST);
                if (hostHeader != null) {
                    proxyToServerRequest.headers(headers -> headers.add(HttpHeader.X_FORWARDED_HOST, hostHeader));
                }
                String localAddress = Request.getLocalAddr(clientToProxyRequest);
                if (localAddress != null) {
                    proxyToServerRequest.headers(headers -> headers.add(HttpHeader.X_FORWARDED_SERVER, localAddress));
                }
            }
        }
    }
}
