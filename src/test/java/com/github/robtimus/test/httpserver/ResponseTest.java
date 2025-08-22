/*
 * ResponseTest.java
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
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class ResponseTest {

    @Nested
    class StatusCodeTest {

        @Test
        void testSupportedStatusCode() {
            TestResponse response = new TestResponse();
            response.statusCode(200);
            assertEquals(OptionalInt.of(200), response.statusCode);
            assertEquals("OK", response.reasonPhrase);
        }
    }

    @Test
    void testAddIntHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            assertSame(response, response.addHeader("test-header", i));
            expectedValues.add(Integer.toString(i));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testAddLongHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (long l = 0; l < 5; l++) {
            assertSame(response, response.addHeader("test-header", l));
            expectedValues.add(Long.toString(l));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testAddInstantHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            ZonedDateTime dateTime = ZonedDateTime.now().plusHours(i);
            assertSame(response, response.addHeader("test-header", dateTime));
            expectedValues.add(DateTimeFormatter.RFC_1123_DATE_TIME.format(dateTime));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testSetIntHeader() {
        TestResponse response = new TestResponse();
        for (int i = 0; i < 5; i++) {
            assertSame(response, response.setHeader("test-header", i));
            assertEquals(Map.of("test-header", List.of(Integer.toString(i))), response.headers);
        }
    }

    @Test
    void testSetLongHeader() {
        TestResponse response = new TestResponse();
        for (long l = 0; l < 5; l++) {
            assertSame(response, response.setHeader("test-header", l));
            assertEquals(Map.of("test-header", List.of(Long.toString(l))), response.headers);
        }
    }

    @Test
    void testSetInstantHeader() {
        TestResponse response = new TestResponse();
        for (int i = -2; i <= 2; i++) {
            ZonedDateTime dateTime = ZonedDateTime.now().plusHours(i);
            assertSame(response, response.setHeader("test-header", dateTime));
            assertEquals(Map.of("test-header", List.of(DateTimeFormatter.RFC_1123_DATE_TIME.format(dateTime))), response.headers);
        }
    }

    private static final class TestResponse implements Response {

        private OptionalInt statusCode;
        private String reasonPhrase;

        private final Map<String, List<String>> headers = new HashMap<>();

        @Override
        public int statusCode() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Response statusCode(int statusCode, String reasonPhrase) {
            this.statusCode = OptionalInt.of(statusCode);
            this.reasonPhrase = reasonPhrase;
            return this;
        }

        @Override
        public Optional<String> reasonPhrase() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Headers headers() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Response addHeader(String name, String value) {
            headerValues(name).add(value);
            return this;
        }

        @Override
        public Response setHeader(String name, String value) {
            List<String> values = headerValues(name);
            values.clear();
            values.add(value);
            return this;
        }

        @Override
        public Response removeHeaders() {
            throw new UnsupportedOperationException();
        }

        private List<String> headerValues(String name) {
            return headers.computeIfAbsent(name, k -> new ArrayList<>());
        }

        @Override
        public Response removeHeaders(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Body> body() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Response body(Body body) {
            throw new UnsupportedOperationException();
        }
    }
}
