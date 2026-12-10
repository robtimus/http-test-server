/*
 * HeadersTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jetty.http.HttpField;
import org.eclipse.jetty.http.HttpFields;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.github.robtimus.test.httpserver.Headers.MapType;

@SuppressWarnings("nls")
class HeadersTest {

    @Nested
    class ToMapTest {

        private Headers headers = new Headers(HttpFields.from(
                new HttpField("header1", "value1"),
                new HttpField("header2", "value2"),
                new HttpField("HEADER3", ""),
                new HttpField("header4", null),
                new HttpField("header2", "value2a"),
                new HttpField("header3", "value3a"),
                new HttpField("HEADER1", "VALUE1")));

        @Test
        void testCaseSensitiveNames() {
            Map<String, List<String>> headerMap = headers.toMap(MapType.CASE_SENSITIVE_NAMES);
            Map<String, List<String>> expectedHeaderMap = Map.of(
                    "header1", List.of("value1"),
                    "header2", List.of("value2", "value2a"),
                    "HEADER3", List.of(""),
                    "header4", List.of(""),
                    "header3", List.of("value3a"),
                    "HEADER1", List.of("VALUE1"));
            assertEquals(expectedHeaderMap, headerMap);
            assertUnmodifiable(headerMap);
            assertEquals(expectedHeaderMap, headerMap);
        }

        @Test
        void testCaseInsensitiveNames() {
            Map<String, List<String>> headerMap = headers.toMap(MapType.CASE_INSENSITIVE_NAMES);
            /*
             * We can use simple equality because the order guarantees that:
             * - HEADER1 gets combined with header1, not the other way around
             * - header3 gets combined with HEADER3, not the other way around
             */
            Map<String, List<String>> expectedHeaderMap = Map.of(
                    "header1", List.of("value1", "VALUE1"),
                    "header2", List.of("value2", "value2a"),
                    "HEADER3", List.of("", "value3a"),
                    "header4", List.of(""));
            assertEquals(expectedHeaderMap, headerMap);
            assertUnmodifiable(headerMap);
            assertEquals(expectedHeaderMap, headerMap);
        }

        @Test
        void testLowerCaseNames() {
            Map<String, List<String>> headerMap = headers.toMap(MapType.LOWER_CASE_NAMES);
            Map<String, List<String>> expectedHeaderMap = Map.of(
                    "header1", List.of("value1", "VALUE1"),
                    "header2", List.of("value2", "value2a"),
                    "header3", List.of("", "value3a"),
                    "header4", List.of(""));
            assertEquals(expectedHeaderMap, headerMap);
            assertUnmodifiable(headerMap);
            assertEquals(expectedHeaderMap, headerMap);
        }

        private void assertUnmodifiable(Map<String, List<String>> headerMap) {
            if (!headerMap.isEmpty()) {
                assertThrows(UnsupportedOperationException.class, headerMap::clear);
            }

            String newKey = UUID.randomUUID().toString();
            List<String> newValues = List.of("foo");
            assertThrows(UnsupportedOperationException.class, () -> headerMap.put(newKey, newValues));

            Set<String> keys = Set.copyOf(headerMap.keySet());
            for (String key : keys) {
                assertThrows(UnsupportedOperationException.class, () -> headerMap.remove(key));
            }
            for (List<String> values : headerMap.values()) {
                assertThrows(UnsupportedOperationException.class, () -> values.add("bar"));
                assertThrows(UnsupportedOperationException.class, () -> values.remove(0));
            }
        }
    }
}
