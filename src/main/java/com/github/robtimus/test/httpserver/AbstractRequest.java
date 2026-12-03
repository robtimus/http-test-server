/*
 * AbstractRequest.java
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
import java.security.Principal;
import java.util.Optional;
import java.util.OptionalInt;
import org.eclipse.jetty.util.URIUtil;

/**
 * A basic representation of an HTTP request.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public abstract sealed class AbstractRequest permits Request, ProxyRequest {

    private final HttpVersion httpVersion;
    private final String method;
    private final URI uri;
    private final Optional<String> scheme;
    private final Optional<String> hostName;
    private final OptionalInt port;
    private final Parameters queryParameters;
    private final Headers headers;
    private final Cookies cookies;
    private final Optional<String> remoteAddress;

    AbstractRequest(org.eclipse.jetty.server.Request jettyRequest) {
        this.httpVersion = getHttpVersion(jettyRequest);
        this.method = jettyRequest.getMethod();
        this.uri = jettyRequest.getHttpURI().toURI();
        this.scheme = Optional.ofNullable(jettyRequest.getHttpURI().getScheme());
        this.hostName = Optional.ofNullable(jettyRequest.getHttpURI().getHost());
        this.port = port(jettyRequest.getHttpURI().getPort());
        /*
         * Don't use org.eclipse.jetty.server.Request.extractQueryParameters, as that
         * a) combines parameters, and
         * b) turns no values into empty values
         */
        this.queryParameters = Parameters.parse(jettyRequest.getHttpURI().getQuery());
        this.headers = new Headers(jettyRequest.getHeaders().asImmutable());
        this.cookies = new Cookies(org.eclipse.jetty.server.Request.getCookies(jettyRequest));
        this.remoteAddress = Optional.of(org.eclipse.jetty.server.Request.getRemoteAddr(jettyRequest));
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
        return method;
    }

    /**
     * Returns the request URI.
     *
     * @return The request URI.
     */
    public URI uri() {
        return uri;
    }

    /**
     * Returns the scheme.
     *
     * @return An {@link Optional} describing the scheme, or {@link Optional#empty()} if no scheme is present.
     */
    public Optional<String> scheme() {
        return scheme;
    }

    /**
     * Returns the host name.
     *
     * @return An {@link Optional} describing the host name, or {@link Optional#empty()} if no host name is present.
     */
    public Optional<String> hostName() {
        return hostName;
    }

    /**
     * Returns the port.
     *
     * @return An {@link OptionalInt} describing the port, or {@link OptionalInt#empty()} if no port is present.
     */
    public OptionalInt port() {
        return port;
    }

    static OptionalInt port(int port) {
        return port == URIUtil.UNDEFINED_PORT ? OptionalInt.empty() : OptionalInt.of(port);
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
     * Returns a {@link Principal} representing the current authenticated user.
     *
     * @return An {@link Optional} describing a {@link Principal} representing the current authenticated user,
     *         or {@link Optional#empty()} if no authenticated user was provided.
     */
    public abstract Optional<Principal> principal();

    /**
     * Returns a {@link Principal} representing the current authenticated user of a specific type.
     *
     * @param <P> The type of {@link Principal} to return.
     * @param principalType The type of {@link Principal} to return.
     * @return An {@link Optional} describing a {@link Principal} representing the current authenticated user of the given type,
     *         or {@link Optional#empty()} if no authenticated user was provided or it was not an instance of the given type.
     * @throws NullPointerException If the given type is {@code null}.
     * @see #principal()
     */
    public <P extends Principal> Optional<P> principal(Class<P> principalType) {
        return principal()
                .filter(principalType::isInstance)
                .map(principalType::cast);
    }

    /**
     * Returns the remote address of the client or last proxy that sent the request.
     *
     * @return An {@link Optional} describing the the remote address, or {@link Optional#empty()} if no remote address is present.
     */
    public Optional<String> remoteAddress() {
        return remoteAddress;
    }

    @Override
    public String toString() {
        return method + " " + uri;
    }
}
