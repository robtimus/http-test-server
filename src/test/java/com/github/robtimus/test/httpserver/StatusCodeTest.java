/*
 * StatusCodeTest.java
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.apache.hc.core5.http.HttpStatus;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.support.ParameterDeclarations;

@SuppressWarnings("nls")
final class StatusCodeTest {

    private static final Map<String, String> FIELD_NAME_MAPPING = Map.of(
            "FOUND", "MOVED_TEMPORARILY",
            "CONTENT_TOO_LARGE", "REQUEST_TOO_LONG",
            "URI_TOO_LONG", "REQUEST_URI_TOO_LONG",
            "RANGE_NOT_SATISFIABLE", "REQUESTED_RANGE_NOT_SATISFIABLE");

    @ParameterizedTest
    @ArgumentsSource(FieldValueProvider.class)
    void testConstant(String fieldName, int expectedValue) {
        VarHandle varHandle = assertDoesNotThrow(() -> MethodHandles.lookup().findStaticVarHandle(StatusCode.class, fieldName, int.class));
        int value = (int) varHandle.get();
        assertEquals(expectedValue, value);
    }

    private static final class FieldValueProvider implements ArgumentsProvider {

        private final MethodHandles.Lookup lookup = MethodHandles.lookup();

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {

            return Arrays.stream(StatusCode.class.getFields())
                    .filter(field -> field.getType() == int.class)
                    .map(Field::getName)
                    .flatMap(field -> findField(field)
                            .map(varHandle -> arguments(field, (int) varHandle.get()))
                            .stream());
        }

        private Optional<VarHandle> findField(String field) {
            String mappedField = "SC_" + FIELD_NAME_MAPPING.getOrDefault(field, field);
            try {
                return Optional.of(lookup.findStaticVarHandle(HttpStatus.class, mappedField, int.class));
            } catch (NoSuchFieldException | IllegalAccessException e) {
                return fail(e);
            }
        }
    }
}
