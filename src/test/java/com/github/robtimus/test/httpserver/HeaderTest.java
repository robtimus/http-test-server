/*
 * HeaderTest.java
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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@SuppressWarnings("nls")
class HeaderTest {

    @Test
    void testCaseSensitiveMatch() {
        Header header1 = new Header("header-name", "header-value");
        Header header2 = new Header("header-name", "header-value");

        assertEquals(header1.name(), header2.name());
        assertEquals(header1.value(), header2.value());

        assertEquals(header1, header2);
        assertEquals(header2, header1);

        assertEquals(header1.hashCode(), header2.hashCode());

        assertEquals(header1.toString(), header2.toString());
    }

    @Test
    void testCaseInsensitiveMatch() {
        Header header1 = new Header("header-name", "header-value");
        Header header2 = new Header("HEADER-NAME", "header-value");

        assertNotEquals(header1.name(), header2.name());
        assertEquals(header1.value(), header2.value());

        assertEquals(header1, header2);
        assertEquals(header2, header1);

        assertEquals(header1.hashCode(), header2.hashCode());

        assertNotEquals(header1.toString(), header2.toString());
    }

    @ParameterizedTest(name = "{0}.equals({1})")
    @MethodSource("equalsArgs")
    void testEquals(Header header, Object other, boolean expected) {
        assertEquals(expected, header.equals(other));
    }

    static Arguments[] equalsArgs() {
        Header header = new Header("header-name", "header-value");
        return new Arguments[] {
                arguments(header, header, true),
                arguments(header, new Header("header-name", "header-value"), true),
                arguments(header, new Header("HEADER-NAME", "header-value"), true),
                arguments(header, new Header("header-name", "HEADER-VALUE"), false),
                arguments(header, new Header("header-name2", "header-value"), false),
                arguments(header, new Header("header-name", "header-value2"), false),
                arguments(header, "foo", false),
                arguments(header, null, false),
        };
    }
}
