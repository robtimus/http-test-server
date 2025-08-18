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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class ParametersTest {

    private static final List<Parameter> PARAMETERS = IntStream.range(0, 10)
            .mapToObj(i -> new Parameter("name" + i, "value" + i))
            .collect(Collectors.toList());

    @Test
    void testStream() {
        Parameters parameters = new TestParameters();

        List<Parameter> parameterList = parameters.stream()
                .collect(Collectors.toList());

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
                .collect(Collectors.toList());

        assertEquals(expectedNames, List.copyOf(parameterMap.keySet()));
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
