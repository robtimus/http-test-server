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

import java.net.URI;
import java.util.Objects;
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
import com.github.robtimus.test.httpserver.auth.AuthenticationResult;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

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
        private HttpAuthenticator authenticator = null;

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
         * Sets the authenticator to use. The default is to not validate any proxy authorization at all.
         *
         * @param authenticator The authenticator to use.
         * @return This object.
         * @throws NullPointerException If the given authenticator is {@code null}.
         */
        public Starter withAuthenticator(HttpAuthenticator authenticator) {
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

    private static final class AuthenticatingConnectHandler extends ConnectHandler {

        private final HttpAuthenticator authenticator;

        private AuthenticatingConnectHandler(HttpAuthenticator authenticator) {
            this.authenticator = authenticator;
        }

        @Override
        protected boolean handleAuthentication(Request request, Response response, String address) {
            if (authenticator != null) {
                String proxyAuthorization = request.getHeaders().get(HttpHeader.PROXY_AUTHORIZATION);
                AuthenticationResult authenticationResult = authenticator.authenticate(proxyAuthorization);
                if (authenticationResult instanceof AuthenticationResult.Failure failure) {
                    response.getHeaders().add(HttpHeader.PROXY_AUTHENTICATE, failure.challenge().value());
                    return false;
                }
            }
            return true;
        }
    }

    private static final class AuthenticatingProxyHandler extends ProxyHandler {

        private final boolean useForwardedHeader;
        private final HttpAuthenticator authenticator;

        private AuthenticatingProxyHandler(boolean useForwardedHeader, HttpAuthenticator authenticator) {
            this.useForwardedHeader = useForwardedHeader;
            this.authenticator = authenticator;
        }

        @Override
        public boolean handle(Request clientToProxyRequest, Response proxyToClientResponse, Callback proxyToClientCallback) {
            if (authenticator != null) {
                String proxyAuthorization = clientToProxyRequest.getHeaders().get(HttpHeader.PROXY_AUTHORIZATION);
                AuthenticationResult authenticationResult = authenticator.authenticate(proxyAuthorization);
                if (authenticationResult instanceof AuthenticationResult.Failure failure) {
                    proxyToClientResponse.getHeaders().add(HttpHeader.PROXY_AUTHENTICATE, failure.challenge().value());
                    Response.writeError(clientToProxyRequest, proxyToClientResponse, proxyToClientCallback,
                            HttpStatus.PROXY_AUTHENTICATION_REQUIRED_407);
                    return true;
                }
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
