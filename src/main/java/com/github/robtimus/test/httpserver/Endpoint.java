/*
 * Endpoint.java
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

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An endpoint for an {@link HttpTestServer}.
 *
 * @author Rob Spoor
 * @param pathPattern The {@linkplain #pathPattern() path pattern} for the new endpoint.
 * @param requestHandler The {@linkplain #requestHandler() request handler} for the new endpoint.
 */
public record Endpoint(Pattern pathPattern, RequestHandler requestHandler) {

    /**
     * Creates a new endpoint.
     *
     * @param pathPattern The {@linkplain #pathPattern() path pattern} for the new endpoint.
     * @param requestHandler The {@linkplain #requestHandler() request handler} for the new endpoint.
     */
    public Endpoint {
        Objects.requireNonNull(pathPattern);
        Objects.requireNonNull(requestHandler);
    }
}
