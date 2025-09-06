/*
 * HttpVersionTest.java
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class HttpVersionTest {

    @Nested
    class ConstructorTest {

        @Test
        void testNegativeMajorVersionNumber() {
            assertThrows(IllegalArgumentException.class, () -> new HttpVersion(-1, 1));
        }

        @Test
        void testNegativeMinorVersionNumber() {
            assertThrows(IllegalArgumentException.class, () -> new HttpVersion(1, -1));
        }
    }

    @Nested
    class ToStringTest {

        @Test
        void testHttp09() {
            assertEquals("HTTP/0.9", new HttpVersion(0, 9).toString());
        }

        @Test
        void testHttp10() {
            assertEquals("HTTP/1.0", new HttpVersion(1, 0).toString());
        }

        @Test
        void testHttp11() {
            assertEquals("HTTP/1.1", new HttpVersion(1, 1).toString());
        }

        @Test
        void testHttp2() {
            assertEquals("HTTP/2.0", new HttpVersion(2, 0).toString());
        }

        @Test
        void testHttp3() {
            assertEquals("HTTP/3.0", new HttpVersion(3, 0).toString());
        }
    }
}
