/*
 * RequestPathTest.java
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@SuppressWarnings("nls")
class RequestPathTest {

    private static Pattern pattern;
    private static RequestPath requestPath;

    @BeforeAll
    static void init() {
        pattern = Pattern.compile("([A-Za-z]+)-(?<name>[A-Za-z]+)-(\\d+)-(?<number>\\d+)");
        Matcher matcher = pattern.matcher("ABCD-efgh-123-456");
        assertTrue(matcher.matches());
        requestPath = new RequestPath(matcher);
    }

    @Test
    void testValue() {
        assertEquals(requestPath.value(), requestPath.group(0));
    }

    @Test
    void testPattern() {
        assertSame(pattern, requestPath.pattern());
    }

    @Nested
    class StartTest {

        @ParameterizedTest
        @CsvSource({
                "0, 0",
                "1, 0",
                "2, 5",
                "3, 10",
                "4, 14"
        })
        void testValidGroup(int group, int expected) {
            assertEquals(expected, requestPath.start(group));
        }

        @ParameterizedTest
        @ValueSource(ints = { -1, 5 })
        void testInvalidGroup(int group) {
            assertThrows(IndexOutOfBoundsException.class, () -> requestPath.start(group));
        }

        @ParameterizedTest
        @CsvSource({
                "name, 5",
                "number, 14"
        })
        void testValidName(String name, int expected) {
            assertEquals(expected, requestPath.start(name));
        }

        @ParameterizedTest
        @ValueSource(strings = { "first", "last" })
        void testInvalidName(String name) {
            assertThrows(IllegalArgumentException.class, () -> requestPath.start(name));
        }
    }

    @Nested
    class EndTest {

        @ParameterizedTest
        @CsvSource({
                "0, 17",
                "1, 4",
                "2, 9",
                "3, 13",
                "4, 17"
        })
        void testValidGroup(int group, int expected) {
            assertEquals(expected, requestPath.end(group));
        }

        @ParameterizedTest
        @ValueSource(ints = { -1, 5 })
        void testInvalidGroup(int group) {
            assertThrows(IndexOutOfBoundsException.class, () -> requestPath.end(group));
        }

        @ParameterizedTest
        @CsvSource({
                "name, 9",
                "number, 17"
        })
        void testValidName(String name, int expected) {
            assertEquals(expected, requestPath.end(name));
        }

        @ParameterizedTest
        @ValueSource(strings = { "first", "last" })
        void testInvalidName(String name) {
            assertThrows(IllegalArgumentException.class, () -> requestPath.end(name));
        }
    }

    @Nested
    class GroupTest {

        @ParameterizedTest
        @CsvSource({
                "0, ABCD-efgh-123-456",
                "1, ABCD",
                "2, efgh",
                "3, 123",
                "4, 456"
        })
        void testValidGroup(int group, String expected) {
            assertEquals(expected, requestPath.group(group));
        }

        @ParameterizedTest
        @ValueSource(ints = { -1, 5 })
        void testInvalidGroup(int group) {
            assertThrows(IndexOutOfBoundsException.class, () -> requestPath.group(group));
        }

        @ParameterizedTest
        @CsvSource({
                "name, efgh",
                "number, 456"
        })
        void testValidName(String name, String expected) {
            assertEquals(expected, requestPath.group(name));
        }

        @ParameterizedTest
        @ValueSource(strings = { "first", "last" })
        void testInvalidName(String name) {
            assertThrows(IllegalArgumentException.class, () -> requestPath.group(name));
        }
    }

    @Test
    void testGroupCount() {
        assertEquals(4, requestPath.groupCount());
    }

    @Test
    void testAsMatchResult() {
        MatchResult matchResult = requestPath.asMatchResult();

        assertEquals(requestPath.groupCount(), matchResult.groupCount());
        for (int i = 0; i < requestPath.groupCount(); i++) {
            assertEquals(requestPath.start(i), matchResult.start(i));
            assertEquals(requestPath.end(i), matchResult.end(i));
            assertEquals(requestPath.group(i), matchResult.group(i));
        }
    }

    @Test
    void testToString() {
        assertEquals("com.github.robtimus.test.httpserver.RequestPath[pattern=" + pattern + ", value=ABCD-efgh-123-456]", requestPath.toString());
    }
}
