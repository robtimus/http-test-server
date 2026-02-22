/*
 * HttpAuthenticator.java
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
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * An authenticator for {@code Authorization} and {@code Proxy-Authorization} header values.
 *
 * @author Rob Spoor
 */
@FunctionalInterface
@SuppressWarnings("nls")
public interface HttpAuthenticator {

    /**
     * Authenticates the value of an {@code Authorization} or {@code Proxy-Authorization} header.
     *
     * @param authorization The possibly {@code null} value of an {@code Authorization} or {@code Proxy-Authorization} header.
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
     * Returns an authenticator that delegates to this authenticator if an {@code Authorization} or {@code Proxy-Authorization} header is found.
     * Otherwise it will not fail authentication.
     *
     * @return An authenticator that delegates to another authenticator if an {@code Authorization} or {@code Proxy-Authorization} header is found,
     *         or returns {@code true} otherwise.
     */
    default HttpAuthenticator optional() {
        return optional(this);
    }

    /**
     * Returns an authenticator that delegates to another authenticator if an {@code Authorization} or {@code Proxy-Authorization} header is found.
     * Otherwise it will not fail authentication.
     *
     * @param authenticator The authenticator to delegate to if an {@code Authorization} or {@code Proxy-Authorization} header is found.
     * @return An authenticator that delegates to another authenticator if an {@code Authorization} or {@code Proxy-Authorization} header is found,
     *         or returns {@code true} otherwise.
     * @throws NullPointerException If the given authenticator is {@code null}.
     */
    static HttpAuthenticator optional(HttpAuthenticator authenticator) {
        Objects.requireNonNull(authenticator);

        return auth -> auth == null || authenticator.authenticate(auth);
    }

    /**
     * Returns an authenticator that does not allow any Authorization or Proxy-Authorization headers.
     *
     * @return An authenticator that does not allow any Authorization or Proxy-Authorization headers.
     */
    static HttpAuthenticator notAllowed() {
        return Objects::isNull;
    }

    /**
     * An authenticator of {@code Authorization} and {@code Proxy-Authorization} header values that requires basic authentication.
     *
     * @author Rob Spoor
     */
    @FunctionalInterface
    interface Basic extends HttpAuthenticator {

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
         * Authenticates the username and password as retrieved from an {@code Authorization} or {@code Proxy-Authorization} header value.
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
     * An authenticator of {@code Authorization} and {@code Proxy-Authorization} header values that requires bearer token authentication.
     *
     * @author Rob Spoor
     */
    @FunctionalInterface
    interface Bearer extends HttpAuthenticator {

        @Override
        default boolean authenticate(String authorization) {
            if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
                return false;
            }
            String token = authorization.substring(7).strip();
            return authenticateToken(token);
        }

        /**
         * Authenticates the bearer token as retrieved from an {@code Authorization} or {@code Proxy-Authorization} header value.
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
