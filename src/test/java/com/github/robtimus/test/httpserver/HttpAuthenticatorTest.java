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

package com.github.robtimus.test.httpserver;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Base64;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junitpioneer.jupiter.params.IntRangeSource;

@SuppressWarnings("nls")
class HttpAuthenticatorTest {

    @Test
    void testBasic() {
        HttpAuthenticator.Basic authenticator = HttpAuthenticator.basic(Object::equals);
        assertTrue(authenticator.authenticate(getBasicAuthorization("test", "test")));
        assertFalse(authenticator.authenticate(getBasicAuthorization("test", "TEST")));
    }

    @Test
    void testBearer() {
        HttpAuthenticator.Bearer authenticator = HttpAuthenticator.bearer("12345"::equals);
        assertTrue(authenticator.authenticate("Bearer 12345"));
        assertFalse(authenticator.authenticate("Bearer 1234"));
    }

    @Nested
    class BasicTest {

        @Test
        void testNull() {
            HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials("test-user", "test-pass");

            assertFalse(authenticator.authenticate(null));
        }

        @Test
        void testNonBasic() {
            HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials("test-user", "test-pass");

            assertFalse(authenticator.authenticate("Bearer 12345"));
        }

        @Test
        void testUpperCase() {
            HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials("test-user", "test-pass");

            String authorization = getBasicAuthorization("test-user", "test-pass").replaceFirst("Basic", "BASIC");

            assertTrue(authenticator.authenticate(authorization));
        }

        @Test
        void testNoPasswordGiven() {
            HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials("test-user", "");

            String authorization = "Basic " + Base64.getEncoder().encodeToString("test-user".getBytes(UTF_8));

            assertFalse(authenticator.authenticate(authorization));
        }

        @Nested
        class WithCredentials {

            @Nested
            class FromUsernameAndPassword {

                private static HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials("test-user", "test-pass");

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

                    assertEquals(expected, authenticator.authenticate(authorization));
                }
            }

            @Nested
            class FromMap {

                private static HttpAuthenticator.Basic authenticator = HttpAuthenticator.Basic.withCredentials(IntStream.range(0, 5)
                        .boxed()
                        .collect(Collectors.toMap(
                                i -> "test-user" + i,
                                i -> "test-pass" + i,
                                (t, u) -> t,
                                () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER))));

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

                    assertEquals(expected, authenticator.authenticate(authorization));
                }
            }
        }
    }

    @Nested
    class BearerTest {

        @Test
        void testNull() {
            HttpAuthenticator.Bearer authenticator = HttpAuthenticator.Bearer.withToken("12345");

            assertFalse(authenticator.authenticate(null));
        }

        @Test
        void testNonBearer() {
            HttpAuthenticator.Bearer authenticator = HttpAuthenticator.Bearer.withToken("12345");

            assertFalse(authenticator.authenticate(getBasicAuthorization("test-user", "test-pass")));
        }

        @Test
        void testLowerCase() {
            HttpAuthenticator.Bearer authenticator = HttpAuthenticator.Bearer.withToken("12345");

            String authorization = "BEARER 12345";

            assertTrue(authenticator.authenticate(authorization));
        }

        @Nested
        class WithToken {

            private static HttpAuthenticator.Bearer authenticator = HttpAuthenticator.Bearer.withToken("12345");

            @Test
            void testValidToken() {
                testAuthenticate("12345", true);
            }

            @Test
            void testInvalidToken() {
                testAuthenticate("123456", false);
            }

            private void testAuthenticate(String token, boolean expected) {
                String authorization = "Bearer " + token;

                assertEquals(expected, authenticator.authenticate(authorization));
            }
        }
    }

    static String getBasicAuthorization(String username, String password) {
        String rawValue = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(rawValue.getBytes(UTF_8));
    }
}
