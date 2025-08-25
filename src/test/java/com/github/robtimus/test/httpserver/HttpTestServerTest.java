/*
 * HttpTestServerTest.java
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
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.hamcrest.Matchers.emptyArray;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.SocketException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.junit.support.OptionalAssertions;
import com.github.robtimus.test.httpserver.HttpTestServer.ClassicHttpRequestWrapper;
import com.github.robtimus.test.httpserver.HttpTestServer.ClassicHttpResponseWrapper;

@SuppressWarnings("nls")
class HttpTestServerTest extends HttpTestServerTestBase {

    @Test
    @SuppressWarnings("resource")
    void testNoEndpoints() throws IOException {
        URI uri = server.baseUri();

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(501, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Test
    @SuppressWarnings("resource")
    void testNoMatchingEndpoints() throws IOException {
        URI uri = server.baseUri().resolve("/path/");

        server.addEndpoint("/non-match", (request, response) -> response.statusCode(500));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(501, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Test
    @SuppressWarnings("resource")
    void testMultipleMatchingEndpoints() throws IOException {
        URI uri = server.baseUri().resolve("/path/");

        server.addEndpoint("/path/.*", (request, response) -> response.statusCode(200));
        server.addEndpoint("/non-match", (request, response) -> response.statusCode(500));
        server.addEndpoint(".*", (request, response) -> response.statusCode(400));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(200, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Test
    @SuppressWarnings("resource")
    void testMatchIgnoringQueryParams() throws IOException {
        URI uri = server.baseUri().resolve("/path/?param=value");

        server.addEndpoint("/path/", (request, response) -> response.statusCode(200));
        server.addEndpoint("/non-match", (request, response) -> response.statusCode(500));
        server.addEndpoint(".*", (request, response) -> response.statusCode(400));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(200, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Nested
    class OptionsTest {

        @Test
        void testCustomPort() throws IOException {
            int port;
            try (ServerSocket socket = new ServerSocket(0)) {
                port = socket.getLocalPort();
            }

            try (HttpTestServer customServer = HttpTestServer.start(HttpTestServer.options().port(port))) {
                URI baseUri = customServer.baseUri();
                assertEquals(port, baseUri.getPort());

                customServer.addEndpoint(".*", (request, response) -> response.statusCode(200));

                ClassicHttpRequest request = new HttpGet(baseUri);
                // Don't use sendRequest because that uses httpClient, which keeps the connection alive.
                // As a result, closing the custom server takes longer.
                try (CloseableHttpClient customHttpClient = HttpClients.createMinimal()) {
                    customHttpClient.execute(request, response -> {
                        assertEquals(200, response.getCode());

                        return null;
                    });
                }
            }
        }
    }

    @Nested
    class ErrorHandlerTest {

        @Test
        void testNoErrorHandlerFound() {
            server.addEndpoint(".*", (request, response) -> {
                throw new IOException();
            });

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            assertThrows(SocketException.class, () -> sendRequest(request, response -> fail()));
        }

        @ParameterizedTest
        @ValueSource(classes = { IOException.class, IllegalArgumentException.class, AssertionError.class })
        void testDirectMatch(Class<? extends Throwable> errorType) throws IOException {
            RequestHandler requestHandler = mock(RequestHandler.class);
            doThrow(errorType).when(requestHandler).handle(any(), any());
            server.addEndpoint(".*", requestHandler);

            server.setErrorHandler(errorType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Internal Server Error");
            });

            verify(requestHandler).handle(any(), any());
            verifyNoMoreInteractions(requestHandler);
        }

        @ParameterizedTest
        @ValueSource(classes = { IOException.class, Exception.class, Throwable.class })
        void testSuperTypeMatch(Class<? extends Throwable> superType) throws IOException {
            server.addEndpoint(".*", (request, response) -> {
                throw new IOException();
            });

            server.setErrorHandler(superType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Internal Server Error");
            });
        }

        @Test
        void testOutOfMemoryError() {
            OutOfMemoryError error = new OutOfMemoryError();
            server.addEndpoint(".*", (request, response) -> {
                throw error;
            });

            ErrorHandler<Throwable> errorHandler = mock();

            server.setErrorHandler(Throwable.class, errorHandler);

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            assertThrows(SocketException.class, () -> sendRequest(request, response -> fail()));

            verifyNoInteractions(errorHandler);
        }

        @Test
        void testErrorHandlerThrows() {
            IOException exception = new IOException();
            server.addEndpoint(".*", (request, response) -> {
                throw exception;
            });

            ErrorHandler<IOException> errorHandler = mock();
            doThrow(IllegalStateException.class).when(errorHandler).handle(any(), any(), any());

            server.setErrorHandler(IOException.class, errorHandler);

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            assertThrows(SocketException.class, () -> sendRequest(request, response -> fail()));

            verify(errorHandler).handle(eq(exception), any(), any());
            verifyNoMoreInteractions(errorHandler);
        }
    }

    @Nested
    class CreateUriTest {

        @Test
        void testValid() {
            // Valid URLs are created for server.baseUri(), use that

            URI baseUri = server.baseUri();

            assertEquals("http", baseUri.getScheme());
            assertEquals("localhost", baseUri.getHost());
            assertNotEquals(0, baseUri.getPort());
            assertNotEquals(-1, baseUri.getPort());

            assertNull(baseUri.getUserInfo());
            assertEquals("", baseUri.getPath());
            assertNull(baseUri.getQuery());
            assertNull(baseUri.getFragment());
        }

        @Test
        void testFromIPv4() {
            URI uri = HttpTestServer.createUri("http", "192.168.1.1", -1);

            assertEquals("http", uri.getScheme());
            assertEquals("192.168.1.1", uri.getHost());
            assertEquals(-1, uri.getPort());

            assertNull(uri.getUserInfo());
            assertEquals("", uri.getPath());
            assertNull(uri.getQuery());
            assertNull(uri.getFragment());
        }

        @Test
        void testFromIPv6() {
            URI uri = HttpTestServer.createUri("http", "::1", -1);

            assertEquals("http", uri.getScheme());
            assertEquals("[::1]", uri.getHost());
            assertEquals(-1, uri.getPort());

            assertNull(uri.getUserInfo());
            assertEquals("", uri.getPath());
            assertNull(uri.getQuery());
            assertNull(uri.getFragment());
        }

        @Test
        void testInvalid() {
            IllegalStateException exception = assertThrows(IllegalStateException.class, () -> HttpTestServer.createUri("http", ":", 1));

            assertInstanceOf(URISyntaxException.class, exception.getCause());
        }
    }

    @Nested
    class ClassicHttpRequestWrapperTest {

        private final PathMatchResult pathMatchResult = new PathMatchResult(Pattern.compile(".*").matcher(""));

        @Test
        void testExtractUriFailure() throws URISyntaxException {
            // In practice this exception shouldn't occur; this test is only to increase code coverage.
            ClassicHttpRequest httpRequest = mock(ClassicHttpRequest.class);
            when(httpRequest.getUri()).thenThrow(URISyntaxException.class);

            assertThrows(IllegalStateException.class, () -> ClassicHttpRequestWrapper.extractUri(httpRequest));
        }

        @ParameterizedTest
        @ValueSource(strings = { "GET", "POST", "DELETE", "PUT" })
        void testMethod(String method) throws IOException {
            ClassicHttpRequest httpRequest = new HttpUriRequestBase(method, server.baseUri());

            Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

            assertEquals(method, request.method());
        }

        @Nested
        class UriTest {

            @Test
            void testSimpleUri() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(server.baseUri().resolve("/"), request.uri());
            }

            @Test
            void testFullUri() throws IOException {
                URI uri = URI.create("https://example.org/path?param=value");
                ClassicHttpRequest httpRequest = new HttpGet(uri);

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(uri, request.uri());
            }
        }

        @Nested
        class SchemeTest {

            @Test
            void testNoScheme() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.empty(), request.scheme());
            }

            @ParameterizedTest
            @ValueSource(strings = { "http", "https" })
            void testScheme(String scheme) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create(scheme + "://localhost"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.of(scheme), request.scheme());
            }
        }

        @Nested
        class UserInfoTest {

            @Test
            void testNoUserInfo() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.empty(), request.userInfo());
            }

            @ParameterizedTest
            @ValueSource(strings = { "user:pass", "user" })
            void testUserInfo(String userInfo) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://" + userInfo + "@localhost/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.of(userInfo), request.userInfo());
            }
        }

        @Nested
        class HostNameTest {

            @Test
            void testNoHostName() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http:///path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.empty(), request.hostName());
            }

            @ParameterizedTest
            @ValueSource(strings = { "localhost", "example.org" })
            void testHostName(String hostName) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://" + hostName + ":8080/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.of(hostName), request.hostName());
            }

            @Test
            void testIPv4() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://127.0.0.1:8080/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.of("127.0.0.1"), request.hostName());
            }

            @Test
            void testIPv6() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://[::1]:8080/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.of("[::1]"), request.hostName());
            }
        }

        @Nested
        class PortTest {

            @Test
            void testNoHost() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http:///path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(OptionalInt.empty(), request.port());
            }

            @Test
            void testNoPort() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(OptionalInt.empty(), request.port());
            }

            @ParameterizedTest
            @ValueSource(ints = { 80, 443, 8080, 8443 })
            void testPort(int port) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost:" + port + "/path"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(OptionalInt.of(port), request.port());
            }
        }

        @Nested
        class PathTest {

            @Test
            void testNoPath() throws IOException {
                // HttpGet currently contains a path of / even if none is given.
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals("/", request.path());
            }

            @ParameterizedTest
            @ValueSource(strings = { "/", "/path" })
            void testPath(String path) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost" + path));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(path, request.path());
            }

            @ParameterizedTest
            @ValueSource(strings = { "/", "/path" })
            void testPathWithQueryParams(String path) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(URI.create("http://localhost" + path + "?param1=value1&param2=value2"));

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(path, request.path());
            }
        }

        @Test
        void testPathMatchResult() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

            Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

            assertSame(pathMatchResult, request.pathMatchResult());
        }

        @Nested
        class QueryParametersTest {

            @ParameterizedTest
            @ValueSource(strings = "?")
            @EmptySource
            void testNoParameters(String queryString) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri() + queryString);

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                Parameters queryParameters = request.queryParameters();

                assertParameters(queryParameters, List.of());

                assertParameterNames(queryParameters, List.of());

                assertNoParameters(queryParameters, "param1");
                assertNoParameters(queryParameters, "test");
            }

            @Test
            void testWithParameters() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri()
                        + "?param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1");

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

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
            }

            private void assertNoParameters(Parameters queryParameters, String name) {
                assertFalse(queryParameters.contains(name));

                assertEquals(Optional.empty(), queryParameters.firstValue(name));

                assertEquals(0, queryParameters.values(name).count());
            }

            private void assertParameters(Parameters queryParameters, String name, List<String> expectedValues) {
                assertTrue(queryParameters.contains(name));

                assertEquals(Optional.ofNullable(expectedValues.get(0)), queryParameters.firstValue(name));

                List<String> values = queryParameters.values(name).collect(Collectors.toList());
                assertEquals(expectedValues, values);
            }

            private void assertParameters(Parameters queryParameters, List<Parameter> expectedParameters) {
                assertEquals(expectedParameters.size(), queryParameters.parameterCount());

                List<Parameter> parameterList = new ArrayList<>();
                for (Parameter parameter : queryParameters) {
                    parameterList.add(parameter);
                }
                assertEquals(expectedParameters, parameterList);

                parameterList = queryParameters.stream().collect(Collectors.toList());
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
                List<String> names = queryParameters.names().collect(Collectors.toList());
                assertEquals(expectedNames, names);
            }
        }

        @Nested
        class HeadersTest {

            @Test
            void testNoHeaders() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                Headers headers = request.headers();

                assertHeaders(headers, List.of());

                assertHeaderNames(headers, List.of());

                assertNoHeaders(headers, "header1");
                assertNoHeaders(headers, "test");
            }

            @Test
            void testWithHeaders() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());
                httpRequest.addHeader("header1", "value1");
                httpRequest.addHeader("header2", "value2");
                httpRequest.addHeader("header3", "");
                httpRequest.addHeader("header4", null);
                httpRequest.addHeader("header2", "value2a");
                httpRequest.addHeader("HEADER1", "VALUE1");

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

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
            }
        }

        @Nested
        class BodyTest {

            @Test
            void testNoBody() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                assertEquals(Optional.empty(), request.body());
            }

            @Test
            void testDefault() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                    httpRequest.setEntity(entity);

                    Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                    Body body = OptionalAssertions.assertIsPresent(request.body());

                    assertEqualContent("test", body);
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertEquals(entity.isChunked(), body.isChunked());
                }
            }

            @Test
            void testNoContentType() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", (org.apache.hc.core5.http.ContentType) null)) {
                    httpRequest.setEntity(entity);

                    Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                    Body body = assertIsPresent(request.body());

                    assertEqualContent("test", body);
                    assertEquals(Optional.empty(), body.contentType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertEquals(entity.isChunked(), body.isChunked());
                }
            }

            @Test
            void testWithContentEncoding() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN, "gzip", false)) {
                    httpRequest.setEntity(entity);

                    Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                    Body body = assertIsPresent(request.body());

                    assertEqualContent("test", body);
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.of("gzip"), body.contentEncoding());
                    assertEquals(entity.isChunked(), body.isChunked());
                }
            }

            @ParameterizedTest
            @ValueSource(booleans = { true, false })
            void testChunked(boolean chunked) throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN, chunked)) {
                    httpRequest.setEntity(entity);

                    Request request = new ClassicHttpRequestWrapper(httpRequest, pathMatchResult);

                    Body body = assertIsPresent(request.body());

                    assertEqualContent("test", body);
                    assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                    assertEquals(OptionalLong.of(4), body.contentLength());
                    assertEquals(Optional.empty(), body.contentEncoding());
                    assertEquals(chunked, body.isChunked());
                }
            }

            private void assertEqualContent(String expected, Body body) throws IOException {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                try (InputStream contentStream = body.content()) {
                    contentStream.transferTo(outputStream);
                }
                assertEquals(expected, outputStream.toString(StandardCharsets.UTF_8));
            }
        }
    }

    @Nested
    class ClassicHttpResponseWrapperTest {

        @Nested
        class StatusCodeTest {

            @Test
            void testSupportedStatusCode() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    assertEquals(200, response.statusCode());
                    assertEquals(Optional.of("OK"), response.reasonPhrase());

                    assertSame(response, response.statusCode(400));

                    assertEquals(400, response.statusCode());
                    assertEquals(400, httpResponse.getCode());

                    assertEquals(Optional.of("Bad Request"), response.reasonPhrase());
                    assertEquals("Bad Request", httpResponse.getReasonPhrase());
                }
            }

            @Test
            void testUnsupportedStatusCode() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    assertEquals(200, response.statusCode());
                    assertEquals(Optional.of("OK"), response.reasonPhrase());

                    assertSame(response, response.statusCode(499));

                    assertEquals(499, response.statusCode());
                    assertEquals(499, httpResponse.getCode());

                    assertEquals(Optional.empty(), response.reasonPhrase());
                    assertNull(httpResponse.getReasonPhrase());
                }
            }

            @Test
            void testExplicitReasonPhrase() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    assertEquals(200, response.statusCode());
                    assertEquals(Optional.of("OK"), response.reasonPhrase());

                    assertSame(response, response.statusCode(499, "You did a bad thing"));

                    assertEquals(499, response.statusCode());
                    assertEquals(499, httpResponse.getCode());

                    assertEquals(Optional.of("You did a bad thing"), response.reasonPhrase());
                    assertEquals("You did a bad thing", httpResponse.getReasonPhrase());
                }
            }

            @ParameterizedTest
            @NullAndEmptySource
            void testBlankReasonPhrase(String reasonPhrase) throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    assertEquals(200, response.statusCode());
                    assertEquals(Optional.of("OK"), response.reasonPhrase());

                    assertSame(response, response.statusCode(499, reasonPhrase));

                    assertEquals(499, response.statusCode());
                    assertEquals(499, httpResponse.getCode());

                    assertEquals(Optional.empty(), response.reasonPhrase());
                    assertNull(httpResponse.getReasonPhrase());
                }
            }
        }

        @Nested
        class HeadersTest {

            @Test
            void testNoHeaders() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Headers headers = response.headers();

                    assertHeaders(headers, List.of());

                    assertHeaderNames(headers, List.of());

                    assertNoHeaders(headers, "header1");
                    assertNoHeaders(headers, "test");
                }
            }

            @Test
            void testWithHeaders() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    httpResponse.addHeader("header1", "value1");
                    httpResponse.addHeader("header2", "value2");
                    httpResponse.addHeader("header3", "");
                    httpResponse.addHeader("header4", null);
                    httpResponse.addHeader("header2", "value2a");
                    httpResponse.addHeader("HEADER1", "VALUE1");

                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Headers headers = response.headers();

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
                }
            }

            private void assertNoHeaders(Headers headers, String name) {
                assertEquals(Optional.empty(), headers.firstValue(name));

                assertEquals(Optional.empty(), headers.lastValue(name));

                assertEquals(0, headers.values(name).count());
            }

            private void assertHeaders(Headers headers, String name, List<String> expectedValues) {
                assertEquals(Optional.ofNullable(expectedValues.get(0)), headers.firstValue(name));

                assertEquals(Optional.ofNullable(expectedValues.get(expectedValues.size() - 1)), headers.lastValue(name));

                List<String> values = headers.values(name).collect(Collectors.toList());
                assertEquals(expectedValues, values);
            }

            private void assertHeaders(Headers headers, List<Header> expectedHeaders) {
                assertEquals(expectedHeaders.size(), headers.headerCount());

                List<Header> headerList = new ArrayList<>();
                for (Header header : headers) {
                    headerList.add(header);
                }
                assertEquals(expectedHeaders, headerList);

                headerList = headers.stream().collect(Collectors.toList());
                assertEquals(expectedHeaders, headerList);

                BiConsumer<String, String> action = mock();
                headers.forEach(action);

                Consumer<Header> headerAction = mock();
                headers.forEach(headerAction);

                expectedHeaders.forEach(header -> verify(action).accept(header.name(), header.value()));
                expectedHeaders.forEach(header -> verify(headerAction).accept(header));

                verifyNoMoreInteractions(action, headerAction);
            }
        }

        @Test
        void testAddHeader() throws IOException {
            try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                Response response = new ClassicHttpResponseWrapper(httpResponse);
                httpResponse.addHeader("header1", "value1");
                httpResponse.addHeader("header2", "value2");
                httpResponse.addHeader("header3", "");
                httpResponse.addHeader("header4", null);
                httpResponse.addHeader("header2", "value2a");
                httpResponse.addHeader("HEADER1", "VALUE1");

                Headers headers = response.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header4", ""),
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
                        new Header("header4", ""),
                        new Header("header2", "value2a"),
                        new Header("HEADER1", "VALUE1"),
                        new Header("header1", "1"),
                        new Header("header2", "2"),
                        new Header("header1", "3"),
                        new Header("newHeader", "0")));

                assertThat(httpResponse.getHeaders(), arrayContaining(List.of(
                        headerMatcher("header1", "value1"),
                        headerMatcher("header2", "value2"),
                        headerMatcher("header3", ""),
                        headerMatcher("header4", null),
                        headerMatcher("header2", "value2a"),
                        headerMatcher("HEADER1", "VALUE1"),
                        headerMatcher("header1", "1"),
                        headerMatcher("header2", "2"),
                        headerMatcher("header1", "3"),
                        headerMatcher("newHeader", "0"))));
            }
        }

        @Test
        void testSetHeader() throws IOException {
            try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                Response response = new ClassicHttpResponseWrapper(httpResponse);
                httpResponse.addHeader("header1", "value1");
                httpResponse.addHeader("header2", "value2");
                httpResponse.addHeader("header3", "");
                httpResponse.addHeader("header4", null);
                httpResponse.addHeader("header2", "value2a");
                httpResponse.addHeader("HEADER1", "VALUE1");

                Headers headers = response.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header4", ""),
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
                        new Header("header4", ""),
                        new Header("newHeader", "0")));

                assertThat(httpResponse.getHeaders(), arrayContaining(List.of(
                        headerMatcher("header1", "3"),
                        headerMatcher("header2", "2"),
                        headerMatcher("header3", ""),
                        headerMatcher("header4", null),
                        headerMatcher("newHeader", "0"))));
            }
        }

        @Test
        void testRemoveNamedHeaders() throws IOException {
            try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                Response response = new ClassicHttpResponseWrapper(httpResponse);
                httpResponse.addHeader("header1", "value1");
                httpResponse.addHeader("header2", "value2");
                httpResponse.addHeader("header3", "");
                httpResponse.addHeader("header4", null);
                httpResponse.addHeader("header2", "value2a");
                httpResponse.addHeader("HEADER1", "VALUE1");

                Headers headers = response.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header4", ""),
                        new Header("header2", "value2a"),
                        new Header("HEADER1", "VALUE1")));

                assertSame(response, response.removeHeaders("header1"));
                assertSame(response, response.removeHeaders("header2"));
                assertSame(response, response.removeHeaders("header1"));
                assertSame(response, response.removeHeaders("newHeader"));

                assertHeaders(headers, List.of(
                        new Header("header3", ""),
                        new Header("header4", "")));

                assertThat(httpResponse.getHeaders(), arrayContaining(List.of(
                        headerMatcher("header3", ""),
                        headerMatcher("header4", null))));
            }
        }

        @Test
        void testRemoveHeaders() throws IOException {
            try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                Response response = new ClassicHttpResponseWrapper(httpResponse);
                httpResponse.addHeader("header1", "value1");
                httpResponse.addHeader("header2", "value2");
                httpResponse.addHeader("header3", "");
                httpResponse.addHeader("header4", null);
                httpResponse.addHeader("header2", "value2a");
                httpResponse.addHeader("HEADER1", "VALUE1");

                Headers headers = response.headers();

                assertHeaders(headers, List.of(
                        new Header("header1", "value1"),
                        new Header("header2", "value2"),
                        new Header("header3", ""),
                        new Header("header4", ""),
                        new Header("header2", "value2a"),
                        new Header("HEADER1", "VALUE1")));

                assertSame(response, response.removeHeaders());

                assertHeaders(headers, List.of());

                assertThat(httpResponse.getHeaders(), emptyArray());
            }
        }

        @Nested
        class BodyTest {

            @Test
            void testNoBody() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    assertEquals(Optional.empty(), response.body());
                }
            }

            @Test
            void testDefault() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Body body = Body.fromString("test", ContentType.TEXT_PLAIN);

                    assertSame(response, response.body(body));
                    assertEquals(Optional.of(body), response.body());

                    try (HttpEntity entity = httpResponse.getEntity()) {
                        assertNotNull(entity);

                        assertEquals(4, entity.getContentLength());
                        assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                        assertNull(entity.getContentEncoding());
                        assertFalse(entity.isChunked());
                        assertEquals(Set.of(), entity.getTrailerNames());
                        assertTrue(entity.isRepeatable());
                        assertEqualContent("test", entity);
                        assertFalse(entity.isStreaming());
                        assertNull(entity.getTrailers());
                    }

                    assertSame(response, response.body(null));

                    try (HttpEntity entity = httpResponse.getEntity()) {
                        assertNull(entity);
                    }
                }
            }

            @Test
            void testNoContentType() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Body body = new Body("test".getBytes(StandardCharsets.UTF_8), Optional.empty(), OptionalLong.of(4), Optional.empty(), false);

                    assertSame(response, response.body(body));
                    assertEquals(Optional.of(body), response.body());

                    try (HttpEntity entity = httpResponse.getEntity()) {
                        assertNotNull(entity);

                        assertEquals(4, entity.getContentLength());
                        assertNull(entity.getContentType());
                        assertNull(entity.getContentEncoding());
                        assertFalse(entity.isChunked());
                        assertEquals(Set.of(), entity.getTrailerNames());
                        assertTrue(entity.isRepeatable());
                        assertEqualContent("test", entity);
                        assertFalse(entity.isStreaming());
                        assertNull(entity.getTrailers());
                    }
                }
            }

            @Test
            void testWithContentEncoding() throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Body body = Body.fromString("test", ContentType.TEXT_PLAIN)
                            .withContentEncoding("gzip");

                    assertSame(response, response.body(body));
                    assertEquals(Optional.of(body), response.body());

                    try (HttpEntity entity = httpResponse.getEntity()) {
                        assertNotNull(entity);

                        assertEquals(4, entity.getContentLength());
                        assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                        assertEquals("gzip", entity.getContentEncoding());
                        assertFalse(entity.isChunked());
                        assertEquals(Set.of(), entity.getTrailerNames());
                        assertTrue(entity.isRepeatable());
                        assertEqualContent("test", entity);
                        assertFalse(entity.isStreaming());
                        assertNull(entity.getTrailers());
                    }
                }
            }

            @ParameterizedTest
            @ValueSource(booleans = { true, false })
            void testChunked(boolean chunked) throws IOException {
                try (ClassicHttpResponse httpResponse = new BasicClassicHttpResponse(200)) {
                    Response response = new ClassicHttpResponseWrapper(httpResponse);

                    Body body = Body.fromString("test", ContentType.TEXT_PLAIN)
                            .chunked(chunked);

                    assertSame(response, response.body(body));
                    assertEquals(Optional.of(body), response.body());

                    try (HttpEntity entity = httpResponse.getEntity()) {
                        assertNotNull(entity);

                        assertEquals(4, entity.getContentLength());
                        assertEquals(ContentType.TEXT_PLAIN.toString(), entity.getContentType());
                        assertNull(entity.getContentEncoding());
                        assertEquals(chunked, entity.isChunked());
                        assertEquals(Set.of(), entity.getTrailerNames());
                        assertTrue(entity.isRepeatable());
                        assertEqualContent("test", entity);
                        assertFalse(entity.isStreaming());
                        assertNull(entity.getTrailers());
                    }
                }
            }

            private void assertEqualContent(String expected, HttpEntity entity) throws IOException {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                try (InputStream contentStream = entity.getContent()) {
                    contentStream.transferTo(outputStream);
                }
                assertEquals(expected, outputStream.toString(StandardCharsets.UTF_8));

                outputStream.reset();
                entity.writeTo(outputStream);
                assertEquals(expected, outputStream.toString(StandardCharsets.UTF_8));
            }
        }
    }

    private void assertNoHeaders(Headers headers, String name) {
        assertEquals(Optional.empty(), headers.firstValue(name));

        assertEquals(Optional.empty(), headers.lastValue(name));

        assertEquals(0, headers.values(name).count());
    }

    private void assertHeaders(Headers headers, String name, List<String> expectedValues) {
        assertEquals(Optional.ofNullable(expectedValues.get(0)), headers.firstValue(name));

        assertEquals(Optional.ofNullable(expectedValues.get(expectedValues.size() - 1)), headers.lastValue(name));

        List<String> values = headers.values(name).collect(Collectors.toList());
        assertEquals(expectedValues, values);
    }

    private void assertHeaders(Headers headers, List<Header> expectedHeaders) {
        assertEquals(expectedHeaders.size(), headers.headerCount());

        List<Header> headerList = new ArrayList<>();
        for (Header header : headers) {
            headerList.add(header);
        }
        assertEquals(expectedHeaders, headerList);

        headerList = headers.stream().collect(Collectors.toList());
        assertEquals(expectedHeaders, headerList);

        BiConsumer<String, String> action = mock();
        headers.forEach(action);

        Consumer<Header> headerAction = mock();
        headers.forEach(headerAction);

        expectedHeaders.forEach(header -> verify(action).accept(header.name(), header.value()));
        expectedHeaders.forEach(header -> verify(headerAction).accept(header));

        verifyNoMoreInteractions(action, headerAction);
    }

    private void assertHeaderNames(Headers headers, List<String> expectedNames) {
        List<String> names = headers.names().collect(Collectors.toList());
        assertEquals(expectedNames, names);
    }
}
