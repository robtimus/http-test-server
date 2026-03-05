/*
 * BasicChallenge.java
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

import java.nio.charset.Charset;
import java.util.Objects;
import java.util.Optional;

/**
 * Represents a challenge for Basic authentication.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class BasicChallenge extends Challenge {

    private final String realm;
    private final Optional<Charset> charset;

    /**
     * Creates a new Basic challenge.
     *
     * @param realm The realm for the Basic authentication challenge.
     * @throws NullPointerException If the given realm is {@code null}.
     */
    public BasicChallenge(String realm) {
        super("Basic realm=\"%s\"".formatted(realm));
        this.realm = Objects.requireNonNull(realm);
        this.charset = Optional.empty();
    }

    /**
     * Creates a new Basic challenge.
     *
     * @param realm The realm for the Basic authentication challenge.
     * @param charset The charset for the Basic authentication challenge.
     * @throws NullPointerException If the given realm or charset is {@code null}.
     */
    public BasicChallenge(String realm, Charset charset) {
        super("Basic realm=\"%s\", charset=\"%s\"".formatted(realm, charset));
        this.realm = Objects.requireNonNull(realm);
        this.charset = Optional.of(charset);
    }

    /**
     * Returns the realm for the Basic authentication challenge.
     *
     * @return The realm for the Basic authentication challenge.
     */
    public String realm() {
        return realm;
    }

    /**
     * Returns the charset for the Basic authentication challenge.
     *
     * @return An {@link Optional} describing the charset for the Basic authentication challenge,
     *         or {@link Optional#empty()} if no charset is available.
     */
    public Optional<Charset> charset() {
        return charset;
    }
}
