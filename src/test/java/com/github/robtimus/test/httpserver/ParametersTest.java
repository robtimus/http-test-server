/*
 * ParametersTest.java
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

@SuppressWarnings("nls")
class ParametersTest {

    private static final List<Parameter> PARAMETERS = IntStream.range(0, 10)
            .mapToObj(i -> new Parameter("name" + i, "value" + i))
            .toList();

    @Test
    void testStream() {
        Parameters parameters = new TestParameters();

        List<Parameter> parameterList = parameters.stream()
                .toList();

        assertEquals(PARAMETERS, parameterList);
    }

    @Test
    void testForEach() {
        Parameters parameters = new TestParameters();

        Map<String, Optional<String>> parameterMap = new LinkedHashMap<>();
        parameters.forEach(parameterMap::put);

        Map<String, Optional<String>> expectedMap = PARAMETERS.stream()
                .collect(Collectors.toMap(Parameter::name, Parameter::value));

        assertEquals(expectedMap, parameterMap);

        List<String> expectedNames = PARAMETERS.stream()
                .map(Parameter::name)
                .toList();

        assertEquals(expectedNames, List.copyOf(parameterMap.keySet()));
    }

    @Nested
    class ParseTest {

        @ParameterizedTest
        @NullAndEmptySource
        void testNoParameters(String parameterString) {
            Parameters parameters = Parameters.parse(parameterString);

            assertParameters(parameters, List.of());

            assertParameterNames(parameters, List.of());

            assertNoParameters(parameters, "param1");
            assertNoParameters(parameters, "test");

            assertEquals("[]", parameters.toString());
        }

        @Test
        void testNonEmptyParameters() {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            Parameters parameters = Parameters.parse(parameterString);

            assertParameters(parameters, List.of(
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    new Parameter("param3", ""),
                    new Parameter("param4", null),
                    new Parameter("param2", "value2a"),
                    new Parameter("PARAM1", "VALUE1"),
                    new Parameter("name with spaces", "value with spaces")));

            assertParameterNames(parameters, List.of("param1", "param2", "param3", "param4", "PARAM1", "name with spaces"));

            assertParameters(parameters, "param1", List.of("value1"));
            assertParameters(parameters, "param2", List.of("value2", "value2a"));
            assertParameters(parameters, "param3", List.of(""));
            assertParameters(parameters, "param4", Arrays.asList((String) null));
            assertParameters(parameters, "PARAM1", List.of("VALUE1"));
            assertParameters(parameters, "name with spaces", List.of("value with spaces"));
            assertNoParameters(parameters, "test");

            assertEquals("[param1=value1, param2=value2, param3=, param4, param2=value2a, PARAM1=VALUE1, name with spaces=value with spaces]",
                    parameters.toString());
        }

        private void assertNoParameters(Parameters queryParameters, String name) {
            assertFalse(queryParameters.contains(name));

            assertEquals(Optional.empty(), queryParameters.firstValue(name));

            assertEquals(0, queryParameters.values(name).count());
        }

        private void assertParameters(Parameters queryParameters, String name, List<String> expectedValues) {
            assertTrue(queryParameters.contains(name));

            assertEquals(Optional.ofNullable(expectedValues.get(0)), queryParameters.firstValue(name));

            List<String> values = queryParameters.values(name).toList();
            assertEquals(expectedValues, values);
        }

        private void assertParameters(Parameters queryParameters, List<Parameter> expectedParameters) {
            assertEquals(expectedParameters.size(), queryParameters.parameterCount());

            List<Parameter> parameterList = new ArrayList<>();
            for (Parameter parameter : queryParameters) {
                parameterList.add(parameter);
            }
            assertEquals(expectedParameters, parameterList);

            parameterList = queryParameters.stream().toList();
            assertEquals(expectedParameters, parameterList);

            BiConsumer<String, Optional<String>> action = mock();
            queryParameters.forEach(action);

            Consumer<Parameter> parameterAction = mock();
            queryParameters.forEach(parameterAction);

            expectedParameters.forEach(parameter -> verify(action).accept(parameter.name(), parameter.value()));
            expectedParameters.forEach(parameter -> verify(parameterAction).accept(parameter));

            verifyNoMoreInteractions(action, parameterAction);
        }

        private void assertParameterNames(Parameters queryParameters, List<String> expectedNames) {
            List<String> names = queryParameters.names().toList();
            assertEquals(expectedNames, names);
        }
    }

    private static final class TestParameters implements Parameters {

        @Override
        public int parameterCount() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Stream<String> names() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean contains(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<String> firstValue(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Stream<String> values(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Iterator<Parameter> iterator() {
            return PARAMETERS.iterator();
        }
    }
}
