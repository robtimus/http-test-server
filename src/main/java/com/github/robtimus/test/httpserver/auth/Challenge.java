/*
 * Challenge.java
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

import java.util.Objects;

/**
 * Represents a challenge as sent in {@code WWW-Authenticate} and {@code Proxy-Authenticate} headers.
 *
 * @author Rob Spoor
 */
public abstract class Challenge {

    private final String value;

    /**
     * Creates a new challenge.
     *
     * @param value The challenge's header value.
     */
    protected Challenge(String value) {
        this.value = Objects.requireNonNull(value);
    }

    /**
     * Returns the challenge's header value.
     *
     * @return The challenge's header value.
     */
    public final String value() {
        return value;
    }

    @Override
    public final String toString() {
        return value;
    }
}
