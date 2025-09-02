/*
 * ContentTypeTest.java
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

import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_ATOM_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_FORM_URLENCODED;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_JSON;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_NDJSON;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_OCTET_STREAM;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_PDF;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_PROBLEM_JSON;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_PROBLEM_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_PROTOBUF;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_RSS_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_SOAP_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_SVG_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_XHTML_XML;
import static com.github.robtimus.test.httpserver.ContentType.APPLICATION_XML;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_BMP;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_GIF;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_JPEG;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_PNG;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_SVG;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_TIFF;
import static com.github.robtimus.test.httpserver.ContentType.IMAGE_WEBP;
import static com.github.robtimus.test.httpserver.ContentType.MULTIPART_FORM_DATA;
import static com.github.robtimus.test.httpserver.ContentType.MULTIPART_MIXED;
import static com.github.robtimus.test.httpserver.ContentType.MULTIPART_RELATED;
import static com.github.robtimus.test.httpserver.ContentType.TEXT_EVENT_STREAM;
import static com.github.robtimus.test.httpserver.ContentType.TEXT_HTML;
import static com.github.robtimus.test.httpserver.ContentType.TEXT_MARKDOWN;
import static com.github.robtimus.test.httpserver.ContentType.TEXT_PLAIN;
import static com.github.robtimus.test.httpserver.ContentType.TEXT_XML;
import static com.github.robtimus.test.httpserver.ContentType.WILDCARD;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import java.nio.charset.Charset;
import java.nio.charset.UnsupportedCharsetException;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.support.ParameterDeclarations;

@SuppressWarnings("nls")
class ContentTypeTest {

    private static final ContentType BASE_CONTENT_TYPE = ContentType.parse("text/plain; charset=UTF-8; value=1");

    @ParameterizedTest(name = "{0}")
    @MethodSource("contentTypes")
    void testContentType(ContentType contentType, String expectedType, String expectedSubType, String expectedMimeType, Charset expectedCharset) {
        assertEquals(expectedType, contentType.type());
        assertEquals(expectedSubType, contentType.subType());
        assertEquals(expectedMimeType, contentType.mimeType());
        assertEquals(Optional.ofNullable(expectedCharset), contentType.charset());
    }

    static Arguments[] contentTypes() {
        return new Arguments[] {
                arguments(APPLICATION_ATOM_XML, "application", "atom+xml", "application/atom+xml", UTF_8),
                arguments(APPLICATION_FORM_URLENCODED, "application", "x-www-form-urlencoded", "application/x-www-form-urlencoded", ISO_8859_1),
                arguments(APPLICATION_JSON, "application", "json", "application/json", UTF_8),
                arguments(APPLICATION_NDJSON, "application", "x-ndjson", "application/x-ndjson", UTF_8),
                arguments(APPLICATION_OCTET_STREAM, "application", "octet-stream", "application/octet-stream", null),
                arguments(APPLICATION_PDF, "application", "pdf", "application/pdf", UTF_8),
                arguments(APPLICATION_PROBLEM_JSON, "application", "problem+json", "application/problem+json", UTF_8),
                arguments(APPLICATION_PROBLEM_XML, "application", "problem+xml", "application/problem+xml", UTF_8),
                arguments(APPLICATION_PROTOBUF, "application", "x-protobuf", "application/x-protobuf", null),
                arguments(APPLICATION_RSS_XML, "application", "rss+xml", "application/rss+xml", UTF_8),
                arguments(APPLICATION_SOAP_XML, "application", "soap+xml", "application/soap+xml", UTF_8),
                arguments(APPLICATION_SVG_XML, "application", "svg+xml", "application/svg+xml", UTF_8),
                arguments(APPLICATION_XHTML_XML, "application", "xhtml+xml", "application/xhtml+xml", UTF_8),
                arguments(APPLICATION_XML, "application", "xml", "application/xml", UTF_8),

                arguments(IMAGE_BMP, "image", "bmp", "image/bmp", null),
                arguments(IMAGE_GIF, "image", "gif", "image/gif", null),
                arguments(IMAGE_JPEG, "image", "jpeg", "image/jpeg", null),
                arguments(IMAGE_PNG, "image", "png", "image/png", null),
                arguments(IMAGE_SVG, "image", "svg+xml", "image/svg+xml", null),
                arguments(IMAGE_TIFF, "image", "tiff", "image/tiff", null),
                arguments(IMAGE_WEBP, "image", "webp", "image/webp", null),

                arguments(MULTIPART_FORM_DATA, "multipart", "form-data", "multipart/form-data", ISO_8859_1),
                arguments(MULTIPART_MIXED, "multipart", "mixed", "multipart/mixed", ISO_8859_1),
                arguments(MULTIPART_RELATED, "multipart", "related", "multipart/related", ISO_8859_1),

                arguments(TEXT_HTML, "text", "html", "text/html", UTF_8),
                arguments(TEXT_MARKDOWN, "text", "markdown", "text/markdown", UTF_8),
                arguments(TEXT_PLAIN, "text", "plain", "text/plain", UTF_8),
                arguments(TEXT_XML, "text", "xml", "text/xml", UTF_8),
                arguments(TEXT_EVENT_STREAM, "text", "event-stream", "text/event-stream", UTF_8),

                arguments(WILDCARD, "*", "*", "*/*", null),
        };
    }

    @Nested
    class ParseTest {

        @ParameterizedTest
        @ValueSource(strings = ";")
        @EmptySource
        void testNoParameters(String parameterString) {
            ContentType contentType = ContentType.parse("text/plain" + parameterString);
            assertEquals("text/plain", contentType.mimeType());
            assertEquals("text", contentType.type());
            assertEquals("plain", contentType.subType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals("text/plain", contentType.toString());
        }

        @Test
        void testWithOneParameter() {
            String s = "application/json; CHARSET=UTF-8";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(s, contentType.toString());
        }

        @Test
        void testWithMultipleParameter() {
            String s = "application/json; CHARSET=UTF-8; last-modified=0";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(Optional.of("0"), contentType.parameter("last-modified"));
            assertEquals(s, contentType.toString());
        }

        @Test
        void testWithEmptyValueParameterInMiddle() {
            String s = "application/json; dummy=; CHARSET=UTF-8";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(Optional.of(""), contentType.parameter("dummy"));
            assertEquals(s, contentType.toString());
        }

        @Test
        void testWithEmptyValueParameterAtEnd() {
            String s = "application/json; CHARSET=UTF-8; dummy=";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(Optional.of(""), contentType.parameter("dummy"));
            assertEquals(s, contentType.toString());
        }

        @Test
        void testWithNoValueParameterInMiddle() {
            String s = "application/json; dummy; CHARSET=UTF-8";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(Optional.of(""), contentType.parameter("dummy"));
            assertNotEquals(s, contentType.toString());
            assertEquals("application/json; dummy=; CHARSET=UTF-8", contentType.toString());
        }

        @Test
        void testWithNoValueParameterAtEnd() {
            String s = "application/json; CHARSET=UTF-8; dummy";

            ContentType contentType = ContentType.parse(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.of(UTF_8), contentType.charset());
            assertEquals(Optional.of("UTF-8"), contentType.parameter("charset"));
            assertEquals(Optional.of(""), contentType.parameter("dummy"));
            assertNotEquals(s, contentType.toString());
            assertEquals("application/json; CHARSET=UTF-8; dummy=", contentType.toString());
        }

        @Test
        void testUnsupportedCharset() {
            assertThrows(UnsupportedCharsetException.class, () -> ContentType.parse("text/plain; charset=xxx"));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = { "text", "text/plain/more" })
        void testInvalidMimeTypeFormat(String mimeType) {
            assertThrows(IllegalArgumentException.class, () -> ContentType.parse(mimeType));
            assertThrows(IllegalArgumentException.class, () -> ContentType.parse(mimeType + "; charset=UTF-8"));
        }

        @ParameterizedTest(name = "{0}")
        @ArgumentsSource(ContentTypeArgumentsProvider.class)
        void testConstantTypeConstant(ContentType contentType) {
            String s = contentType.toString();
            ContentType parsed = ContentType.parse(s);
            assertEquals(s, parsed.toString());
        }
    }

    @Nested
    class ParseLenientTest {

        @Test
        void testWithEscapedAndQuotedParameter() {
            String s = "application/json; CHARSET=\"UTF-8;\"; last-modified=\\\"\\\\0; quote=\"\\\"\"; slash=\"\\\\\"";

            ContentType contentType = ContentType.parseLenient(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals(Optional.of("UTF-8;"), contentType.parameter("charset"));
            assertEquals(Optional.of("\"\\0"), contentType.parameter("last-modified"));
            assertEquals(Optional.of("\""), contentType.parameter("quote"));
            assertEquals(Optional.of("\\"), contentType.parameter("slash"));
            assertNotEquals(s, contentType.toString());
            assertEquals("application/json; CHARSET=\"UTF-8;\"; last-modified=\"\\\"\\\\0\"; quote=\"\\\"\"; slash=\"\\\\\"", contentType.toString());
        }

        @Test
        void testWithOnlyNoParametera() {
            String s = "application/json; CHARSET; dummy";

            ContentType contentType = ContentType.parseLenient(s);

            assertEquals("application/json", contentType.mimeType());
            assertEquals("application", contentType.type());
            assertEquals("json", contentType.subType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals(Optional.of(""), contentType.parameter("charset"));
            assertEquals(Optional.of(""), contentType.parameter("dummy"));
            assertNotEquals(s, contentType.toString());
            assertEquals("application/json; CHARSET=; dummy=", contentType.toString());
        }

        @Test
        void testUnsupportedCharset() {
            ContentType contentType = assertDoesNotThrow(() -> ContentType.parseLenient("text/plain; charset=xxx"));
            assertEquals("text/plain", contentType.mimeType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals(Optional.of("xxx"), contentType.parameter("charset"));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = { "text", "text/plain/more" })
        void testInvalidMimeTypeFormat(String mimeType) {
            assertThrows(IllegalArgumentException.class, () -> ContentType.parseLenient(mimeType + "; charset=UTF-8"));
        }

        @ParameterizedTest(name = "{0}")
        @ArgumentsSource(ContentTypeArgumentsProvider.class)
        void testConstantTypeConstant(ContentType contentType) {
            String s = contentType.toString();
            ContentType parsed = ContentType.parseLenient(s);
            assertEquals(s, parsed.toString());
        }
    }

    @Nested
    class WildcardTest {

        @ParameterizedTest
        @ValueSource(strings = { "application", "image", "multipart", "text", "*" })
        void testCachedWildcard(String type) {
            ContentType contentType = ContentType.wildcard(type);

            assertEquals(type, contentType.type());
            assertEquals("*", contentType.subType());
            assertEquals(type + "/*", contentType.mimeType());
            assertEquals(contentType.mimeType(), contentType.toString());

            assertSame(contentType, ContentType.wildcard(type));
        }

        @ParameterizedTest
        @ValueSource(strings = { "audio", "font", "video" })
        void testNonCachedWildcard(String type) {
            ContentType contentType = ContentType.wildcard(type);

            assertEquals(type, contentType.type());
            assertEquals("*", contentType.subType());
            assertEquals(type + "/*", contentType.mimeType());
            assertEquals(contentType.mimeType(), contentType.toString());

            assertNotSame(contentType, ContentType.wildcard(type));
        }

        @ParameterizedTest
        @ValueSource(strings = "text/plain")
        @EmptySource
        void testInvalidTypeFormat(String type) {
            assertThrows(IllegalArgumentException.class, () -> ContentType.wildcard(type));
        }
    }

    @Nested
    class WithCharsetTest {

        @Test
        void testNonNullCharset() {
            ContentType contentType = BASE_CONTENT_TYPE.withCharset(US_ASCII);
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(Optional.of(US_ASCII), contentType.charset());
            assertEquals(Optional.of("US-ASCII"), contentType.parameter("charset"));
            assertEquals(Optional.empty(), contentType.parameter("value"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testNullCharset() {
            ContentType contentType = BASE_CONTENT_TYPE.withCharset((Charset) null);
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals(Optional.empty(), contentType.parameter("charset"));
            assertEquals(Optional.empty(), contentType.parameter("value"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testNonNullString() {
            ContentType contentType = BASE_CONTENT_TYPE.withCharset("US-ASCII");
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(Optional.of(US_ASCII), contentType.charset());
            assertEquals(Optional.of("US-ASCII"), contentType.parameter("charset"));
            assertEquals(Optional.empty(), contentType.parameter("value"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testNullString() {
            ContentType contentType = BASE_CONTENT_TYPE.withCharset((String) null);
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(Optional.empty(), contentType.charset());
            assertEquals(Optional.empty(), contentType.parameter("charset"));
            assertEquals(Optional.empty(), contentType.parameter("value"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testInvalidCharsetString() {
            assertThrows(UnsupportedCharsetException.class, () -> BASE_CONTENT_TYPE.withCharset("xxx"));
        }
    }

    @Nested
    class WithParametersTest {

        @Test
        void testNoParameters() {
            ContentType contentType = BASE_CONTENT_TYPE.withParameters();
            assertSame(BASE_CONTENT_TYPE, contentType);
        }

        @Test
        void testNonNullParameters() {
            ContentType contentType = BASE_CONTENT_TYPE.withParameters(new Parameter("param1", "value1"), new Parameter("param2", "value2"));
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(BASE_CONTENT_TYPE.charset(), contentType.charset());
            assertEquals(BASE_CONTENT_TYPE.parameter("charset"), contentType.parameter("charset"));
            assertEquals(BASE_CONTENT_TYPE.parameter("value"), contentType.parameter("value"));
            assertEquals(Optional.of("value1"), contentType.parameter("param1"));
            assertEquals(Optional.of("value2"), contentType.parameter("param2"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testParameterOverride() {
            ContentType contentType = BASE_CONTENT_TYPE.withParameters(new Parameter("value", "2"), new Parameter("param2", "value2"));
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(BASE_CONTENT_TYPE.charset(), contentType.charset());
            assertEquals(BASE_CONTENT_TYPE.parameter("charset"), contentType.parameter("charset"));
            assertEquals(Optional.of("2"), contentType.parameter("value"));
            assertEquals(Optional.of("value2"), contentType.parameter("param2"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testCharsetOverride() {
            ContentType contentType = BASE_CONTENT_TYPE.withParameters(new Parameter("charset", "US-ASCII"));
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(Optional.of(US_ASCII), contentType.charset());
            assertEquals(Optional.of("US-ASCII"), contentType.parameter("charset"));
            assertEquals(Optional.of("1"), contentType.parameter("value"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testNullValueParameters() {
            ContentType contentType = BASE_CONTENT_TYPE.withParameters(new Parameter("param", null));
            assertEquals(BASE_CONTENT_TYPE.mimeType(), contentType.mimeType());
            assertEquals(BASE_CONTENT_TYPE.charset(), contentType.charset());
            assertEquals(BASE_CONTENT_TYPE.parameter("charset"), contentType.parameter("charset"));
            assertEquals(BASE_CONTENT_TYPE.parameter("value"), contentType.parameter("value"));
            assertEquals(Optional.of(""), contentType.parameter("param"));
            assertEquals(Optional.empty(), contentType.parameter("non-existing"));
        }

        @Test
        void testNullParameter() {
            Parameter[] parameters = {
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    null,
            };
            assertThrows(NullPointerException.class, () -> BASE_CONTENT_TYPE.withParameters(parameters));
        }
    }

    @Nested
    class MatchesTest {

        @Test
        void testNullContentType() {
            ContentType contentType = BASE_CONTENT_TYPE;

            assertFalse(contentType.matches(null));
        }

        @Test
        void testWildcard() {
            ContentType contentType = BASE_CONTENT_TYPE;

            assertTrue(contentType.matches(WILDCARD));
            assertFalse(WILDCARD.matches(contentType));
        }

        @Test
        void testDifferentType() {
            ContentType contentType = BASE_CONTENT_TYPE;
            ContentType other = ContentType.parse("test/" + contentType.subType());

            assertFalse(other.matches(contentType));
            assertFalse(contentType.matches(other));
        }

        @Test
        void testSameMimeType() {
            ContentType contentType = BASE_CONTENT_TYPE;
            ContentType other = ContentType.parse(contentType.mimeType());

            assertTrue(other.matches(contentType));
            assertTrue(contentType.matches(other));
        }

        @Test
        void testSubTypeWildcard() {
            ContentType contentType = BASE_CONTENT_TYPE;
            ContentType other = ContentType.parse(contentType.type() + "/*");

            assertTrue(contentType.matches(other));
            assertFalse(other.matches(contentType));
        }

        @Nested
        class WithSuffixesTest {

            @Test
            void testSameType() {
                ContentType contentType = ContentType.parse("application/problem+json");
                ContentType other = ContentType.parse(contentType.mimeType());

                assertTrue(other.matches(contentType));
                assertTrue(contentType.matches(other));
            }

            @Test
            void testSubTypeWildcardWithSameSuffix() {
                ContentType contentType = ContentType.parse("application/problem+json");
                ContentType other = ContentType.parse("application/*+json");

                assertTrue(contentType.matches(other));
                assertFalse(other.matches(contentType));
            }

            @ParameterizedTest(name = "suffix = {0}")
            @ValueSource(strings = { "+xml", "+x+json" })
            void testSubTypeWildcardWithDifferentSuffix(String suffix) {
                ContentType contentType = ContentType.parse("application/problem+json");
                ContentType other = ContentType.parse("application/*" + suffix);

                assertFalse(contentType.matches(other));
                assertFalse(other.matches(contentType));
            }

            @Test
            void testSubTypeWildcardWithNoSuffix() {
                ContentType contentType = ContentType.parse("application/problem+json");
                ContentType other = ContentType.parse("application/*");

                assertTrue(contentType.matches(other));
                assertFalse(other.matches(contentType));
            }

            @Test
            void testSubTypeWildcardVersusNoSuffix() {
                ContentType contentType = ContentType.parse("application/json");
                ContentType other = ContentType.parse("application/*+json");

                assertFalse(contentType.matches(other));
                assertFalse(other.matches(contentType));
            }
        }
    }

    @Nested
    class MatchesAnyTest {

        @Test
        void testMatchesFirst() {
            ContentType contentType = BASE_CONTENT_TYPE;

            assertTrue(contentType.matchesAny(WILDCARD, TEXT_XML));
        }

        @Test
        void testMatchesLast() {
            ContentType contentType = BASE_CONTENT_TYPE;

            assertTrue(contentType.matchesAny(TEXT_XML, BASE_CONTENT_TYPE));
        }

        @Test
        void testMatchesNone() {
            ContentType contentType = BASE_CONTENT_TYPE;

            assertFalse(contentType.matchesAny(TEXT_XML, IMAGE_PNG));
        }
    }

    private static final class ContentTypeArgumentsProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            return Arrays.stream(ContentType.class.getDeclaredFields())
                    .filter(field -> field.getType() == ContentType.class)
                    .map(field -> assertDoesNotThrow(() -> (ContentType) field.get(null)))
                    .map(Arguments::of);
        }
    }
}
