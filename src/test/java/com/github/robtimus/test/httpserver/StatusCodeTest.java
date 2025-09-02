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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.impl.EnglishReasonPhraseCatalog;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.support.ParameterDeclarations;
import com.github.robtimus.junit.support.OptionalAssertions;

@SuppressWarnings("nls")
final class StatusCodeTest {

    // Mapping of StatusCode field to HttpStatus field minus SC_ prefix
    private static final Map<String, String> FIELD_NAME_MAPPING = Map.of(
            "FOUND", "MOVED_TEMPORARILY",
            "CONTENT_TOO_LARGE", "REQUEST_TOO_LONG",
            "URI_TOO_LONG", "REQUEST_URI_TOO_LONG",
            "RANGE_NOT_SATISFIABLE", "REQUESTED_RANGE_NOT_SATISFIABLE");

    // Mapping of EnglishReasonPhraseCatalog reason phrase to StatusCode reason phrase
    static final Map<String, String> REASON_PHRASE_MAPPING = Map.of(
            "Non Authoritative Information", "Non-Authoritative Information",
            "Moved Temporarily", "Found",
            "Request Too Long", "Content Too Large",
            "Request-URI Too Long", "URI Too Long",
            "Requested Range Not Satisfiable", "Range Not Satisfiable",
            "Http Version Not Supported", "HTTP Version Not Supported");

    @ParameterizedTest
    @ArgumentsSource(FieldValueProvider.class)
    void testConstant(String fieldName, int expectedValue) {
        VarHandle varHandle = assertDoesNotThrow(() -> MethodHandles.lookup().findStaticVarHandle(StatusCode.class, fieldName, int.class));
        int value = (int) varHandle.get();
        assertEquals(expectedValue, value);
    }

    @Nested
    class ReasonPhraseTest {

        @ParameterizedTest
        @ArgumentsSource(SupportedStatusCodeProvider.class)
        void testSupportedStatusCode(int statusCode) {
            String reasonPhrase = OptionalAssertions.assertIsPresent(StatusCode.reasonPhrase(statusCode));

            String expectedReasonPhrase = EnglishReasonPhraseCatalog.INSTANCE.getReason(statusCode, Locale.ROOT);
            expectedReasonPhrase = REASON_PHRASE_MAPPING.getOrDefault(expectedReasonPhrase, expectedReasonPhrase);

            assertEquals(expectedReasonPhrase, reasonPhrase);
        }

        @ParameterizedTest
        @ArgumentsSource(UnsupportedStatusCodeProvider.class)
        void testUnsupportedStatusCode(int statusCode) {
            assertEquals(Optional.empty(), StatusCode.reasonPhrase(statusCode));
        }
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

    static final class SupportedStatusCodeProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            return supportedStatusCodes()
                    .map(Arguments::of);
        }

        static Stream<Integer> supportedStatusCodes() {
            MethodHandles.Lookup lookup = MethodHandles.lookup();

            return Arrays.stream(StatusCode.class.getDeclaredFields())
                    .filter(field -> field.getType() == int.class)
                    .map(field -> assertDoesNotThrow(() -> lookup.findStaticVarHandle(StatusCode.class, field.getName(), int.class)))
                    .map(varHandle -> (int) varHandle.get())
                    .sorted();
        }
    }

    static final class SupportedErrorStatusCodeProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            return SupportedStatusCodeProvider.supportedStatusCodes()
                    .filter(code -> code >= 400 && code <= 599)
                    .map(Arguments::of);
        }
    }

    static final class UnsupportedStatusCodeProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            Set<Integer> supportedStatusCodes = SupportedStatusCodeProvider.supportedStatusCodes()
                    .collect(Collectors.toSet());

            return IntStream.rangeClosed(99, 600)
                    .filter(i -> !supportedStatusCodes.contains(i))
                    .mapToObj(Arguments::of);
        }
    }
}
