/*
 * ResponseTest.java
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

import static com.github.robtimus.junit.support.OptionalAssertions.assertIsPresent;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.Charset;
import java.security.SecureRandom;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.apache.hc.core5.http.message.BasicHttpResponse;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.junit.support.extension.testresource.EOL;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.Response.Body.ContentProvider;
import com.github.robtimus.test.httpserver.StatusCodeTest.SupportedStatusCodeProvider;

@SuppressWarnings("nls")
class ResponseTest {

    @Test
    void testAddIntHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            assertSame(response, response.addHeader("test-header", i));
            expectedValues.add(Integer.toString(i));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testAddLongHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (long l = 0; l < 5; l++) {
            assertSame(response, response.addHeader("test-header", l));
            expectedValues.add(Long.toString(l));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testAddInstantHeader() {
        TestResponse response = new TestResponse();
        List<String> expectedValues = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            ZonedDateTime dateTime = ZonedDateTime.now().plusHours(i);
            assertSame(response, response.addHeader("test-header", dateTime));
            expectedValues.add(DateTimeFormatter.RFC_1123_DATE_TIME.format(dateTime));
        }
        assertEquals(Map.of("test-header", expectedValues), response.headers);
    }

    @Test
    void testSetIntHeader() {
        TestResponse response = new TestResponse();
        for (int i = 0; i < 5; i++) {
            assertSame(response, response.setHeader("test-header", i));
            assertEquals(Map.of("test-header", List.of(Integer.toString(i))), response.headers);
        }
    }

    @Test
    void testSetLongHeader() {
        TestResponse response = new TestResponse();
        for (long l = 0; l < 5; l++) {
            assertSame(response, response.setHeader("test-header", l));
            assertEquals(Map.of("test-header", List.of(Long.toString(l))), response.headers);
        }
    }

    @Test
    void testSetInstantHeader() {
        TestResponse response = new TestResponse();
        for (int i = -2; i <= 2; i++) {
            ZonedDateTime dateTime = ZonedDateTime.now().plusHours(i);
            assertSame(response, response.setHeader("test-header", dateTime));
            assertEquals(Map.of("test-header", List.of(DateTimeFormatter.RFC_1123_DATE_TIME.format(dateTime))), response.headers);
        }
    }

    @Nested
    class BodyTest {

        @Nested
        class FromStringTest {

            private @TestResource("lorum.txt") @EOL(EOL.LF) String content;

            @Test
            void testNullContent() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.fromString(null, contentType));
            }

            @Test
            void testNullContentType() {
                assertThrows(NullPointerException.class, () -> Response.Body.fromString(content, null));
            }

            @Test
            void testContentTypeWithCharset() throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;
                Charset charset = contentType.charset().orElseThrow();

                Response.Body body = Response.Body.fromString(content, contentType).build();

                assertEqualContent(content, charset, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.getBytes(charset).length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertEquals(content, outputStream.toString(charset));

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length(), body.toString());
            }

            @Test
            void testContentTypeWithoutCharset() throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN.withCharset((Charset) null);
                assertEquals(Optional.empty(), contentType.charset());

                Response.Body body = Response.Body.fromString(content, contentType).build();

                assertEqualContent(content, UTF_8, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.getBytes(UTF_8).length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertEquals(content, outputStream.toString(UTF_8));

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length(), body.toString());
            }

            @Test
            void testEmptyContent() throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromString("", contentType).build();

                assertEqualContent(new byte[0], body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(0), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertEquals("", outputStream.toString(UTF_8));

                assertEquals("contentType=" + contentType + ", contentLength=0", body.toString());
            }
        }

        @Nested
        class FromBytesTest {

            @Test
            void testNullContent() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.fromBytes(null, contentType));
            }

            @Test
            void testNullContentType() {
                assertThrows(NullPointerException.class, () -> Response.Body.fromBytes(new byte[100], null));
            }

            @Test
            void testNonEmptyContent(@TestResource("lorum.txt") byte[] content, @TestResource("lorum.txt") byte[] expected) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType).build();

                Arrays.fill(content, (byte) 0);

                assertEqualContent(expected, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertArrayEquals(expected, outputStream.toByteArray());

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
            }

            @Test
            void testEmptyContent() throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(new byte[0], contentType).build();

                assertEqualContent(new byte[0], body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(0), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertArrayEquals(new byte[0], outputStream.toByteArray());

                assertEquals("contentType=" + contentType + ", contentLength=0", body.toString());
            }
        }

        @Nested
        class FromResourceTest {

            @Test
            void testNullClass() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.fromResource(null, "lorum.txt", contentType));
            }

            @Test
            void testNullResource() {
                Class<?> c = getClass();
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.fromResource(c, null, contentType));
            }

            @Test
            void testNullContentType() {
                Class<?> c = getClass();

                assertThrows(NullPointerException.class, () -> Response.Body.fromResource(c, "lorum.txt", null));
            }

            @Test
            void testNonExistingResource() {
                Class<?> c = getClass();
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(FileNotFoundException.class, () -> Response.Body.fromResource(c, "non-existing", contentType));
            }

            @Test
            void testNonEmptyContent(@TestResource("lorum.txt") byte[] expected) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromResource(getClass(), "lorum.txt", contentType).build();

                assertEqualContent(expected, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(expected.length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertArrayEquals(expected, outputStream.toByteArray());

                assertEquals("contentType=" + contentType + ", contentLength=" + expected.length, body.toString());
            }
        }

        @Nested
        class ProvidedByTest {

            @Test
            void testNullContentProvider() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.providedBy(null, contentType));
            }

            @Test
            void testNullContentType() {
                ContentProvider contentProvider = outputStream -> outputStream.write(0);

                assertThrows(NullPointerException.class, () -> Response.Body.providedBy(contentProvider, null));
            }

            @Test
            void testNonEmptyContent() throws IOException {
                byte[] data = new byte[100];
                new SecureRandom().nextBytes(data);

                ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                Response.Body body = Response.Body.providedBy(outputStream -> outputStream.write(data), contentType).build();

                assertEqualContent(data, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.empty(), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertArrayEquals(data, outputStream.toByteArray());

                assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
            }

            @Test
            void testEmptyContent() throws IOException {
                byte[] data = new byte[0];

                ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                Response.Body body = Response.Body.providedBy(outputStream -> outputStream.write(data), contentType).build();

                assertEqualContent(data, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.empty(), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertArrayEquals(data, outputStream.toByteArray());

                assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
            }
        }

        @Nested
        class FromRawRequestTest {

            @Test
            void testNullRequestBody() {
                assertThrows(NullPointerException.class, () -> Response.Body.fromRawRequestBody(null));
            }

            @Test
            void testNonNullRequestBody(@TestResource("lorum.txt") @EOL(EOL.LF) String content) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;
                Charset charset = contentType.charset().orElseThrow();

                RawContent rawContent = RawContent.fromString(content, charset);

                Request.RawBody requestBody = new Request.RawBody(rawContent,
                                                                  Optional.of(contentType),
                                                                  OptionalLong.of(content.length()),
                                                                  Optional.empty(),
                                                                  Optional.empty());

                Response.Body responseBody = Response.Body.fromRawRequestBody(requestBody);

                assertSame(requestBody.contentType(), responseBody.contentType());
                assertSame(requestBody.contentLength(), responseBody.contentLength());
                assertSame(requestBody.contentEncoding(), responseBody.contentEncoding());
                assertSame(requestBody.transferEncoding(), responseBody.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                responseBody.writeTo(outputStream);
                assertEquals(content, outputStream.toString(charset));

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length(), responseBody.toString());
            }

            @Test
            void testNoContentType(@TestResource("lorum.txt") @EOL(EOL.LF) String content) throws IOException {
                RawContent rawContent = RawContent.fromString(content, UTF_8);

                Request.RawBody requestBody = new Request.RawBody(rawContent,
                                                                  Optional.empty(),
                                                                  OptionalLong.of(content.length()),
                                                                  Optional.empty(),
                                                                  Optional.empty());

                Response.Body responseBody = Response.Body.fromRawRequestBody(requestBody);

                assertSame(requestBody.contentType(), responseBody.contentType());
                assertSame(requestBody.contentLength(), responseBody.contentLength());
                assertSame(requestBody.contentEncoding(), responseBody.contentEncoding());
                assertSame(requestBody.transferEncoding(), responseBody.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                responseBody.writeTo(outputStream);
                assertEquals(content, outputStream.toString(UTF_8));

                assertEquals("contentType=<unknown>, contentLength=" + content.length(), responseBody.toString());
            }
        }

        @Nested
        class ForStatusCodeTest {

            @ParameterizedTest
            @ArgumentsSource(SupportedStatusCodeProvider.class)
            void testSupportedStatusCode(int statusCode) throws IOException {
                Response.Body body = assertIsPresent(Response.Body.forStatusCode(statusCode));

                String expected = new BasicHttpResponse(statusCode).getReasonPhrase();
                expected = StatusCodeTest.REASON_PHRASE_MAPPING.getOrDefault(expected, expected);

                assertEqualContent(expected, US_ASCII, body);
                assertEquals(Optional.of(ContentType.TEXT_PLAIN), body.contentType());
                assertEquals(OptionalLong.of(expected.length()), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                body.writeTo(outputStream);
                assertEquals(expected, outputStream.toString(US_ASCII));

                assertEquals("contentType=" + ContentType.TEXT_PLAIN + ", contentLength=" + expected.length(), body.toString());
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 99, 199, 299, 399, 499, 599, 600 })
            void testUnsupportedStatusCode(int statusCode) {
                assertEquals(Optional.empty(), Response.Body.forStatusCode(statusCode));
            }
        }

        @Nested
        class BuilderTest {

            @Nested
            class WithContentLengthTest {

                private @TestResource("lorum.txt") byte[] content;

                @Test
                void testNegativeContentLength() {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body.Builder builder = Response.Body.fromBytes(content, contentType);

                    assertThrows(IllegalArgumentException.class, () -> builder.withContentLength(-1));
                }

                @ParameterizedTest(name = "contentLength = {0}")
                @ValueSource(longs = { 0, 1, 200, Long.MAX_VALUE })
                void testNonNegativeContentLength(long contentLength) throws IOException {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType)
                            .withContentLength(contentLength)
                            .build();

                    assertEqualContent(content, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.of(contentLength), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    assertEquals("contentType=" + contentType + ", contentLength=" + contentLength, body.toString());
                }
            }

            @Test
            void testWithoutContentLength(@TestResource("lorum.txt") byte[] content) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType)
                        .withoutContentLength()
                        .build();

                assertEqualContent(content, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.empty(), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
            }

            @Nested
            class WithContentEncodingTest {

                private @TestResource("lorum.txt") byte[] content;

                @Test
                void testNullContentEncoding() {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body.Builder builder = Response.Body.fromBytes(content, contentType);

                    assertThrows(NullPointerException.class, () -> builder.withContentEncoding(null));
                }

                @Test
                void testNonNullContentEncoding() throws IOException {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType)
                            .withContentEncoding("gzip")
                            .build();

                    assertEqualContent(content, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.of(content.length), body.contentLength());
                    assertEquals(Optional.of("gzip"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
                }
            }

            @Test
            void testWithoutContentEncoding(@TestResource("lorum.txt") byte[] content) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType)
                        .withContentEncoding("gzip")
                        .withoutContentEncoding()
                        .build();

                assertEqualContent(content, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
            }

            @Nested
            class WithTransferEncodingTest {

                private @TestResource("lorum.txt") byte[] content;

                @Test
                void testNullTransferEncoding() {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body.Builder builder = Response.Body.fromBytes(content, contentType);

                    assertThrows(NullPointerException.class, () -> builder.withTransferEncoding(null));
                }

                @Test
                void testNonNullTransferEncoding() throws IOException {
                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType)
                            .withTransferEncoding("gzip")
                            .build();

                    assertEqualContent(content, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.of(content.length), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertEquals(Optional.of("gzip"), body.transferEncoding());

                    assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
                }
            }

            @Test
            void testWithoutTransferEncoding(@TestResource("lorum.txt") byte[] content) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType)
                        .withTransferEncoding("gzip")
                        .withoutTransferEncoding()
                        .build();

                assertEqualContent(content, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.empty(), body.transferEncoding());

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
            }

            @Test
            void testChunked(@TestResource("lorum.txt") byte[] content) throws IOException {
                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType)
                        .chunked()
                        .build();

                assertEqualContent(content, body);
                assertEquals(Optional.of(contentType), body.contentType());
                assertEquals(OptionalLong.of(content.length), body.contentLength());
                assertEquals(Optional.empty(), body.contentEncoding());
                assertEquals(Optional.of("chunked"), body.transferEncoding());

                assertEquals("contentType=" + contentType + ", contentLength=" + content.length, body.toString());
            }
        }

        private void assertEqualContent(String expected, Charset charset, Response.Body body) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            body.writeTo(outputStream);
            assertEquals(expected, outputStream.toString(charset));
        }

        private void assertEqualContent(byte[] expected, Response.Body body) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            body.writeTo(outputStream);
            assertArrayEquals(expected, outputStream.toByteArray());
        }
    }

    private static final class TestResponse implements Response {

        private final Map<String, List<String>> headers = new HashMap<>();

        @Override
        public Response setStatusCode(int statusCode) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int statusCode() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Headers headers() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Response addHeader(String name, String value) {
            headerValues(name).add(value);
            return this;
        }

        @Override
        public Response setHeader(String name, String value) {
            List<String> values = headerValues(name);
            values.clear();
            values.add(value);
            return this;
        }

        @Override
        public Response removeHeaders() {
            throw new UnsupportedOperationException();
        }

        private List<String> headerValues(String name) {
            return headers.computeIfAbsent(name, k -> new ArrayList<>());
        }

        @Override
        public Response removeHeaders(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Response setBody(Body body) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Body> body() {
            throw new UnsupportedOperationException();
        }
    }
}
