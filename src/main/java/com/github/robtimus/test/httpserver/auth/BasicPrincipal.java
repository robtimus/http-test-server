/*
 * BasicPrincipal.java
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

package com.github.robtimus.test.httpserver.auth;

import java.security.Principal;
import java.util.Objects;

/**
 * Represents a {@link Principal} based on a Basic authentication's username.
 *
 * @author Rob Spoor
 * @param username The username for the {@link Principal}.
 */
public record BasicPrincipal(String username) implements Principal {

    /**
     * Creates a new Basic {@link Principal}.
     *
     * @param username The username for the {@link Principal}.
     */
    public BasicPrincipal {
        Objects.requireNonNull(username);
    }

    @Override
    public String getName() {
        return username;
    }

    @Override
    @SuppressWarnings("nls")
    public String toString() {
        return "Basic[username=" + username + "]";
    }
}
