/*
 * HttpAuthenticatorTest.java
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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import java.util.Base64;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junitpioneer.jupiter.params.IntRangeSource;

@SuppressWarnings("nls")
final class HttpAuthenticatorTest {

    private HttpAuthenticatorTest() {
    }

    @Nested
    class Or {

        @Test
        void testNullAuthenticator() {
            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));

            assertThrows(NullPointerException.class, () -> authenticator.or(null));
        }

        @Test
        void testThisSucceeds() {
            HttpAuthenticator first = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
            HttpAuthenticator second = mock();

            HttpAuthenticator combined = first.or(second);

            AuthenticationResult authenticationResult = combined.authenticate(getBasicAuthorization("test-user", "test-pass"));

            assertAuthenticationSuccess(authenticationResult);

            verifyNoInteractions(second);
        }

        @Test
        void testThisReturnsNone() {
            HttpAuthenticator first = authorization -> AuthenticationResult.NONE;
            HttpAuthenticator second = mock();

            HttpAuthenticator combined = first.or(second);

            AuthenticationResult authenticationResult = combined.authenticate(getBasicAuthorization("test-user", "test-pass"));

            assertAuthenticationNone(authenticationResult);

            verifyNoInteractions(second);
        }

        @Nested
        class ThisFails {

            @Test
            void testOtherSucceeds() {
                HttpAuthenticator first = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
                HttpAuthenticator second = HttpAuthenticator.basic("test-user2", "test-pass2", () -> new BasicChallenge("test2"));

                HttpAuthenticator combined = first.or(second);

                AuthenticationResult authenticationResult = combined.authenticate(getBasicAuthorization("test-user2", "test-pass2"));

                assertAuthenticationSuccess(authenticationResult);
            }

            @Test
            void testOtherIsNone() {
                HttpAuthenticator first = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
                HttpAuthenticator second = authorization -> AuthenticationResult.NONE;

                HttpAuthenticator combined = first.or(second);

                AuthenticationResult authenticationResult = combined.authenticate(getBasicAuthorization("test-user2", "test-pass2"));

                assertAuthenticationNone(authenticationResult);
            }

            @Test
            void testOtherFails() {
                HttpAuthenticator first = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
                HttpAuthenticator second = HttpAuthenticator.basic("test-user2", "test-pass2", () -> new BasicChallenge("test2"));

                HttpAuthenticator combined = first.or(second);

                AuthenticationResult authenticationResult = combined.authenticate(getBasicAuthorization("test-user3", "test-pass3"));

                assertAuthenticationFailure(authenticationResult, "test");
            }
        }
    }

    @Nested
    class Basic {

        @Test
        void testNull() {
            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));

            AuthenticationResult authenticationResult = authenticator.authenticate(null);

            assertAuthenticationFailure(authenticationResult);
        }

        @Test
        void testNonBasic() {
            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));

            AuthenticationResult authenticationResult = authenticator.authenticate("Bearer 12345");

            assertAuthenticationFailure(authenticationResult);
        }

        @Test
        void testUpperCase() {
            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));

            String authorization = getBasicAuthorization("test-user", "test-pass").replaceFirst("Basic", "BASIC");

            AuthenticationResult authenticationResult = authenticator.authenticate(authorization);

            assertAuthenticationSuccess(authenticationResult);
        }

        @Test
        void testNoPasswordGiven() {
            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "", () -> new BasicChallenge("test"));

            String authorization = "Basic " + Base64.getEncoder().encodeToString("test-user".getBytes(UTF_8));

            AuthenticationResult authenticationResult = authenticator.authenticate(authorization);

            assertAuthenticationFailure(authenticationResult);
        }

        @Nested
        class WithCredentials {

            @Nested
            class FromUsernameAndPassword {

                private static HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));

                @Test
                void testValidCredentials() {
                    testAuthenticate("test-user", "test-pass", true);
                }

                @Test
                void testInvalidUsername() {
                    testAuthenticate("TEST-USER", "test-pass", false);
                }

                @Test
                void testInvalidPassword() {
                    testAuthenticate("test-user", "TEST-PASS", false);
                }

                private void testAuthenticate(String username, String password, boolean expected) {
                    String authorization = getBasicAuthorization(username, password);

                    AuthenticationResult authenticationResult = authenticator.authenticate(authorization);

                    if (expected) {
                        assertAuthenticationSuccess(authenticationResult);
                    } else {
                        assertAuthenticationFailure(authenticationResult);
                    }
                }
            }

            @Nested
            class FromMap {

                private static HttpAuthenticator authenticator = HttpAuthenticator.basic(IntStream.range(0, 5)
                        .boxed()
                        .collect(Collectors.toMap(
                                i -> "test-user" + i,
                                i -> "test-pass" + i,
                                (t, u) -> t,
                                () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER))),
                        () -> new BasicChallenge("test"));

                @ParameterizedTest
                @IntRangeSource(from = 0, to = 5)
                void testValidCredentials(int i) {
                    testAuthenticate("test-user" + i, "test-pass" + i, true);
                    testAuthenticate("TEST-USER" + i, "test-pass" + i, true);
                }

                @Test
                void testInvalidUsername() {
                    testAuthenticate("test-user" + 5, "test-pass" + 5, false);
                }

                @ParameterizedTest
                @IntRangeSource(from = 0, to = 5)
                void testInvalidPassword(int i) {
                    testAuthenticate("test-user" + i, "TEST-PASS" + i, false);
                }

                private void testAuthenticate(String username, String password, boolean expected) {
                    String authorization = getBasicAuthorization(username, password);

                    AuthenticationResult authenticationResult = authenticator.authenticate(authorization);

                    if (expected) {
                        assertAuthenticationSuccess(authenticationResult);
                    } else {
                        assertAuthenticationFailure(authenticationResult);
                    }
                }
            }
        }
    }

    private void assertAuthenticationSuccess(AuthenticationResult authenticationResult) {
        assertInstanceOf(AuthenticationResult.Success.class, authenticationResult);
    }

    private void assertAuthenticationFailure(AuthenticationResult authenticationResult) {
        assertAuthenticationFailure(authenticationResult, "test");
    }

    private void assertAuthenticationNone(AuthenticationResult authenticationResult) {
        assertInstanceOf(AuthenticationResult.None.class, authenticationResult);
    }

    private void assertAuthenticationFailure(AuthenticationResult authenticationResult, String expectedRealm) {
        AuthenticationResult.Failure failure = assertInstanceOf(AuthenticationResult.Failure.class, authenticationResult);
        assertEquals("Basic realm=\"%s\"".formatted(expectedRealm), failure.challenge().value());
    }

    private String getBasicAuthorization(String username, String password) {
        String rawValue = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(rawValue.getBytes(UTF_8));
    }
}
