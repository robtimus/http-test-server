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
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.cookie.BasicCookieStore;
import org.apache.hc.client5.http.cookie.CookieStore;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.cookie.BasicClientCookie;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.message.BasicHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.filesystems.memory.MemoryFileSystemProvider;
import com.github.robtimus.io.function.IOConsumer;
import com.github.robtimus.junit.support.extension.testresource.EOL;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.Response.Body.ContentEncoder;
import com.github.robtimus.test.httpserver.Response.Body.ContentProvider;

@SuppressWarnings("nls")
class ResponseTest extends HttpTestServerTestBase {

    @Test
    void testStatusCode() throws IOException {
        testResponse((request, response) -> {
            assertEquals(200, response.statusCode());

            assertSame(response, response.setStatusCode(400));

            assertEquals(400, response.statusCode());
        }, response -> {
            assertEquals(400, response.getCode());

            assertNoEntity(response);
        });
    }

    @Test
    void testAddHeader() throws IOException {
        testResponse((request, response) -> {
            response.addHeader("header1", "value1");
            response.addHeader("header2", "value2");
            response.addHeader("header3", "");
            response.addHeader("header2", "value2a");
            response.addHeader("HEADER1", "VALUE1");

            Headers headers = response.headers();

            assertHeaders(headers, List.of(
                    new Header("header1", "value1"),
                    new Header("header2", "value2"),
                    new Header("header3", ""),
                    new Header("header2", "value2a"),
                    new Header("HEADER1", "VALUE1")));

            assertSame(response, response.addHeader("header1", 1));
            assertSame(response, response.addHeader("header2", 2));
            assertSame(response, response.addHeader("header1", 3));
            assertSame(response, response.addHeader("newHeader", 0));

            assertHeaders(headers, List.of(
                    new Header("header1", "value1"),
                    new Header("header2", "value2"),
                    new Header("header3", ""),
                    new Header("header2", "value2a"),
                    new Header("HEADER1", "VALUE1"),
                    new Header("header1", "1"),
                    new Header("header2", "2"),
                    new Header("header1", "3"),
                    new Header("newHeader", "0")));
        }, response -> {
            assertHeaders(response, "header1", "value1", "VALUE1", "1", "3");
            assertHeaders(response, "header2", "value2", "value2a", "2");
            assertHeader(response, "header3", "");
            assertHeaders(response, "HEADER1", "value1", "VALUE1", "1", "3");
            assertHeader(response, "newHeader", "0");
        });
    }

    @Test
    void testAddIntHeader() throws IOException {
        List<String> expectedValues = new ArrayList<>();
        testResponse((request, response) -> {
            for (int i = 0; i < 5; i++) {
                assertSame(response, response.addHeader("test-header", i));
                expectedValues.add(Integer.toString(i));
            }
        }, response -> assertHeaders(response, "test-header", expectedValues));
    }

    @Test
    void testAddLongHeader() throws IOException {
        List<String> expectedValues = new ArrayList<>();
        testResponse((request, response) -> {
            for (long l = 0; l < 5; l++) {
                assertSame(response, response.addHeader("test-header", l));
                expectedValues.add(Long.toString(l));
            }
        }, response -> assertHeaders(response, "test-header", expectedValues));
    }

    @Test
    void testAddZonedDateTimeHeader() throws IOException {
        List<String> expectedValues = new ArrayList<>();
        testResponse((request, response) -> {
            ZonedDateTime now = ZonedDateTime.now();
            for (int i = -2; i <= 2; i++) {
                ZonedDateTime dateTime = now.plusHours(i);
                assertSame(response, response.addHeader("test-header", dateTime));
                expectedValues.add(DateTimeFormatter.RFC_1123_DATE_TIME.format(dateTime));
            }
        }, response -> assertHeaders(response, "test-header", expectedValues));
    }

    @Test
    void testSetHeader() throws IOException {
        testResponse((request, response) -> {
            response.addHeader("header1", "value1");
            response.addHeader("header2", "value2");
            response.addHeader("header3", "");
            response.addHeader("header2", "value2a");
            response.addHeader("HEADER1", "VALUE1");

            Headers headers = response.headers();

            assertHeaders(headers, List.of(
                    new Header("header1", "value1"),
                    new Header("header2", "value2"),
                    new Header("header3", ""),
                    new Header("header2", "value2a"),
                    new Header("HEADER1", "VALUE1")));

            assertSame(response, response.setHeader("header1", 1));
            assertSame(response, response.setHeader("header2", 2));
            assertSame(response, response.setHeader("header1", 3));
            assertSame(response, response.setHeader("newHeader", 0));

            assertHeaders(headers, List.of(
                    new Header("header1", "3"),
                    new Header("header2", "2"),
                    new Header("header3", ""),
                    new Header("newHeader", "0")));
        }, response -> {
            assertHeader(response, "header1", "3");
            assertHeader(response, "header2", "2");
            assertHeader(response, "header3", "");
            assertHeader(response, "newHeader", "0");
        });
    }

    @Test
    void testSetIntHeader() throws IOException {
        testResponse((request, response) -> {
            for (int i = 0; i < 5; i++) {
                assertSame(response, response.setHeader("test-header", i));
            }
        }, response -> assertHeader(response, "test-header", "4"));
    }

    @Test
    void testSetLongHeader() throws IOException {
        testResponse((request, response) -> {
            for (long l = 0; l < 5; l++) {
                assertSame(response, response.setHeader("test-header", l));
            }
        }, response -> assertHeader(response, "test-header", "4"));
    }

    @Test
    void testSetZonedDateTimeHeader() throws IOException {
        ZonedDateTime now = ZonedDateTime.now();
        testResponse((request, response) -> {
            for (int i = -2; i <= 2; i++) {
                ZonedDateTime dateTime = now.plusHours(i);
                assertSame(response, response.setHeader("test-header", dateTime));
            }
        }, response -> assertHeader(response, "test-header", DateTimeFormatter.RFC_1123_DATE_TIME.format(now.plusHours(2))));
    }

    @Test
    void testRemoveNamedHeaders() throws IOException {
        testResponse((request, response) -> {
            response.addHeader("header1", "value1");
            response.addHeader("header2", "value2");
            response.addHeader("header3", "");
            response.addHeader("header2", "value2a");
            response.addHeader("HEADER1", "VALUE1");

            Headers headers = response.headers();

            assertHeaders(headers, List.of(
                    new Header("header1", "value1"),
                    new Header("header2", "value2"),
                    new Header("header3", ""),
                    new Header("header2", "value2a"),
                    new Header("HEADER1", "VALUE1")));

            assertSame(response, response.removeHeaders("header1"));
            assertSame(response, response.removeHeaders("header2"));
            assertSame(response, response.removeHeaders("header1"));
            assertSame(response, response.removeHeaders("newHeader"));

            assertHeaders(headers, List.of(new Header("header3", "")));

        }, response -> {
            assertHeader(response, "header3", "");
            assertNoHeader(response, "header1");
            assertNoHeader(response, "header2");
            assertNoHeader(response, "newHeader");
        });
    }

    @Test
    void testRemoveHeaders() throws IOException {
        testResponse((request, response) -> {
            response.addHeader("header1", "value1");
            response.addHeader("header2", "value2");
            response.addHeader("header3", "");
            response.addHeader("header2", "value2a");
            response.addHeader("HEADER1", "VALUE1");

            Headers headers = response.headers();

            assertHeaders(headers, List.of(
                    new Header("header1", "value1"),
                    new Header("header2", "value2"),
                    new Header("header3", ""),
                    new Header("header2", "value2a"),
                    new Header("HEADER1", "VALUE1")));

            assertSame(response, response.removeHeaders());

            assertHeaders(headers, List.of());
        }, response -> {
            assertNoHeader(response, "header1");
            assertNoHeader(response, "header2");
            assertNoHeader(response, "header3");
            assertNoHeader(response, "HEADER1");
        });
    }

    @Nested
    class AddCookieTest {

        @Test
        void testExpiresNotPresent() throws IOException {
            CookieStore cookieStore = new BasicCookieStore();
            addCookie(cookieStore, "to-update", "old-value");
            addCookie(cookieStore, "to-expire", "old-value");
            addCookie(cookieStore, "to-remove", "old-value");

            Instant now = Instant.now();

            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setDefaultCookieStore(cookieStore)
                    .build()) {

                testResponse(httpClient, (request, response) -> {
                    response.addCookie(Cookie.builder("cookie1", "value1"));
                    response.addCookie(Cookie.builder("cookie2", "value2").withExpires(now.plusSeconds(5)));
                    response.addCookie(Cookie.builder("cookie3", "").withPath("/path"));
                    response.addCookie(Cookie.builder("to-update", "new-value"));
                    response.addCookie(Cookie.builder("to-expire", "new-value").withExpires(Instant.EPOCH));
                    response.addCookie(Cookie.builder("to-remove", "new-value").withMaxAge(0));

                    List<String> expectedSetCookies = List.of(
                            "cookie1=value1; Secure; HttpOnly",
                            "cookie2=value2; Expires=%s; Secure; HttpOnly".formatted(format(now.plusSeconds(5))),
                            "cookie3=; Path=/path; Secure; HttpOnly",
                            "to-update=new-value; Secure; HttpOnly",
                            "to-expire=new-value; Expires=%s; Secure; HttpOnly".formatted(format(Instant.EPOCH)),
                            "to-remove=new-value; Max-Age=0; Secure; HttpOnly");

                    assertEquals(expectedSetCookies, response.headers().values("Set-Cookie").toList());

                    assertEquals(Optional.of(format(Instant.EPOCH)), response.headers().firstValue("Expires"));
                }, response -> assertThat(cookieStore.getCookies(), containsInAnyOrder(List.of(
                        cookieMatcher(Cookie.builder("cookie1", "value1").withDomain("localhost").withPath("/")),
                        cookieMatcher(Cookie.builder("cookie2", "value2").withDomain("localhost").withPath("/").withExpires(now.plusSeconds(5))),
                        cookieMatcher(Cookie.builder("cookie3", "").withDomain("localhost").withPath("/path")),
                        cookieMatcher(Cookie.builder("to-update", "new-value").withDomain("localhost").withPath("/"))))));
            }
        }

        @Test
        void testExpiresPresent() throws IOException {
            CookieStore cookieStore = new BasicCookieStore();
            addCookie(cookieStore, "to-update", "old-value");
            addCookie(cookieStore, "to-expire", "old-value");
            addCookie(cookieStore, "to-remove", "old-value");

            Instant now = Instant.now();

            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setDefaultCookieStore(cookieStore)
                    .build()) {

                testResponse(httpClient, (request, response) -> {
                    response.addHeader("Expires", format(now.minusSeconds(5)));

                    response.addCookie(Cookie.builder("cookie1", "value1"));
                    response.addCookie(Cookie.builder("cookie2", "value2").withExpires(now.plusSeconds(5)));
                    response.addCookie(Cookie.builder("cookie3", "").withPath("/path"));
                    response.addCookie(Cookie.builder("to-update", "new-value"));
                    response.addCookie(Cookie.builder("to-expire", "new-value").withExpires(Instant.EPOCH));
                    response.addCookie(Cookie.builder("to-remove", "new-value").withMaxAge(0));

                    List<String> expectedSetCookies = List.of(
                            "cookie1=value1; Secure; HttpOnly",
                            "cookie2=value2; Expires=%s; Secure; HttpOnly".formatted(format(now.plusSeconds(5))),
                            "cookie3=; Path=/path; Secure; HttpOnly",
                            "to-update=new-value; Secure; HttpOnly",
                            "to-expire=new-value; Expires=%s; Secure; HttpOnly".formatted(format(Instant.EPOCH)),
                            "to-remove=new-value; Max-Age=0; Secure; HttpOnly");

                    assertEquals(expectedSetCookies, response.headers().values("Set-Cookie").toList());

                    assertEquals(Optional.of(format(now.minusSeconds(5))), response.headers().firstValue("Expires"));
                }, response -> assertThat(cookieStore.getCookies(), containsInAnyOrder(List.of(
                        cookieMatcher(Cookie.builder("cookie1", "value1").withDomain("localhost").withPath("/")),
                        cookieMatcher(Cookie.builder("cookie2", "value2").withDomain("localhost").withPath("/").withExpires(now.plusSeconds(5))),
                        cookieMatcher(Cookie.builder("cookie3", "").withDomain("localhost").withPath("/path")),
                        cookieMatcher(Cookie.builder("to-update", "new-value").withDomain("localhost").withPath("/"))))));
            }
        }

        private void addCookie(CookieStore cookieStore, String name, String value) {
            BasicClientCookie cookie = new BasicClientCookie(name, value);
            cookie.setDomain(baseUri().getHost());
            cookieStore.addCookie(cookie);
        }

        private String format(Instant instant) {
            return DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneOffset.UTC));
        }
    }

    @Nested
    class HeadersTest {

        @Test
        void testNoHeaders() throws IOException {
            testResponse((request, response) -> {
                Headers headers = response.headers();

                assertHeaders(headers, List.of());

                assertHeaderNames(headers, List.of());

                assertNoHeaders(headers, "header1");
                assertNoHeaders(headers, "test");
            }, response -> {
                assertNoHeader(response, "header1");
                assertNoHeader(response, "test");
            });
        }

        @Test
        void testWithHeaders() throws IOException {
            testResponse((request, response) -> {
                response.addHeader("header1", "value1");
                response.addHeader("header2", "value2");
                response.addHeader("header3", "");
                response.addHeader("header2", "value2a");
                response.addHeader("HEADER1", "VALUE1");

                Headers headers = response.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header2", "value2a"),
                        new Header("HEADER1", "VALUE1")));

                assertHeaderNames(headers, List.of("header1", "header2", "header3"));

                assertHeaders(headers, "header1", List.of("value1", "VALUE1"));
                assertHeaders(headers, "header2", List.of("value2", "value2a"));
                assertHeaders(headers, "header3", List.of(""));
                assertHeaders(headers, "HEADER1", List.of("value1", "VALUE1"));
                assertNoHeaders(headers, "test");

            }, response -> {
                assertHeaders(response, "header1", "value1", "VALUE1");
                assertHeaders(response, "header2", "value2", "value2a");
                assertHeader(response, "header3", "");
                assertHeaders(response, "HEADER1", "value1", "VALUE1");
            });
        }
    }

    @Nested
    class BodyTest {

        @Test
        void testNoBody() throws IOException {
            testResponse(
                    (request, response) -> assertEquals(Optional.empty(), response.body()),
                    response -> assertNoEntity(response));
        }

        @Test
        void testBodyRemoved() throws IOException {
            testResponse((request, response) -> {
                Response.Body body = Response.Body.fromString("test", ContentType.TEXT_PLAIN).build();

                assertSame(response, response.setBody(body));
                assertEquals(Optional.of(body), response.body());

                assertSame(response, response.removeBody());
                assertEquals(Optional.empty(), response.body());
            }, response -> assertNoEntity(response));
        }

        @Test
        void testDefault() throws IOException {
            testResponse((request, response) -> {
                Response.Body body = Response.Body.fromString("test", ContentType.TEXT_PLAIN).build();

                assertSame(response, response.setBody(body));
                assertEquals(Optional.of(body), response.body());
            }, response -> {
                try (HttpEntity entity = response.getEntity()) {
                    assertNotNull(entity);

                    assertEquals(4, entity.getContentLength());
                    assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                    assertNull(entity.getContentEncoding());
                    assertFalse(entity.isChunked());
                    assertEqualContent("test", entity);
                }
            });
        }

        @Test
        void testNoContentType() throws IOException {
            testResponse((request, response) -> {
                RawContent content = RawContent.fromString("test", UTF_8);
                Response.Body body = new Response.RawContentBody(content, Optional.empty(), OptionalLong.of(4), Optional.empty(), Optional.empty());

                assertSame(response, response.setBody(body));
                assertEquals(Optional.of(body), response.body());
            }, response -> {
                @SuppressWarnings("resource")
                HttpEntity entity = response.getEntity();
                assertNotNull(entity);

                assertEquals(4, entity.getContentLength());
                assertNull(entity.getContentType());
                assertNull(entity.getContentEncoding());
                assertFalse(entity.isChunked());
                assertEqualContent("test", entity);
            });
        }

        @Test
        void testWithContentEncoding() throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (GZIPOutputStream gzipOutputStream = new GZIPOutputStream(outputStream)) {
                gzipOutputStream.write("test".getBytes(UTF_8));
            }
            byte[] content = outputStream.toByteArray();

            testResponse((request, response) -> {
                Response.Body body = Response.Body.fromBytes(content, ContentType.TEXT_PLAIN)
                        .withContentEncoding("gzip")
                        .build();

                assertSame(response, response.setBody(body));
                assertEquals(Optional.of(body), response.body());
            }, response -> {
                try (HttpEntity entity = response.getEntity()) {
                    assertNotNull(entity);

                    assertEquals(content.length, entity.getContentLength());
                    assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                    assertEquals("gzip", entity.getContentEncoding());
                    assertFalse(entity.isChunked());
                    assertEqualContent(content, entity);
                }
            });
        }

        @Test
        void testTransferEncoding() throws IOException {
            testResponse((request, response) -> {
                Response.Body body = Response.Body.fromString("test", ContentType.TEXT_PLAIN)
                        .chunked()
                        .build();

                assertSame(response, response.setBody(body));
                assertEquals(Optional.of(body), response.body());
            }, response -> {
                try (HttpEntity entity = response.getEntity()) {
                    assertNotNull(entity);

                    assertThat(entity.getContentLength(), lessThanOrEqualTo(0L));
                    assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                    assertNull(entity.getContentEncoding());
                    assertTrue(entity.isChunked());
                    assertEqualContent("test", entity);
                }
            });
        }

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
            void testNonEmptyContent(@TestResource("lorum.txt") byte[] content) throws IOException {
                byte[] expected = content.clone();

                ContentType contentType = ContentType.TEXT_PLAIN;

                Response.Body body = Response.Body.fromBytes(content, contentType).build();

                // Clear content to show the body does not store a direct reference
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

            @Nested
            class EncodedTest {

                @Test
                void testGZIP(@TestResource("lorum.txt") byte[] content) throws IOException {
                    byte[] expected = gzip(content);

                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType).build()
                            .encodeWith(ContentEncoder.GZIP);

                    // Clear content to show the body does not store a direct reference
                    Arrays.fill(content, (byte) 0);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("gzip"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }

                @Test
                void testDeflate(@TestResource("lorum.txt") byte[] content) throws IOException {
                    byte[] expected = deflate(content);

                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType).build()
                            .encodeWith(ContentEncoder.DEFLATE);

                    // Clear content to show the body does not store a direct reference
                    Arrays.fill(content, (byte) 0);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("deflate"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }

                @Test
                void testEncodedTwice(@TestResource("lorum.txt") byte[] content) throws IOException {
                    byte[] expected = deflate(gzip(content));

                    ContentType contentType = ContentType.TEXT_PLAIN;

                    Response.Body body = Response.Body.fromBytes(content, contentType).build()
                            .encodeWith(ContentEncoder.GZIP)
                            .encodeWith(ContentEncoder.DEFLATE);

                    // Clear content to show the body does not store a direct reference
                    Arrays.fill(content, (byte) 0);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("gzip, deflate"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }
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
        class FromFileTest {

            @BeforeEach
            @AfterEach
            void clearMemoryFileSystem() {
                MemoryFileSystemProvider.clear();
            }

            @Test
            void testNullFile() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.fromFile(null, contentType));
            }

            @Test
            void testNullContentType() {
                Path file = Path.of(URI.create("memory:/foo"));

                assertThrows(NullPointerException.class, () -> Response.Body.fromFile(file, null));
            }

            @Test
            void testNonExistingFile() {
                Path file = Path.of(URI.create("memory:/foo"));
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NoSuchFileException.class, () -> Response.Body.fromFile(file, contentType));
            }

            @Test
            void testNonEmptyContent(@TestResource("lorum.txt") byte[] expected) throws IOException {
                Path file = Path.of(URI.create("memory:/foo"));
                ContentType contentType = ContentType.TEXT_PLAIN;

                MemoryFileSystemProvider.setContent(file, expected);

                Response.Body body = Response.Body.fromFile(file, contentType).build();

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

            @Nested
            class EncodedTest {

                @Test
                void testGZIP() throws IOException {
                    byte[] data = new byte[100];
                    new SecureRandom().nextBytes(data);

                    byte[] expected = gzip(data);

                    ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                    Response.Body body = Response.Body.providedBy(outputStream -> outputStream.write(data), contentType).build()
                            .encodeWith(ContentEncoder.GZIP);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("gzip"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }

                @Test
                void testDeflate() throws IOException {
                    byte[] data = new byte[100];
                    new SecureRandom().nextBytes(data);

                    byte[] expected = deflate(data);

                    ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                    Response.Body body = Response.Body.providedBy(outputStream -> outputStream.write(data), contentType).build()
                            .encodeWith(ContentEncoder.DEFLATE);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("deflate"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }

                @Test
                void testEncodedTwice() throws IOException {
                    byte[] data = new byte[100];
                    new SecureRandom().nextBytes(data);

                    byte[] expected = deflate(gzip(data));

                    ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                    Response.Body body = Response.Body.providedBy(outputStream -> outputStream.write(data), contentType).build()
                            .encodeWith(ContentEncoder.GZIP)
                            .encodeWith(ContentEncoder.DEFLATE);

                    assertEqualContent(expected, body);
                    assertEquals(Optional.of(contentType), body.contentType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("gzip, deflate"), body.contentEncoding());
                    assertEquals(Optional.empty(), body.transferEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    body.writeTo(outputStream);
                    assertArrayEquals(expected, outputStream.toByteArray());

                    assertEquals("contentType=" + contentType + ", contentLength=<unknown>", body.toString());
                }
            }
        }

        @Nested
        class ProvidedByInputStreamTest {

            @Test
            void testNullInputStreamProvider() {
                ContentType contentType = ContentType.TEXT_PLAIN;

                assertThrows(NullPointerException.class, () -> Response.Body.providedByInputStream(null, contentType));
            }

            @Test
            void testNullContentType() {
                ContentProvider.AsInputStream contentProvider = () -> new ByteArrayInputStream(new byte[0]);

                assertThrows(NullPointerException.class, () -> Response.Body.providedByInputStream(contentProvider, null));
            }

            @Test
            void testNonEmptyContent() throws IOException {
                byte[] data = new byte[100];
                new SecureRandom().nextBytes(data);

                ContentType contentType = ContentType.APPLICATION_OCTET_STREAM;

                Response.Body body = Response.Body.providedByInputStream(() -> new ByteArrayInputStream(data), contentType).build();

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

                Response.Body body = Response.Body.providedByInputStream(() -> new ByteArrayInputStream(data), contentType).build();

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

                Response.Body responseBody = Response.Body.fromRawRequestBody(requestBody).build();

                assertSame(requestBody.contentType(), responseBody.contentType());
                assertSame(requestBody.contentLength(), responseBody.contentLength());
                assertSame(requestBody.contentEncoding(), responseBody.contentEncoding());
                assertEquals(Optional.empty(), responseBody.transferEncoding());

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

                Response.Body responseBody = Response.Body.fromRawRequestBody(requestBody).build();

                assertSame(requestBody.contentType(), responseBody.contentType());
                assertSame(requestBody.contentLength(), responseBody.contentLength());
                assertSame(requestBody.contentEncoding(), responseBody.contentEncoding());
                assertEquals(Optional.empty(), responseBody.transferEncoding());

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                responseBody.writeTo(outputStream);
                assertEquals(content, outputStream.toString(UTF_8));

                assertEquals("contentType=<unknown>, contentLength=" + content.length(), responseBody.toString());
            }
        }

        @Nested
        class ForStatusCodeTest {

            @ParameterizedTest
            @EnumSource(StatusCode.class)
            void testSupportedStatusCode(StatusCode statusCode) throws IOException {
                Response.Body body = assertIsPresent(Response.Body.forStatusCode(statusCode.value()));

                String expected = new BasicHttpResponse(statusCode.value()).getReasonPhrase();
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

        private void assertEqualContent(String expected, HttpEntity entity) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream contentStream = entity.getContent()) {
                contentStream.transferTo(outputStream);
            }
            assertEquals(expected, outputStream.toString(UTF_8));
        }

        private void assertEqualContent(byte[] expected, HttpEntity entity) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream contentStream = entity.getContent()) {
                contentStream.transferTo(outputStream);
            }
            assertArrayEquals(expected, outputStream.toByteArray());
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

        private byte[] gzip(byte[] content) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (GZIPOutputStream gzipOutputStream = new GZIPOutputStream(outputStream)) {
                gzipOutputStream.write(content);
            }
            return outputStream.toByteArray();
        }

        private byte[] deflate(byte[] content) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (DeflaterOutputStream gzipOutputStream = new DeflaterOutputStream(outputStream)) {
                gzipOutputStream.write(content);
            }
            return outputStream.toByteArray();
        }
    }

    @Nested
    class ContentEncoderTest {

        @Test
        void testBlankEncoding() {
            class TestEncoder extends ContentEncoder {

                TestEncoder() {
                    super(" ");
                }

                @Override
                public OutputStream encode(OutputStream outputStream) throws IOException {
                    return outputStream;
                }

                @Override
                public OptionalLong encodedContentLength(long contentLength) {
                    return OptionalLong.empty();
                }
            }

            assertThrows(IllegalArgumentException.class, TestEncoder::new);
        }

        @Test
        void testEncoding() {
            assertEquals("gzip", ContentEncoder.GZIP.encoding());
            assertEquals("deflate", ContentEncoder.DEFLATE.encoding());
        }
    }

    @Test
    void testToString() throws IOException {
        testResponse((request, response) -> {
            assertEquals("200", response.toString());

            response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

            assertEquals("200: contentType=" + ContentType.TEXT_PLAIN + ", contentLength=4", response.toString());
        }, response -> {
            // No content
        });
    }

    private void testResponse(RequestHandler requestHandler, IOConsumer<ClassicHttpResponse> httpResponseAsserter) throws IOException {
        FailureCaptor captor = FailureCaptor.create();

        addEndpoint("(?<path>.*)", captor.captureFailure(requestHandler));

        ClassicHttpRequest httpRequest = new HttpGet(baseUri());
        sendRequest(httpRequest, httpResponse -> {
            captor.throwFailure();

            httpResponseAsserter.accept(httpResponse);
        });
    }

    private void testResponse(HttpClient httpClient, RequestHandler requestHandler, IOConsumer<ClassicHttpResponse> httpResponseAsserter)
            throws IOException {

        FailureCaptor captor = FailureCaptor.create();

        addEndpoint("(?<path>.*)", captor.captureFailure(requestHandler));

        ClassicHttpRequest httpRequest = new HttpGet(baseUri());
        sendRequest(httpClient, httpRequest, httpResponse -> {
            captor.throwFailure();

            httpResponseAsserter.accept(httpResponse);
        });
    }
}
