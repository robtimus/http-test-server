/*
 * ParameterTest.java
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
class ParameterTest {

    @Test
    void testCaseSensitiveMatch() {
        Parameter parameter1 = new Parameter("parameter-name", "parameter-value");
        Parameter parameter2 = new Parameter("parameter-name", "parameter-value");

        assertEquals(parameter1.name(), parameter2.name());
        assertEquals(parameter1.value(), parameter2.value());

        assertEquals(parameter1, parameter2);
        assertEquals(parameter2, parameter1);

        assertEquals(parameter1.hashCode(), parameter2.hashCode());

        assertEquals(parameter1.toString(), parameter2.toString());
    }

    @Test
    void testCaseInsensitiveMatch() {
        Parameter parameter1 = new Parameter("parameter-name", "parameter-value");
        Parameter parameter2 = new Parameter("HEADER-NAME", "parameter-value");

        assertNotEquals(parameter1.name(), parameter2.name());
        assertEquals(parameter1.value(), parameter2.value());

        assertNotEquals(parameter1, parameter2);
        assertNotEquals(parameter2, parameter1);

        assertNotEquals(parameter1.hashCode(), parameter2.hashCode());

        assertNotEquals(parameter1.toString(), parameter2.toString());
    }

    @ParameterizedTest(name = "{0}.equals({1})")
    @MethodSource("equalsArgs")
    void testEquals(Parameter parameter, Object other, boolean expected) {
        assertEquals(expected, parameter.equals(other));
    }

    static Arguments[] equalsArgs() {
        Parameter parameter = new Parameter("parameter-name", "parameter-value");
        return new Arguments[] {
                arguments(parameter, parameter, true),
                arguments(parameter, new Parameter("parameter-name", "parameter-value"), true),
                arguments(parameter, new Parameter("HEADER-NAME", "parameter-value"), false),
                arguments(parameter, new Parameter("parameter-name", "HEADER-VALUE"), false),
                arguments(parameter, new Parameter("parameter-name2", "parameter-value"), false),
                arguments(parameter, new Parameter("parameter-name", "parameter-value2"), false),
                arguments(parameter, "foo", false),
                arguments(parameter, null, false),
        };
    }
}
