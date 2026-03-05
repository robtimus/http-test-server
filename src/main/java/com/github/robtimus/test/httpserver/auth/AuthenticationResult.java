/*
 * AuthenticationResult.java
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
 * Represents the result of authenticating an {@code Authorization} or {@code Proxy-Authorization} header value.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public abstract sealed class AuthenticationResult {

    private static final AuthenticationResult SUCCESS = new Success();

    private AuthenticationResult() {
    }

    /**
     * Returns an authentication result that represents successful authentication.
     *
     * @return An authentication result that represents successful authentication.
     */
    public static AuthenticationResult success() {
        return SUCCESS;
    }

    /**
     * Returns an authentication result that represents failed authentication.
     *
     * @param challenge The challenge that should be used for a {@code WWW-Authenticate} or {@code Proxy-Authenticate} header.
     * @return An authentication result that represents failed authentication.
     * @throws NullPointerException If the given challenge is {@code null}.
     */
    public static AuthenticationResult failed(Challenge challenge) {
        Objects.requireNonNull(challenge);

        return new Failure(challenge);
    }

    /**
     * Represents a success result of authenticating an {@code Authorization} or {@code Proxy-Authorization} header value.
     *
     * @author Rob Spoor
     */
    public static final class Success extends AuthenticationResult {

        private Success() {
        }

        @Override
        public String toString() {
            return "AuthenticationResult.Success";
        }
    }

    /**
     * Represents a failure result of authenticating an {@code Authorization} or {@code Proxy-Authorization} header value.
     *
     * @author Rob Spoor
     */
    public static final class Failure extends AuthenticationResult {

        private final Challenge challenge;

        private Failure(Challenge challenge) {
            this.challenge = challenge;
        }

        /**
         * Returns the challenge that should be used for a {@code WWW-Authenticate} or {@code Proxy-Authenticate} header.
         *
         * @return The challenge that should be used for a {@code WWW-Authenticate} or {@code Proxy-Authenticate}.
         */
        public Challenge challenge() {
            return challenge;
        }

        @Override
        public String toString() {
            return "AuthenticationResult.Failure[challenge=" + challenge + "]";
        }
    }
}
