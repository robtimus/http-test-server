/*
 * AuthenticationResultTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class AuthenticationResultTest {

    @Nested
    class Success {

        @Test
        void testNullPrincipal() {
            assertThrows(NullPointerException.class, () -> AuthenticationResult.success(null));
        }

        @Test
        void testNonNullPrincipal() {
            AuthenticationResult authenticationResult = AuthenticationResult.success(new BasicPrincipal("test"));

            assertInstanceOf(AuthenticationResult.Success.class, authenticationResult);
            assertEquals("AuthenticationResult.Success[principal=Basic[username=test]]", authenticationResult.toString());
        }
    }

    @Nested
    class Failed {

        @Test
        void testNullChallenge() {
            assertThrows(NullPointerException.class, () -> AuthenticationResult.failed(null));
        }

        @Test
        void testNonNullChallenge() {
            Challenge challenge = new BasicChallenge("test");

            AuthenticationResult authenticationResult = AuthenticationResult.failed(challenge);

            AuthenticationResult.Failure failure = assertInstanceOf(AuthenticationResult.Failure.class, authenticationResult);
            assertEquals(challenge, failure.challenge());
            assertEquals("AuthenticationResult.Failure[challenge=Basic realm=\"test\"]", authenticationResult.toString());
        }
    }

    @Test
    void testNone() {
        AuthenticationResult authenticationResult = AuthenticationResult.NONE;

        assertInstanceOf(AuthenticationResult.None.class, authenticationResult);
        assertEquals("AuthenticationResult.None", authenticationResult.toString());
    }
}
