/*
 * EndpointTest.java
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@SuppressWarnings("nls")
class EndpointTest {

    @Nested
    class PathPatternTest {

        @Nested
        class OfParameterizedPathTest {

            @Test
            void testNoParameters() {
                String input = "/foo";

                Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                assertEquals("\\Q/foo\\E", pattern.pattern());
                assertEquals(Pattern.quote(input), pattern.pattern());
            }

            @Test
            void testSingleParameter() {
                String input = "/foo/{param}/bar";

                Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                assertEquals("\\Q/foo/\\E"
                        + "(?<param>[^/]+)"
                        + "\\Q/bar\\E",
                        pattern.pattern());
                assertEquals(Pattern.quote("/foo/")
                        + "(?<param>[^/]+)"
                        + Pattern.quote("/bar"),
                        pattern.pattern());

                Matcher matcher = pattern.matcher("/foo/value/bar");
                assertTrue(matcher.matches());
                assertEquals("value", matcher.group("param"));
            }

            @Test
            void testMultipleParameters() {
                String input = "/foo/{param1}/bar/{param2}/baz";

                Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input, Map.of("param1", "\\d+"));

                assertEquals("\\Q/foo/\\E"
                        + "(?<param1>\\d+)"
                        + "\\Q/bar/\\E"
                        + "(?<param2>[^/]+)"
                        + "\\Q/baz\\E",
                        pattern.pattern());
                assertEquals(Pattern.quote("/foo/")
                        + "(?<param1>\\d+)"
                        + Pattern.quote("/bar/")
                        + "(?<param2>[^/]+)"
                        + Pattern.quote("/baz"),
                        pattern.pattern());

                Matcher matcher = pattern.matcher("/foo/123/bar/value/baz");
                assertTrue(matcher.matches());
                assertEquals("123", matcher.group("param1"));
                assertEquals("value", matcher.group("param2"));
            }

            @Test
            void testPatternQuoteStartInPath() {
                String input = "/foo\\Q/{param}/bar\\Q";

                Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                assertEquals("\\Q/foo\\Q/\\E"
                        + "(?<param>[^/]+)"
                        + "\\Q/bar\\Q\\E",
                        pattern.pattern());
                assertEquals(Pattern.quote("/foo\\Q/")
                        + "(?<param>[^/]+)"
                        + Pattern.quote("/bar\\Q"),
                        pattern.pattern());

                Matcher matcher = pattern.matcher("/foo\\Q/value/bar\\Q");
                assertTrue(matcher.matches());
                assertEquals("value", matcher.group("param"));
            }

            @Nested
            class PatternQuoteEndInPathTest {

                @Test
                void testPatternQuoteEndInEachLiteral() {
                    String input = "/foo\\E/{param1}/bar\\E/{param2}/baz\\E";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo\\E\\\\E\\Q/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar\\E\\\\E\\Q/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E\\\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo\\E/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar\\E/")
                            + "(?<param2>[^/]+)"
                            // Pattern.quote returns a string that ends with \\E\Q\E, but the created pattern omits the trailing \Q\E
                            + Pattern.quote("/baz\\E").replace("\\\\E\\Q\\E", "\\\\E"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo\\E/value1/bar\\E/value2/baz\\E");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndsInEachLiteral() {
                    String input = "/\\Efoo\\E/{param1}/\\Ebar\\E/{param2}/\\Ebaz\\E";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/\\E\\\\E\\Qfoo\\E\\\\E\\Q/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/\\E\\\\E\\Qbar\\E\\\\E\\Q/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/\\E\\\\E\\Qbaz\\E\\\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/\\Efoo\\E/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/\\Ebar\\E/")
                            + "(?<param2>[^/]+)"
                            // Pattern.quote returns a string that ends with \\E\Q\E, but the created pattern omits the trailing \Q\E
                            + Pattern.quote("/\\Ebaz\\E").replace("\\\\E\\Q\\E", "\\\\E"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/\\Efoo\\E/value1/\\Ebar\\E/value2/\\Ebaz\\E");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndInFirstLiteral() {
                    String input = "/foo\\E/{param1}/bar/{param2}/baz";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo\\E\\\\E\\Q/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo\\E/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar/")
                            + "(?<param2>[^/]+)"
                            + Pattern.quote("/baz"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo\\E/value1/bar/value2/baz");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndsInFirstLiteral() {
                    String input = "/\\Efoo\\E/{param1}/bar/{param2}/baz";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/\\E\\\\E\\Qfoo\\E\\\\E\\Q/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/\\Efoo\\E/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar/")
                            + "(?<param2>[^/]+)"
                            + Pattern.quote("/baz"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/\\Efoo\\E/value1/bar/value2/baz");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndInMiddleLiteral() {
                    String input = "/foo/{param1}/bar\\E/{param2}/baz";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar\\E\\\\E\\Q/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar\\E/")
                            + "(?<param2>[^/]+)"
                            + Pattern.quote("/baz"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo/value1/bar\\E/value2/baz");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndsInMiddleLiteral() {
                    String input = "/foo/{param1}/\\Ebar\\E/{param2}/baz";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/\\E\\\\E\\Qbar\\E\\\\E\\Q/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/\\Ebar\\E/")
                            + "(?<param2>[^/]+)"
                            + Pattern.quote("/baz"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo/value1/\\Ebar\\E/value2/baz");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndInLastLiteral() {
                    String input = "/foo/{param1}/bar/{param2}/baz\\E";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/baz\\E\\\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar/")
                            + "(?<param2>[^/]+)"
                            // Pattern.quote returns a string that ends with \\E\Q\E, but the created pattern omits the trailing \Q\E
                            + Pattern.quote("/baz\\E").replace("\\\\E\\Q\\E", "\\\\E"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo/value1/bar/value2/baz\\E");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }

                @Test
                void testPatternQuoteEndsInLastLiteral() {
                    String input = "/foo/{param1}/bar/{param2}/\\Ebaz\\E";

                    Pattern pattern = Endpoint.PathPattern.ofParameterizedPath(input);

                    assertEquals("\\Q/foo/\\E"
                            + "(?<param1>[^/]+)"
                            + "\\Q/bar/\\E"
                            + "(?<param2>[^/]+)"
                            + "\\Q/\\E\\\\E\\Qbaz\\E\\\\E",
                            pattern.pattern());
                    assertEquals(Pattern.quote("/foo/")
                            + "(?<param1>[^/]+)"
                            + Pattern.quote("/bar/")
                            + "(?<param2>[^/]+)"
                            // Pattern.quote returns a string that ends with \\E\Q\E, but the created pattern omits the trailing \Q\E
                            + Pattern.quote("/\\Ebaz\\E").replace("\\\\E\\Q\\E", "\\\\E"),
                            pattern.pattern());

                    Matcher matcher = pattern.matcher("/foo/value1/bar/value2/\\Ebaz\\E");
                    assertTrue(matcher.matches());
                    assertEquals("value1", matcher.group("param1"));
                    assertEquals("value2", matcher.group("param2"));
                }
            }

            @Test
            void testInvalidFormat() {
                String input = "/foo/{param$/bar";

                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                        () -> Endpoint.PathPattern.ofParameterizedPath(input));
                assertEquals("Unterminated parameter found at index 5", exception.getMessage());
            }

            @ParameterizedTest
            @ValueSource(strings = { "param$", "1foo", "foo_bar" })
            @EmptySource
            void testInvalidParameterName(String name) {
                String input = "/foo/{%s}/bar".formatted(name);

                assertThrows(PatternSyntaxException.class, () -> Endpoint.PathPattern.ofParameterizedPath(input));
            }

            @Test
            void testDuplicateParameterNames() {
                String input = "/foo/{param}/bar/{param}/baz";

                assertThrows(PatternSyntaxException.class, () -> Endpoint.PathPattern.ofParameterizedPath(input));
            }
        }
    }
}
