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

import java.net.URI;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A representation of an HTTP request.
 *
 * @author Rob Spoor
 */
public interface Request {

    /**
     * Returns the HTTP method.
     *
     * @return The HTTP method.
     */
    String method();

    /**
     * Returns the request URI.
     *
     * @return The request URI.
     */
    URI uri();

    /**
     * Returns the scheme.
     *
     * @return An {@link Optional} describing the scheme, or {@link Optional#empty()} if no scheme is present.
     */
    Optional<String> scheme();

    /**
     * Returns the host name.
     *
     * @return An {@link Optional} describing the host name, or {@link Optional#empty()} if no host name is present.
     */
    Optional<String> hostName();

    /**
     * Returns the port.
     *
     * @return An {@link OptionalInt} describing the port, or {@link OptionalInt#empty()} if no port is present.
     */
    OptionalInt port();

    /**
     * Returns the path.
     *
     * @return The path.
     */
    String path();

    /**
     * Returns the result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     * This result allows retrieving values for any capturing groups defined in the path pattern without having to parse the path.
     *
     * @return The result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
     */
    PathMatchResult pathMatchResult();

    /**
     * Returns the query parameters.
     *
     * @return The query parameters.
     */
    Parameters queryParameters();

    /**
     * Returns the request headers.
     *
     * @return The request headers.
     */
    Headers headers();

    /**
     * Returns the request body.
     *
     * @return An {@link Optional} describing the request body, or {@link Optional#empty()} if no request body is present.
     */
    Optional<Body> body();

    /**
     * Returns the remote address of the client or last proxy that sent the request.
     *
     * @return An {@link Optional} describing the the remote address, or {@link Optional#empty()} if no remote address is present.
     */
    Optional<String> remoteAddress();
}
