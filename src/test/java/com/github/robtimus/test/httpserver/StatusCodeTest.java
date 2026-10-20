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
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.support.ParameterDeclarations;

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
    @EnumSource(StatusCode.class)
    void testValue(StatusCode statusCode) {
        String mappedField = "SC_" + FIELD_NAME_MAPPING.getOrDefault(statusCode.name(), statusCode.name());
        int expectedValue = assertDoesNotThrow(() -> {
            VarHandle varHandle = MethodHandles.lookup().findStaticVarHandle(HttpStatus.class, mappedField, int.class);
            return (int) varHandle.get();
        });
        assertEquals(expectedValue, statusCode.value());
    }

    @ParameterizedTest
    @EnumSource(StatusCode.class)
    void testReasonPhrase(StatusCode statusCode) {
        String expectedReasonPhrase = EnglishReasonPhraseCatalog.INSTANCE.getReason(statusCode.value(), Locale.ROOT);
        expectedReasonPhrase = REASON_PHRASE_MAPPING.getOrDefault(expectedReasonPhrase, expectedReasonPhrase);
        assertEquals(expectedReasonPhrase, statusCode.reasonPhrase());
    }

    @Nested
    class OfValueTest {

        @ParameterizedTest
        @EnumSource(StatusCode.class)
        void testSupportedStatusCode(StatusCode statusCode) {
            assertEquals(Optional.of(statusCode), StatusCode.ofValue(statusCode.value()));
        }

        @ParameterizedTest
        @ArgumentsSource(UnsupportedStatusCodeProvider.class)
        void testUnsupportedStatusCode(int statusCode) {
            assertEquals(Optional.empty(), StatusCode.ofValue(statusCode));
        }
    }

    private static final class UnsupportedStatusCodeProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            Set<Integer> supportedStatusCodes = Arrays.stream(StatusCode.values())
                    .map(StatusCode::value)
                    .collect(Collectors.toSet());

            return IntStream.rangeClosed(99, 600)
                    .filter(i -> !supportedStatusCodes.contains(i))
                    .mapToObj(Arguments::of);
        }
    }
}
