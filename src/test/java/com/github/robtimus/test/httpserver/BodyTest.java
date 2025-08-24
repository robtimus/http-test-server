/*
 * BodyTest.java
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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalLong;
import org.apache.hc.client5.http.utils.Base64;
import org.apache.hc.core5.http.message.BasicHttpResponse;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.junit.support.extension.testresource.EOL;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.StatusCodeTest.SupportedStatusCodeProvider;

@SuppressWarnings("nls")
class BodyTest {

    @Nested
    class FromStringTest {

        private @TestResource("lorum.txt") @EOL(EOL.LF) String content;

        @Test
        void testNullContent() {
            ContentType contentType = ContentType.TEXT_PLAIN;

            assertThrows(NullPointerException.class, () -> Body.fromString(null, contentType));
        }

        @Test
        void testNullContentType() {
            assertThrows(NullPointerException.class, () -> Body.fromString(content, null));
        }

        @Test
        void testContentTypeWithCharset() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;
            Charset charset = contentType.charset().orElseThrow();

            Body body = Body.fromString(content, contentType);

            assertEqualContent(content, charset, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(content.getBytes(charset).length), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertEquals(content, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toString(charset);
            }));

            assertEquals(content, body.contentString());
        }

        @Test
        void testContentTypeWithoutCharset() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN.withCharset((Charset) null);
            assertEquals(Optional.empty(), contentType.charset());

            Body body = Body.fromString(content, contentType);

            assertEqualContent(content, StandardCharsets.UTF_8, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(content.getBytes(StandardCharsets.UTF_8).length), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertEquals(content, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toString(StandardCharsets.UTF_8);
            }));

            assertEquals(content, body.contentString());
        }

        @Test
        void testEmptyContent() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromString("", contentType);

            assertEqualContent(new byte[0], body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(0), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertEquals("", body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toString(StandardCharsets.UTF_8);
            }));

            assertEquals("", body.contentString());
        }
    }

    @Nested
    class FromBytesTest {

        @Test
        void testNullContent() {
            ContentType contentType = ContentType.TEXT_PLAIN;

            assertThrows(NullPointerException.class, () -> Body.fromBytes(null, contentType));
        }

        @Test
        void testNullContentType() {
            assertThrows(NullPointerException.class, () -> Body.fromBytes(new byte[100], null));
        }

        @Test
        void testNonEmptyContent(@TestResource("lorum.txt") byte[] content, @TestResource("lorum.txt") byte[] expected) throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(content, contentType);

            Arrays.fill(content, (byte) 0);

            assertEqualContent(expected, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(content.length), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertEquals(Base64.encodeBase64String(expected), body.content(java.util.Base64.getEncoder()));
            assertArrayEquals(expected, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toByteArray();
            }));

            assertEquals(new String(expected, StandardCharsets.UTF_8), body.contentString());
        }

        @Test
        void testEmptyContent() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(new byte[0], contentType);

            assertEqualContent(new byte[0], body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(0), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertArrayEquals(new byte[0], body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toByteArray();
            }));

            assertEquals("", body.contentString());
        }
    }

    @Nested
    class FromResourceTest {

        @Test
        void testNullClass() {
            ContentType contentType = ContentType.TEXT_PLAIN;

            assertThrows(NullPointerException.class, () -> Body.fromResource(null, "lorum.txt", contentType));
        }

        @Test
        void testNullResource() {
            Class<?> c = getClass();
            ContentType contentType = ContentType.TEXT_PLAIN;

            assertThrows(NullPointerException.class, () -> Body.fromResource(c, null, contentType));
        }

        @Test
        void testNullContentType() {
            Class<?> c = getClass();

            assertThrows(NullPointerException.class, () -> Body.fromResource(c, "lorum.txt", null));
        }

        @Test
        void testNonExistingResource() {
            Class<?> c = getClass();
            ContentType contentType = ContentType.TEXT_PLAIN;

            assertThrows(FileNotFoundException.class, () -> Body.fromResource(c, "non-existing", contentType));
        }

        @Test
        void testNonEmptyContent(@TestResource("lorum.txt") byte[] expected) throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromResource(getClass(), "lorum.txt", contentType);

            assertEqualContent(expected, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(expected.length), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertArrayEquals(expected, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toByteArray();
            }));

            assertEquals(new String(expected, StandardCharsets.UTF_8), body.contentString());
        }
    }

    @Nested
    class ForStatusCodeTest {

        @ParameterizedTest
        @ArgumentsSource(SupportedStatusCodeProvider.class)
        void testSupportedStatusCode(int statusCode) throws IOException {
            Body body = assertIsPresent(Body.forStatusCode(statusCode));

            String expected = new BasicHttpResponse(statusCode).getReasonPhrase();
            expected = StatusCodeTest.REASON_PHRASE_MAPPING.getOrDefault(expected, expected);

            assertEqualContent(expected, StandardCharsets.US_ASCII, body);
            assertEquals(Optional.of(ContentType.TEXT_PLAIN), body.contentType());
            assertEquals(OptionalLong.of(expected.length()), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());

            assertEquals(expected, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toString(StandardCharsets.US_ASCII);
            }));

            assertEquals(expected, body.contentString());
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 99, 199, 299, 399, 499, 599, 600 })
        void testUnsupportedStatusCode(int statusCode) {
            assertEquals(Optional.empty(), Body.forStatusCode(statusCode));
        }
    }

    @Nested
    class WithContentLengthTest {

        private @TestResource("lorum.txt") byte[] content;

        @Test
        void testNegativeContentLength() {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(content, contentType);

            assertThrows(IllegalArgumentException.class, () -> body.withContentLength(-1));
        }

        @ParameterizedTest(name = "contentLength = {0}")
        @ValueSource(longs = { 0, 1, 200, Long.MAX_VALUE })
        void testNonNegativeContentLength(long contentLength) throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(content, contentType).withContentLength(contentLength);

            assertEqualContent(content, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(contentLength), body.contentLength());
            assertEquals(Optional.empty(), body.contentEncoding());
            assertFalse(body.isChunked());
        }
    }

    @Test
    void testWithoutContentLength(@TestResource("lorum.txt") byte[] content) throws IOException {
        ContentType contentType = ContentType.TEXT_PLAIN;

        Body body = Body.fromBytes(content, contentType).withoutContentLength();

        assertEqualContent(content, body);
        assertEquals(Optional.of(contentType), body.contentType());
        assertEquals(OptionalLong.empty(), body.contentLength());
        assertEquals(Optional.empty(), body.contentEncoding());
        assertFalse(body.isChunked());
    }

    @Nested
    class WithContentEncodingTest {

        private @TestResource("lorum.txt") byte[] content;

        @Test
        void testNullContentEncoding() {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(content, contentType);

            assertThrows(NullPointerException.class, () -> body.withContentEncoding(null));
        }

        void testNonNullContentEncoding() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;

            Body body = Body.fromBytes(content, contentType).withContentEncoding("gzip");

            assertEqualContent(content, body);
            assertEquals(Optional.of(contentType), body.contentType());
            assertEquals(OptionalLong.of(content.length), body.contentLength());
            assertEquals(Optional.of("gzip"), body.contentEncoding());
            assertFalse(body.isChunked());
        }
    }

    @Test
    void testWithoutContentEncoding(@TestResource("lorum.txt") byte[] content) throws IOException {
        ContentType contentType = ContentType.TEXT_PLAIN;

        Body body = Body.fromBytes(content, contentType).withContentEncoding("gzip").withoutContentEncoding();

        assertEqualContent(content, body);
        assertEquals(Optional.of(contentType), body.contentType());
        assertEquals(OptionalLong.of(content.length), body.contentLength());
        assertEquals(Optional.empty(), body.contentEncoding());
        assertFalse(body.isChunked());
    }

    @Test
    void testChunked(@TestResource("lorum.txt") byte[] content) throws IOException {
        ContentType contentType = ContentType.TEXT_PLAIN;

        Body body = Body.fromBytes(content, contentType);

        assertEqualContent(content, body);
        assertEquals(Optional.of(contentType), body.contentType());
        assertEquals(OptionalLong.of(content.length), body.contentLength());
        assertEquals(Optional.empty(), body.contentEncoding());
        assertFalse(body.isChunked());

        body = body.chunked(true);

        assertEqualContent(content, body);
        assertEquals(Optional.of(contentType), body.contentType());
        assertEquals(OptionalLong.of(content.length), body.contentLength());
        assertEquals(Optional.empty(), body.contentEncoding());
        assertTrue(body.isChunked());

        body = body.chunked(false);

        assertEqualContent(content, body);
        assertEquals(Optional.of(contentType), body.contentType());
        assertEquals(OptionalLong.of(content.length), body.contentLength());
        assertEquals(Optional.empty(), body.contentEncoding());
        assertFalse(body.isChunked());
    }

    private void assertEqualContent(String expected, Charset charset, Body body) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream contentStream = body.content()) {
            contentStream.transferTo(outputStream);
        }
        assertEquals(expected, outputStream.toString(charset));

        outputStream.reset();
        body.writeTo(outputStream);
        assertEquals(expected, outputStream.toString(charset));
    }

    private void assertEqualContent(byte[] expected, Body body) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream contentStream = body.content()) {
            contentStream.transferTo(outputStream);
        }
        assertArrayEquals(expected, outputStream.toByteArray());

        outputStream.reset();
        body.writeTo(outputStream);
        assertArrayEquals(expected, outputStream.toByteArray());
    }
}
