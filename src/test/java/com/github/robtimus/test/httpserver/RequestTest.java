/*
 * RequestTest.java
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
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.hc.client5.http.auth.BasicUserPrincipal;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.cookie.BasicCookieStore;
import org.apache.hc.client5.http.cookie.CookieStore;
import org.apache.hc.client5.http.entity.GzipCompressingEntity;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.cookie.BasicClientCookie;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.io.entity.BufferedHttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.io.function.IOConsumer;
import com.github.robtimus.junit.support.OptionalAssertions;
import com.github.robtimus.junit.support.extension.testresource.Encoding;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris;

@SuppressWarnings("nls")
class RequestTest extends HttpTestServerTestBase {

    @ParameterizedTest
    @ValueSource(strings = { "GET", "POST", "DELETE", "PUT" })
    void testMethod(String method) throws IOException {
        ClassicHttpRequest httpRequest = new HttpUriRequestBase(method, baseUri());

        testRequest(httpRequest, request -> assertEquals(method, request.method()));
    }

    @Nested
    class UriTest {

        @Test
        void testSimpleUri() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());

            testRequest(httpRequest, request -> assertEquals(baseUri().resolve("/"), request.uri()));
        }

        @Test
        void testFullUri() throws IOException {
            URI uri = URI.create(baseUri() + "/path?param=value");
            ClassicHttpRequest httpRequest = new HttpGet(uri);

            testRequest(httpRequest, request -> assertEquals(uri, request.uri()));
        }
    }

    @Test
    void testScheme() throws IOException {
        ClassicHttpRequest httpRequest = new HttpGet(baseUri());

        testRequest(httpRequest, request -> assertEquals(Optional.of(baseUri().getScheme()), request.scheme()));
    }

    @Test
    void testHostName() throws IOException {
        ClassicHttpRequest httpRequest = new HttpGet(baseUri());

        testRequest(httpRequest, request -> assertEquals(Optional.of(baseUri().getHost()), request.hostName()));
    }

    @Test
    void testPort() throws IOException {
        ClassicHttpRequest httpRequest = new HttpGet(baseUri());

        testRequest(httpRequest, request -> assertEquals(OptionalInt.of(baseUri().getPort()), request.port()));
    }

    @Nested
    class PathTest {

        @Test
        void testNoPath() throws IOException {
            URI uri = baseUri();
            ClassicHttpRequest httpRequest = new HttpGet(URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort()));

            testRequest(httpRequest, request -> {
                Request.Path requestPath = request.path();
                assertEquals(1, requestPath.matchedGroupCount());
                assertEquals("/", requestPath.toString());
                assertEquals("/", requestPath.matchedGroup(0));
                assertEquals("/", requestPath.matchedGroup(1));
                assertEquals("/", requestPath.matchedGroup("path"));
            });
        }

        @ParameterizedTest
        @ValueSource(strings = { "/", "/path" })
        void testPath(String path) throws IOException {
            URI uri = baseUri();
            ClassicHttpRequest httpRequest = new HttpGet(URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort() + path));

            testRequest(httpRequest, request -> {
                Request.Path requestPath = request.path();
                assertEquals(1, requestPath.matchedGroupCount());
                assertEquals(path, requestPath.toString());
                assertEquals(path, requestPath.matchedGroup(0));
                assertEquals(path, requestPath.matchedGroup(1));
                assertEquals(path, requestPath.matchedGroup("path"));
            });
        }

        @ParameterizedTest
        @ValueSource(strings = { "/", "/path" })
        void testPathWithQueryParams(String path) throws IOException {
            URI uri = baseUri();
            ClassicHttpRequest httpRequest = new HttpGet(
                    URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort() + path + "?param1=value1&param2=value2"));

            testRequest(httpRequest, request -> {
                Request.Path requestPath = request.path();
                assertEquals(1, requestPath.matchedGroupCount());
                assertEquals(path, requestPath.toString());
                assertEquals(path, requestPath.matchedGroup(0));
                assertEquals(path, requestPath.matchedGroup(1));
                assertEquals(path, requestPath.matchedGroup("path"));
            });
        }

        @Test
        void testURLEncodedPath() throws IOException {
            // Jetty does not allow encoded / or % in paths, let's work with that
            String unencodedValue = "value with spaces, 😀 and &?";
            String encodedValue = "value+with+spaces,%20%F0%9F%98%80%20and+%26%3F";
            assertEquals(unencodedValue, URLDecoder.decode(encodedValue, UTF_8));
            URI uri = baseUri();
            ClassicHttpRequest httpRequest = new HttpGet(
                    URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort() + "/path/" + encodedValue));

            FailureCaptor captor = FailureCaptor.create();

            addEndpoint("/path/(?<value>[^/]*)(?:/trailing/(?<trailing>[^/]+))?", captor.captureFailure((request, response) -> {
                Request.Path requestPath = request.path();

                assertEquals("/path/" + encodedValue, requestPath.toString());

                assertEquals(unencodedValue, requestPath.matchedGroup(1));
                assertEquals(unencodedValue, requestPath.matchedGroup("value"));
                assertEquals(unencodedValue, requestPath.matchedGroup("value", Request.Path.MatchFormat.URL_DECODED));
                assertEquals(encodedValue, requestPath.matchedGroup("value", Request.Path.MatchFormat.RAW));

                assertNull(requestPath.matchedGroup(2));
                assertNull(requestPath.matchedGroup("trailing"));

                response.setStatusCode(204);
            }));

            sendRequest(httpRequest, httpResponse -> {
                captor.throwFailure();
                assertEquals(204, httpResponse.getCode());
            });
        }

        @Nested
        class ComplexPathTest {

            private static Pattern pattern;
            private static Request.Path requestPath;

            @BeforeAll
            static void init() {
                pattern = Pattern.compile("([A-Za-z]+)-(?<name>[A-Za-z]+)-(\\d+)-(?<number>\\d+)");
                Matcher matcher = pattern.matcher("ABCD-efgh-123-456");
                assertTrue(matcher.matches());
                requestPath = new Request.Path(matcher);
            }

            @Test
            void testMatchedPattern() {
                assertSame(pattern, requestPath.matchedPattern());
            }

            @Nested
            class MatchedStartTest {

                @ParameterizedTest
                @CsvSource({
                        "0, 0",
                        "1, 0",
                        "2, 5",
                        "3, 10",
                        "4, 14"
                })
                void testValidGroup(int group, int expected) {
                    assertEquals(expected, requestPath.matchedStart(group));
                }

                @ParameterizedTest
                @ValueSource(ints = { -1, 5 })
                void testInvalidGroup(int group) {
                    assertThrows(IndexOutOfBoundsException.class, () -> requestPath.matchedStart(group));
                }

                @ParameterizedTest
                @CsvSource({
                        "name, 5",
                        "number, 14"
                })
                void testValidName(String name, int expected) {
                    assertEquals(expected, requestPath.matchedStart(name));
                }

                @ParameterizedTest
                @ValueSource(strings = { "first", "last" })
                void testInvalidName(String name) {
                    assertThrows(IllegalArgumentException.class, () -> requestPath.matchedStart(name));
                }
            }

            @Nested
            class MatchedEndTest {

                @ParameterizedTest
                @CsvSource({
                        "0, 17",
                        "1, 4",
                        "2, 9",
                        "3, 13",
                        "4, 17"
                })
                void testValidGroup(int group, int expected) {
                    assertEquals(expected, requestPath.matchedEnd(group));
                }

                @ParameterizedTest
                @ValueSource(ints = { -1, 5 })
                void testInvalidGroup(int group) {
                    assertThrows(IndexOutOfBoundsException.class, () -> requestPath.matchedEnd(group));
                }

                @ParameterizedTest
                @CsvSource({
                        "name, 9",
                        "number, 17"
                })
                void testValidName(String name, int expected) {
                    assertEquals(expected, requestPath.matchedEnd(name));
                }

                @ParameterizedTest
                @ValueSource(strings = { "first", "last" })
                void testInvalidName(String name) {
                    assertThrows(IllegalArgumentException.class, () -> requestPath.matchedEnd(name));
                }
            }

            @Nested
            class MatchedGroupTest {

                @ParameterizedTest
                @CsvSource({
                        "0, ABCD-efgh-123-456",
                        "1, ABCD",
                        "2, efgh",
                        "3, 123",
                        "4, 456"
                })
                void testValidGroup(int group, String expected) {
                    assertEquals(expected, requestPath.matchedGroup(group));
                }

                @ParameterizedTest
                @ValueSource(ints = { -1, 5 })
                void testInvalidGroup(int group) {
                    assertThrows(IndexOutOfBoundsException.class, () -> requestPath.matchedGroup(group));
                }

                @ParameterizedTest
                @CsvSource({
                        "name, efgh",
                        "number, 456"
                })
                void testValidName(String name, String expected) {
                    assertEquals(expected, requestPath.matchedGroup(name));
                }

                @ParameterizedTest
                @ValueSource(strings = { "first", "last" })
                void testInvalidName(String name) {
                    assertThrows(IllegalArgumentException.class, () -> requestPath.matchedGroup(name));
                }
            }

            @Test
            void testGroupCount() {
                assertEquals(4, requestPath.matchedGroupCount());
            }

            @Test
            void testAsMatchResult() {
                MatchResult matchResult = requestPath.asMatchResult();

                assertEquals(requestPath.matchedGroupCount(), matchResult.groupCount());
                for (int i = 0; i < requestPath.matchedGroupCount(); i++) {
                    assertEquals(requestPath.matchedStart(i), matchResult.start(i));
                    assertEquals(requestPath.matchedEnd(i), matchResult.end(i));
                    assertEquals(requestPath.matchedGroup(i), matchResult.group(i));
                }
            }

            @Test
            void testToString() {
                assertEquals(requestPath.toString(), requestPath.matchedGroup(0));
            }
        }
    }

    @Nested
    class QueryParametersTest {

        @ParameterizedTest
        @ValueSource(strings = "?")
        @EmptySource
        void testNoParameters(String queryString) throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri() + queryString);

            testRequest(httpRequest, request -> {
                Parameters queryParameters = request.queryParameters();

                assertParameters(queryParameters, List.of());

                assertParameterNames(queryParameters, List.of());

                assertNoParameters(queryParameters, "param1");
                assertNoParameters(queryParameters, "test");
            });
        }

        @Test
        void testWithParameters() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri()
                    + "?param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1");

            testRequest(httpRequest, request -> {
                Parameters queryParameters = request.queryParameters();

                assertParameters(queryParameters, List.of(
                        new Parameter("param1", "value1"),
                        new Parameter("param2", "value2"),
                        new Parameter("param3", ""),
                        new Parameter("param4", null),
                        new Parameter("param2", "value2a"),
                        new Parameter("PARAM1", "VALUE1")));

                assertParameterNames(queryParameters, List.of("param1", "param2", "param3", "param4", "PARAM1"));

                assertParameters(queryParameters, "param1", List.of("value1"));
                assertParameters(queryParameters, "param2", List.of("value2", "value2a"));
                assertParameters(queryParameters, "param3", List.of(""));
                assertParameters(queryParameters, "param4", Arrays.asList((String) null));
                assertParameters(queryParameters, "PARAM1", List.of("VALUE1"));
                assertNoParameters(queryParameters, "test");
            });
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

    @Nested
    class HeadersTest {

        @Test
        void testNoHeaders() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());

            testRequest(httpRequest, request -> {
                Headers headers = request.headers();

                assertHeaders(headers, List.of());

                assertHeaderNames(headers, List.of());

                assertNoHeaders(headers, "header1");
                assertNoHeaders(headers, "test");
            });
        }

        @Test
        void testWithHeaders() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());
            httpRequest.addHeader("header1", "value1");
            httpRequest.addHeader("header2", "value2");
            httpRequest.addHeader("header3", "");
            httpRequest.addHeader("header4", null);
            httpRequest.addHeader("header2", "value2a");
            httpRequest.addHeader("HEADER1", "VALUE1");

            testRequest(httpRequest, request -> {
                Headers headers = request.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header4", ""),
                        new Header("header2", "value2a"),
                        new Header("HEADER1", "VALUE1")));

                assertHeaderNames(headers, List.of("header1", "header2", "header3", "header4"));

                assertHeaders(headers, "header1", List.of("value1", "VALUE1"));
                assertHeaders(headers, "header2", List.of("value2", "value2a"));
                assertHeaders(headers, "header3", List.of(""));
                assertHeaders(headers, "header4", List.of(""));
                assertHeaders(headers, "HEADER1", List.of("value1", "VALUE1"));
                assertNoHeaders(headers, "test");
            });
        }
    }

    @Nested
    class CookiesTest {

        @Test
        void testNoCookies() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());

            testRequest(httpRequest, request -> assertEquals(0, request.cookies().cookieCount()));
        }

        @Test
        void testWithCookies() throws IOException {
            CookieStore cookieStore = new BasicCookieStore();
            addCookie(cookieStore, "cookie1", "value1");
            addCookie(cookieStore, "cookie2", "value2");
            addCookie(cookieStore, "cookie3", "");
            addCookie(cookieStore, "COOKIE1", "VALUE1");

            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setDefaultCookieStore(cookieStore)
                    .build()) {

                ClassicHttpRequest httpRequest = new HttpGet(baseUri());

                testRequest(httpClient, httpRequest, request -> {
                    Cookies cookies = request.cookies();

                    assertEquals(4, cookies.cookieCount());
                    assertCookie(cookies, "cookie1", "value1");
                    assertCookie(cookies, "cookie2", "value2");
                    assertCookie(cookies, "cookie3", "");
                    assertCookie(cookies, "COOKIE1", "VALUE1");
                });
            }
        }

        private void addCookie(CookieStore cookieStore, String name, String value) {
            BasicClientCookie cookie = new BasicClientCookie(name, value);
            cookie.setDomain(baseUri().getHost());
            cookieStore.addCookie(cookie);
        }

        private void assertCookie(Cookies cookies, String name, String value) {
            Cookie cookie = assertIsPresent(cookies.cookie(name));
            assertEquals(value, cookie.value());
            // Domain is not sent for request cookies
            assertEquals(Optional.empty(), cookie.domain());
        }
    }

    @Nested
    class BodyTest {

        @Test
        void testNoBody() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());

            testRequest(httpRequest, request -> assertEquals(Optional.empty(), request.body()));
        }

        @Test
        void testDefault() throws IOException {
            ClassicHttpRequest httpRequest = new HttpPost(baseUri());
            try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                httpRequest.setEntity(entity);

                testRequest(httpRequest, request -> {
                    Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                    assertEqualContent("test", body.content());
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertChunked(entity.isChunked(), body);
                });
            }
        }

        @Test
        void testNoContentType() throws IOException {
            ClassicHttpRequest httpRequest = new HttpPost(baseUri());
            try (HttpEntity entity = new StringEntity("test", (org.apache.hc.core5.http.ContentType) null)) {
                httpRequest.setEntity(entity);

                testRequest(httpRequest, request -> {
                    Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                    assertEqualContent("test", body.content());
                    assertEquals(Optional.empty(), body.contentType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertChunked(entity.isChunked(), body);
                });
            }
        }

        @Test
        void testWithContentEncoding() throws IOException {
            ClassicHttpRequest httpRequest = new HttpPost(baseUri());
            try (HttpEntity stringEntity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN);
                    HttpEntity gzipEntity = new GzipCompressingEntity(stringEntity)) {

                httpRequest.setEntity(gzipEntity);

                testRequest(httpRequest, request -> {
                    Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                    ByteArrayOutputStream expectedBodyOutputStream = new ByteArrayOutputStream();
                    gzipEntity.writeTo(expectedBodyOutputStream);
                    byte[] expectedBody = expectedBodyOutputStream.toByteArray();

                    assertEqualContent(expectedBody, body.content());
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.of("gzip"), body.contentEncoding());
                    assertChunked(true, body);
                });
            }
        }

        @Test
        void testChunked() throws IOException {
            ClassicHttpRequest httpRequest = new HttpPost(baseUri());
            try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN, true)) {
                httpRequest.setEntity(entity);

                testRequest(httpRequest, request -> {
                    Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                    assertEqualContent("test", body.content());
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.empty(), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertChunked(true, body);
                });
            }
        }

        @Test
        void testUrlFormEncoded() throws IOException {
            ClassicHttpRequest httpRequest = new HttpPost(baseUri());
            List<NameValuePair> nameValuePairs = List.of(
                    new BasicNameValuePair("param1", "value1"),
                    new BasicNameValuePair("param2", "value2"),
                    new BasicNameValuePair("param3", ""),
                    new BasicNameValuePair("param4", null),
                    new BasicNameValuePair("param2", "value2a"),
                    new BasicNameValuePair("PARAM1", "VALUE1"));
            try (HttpEntity entity = new UrlEncodedFormEntity(nameValuePairs)) {
                httpRequest.setEntity(entity);

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                entity.writeTo(outputStream);
                byte[] rawRequestBytes = outputStream.toByteArray();

                testRequest(httpRequest, request -> {
                    Request.UrlEncodedFormBody body = assertInstanceOf(Request.UrlEncodedFormBody.class, assertIsPresent(request.body()));

                    assertEquals("application/x-www-form-urlencoded", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(rawRequestBytes.length), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertChunked(entity.isChunked(), body);

                    Parameters parameters = body.parameters();
                    assertEquals(6, parameters.parameterCount());
                    assertEquals(List.of("param1", "param2", "param3", "param4", "PARAM1"), parameters.names().toList());

                    RawContent content = body.asRawContent();

                    assertEqualContent(rawRequestBytes, content);
                });
            }
        }

        @Test
        void testMultipartFormData() throws IOException {
            byte[] file1 = new byte[1024];
            byte[] file2 = new byte[1024];
            byte[] file1a = new byte[1024];
            Random random = new SecureRandom();
            random.nextBytes(file1);
            random.nextBytes(file2);
            random.nextBytes(file1a);

            ClassicHttpRequest httpRequest = new HttpPost(HttpBinUris.post(baseUri()));
            try (HttpEntity entity = MultipartEntityBuilder.create()
                    .addTextBody("param1", "value1")
                    .addTextBody("param2", "value2")
                    .addTextBody("param3", "")
                    .addTextBody("param2", "value2a")
                    .addTextBody("PARAM1", "VALUE1")
                    .addBinaryBody("file1", file1, org.apache.hc.core5.http.ContentType.APPLICATION_PDF, "file1.pdf")
                    .addBinaryBody("file2", file2)
                    .addBinaryBody("file1", file1a)
                    .build();
                    HttpEntity bufferedEntity = new BufferedHttpEntity(entity)) {

                httpRequest.setEntity(bufferedEntity);

                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                bufferedEntity.writeTo(outputStream);
                byte[] rawRequestBytes = outputStream.toByteArray();

                testRequest(httpRequest, request -> {
                    Request.MultipartFormDataBody body = assertInstanceOf(Request.MultipartFormDataBody.class, assertIsPresent(request.body()));

                    assertEquals("multipart/form-data", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(rawRequestBytes.length), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertChunked(bufferedEntity.isChunked(), body);

                    Request.MultipartFormDataBody.Parts parts = body.parts();

                    assertEquals(8, parts.partCount());
                    assertEquals(List.of("param1", "param2", "param3", "PARAM1", "file1", "file2"), parts.names().toList());

                    Request.MultipartFormDataBody.Part part1 = assertIsPresent(parts.firstPart("param1"));
                    assertPart(part1, "param1", "value1", ContentType.TEXT_PLAIN,
                            new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                            new Header("Content-Disposition", "form-data; name=\"param1\""));

                    List<Request.MultipartFormDataBody.Part> partList = parts.parts("param1").toList();
                    assertEquals(List.of(part1), partList);

                    partList = parts.parts("param2").toList();
                    assertEquals(2, partList.size());

                    assertPart(partList.get(0), "param2", "value2", ContentType.TEXT_PLAIN,
                            new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                            new Header("Content-Disposition", "form-data; name=\"param2\""));
                    assertPart(partList.get(1), "param2", "value2a", ContentType.TEXT_PLAIN,
                            new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                            new Header("Content-Disposition", "form-data; name=\"param2\""));

                    partList = parts.parts("param3").toList();
                    assertEquals(1, partList.size());

                    assertPart(partList.get(0), "param3", "", ContentType.TEXT_PLAIN,
                            new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                            new Header("Content-Disposition", "form-data; name=\"param3\""));

                    partList = parts.parts("PARAM1").toList();
                    assertEquals(1, partList.size());

                    assertPart(partList.get(0), "PARAM1", "VALUE1", ContentType.TEXT_PLAIN,
                            new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                            new Header("Content-Disposition", "form-data; name=\"PARAM1\""));

                    partList = parts.parts("file1").toList();
                    assertEquals(2, partList.size());

                    assertPart(partList.get(0), "file1", file1, "file1.pdf", ContentType.APPLICATION_PDF,
                            new Header("Content-Type", ContentType.APPLICATION_PDF.toString()),
                            new Header("Content-Disposition", "form-data; name=\"file1\"; filename=\"file1.pdf\""));
                    assertPart(partList.get(1), "file1", file1a, null, ContentType.APPLICATION_OCTET_STREAM,
                            new Header("Content-Type", ContentType.APPLICATION_OCTET_STREAM.toString()),
                            new Header("Content-Disposition", "form-data; name=\"file1\""));

                    partList = parts.parts("file2").toList();
                    assertEquals(1, partList.size());

                    assertPart(partList.get(0), "file2", file2, null, ContentType.APPLICATION_OCTET_STREAM,
                            new Header("Content-Type", ContentType.APPLICATION_OCTET_STREAM.toString()),
                            new Header("Content-Disposition", "form-data; name=\"file2\""));
                });
            }
        }

        @Nested
        class StoredOnDiskTest {

            @TempDir
            private Path tempDir;

            private HttpTestServer server;

            @BeforeEach
            void startServer() {
                server = assertDoesNotThrow(() -> HttpTestServer.custom()
                        .withRequestBodyStorage(tempDir, 100)
                        .start());
            }

            @AfterEach
            void closeServer() throws Exception {
                server.close();
            }

            @Test
            void testNoBody() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                testRequest(httpRequest, request -> {
                    assertEquals(Optional.empty(), request.body());

                    // No files are stored, as empty bodies are ignored
                    assertEquals(List.of(), listStorageFileSizes());
                });
            }

            @Test
            void testDefault() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                    httpRequest.setEntity(entity);

                    testRequest(httpRequest, request -> {
                        Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                        assertEqualContent("test", body.content());
                        assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.of(4), body.contentLength());
                        assertEquals(Optional.empty(), body.contentEncoding());
                        assertChunked(entity.isChunked(), body);

                        // No files are stored, as the content length does not exceed the threshold
                        assertEquals(List.of(), listStorageFileSizes());
                    });
                }
            }

            @Test
            void testNoContentType() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", (org.apache.hc.core5.http.ContentType) null)) {
                    httpRequest.setEntity(entity);

                    testRequest(httpRequest, request -> {
                        Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                        assertEqualContent("test", body.content());
                        assertEquals(Optional.empty(), body.contentType());
                        assertEquals(OptionalLong.of(4), body.contentLength());
                        assertEquals(Optional.empty(), body.contentEncoding());
                        assertChunked(entity.isChunked(), body);

                        // No files are stored, as the content length does not exceed the threshold
                        assertEquals(List.of(), listStorageFileSizes());
                    });
                }
            }

            @Test
            void testWithContentEncoding() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity stringEntity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN);
                        HttpEntity gzipEntity = new GzipCompressingEntity(stringEntity)) {

                    httpRequest.setEntity(gzipEntity);

                    testRequest(httpRequest, request -> {
                        Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                        ByteArrayOutputStream expectedBodyOutputStream = new ByteArrayOutputStream();
                        gzipEntity.writeTo(expectedBodyOutputStream);
                        byte[] expectedBody = expectedBodyOutputStream.toByteArray();

                        assertEqualContent(expectedBody, body.content());
                        assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.empty(), body.contentLength());
                        assertEquals(Optional.of("gzip"), body.contentEncoding());
                        assertChunked(true, body);

                        // A single file is stored, as the content length is not specified
                        assertEquals(List.of((long) expectedBody.length), listStorageFileSizes());
                    });
                }
            }

            @Test
            void testChunked() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN, true)) {
                    httpRequest.setEntity(entity);

                    testRequest(httpRequest, request -> {
                        Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                        assertEqualContent("test", body.content());
                        assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.empty(), body.contentLength());
                        assertEquals(Optional.empty(), body.contentEncoding());
                        assertChunked(true, body);

                        // A single file is stored, as the content length is not specified
                        assertEquals(List.of(4L), listStorageFileSizes());
                    });
                }
            }

            @Test
            void testUrlFormEncoded() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                List<NameValuePair> nameValuePairs = List.of(
                        new BasicNameValuePair("param1", "value1"),
                        new BasicNameValuePair("param2", "value2"),
                        new BasicNameValuePair("param3", ""),
                        new BasicNameValuePair("param4", null),
                        new BasicNameValuePair("param2", "value2a"),
                        new BasicNameValuePair("PARAM1", "VALUE1"));
                try (HttpEntity entity = new UrlEncodedFormEntity(nameValuePairs)) {
                    httpRequest.setEntity(entity);

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    entity.writeTo(outputStream);
                    byte[] rawRequestBytes = outputStream.toByteArray();

                    testRequest(httpRequest, request -> {
                        Request.UrlEncodedFormBody body = assertInstanceOf(Request.UrlEncodedFormBody.class, assertIsPresent(request.body()));

                        assertEquals("application/x-www-form-urlencoded", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.of(rawRequestBytes.length), body.contentLength());
                        assertEquals(Optional.empty(), body.contentEncoding());
                        assertChunked(entity.isChunked(), body);

                        Parameters parameters = body.parameters();
                        assertEquals(6, parameters.parameterCount());
                        assertEquals(List.of("param1", "param2", "param3", "param4", "PARAM1"), parameters.names().toList());

                        RawContent content = body.asRawContent();

                        assertEqualContent(rawRequestBytes, content);

                        // No files are stored, as the content length does not exceed the threshold
                        assertEquals(List.of(), listStorageFileSizes());
                    });
                }
            }

            @Test
            @SuppressWarnings("squid:S5961")
            void testMultipartFormData() throws IOException {
                byte[] file1 = new byte[1024];
                byte[] file2 = new byte[1024];
                byte[] file1a = new byte[1024];
                Random random = new SecureRandom();
                random.nextBytes(file1);
                random.nextBytes(file2);
                random.nextBytes(file1a);

                ClassicHttpRequest httpRequest = new HttpPost(HttpBinUris.post(server.baseUri()));
                try (HttpEntity entity = MultipartEntityBuilder.create()
                        .addTextBody("param1", "value1")
                        .addTextBody("param2", "value2")
                        .addTextBody("param3", "")
                        .addTextBody("param2", "value2a")
                        .addTextBody("PARAM1", "VALUE1")
                        .addBinaryBody("file1", file1, org.apache.hc.core5.http.ContentType.APPLICATION_PDF, "file1.pdf")
                        .addBinaryBody("file2", file2)
                        .addBinaryBody("file1", file1a)
                        .build();
                        HttpEntity bufferedEntity = new BufferedHttpEntity(entity)) {

                    httpRequest.setEntity(bufferedEntity);

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    bufferedEntity.writeTo(outputStream);
                    byte[] rawRequestBytes = outputStream.toByteArray();

                    testRequest(httpRequest, request -> {
                        Request.MultipartFormDataBody body = assertInstanceOf(Request.MultipartFormDataBody.class, assertIsPresent(request.body()));

                        assertEquals("multipart/form-data", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.of(rawRequestBytes.length), body.contentLength());
                        assertEquals(Optional.empty(), body.contentEncoding());
                        assertChunked(bufferedEntity.isChunked(), body);

                        Request.MultipartFormDataBody.Parts parts = body.parts();

                        assertEquals(8, parts.partCount());
                        assertEquals(List.of("param1", "param2", "param3", "PARAM1", "file1", "file2"), parts.names().toList());

                        Request.MultipartFormDataBody.Part part1 = assertIsPresent(parts.firstPart("param1"));
                        assertPart(part1, "param1", "value1", ContentType.TEXT_PLAIN,
                                new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                                new Header("Content-Disposition", "form-data; name=\"param1\""));

                        List<Request.MultipartFormDataBody.Part> partList = parts.parts("param1").toList();
                        assertEquals(List.of(part1), partList);

                        partList = parts.parts("param2").toList();
                        assertEquals(2, partList.size());

                        assertPart(partList.get(0), "param2", "value2", ContentType.TEXT_PLAIN,
                                new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                                new Header("Content-Disposition", "form-data; name=\"param2\""));
                        assertPart(partList.get(1), "param2", "value2a", ContentType.TEXT_PLAIN,
                                new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                                new Header("Content-Disposition", "form-data; name=\"param2\""));

                        partList = parts.parts("param3").toList();
                        assertEquals(1, partList.size());

                        assertPart(partList.get(0), "param3", "", ContentType.TEXT_PLAIN,
                                new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                                new Header("Content-Disposition", "form-data; name=\"param3\""));

                        partList = parts.parts("PARAM1").toList();
                        assertEquals(1, partList.size());

                        assertPart(partList.get(0), "PARAM1", "VALUE1", ContentType.TEXT_PLAIN,
                                new Header("Content-Type", ContentType.TEXT_PLAIN.toString()),
                                new Header("Content-Disposition", "form-data; name=\"PARAM1\""));

                        partList = parts.parts("file1").toList();
                        assertEquals(2, partList.size());

                        assertPart(partList.get(0), "file1", file1, "file1.pdf", ContentType.APPLICATION_PDF,
                                new Header("Content-Type", ContentType.APPLICATION_PDF.toString()),
                                new Header("Content-Disposition", "form-data; name=\"file1\"; filename=\"file1.pdf\""));
                        assertPart(partList.get(1), "file1", file1a, null, ContentType.APPLICATION_OCTET_STREAM,
                                new Header("Content-Type", ContentType.APPLICATION_OCTET_STREAM.toString()),
                                new Header("Content-Disposition", "form-data; name=\"file1\""));

                        partList = parts.parts("file2").toList();
                        assertEquals(1, partList.size());

                        assertPart(partList.get(0), "file2", file2, null, ContentType.APPLICATION_OCTET_STREAM,
                                new Header("Content-Type", ContentType.APPLICATION_OCTET_STREAM.toString()),
                                new Header("Content-Disposition", "form-data; name=\"file2\""));

                        /*
                         * A single file for each part, as they have no separate content lengths.
                         * File sizes:
                         * - 6 for param1, param2, PARAM1
                         * - 7 for param2
                         * - 1024 for the files
                         *
                         * The empty file for param3 is omitted.
                         */
                        assertEquals(List.of(6L, 6L, 6L, 7L, 1024L, 1024L, 1024L), listStorageFileSizes());
                    });
                }
            }

            private void testRequest(ClassicHttpRequest httpRequest, IOConsumer<Request> requestAsserter) throws IOException {
                FailureCaptor captor = FailureCaptor.create();

                server.addEndpoint("(?<path>.*)", captor.captureFailure((request, response) -> {
                    requestAsserter.accept(request);
                    response.setStatusCode(204);
                }));

                sendRequest(httpRequest, httpResponse -> {
                    captor.throwFailure();
                    assertEquals(204, httpResponse.getCode());
                });
            }

            private List<Long> listStorageFileSizes() throws IOException {
                try (Stream<Path> stream = Files.walk(tempDir)) {
                    return stream.filter(f -> !tempDir.equals(f))
                            .map(f -> {
                                try {
                                    return Files.size(f);
                                } catch (IOException e) {
                                    throw new UncheckedIOException(e);
                                }
                            })
                            .sorted()
                            .toList();
                }
            }
        }

        private void assertEqualContent(String expected, RawContent content) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream contentStream = content.stream()) {
                contentStream.transferTo(outputStream);
            }
            assertEquals(expected, outputStream.toString(UTF_8));
        }

        private void assertEqualContent(byte[] expected, RawContent content) throws IOException {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream contentStream = content.stream()) {
                contentStream.transferTo(outputStream);
            }
            assertArrayEquals(expected, outputStream.toByteArray());
        }

        private void assertChunked(boolean expected, Request.Body body) {
            String expectedTransferEncoding = expected ? "chunked" : null;
            assertEquals(Optional.ofNullable(expectedTransferEncoding), body.transferEncoding());
        }

        private void assertPart(Request.MultipartFormDataBody.Part part, String expectedName, String expectedValue,
                                ContentType expectedContentType, Header... expectedHeaders) throws IOException {

            assertEquals(expectedName, part.name());
            assertEquals(expectedValue, part.content().asString());
            assertEquals(Optional.empty(), part.fileName());
            assertEquals(Optional.ofNullable(expectedContentType).map(ContentType::toString), part.contentType().map(ContentType::toString));

            assertEquals(Set.of(expectedHeaders), part.headers().stream().collect(Collectors.toSet()));
        }

        private void assertPart(Request.MultipartFormDataBody.Part part, String expectedName, byte[] expectedValue, String expectedFileName,
                                ContentType expectedContentType, Header... expectedHeaders) throws IOException {

            assertEquals(expectedName, part.name());
            assertArrayEquals(expectedValue, part.content().converted(inputStream -> {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                inputStream.transferTo(outputStream);
                return outputStream.toByteArray();
            }));
            assertEquals(expectedFileName, part.fileName().orElse(null));
            assertEquals(Optional.ofNullable(expectedContentType).map(ContentType::toString), part.contentType().map(ContentType::toString));

            assertEquals(Set.of(expectedHeaders), part.headers().stream().collect(Collectors.toSet()));
        }
    }

    @Nested
    class PrincipalTest {

        // Principals set through RequestHandler.requireAuthorization are tested in RequestHandlerTest.RequireAuthorizationTest

        @Test
        void testNoPrincipalByDefault() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(baseUri());

            testRequest(httpRequest, request -> {
                OptionalAssertions.assertIsEmpty(request.principal());
                OptionalAssertions.assertIsEmpty(request.principal(BasicUserPrincipal.class));
            });
        }
    }

    @Test
    void testRemoteAddress() throws IOException {
        ClassicHttpRequest httpRequest = new HttpGet(baseUri());

        testRequest(httpRequest, request -> {
            String remoteAddress = OptionalAssertions.assertIsPresent(request.remoteAddress());
            InetAddress inetAddress = InetAddress.getByName(remoteAddress);
            assertEquals(remoteAddress, inetAddress.getHostAddress());
        });
    }

    @Test
    void testToString() throws IOException {
        ClassicHttpRequest httpRequest = new HttpGet(baseUri() + "/some-path?param=value");

        testRequest(httpRequest, request -> assertEquals("GET " + baseUri() + "/some-path?param=value", request.toString()));
    }

    private void testRequest(ClassicHttpRequest httpRequest, IOConsumer<Request> requestAsserter) throws IOException {
        FailureCaptor captor = FailureCaptor.create();

        addEndpoint("(?<path>.*)", captor.captureFailure((request, response) -> {
            requestAsserter.accept(request);
            response.setStatusCode(204);
        }));

        sendRequest(httpRequest, httpResponse -> {
            captor.throwFailure();
            assertEquals(204, httpResponse.getCode());
        });
    }

    private void testRequest(HttpClient httpClient, ClassicHttpRequest httpRequest, IOConsumer<Request> requestAsserter) throws IOException {
        FailureCaptor captor = FailureCaptor.create();

        addEndpoint("(?<path>.*)", captor.captureFailure((request, response) -> {
            requestAsserter.accept(request);
            response.setStatusCode(204);
        }));

        sendRequest(httpClient, httpRequest, httpResponse -> {
            captor.throwFailure();
            assertEquals(204, httpResponse.getCode());
        });
    }

    @Nested
    class RawBodyTest {

        @Test
        void testToString() {
            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromBytes(new byte[0], charset);

            Request.RawBody body = new Request.RawBody(content,
                                                       Optional.of(contentType),
                                                       OptionalLong.of(0),
                                                       Optional.empty(),
                                                       Optional.empty());

            assertEquals("contentType=" + contentType + ", contentLength=0", body.toString());
        }
    }

    @Nested
    class UrlEncodedFormBodyTest {

        @Test
        void testParameters() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            Parameters parameters = body.parameters();

            List<Parameter> expected = List.of(
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    new Parameter("param3", ""),
                    new Parameter("param4", null),
                    new Parameter("param2", "value2a"),
                    new Parameter("PARAM1", "VALUE1"),
                    new Parameter("name with spaces", "value with spaces"));

            assertEquals(expected, parameters.stream().toList());
        }

        @Test
        void testRawContent() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            assertSame(content, body.asRawContent());
        }

        @Test
        void testToString() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            String expected = "contentType=" + contentType
                    + ", contentLength=" + parameterString.length()
                    + ", parameters=[" + String.join(", ",
                            "param1=value1",
                            "param2=value2",
                            "param3=",
                            "param4",
                            "param2=value2a",
                            "PARAM1=VALUE1",
                            "name with spaces=value with spaces")
                    + "]";

            assertEquals(expected, body.toString());
        }
    }

    @Nested
    class MultipartFormDataBodyTest {

        @Test
        void testNoParts() {
            ContentType contentType = ContentType.MULTIPART_FORM_DATA.withParameters(new Parameter("boundary", UUID.randomUUID().toString()));

            Request.MultipartFormDataBody body = new Request.MultipartFormDataBody(List.of(),
                                                                                   Optional.of(contentType),
                                                                                   OptionalLong.empty(),
                                                                                   Optional.empty(),
                                                                                   Optional.empty());

            Request.MultipartFormDataBody.Parts parts = body.parts();

            assertEquals(0, parts.partCount());
            assertEquals(List.of(), parts.names().toList());
            assertEquals(Optional.empty(), parts.firstPart("param"));
            assertEquals(List.of(), parts.parts("param").toList());
            assertEquals(List.of(), parts.stream().toList());

            List<Request.MultipartFormDataBody.Part> partList = new ArrayList<>();
            for (Request.MultipartFormDataBody.Part part : parts) {
                partList.add(part);
            }
            assertEquals(List.of(), partList);

            Consumer<Request.MultipartFormDataBody.Part> action = mock();
            parts.forEach(action);

            verifyNoInteractions(action);

            assertEquals("contentType=" + contentType + ", contentLength=<unknown>, parts=[]", body.toString());
        }

        @Test
        void testMultipleParts() {
            ContentType contentType = ContentType.MULTIPART_FORM_DATA.withParameters(new Parameter("boundary", UUID.randomUUID().toString()));

            byte[] file1Content = new byte[1024];
            byte[] file2Content = new byte[1024];
            byte[] file1aContent = new byte[1024];
            Random random = new SecureRandom();
            random.nextBytes(file1Content);
            random.nextBytes(file2Content);
            random.nextBytes(file1aContent);

            Headers headers = mock(Headers.class);

            Request.MultipartFormDataBody.Part part1 = new Request.MultipartFormDataBody.Part("param1",
                                                                                              RawContent.fromString("value1", UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part2 = new Request.MultipartFormDataBody.Part("param2",
                                                                                              RawContent.fromString("value2", UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part3 = new Request.MultipartFormDataBody.Part("param3",
                                                                                              RawContent.fromBytes(new byte[0], UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part2a = new Request.MultipartFormDataBody.Part("param2",
                                                                                               RawContent.fromString("value2a", UTF_8),
                                                                                               Optional.empty(),
                                                                                               Optional.empty(),
                                                                                               headers);

            Request.MultipartFormDataBody.Part part1u = new Request.MultipartFormDataBody.Part("PARAM1",
                                                                                               RawContent.fromString("VALUE1", UTF_8),
                                                                                               Optional.empty(),
                                                                                               Optional.empty(),
                                                                                               headers);

            Request.MultipartFormDataBody.Part file1 = new Request.MultipartFormDataBody.Part("file1",
                                                                                              RawContent.fromBytes(file1Content, UTF_8),
                                                                                              Optional.of("file1.pdf"),
                                                                                              Optional.of(ContentType.APPLICATION_PDF),
                                                                                              headers);

            Request.MultipartFormDataBody.Part file2 = new Request.MultipartFormDataBody.Part("file2",
                                                                                              RawContent.fromBytes(file2Content, UTF_8),
                                                                                              Optional.of("file2.pdf"),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part file1a = new Request.MultipartFormDataBody.Part("file1",
                                                                                               RawContent.fromBytes(file1aContent, UTF_8),
                                                                                               Optional.of("file1a.pdf"),
                                                                                               Optional.empty(),
                                                                                               headers);

            List<Request.MultipartFormDataBody.Part> expectedParts = List.of(part1, part2, part3, part2a, part1u, file1, file2, file1a);

            Request.MultipartFormDataBody body = new Request.MultipartFormDataBody(expectedParts,
                                                                                   Optional.of(contentType),
                                                                                   OptionalLong.empty(),
                                                                                   Optional.empty(),
                                                                                   Optional.empty());

            assertEquals(Optional.of(contentType), body.contentType());

            Request.MultipartFormDataBody.Parts parts = body.parts();

            assertEquals(expectedParts.size(), parts.partCount());
            assertEquals(List.of("param1", "param2", "param3", "PARAM1", "file1", "file2"), parts.names().toList());
            assertEquals(Optional.of(part1), parts.firstPart("param1"));
            assertEquals(List.of(part1), parts.parts("param1").toList());
            assertEquals(List.of(part2, part2a), parts.parts("param2").toList());
            assertEquals(List.of(part3), parts.parts("param3").toList());
            assertEquals(List.of(part1u), parts.parts("PARAM1").toList());
            assertEquals(List.of(file1, file1a), parts.parts("file1").toList());
            assertEquals(List.of(file2), parts.parts("file2").toList());
            assertEquals(expectedParts, parts.stream().toList());

            List<Request.MultipartFormDataBody.Part> partList = new ArrayList<>();
            for (Request.MultipartFormDataBody.Part part : parts) {
                partList.add(part);
            }
            assertEquals(expectedParts, partList);

            Consumer<Request.MultipartFormDataBody.Part> action = mock();
            parts.forEach(action);

            expectedParts.forEach(part -> verify(action).accept(part));
            verifyNoMoreInteractions(action);

            assertEquals("contentType=" + contentType + ", contentLength=<unknown>, parts=" + expectedParts, body.toString());
        }

        @Nested
        class PartTest {

            @TestResource("lorum.txt")
            @Encoding("UTF-8")
            private String content;

            @Test
            void testMinimal() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.empty(),
                                                                                                 Optional.empty(),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, null, null);
                assertEquals("partName[]", part.toString());
            }

            @Test
            void testWithFileName() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.of("file.pdf"),
                                                                                                 Optional.empty(),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, "file.pdf", null);
                assertEquals("partName[fileName=file.pdf]", part.toString());
            }

            @Test
            void testWithContentType() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.empty(),
                                                                                                 Optional.of(ContentType.TEXT_PLAIN),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, null, ContentType.TEXT_PLAIN);
                assertEquals("partName[contentType=" + ContentType.TEXT_PLAIN + "]", part.toString());
            }

            @Test
            void testWithFileNameAndContentType() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.of("file.pdf"),
                                                                                                 Optional.of(ContentType.APPLICATION_PDF),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, "file.pdf", ContentType.APPLICATION_PDF);
                assertEquals("partName[fileName=file.pdf, contentType=" + ContentType.APPLICATION_PDF + "]", part.toString());
            }

            private void assertPart(Request.MultipartFormDataBody.Part part, String expectedName, String expectedContent, String expectedFileName,
                                    ContentType expectedContentType) throws IOException {

                assertEquals(expectedName, part.name());
                assertEquals(expectedContent, part.content().asString());
                assertEquals(Optional.ofNullable(expectedFileName), part.fileName());
                assertEquals(Optional.ofNullable(expectedContentType).map(ContentType::toString), part.contentType().map(ContentType::toString));
            }
        }
    }
}
