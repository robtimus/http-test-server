/*
 * CookieTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@SuppressWarnings("nls")
class CookieTest {

    @Nested
    class BuilderTest {

        @ParameterizedTest
        @ValueSource(strings = "name=")
        @EmptySource
        void testInvalidName(String name) {
            assertThrows(IllegalArgumentException.class, () -> Cookie.builder(name, "value"));
        }

        @ParameterizedTest
        @ValueSource(strings = "value;")
        void testValueName(String value) {
            assertThrows(IllegalArgumentException.class, () -> Cookie.builder("name", value));
        }

        @Test
        void testDefault() {
            Cookie cookie = Cookie.builder("name", "value").build();

            assertEquals("name", cookie.name());
            assertEquals("value", cookie.value());
            assertEquals(Optional.empty(), cookie.expires());
            assertEquals(OptionalLong.empty(), cookie.maxAge());
            assertFalse(cookie.expired());
            assertEquals(Optional.empty(), cookie.domain());
            assertEquals(Optional.empty(), cookie.path());
            assertTrue(cookie.secure());
            assertEquals(Optional.empty(), cookie.sameSite());
            assertTrue(cookie.httpOnly());

            assertEquals("name=value; Secure; HttpOnly", cookie.toString());
        }

        @Test
        void testImplicitlyMinimal() {
            Cookie cookie = Cookie.builder("name", "value")
                    .withSecure(false)
                    .withHttpOnly(false)
                    .build();

            assertEquals("name", cookie.name());
            assertEquals("value", cookie.value());
            assertEquals(Optional.empty(), cookie.expires());
            assertEquals(OptionalLong.empty(), cookie.maxAge());
            assertFalse(cookie.expired());
            assertEquals(Optional.empty(), cookie.domain());
            assertEquals(Optional.empty(), cookie.path());
            assertFalse(cookie.secure());
            assertEquals(Optional.empty(), cookie.sameSite());
            assertFalse(cookie.httpOnly());

            assertEquals("name=value", cookie.toString());
        }

        @Test
        void testExplicitlyMinimal() {
            Cookie cookie = Cookie.builder("name", "value")
                    .withExpires(null)
                    .withMaxAge(-1)
                    .withDomain(null)
                    .withPath(null)
                    .withSecure(false)
                    .withSameSite(null)
                    .withHttpOnly(false)
                    .build();

            assertEquals("name", cookie.name());
            assertEquals("value", cookie.value());
            assertEquals(Optional.empty(), cookie.expires());
            assertEquals(OptionalLong.empty(), cookie.maxAge());
            assertFalse(cookie.expired());
            assertEquals(Optional.empty(), cookie.domain());
            assertEquals(Optional.empty(), cookie.path());
            assertFalse(cookie.secure());
            assertEquals(Optional.empty(), cookie.sameSite());
            assertFalse(cookie.httpOnly());

            assertEquals("name=value", cookie.toString());
        }

        @Test
        void testEmptyValues() {
            Cookie cookie = Cookie.builder("name", "")
                    .withMaxAge(0)
                    .withDomain("")
                    .withPath("")
                    .build();

            assertEquals("name", cookie.name());
            assertEquals("", cookie.value());
            assertEquals(Optional.empty(), cookie.expires());
            assertEquals(OptionalLong.of(0), cookie.maxAge());
            assertEquals(Optional.of(""), cookie.domain());
            assertEquals(Optional.of(""), cookie.path());
            assertTrue(cookie.secure());
            assertEquals(Optional.empty(), cookie.sameSite());
            assertTrue(cookie.httpOnly());

            assertEquals("name=; Max-Age=0; Secure; HttpOnly", cookie.toString());
        }

        @ParameterizedTest
        @EnumSource(Cookie.SameSite.class)
        void testFull(Cookie.SameSite sameSite) {
            Instant expires = Instant.now().plusSeconds(2).truncatedTo(ChronoUnit.SECONDS);

            Cookie cookie = Cookie.builder("name", "value")
                    .withExpires(expires)
                    .withMaxAge(3600)
                    .withDomain("example.org")
                    .withPath("/path")
                    .withSecure(true)
                    .withSameSite(sameSite)
                    .withHttpOnly(true)
                    .build();

            assertEquals("name", cookie.name());
            assertEquals("value", cookie.value());
            assertEquals(Optional.of(expires), cookie.expires());
            assertEquals(OptionalLong.of(3600), cookie.maxAge());
            assertFalse(cookie.expired());
            assertEquals(Optional.of("example.org"), cookie.domain());
            assertEquals(Optional.of("/path"), cookie.path());
            assertTrue(cookie.secure());
            assertEquals(Optional.of(sameSite), cookie.sameSite());
            assertTrue(cookie.httpOnly());

            String expected = "name=value; Path=/path; Domain=example.org; Expires=%s; Max-Age=3600; Secure; HttpOnly; SameSite=%s".formatted(
                    DateTimeFormatter.RFC_1123_DATE_TIME.format(expires.atZone(ZoneOffset.UTC)),
                    sameSite.value().getAttributeValue());

            assertEquals(expected, cookie.toString());
        }
    }

    @ParameterizedTest(name = "{0}.equals({1})")
    @MethodSource("equalsArgs")
    void testEquals(Cookie cookie, Object other, boolean expected) {
        assertEquals(expected, cookie.equals(other));
        if (expected) {
            assertEquals(other.hashCode(), cookie.hashCode());
        }
    }

    static Arguments[] equalsArgs() {
        Cookie cookie = Cookie.builder("name", "value")
                .withDomain("example.org")
                .withPath("/path")
                .build();
        return new Arguments[] {
                arguments(cookie, cookie, true),
                arguments(cookie, Cookie.builder("name", "value")
                        .withDomain("example.org")
                        .withPath("/path")
                        .build(), true),
                arguments(cookie, Cookie.builder("NAME", "value")
                        .withDomain("example.org")
                        .withPath("/path")
                        .build(), false),
                arguments(cookie, Cookie.builder("name", "VALUE")
                        .withDomain("example.org")
                        .withPath("/path")
                        .build(), true),
                arguments(cookie, Cookie.builder("name", "value")
                        .withDomain("EXAMPLE.ORG")
                        .withPath("/path")
                        .build(), true),
                arguments(cookie, Cookie.builder("name", "value")
                        .withDomain("example.com")
                        .withPath("/path")
                        .build(), false),
                arguments(cookie, Cookie.builder("name", "value")
                        .withDomain("example.org")
                        .withPath("/path2")
                        .build(), false),
                arguments(cookie, "foo", false),
                arguments(cookie, null, false),
        };
    }
}
