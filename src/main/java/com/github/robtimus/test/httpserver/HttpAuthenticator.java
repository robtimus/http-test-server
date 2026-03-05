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
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;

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
     * @return An object representing the authentication result.
     */
    AuthenticationResult authenticate(String authorization);

    /**
     * Returns an authenticator that will delegate to this authenticator, and if authentication fails to another authenticator.
     * If both authenticators fail to authenticate the value of an {@code Authorization} or {@code Proxy-Authorization} header the failure result
     * of this authenticator is returned.
     *
     * @param other The authenticator to delegate to if authentication with this authenticator fails.
     * @return An authenticator that will delegate to this authenticator, and if authentication fails to the given authenticator.
     * @throws NullPointerException If the given authenticator is {@code null}.
     */
    default HttpAuthenticator or(HttpAuthenticator other) {
        Objects.requireNonNull(other);

        return auth -> {
            AuthenticationResult authenticationResult = authenticate(auth);
            if (authenticationResult instanceof AuthenticationResult.Failure) {
                AuthenticationResult otherAuthenticationResult = other.authenticate(auth);
                if (otherAuthenticationResult instanceof AuthenticationResult.Success) {
                    return otherAuthenticationResult;
                }
            }
            return authenticationResult;
        };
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

        return auth -> auth == null
                ? AuthenticationResult.success()
                : authenticator.authenticate(auth);
    }

    /**
     * Returns an authenticator that requires Basic authentication.
     *
     * @param credentialPredicate A predicate that determines whether a Basic authorization's username and password combination is valid.
     * @param challengeSupplier A supplier for the challenge in case authentication fails.
     * @return An authenticator that requires Basic authentication that matches the given credential predicate.
     * @throws NullPointerException If the given predicate or supplier is {@code null}.
     */
    static HttpAuthenticator basic(BiPredicate<? super String, ? super String> credentialPredicate, Supplier<BasicChallenge> challengeSupplier) {
        Objects.requireNonNull(credentialPredicate);
        Objects.requireNonNull(challengeSupplier);

        return authorization -> {
            if (authorization == null || !authorization.regionMatches(true, 0, "Basic ", 0, 6)) {
                return AuthenticationResult.failed(challengeSupplier.get());
            }
            String credentials = new String(Base64.getDecoder().decode(authorization.substring(6).strip()), UTF_8);

            int index = credentials.indexOf(':');
            if (index == -1) {
                return AuthenticationResult.failed(challengeSupplier.get());
            }
            String username = credentials.substring(0, index);
            String password = credentials.substring(index + 1);

            return credentialPredicate.test(username, password)
                    ? AuthenticationResult.success()
                    : AuthenticationResult.failed(challengeSupplier.get());
        };
    }

    /**
     * Returns an authenticator that requires Basic authentication.
     *
     * @param passwordLookup A function that returns the password when given a username, or {@code null} if the username is not known.
     * @param challengeSupplier A supplier for the challenge in case authentication fails.
     * @return An authenticator that requires Basic authentication using the given function.
     * @throws NullPointerException If the given function or supplier is {@code null}.
     */
    static HttpAuthenticator basic(Function<? super String, String> passwordLookup, Supplier<BasicChallenge> challengeSupplier) {
        Objects.requireNonNull(passwordLookup);

        return basic((u, p) -> {
            String password = passwordLookup.apply(u);
            return password != null && password.equals(p);
        }, challengeSupplier);
    }

    /**
     * Returns an authenticator that requires Basic authentication.
     *
     * @param username The username to allow.
     * @param password The password for the given username.
     * @param challengeSupplier A supplier for the challenge in case authentication fails.
     * @return An authenticator that requires Basic authentication using the given username and password combination.
     * @throws NullPointerException If the given username, password or supplier is {@code null}.
     */
    static HttpAuthenticator basic(String username, String password, Supplier<BasicChallenge> challengeSupplier) {
        Objects.requireNonNull(username);
        Objects.requireNonNull(password);

        return basic((u, p) -> username.equals(u) && password.equals(p), challengeSupplier);
    }

    /**
     * Returns an authenticator that requires Basic authentication.
     * The given map determines whether the username lookup is case sensitive or not.
     *
     * @param credentials A map with the username and password combinations to allow.
     * @param challengeSupplier A supplier for the challenge in case authentication fails.
     * @return An authenticator that requires Basic authentication using the username and password combinations from the given map.
     * @throws NullPointerException If the given map or supplier is {@code null}.
     */
    static HttpAuthenticator basic(Map<String, String> credentials, Supplier<BasicChallenge> challengeSupplier) {
        Objects.requireNonNull(credentials);

        return basic(credentials::get, challengeSupplier);
    }

    /**
     * Represents a challenge as sent in {@code WWW-Authenticate} and {@code Proxy-Authenticate} headers.
     *
     * @author Rob Spoor
     */
    abstract class Challenge {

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

    /**
     * Represents a challenge for Basic authentication.
     *
     * @author Rob Spoor
     */
    final class BasicChallenge extends Challenge {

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

    /**
     * Represents the result of authenticating an {@code Authorization} or {@code Proxy-Authorization} header value.
     *
     * @author Rob Spoor
     */
    abstract sealed class AuthenticationResult {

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
}
