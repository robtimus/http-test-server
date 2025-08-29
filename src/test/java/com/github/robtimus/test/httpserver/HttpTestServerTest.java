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
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.zip.GZIPOutputStream;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.io.entity.BufferedHttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.eclipse.jetty.http.HttpHeader;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.io.function.IOConsumer;
import com.github.robtimus.junit.support.OptionalAssertions;
import com.github.robtimus.test.httpserver.HttpTestServer.JettyRequestWrapper;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris;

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

        server.addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));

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

        server.addEndpoint("/path/.*", (request, response) -> response.setStatusCode(200));
        server.addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
        server.addEndpoint(".*", (request, response) -> response.setStatusCode(400));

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

        server.addEndpoint("/path/", (request, response) -> response.setStatusCode(200));
        server.addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
        server.addEndpoint(".*", (request, response) -> response.setStatusCode(400));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(200, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Nested
    class OptionsTest {

        @Test
        void testCustomPort() throws Exception {
            int port;
            try (ServerSocket socket = new ServerSocket(0)) {
                port = socket.getLocalPort();
            }

            try (HttpTestServer customServer = HttpTestServer.start(HttpTestServer.options().port(port))) {
                URI baseUri = customServer.baseUri();
                assertEquals(port, baseUri.getPort());

                customServer.addEndpoint(".*", (request, response) -> response.setStatusCode(200));

                ClassicHttpRequest request = new HttpGet(baseUri);
                // Don't use sendRequest because that uses httpClient, which keeps the connection alive.
                // As a result, closing the custom server takes longer.
                try (CloseableHttpClient customHttpClient = HttpClients.createMinimal()) {
                    sendRequest(customHttpClient, request, response -> assertEquals(200, response.getCode()));
                }
            }
        }
    }

    @Nested
    class ErrorHandlerTest {

        @Test
        void testNoErrorHandlerFound() throws IOException {
            server.addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.addHeader("x-test", "1");

                throw new IOException();
            });

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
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
        void testErrorHandlerThrows() throws IOException {
            IOException exception = new IOException();
            server.addEndpoint(".*", (request, response) -> {
                throw exception;
            });

            ErrorHandler<IOException> errorHandler = (e, request, response) -> {
                response.setStatusCode(599);
                response.addHeader("x-test", "1");
                throw new IllegalStateException();
            };

            server.setErrorHandler(IOException.class, errorHandler);

            ClassicHttpRequest request = new HttpGet(server.baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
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
    class JettyRequestWrapperTest {

        @ParameterizedTest
        @ValueSource(strings = { "GET", "POST", "DELETE", "PUT" })
        void testMethod(String method) throws IOException {
            ClassicHttpRequest httpRequest = new HttpUriRequestBase(method, server.baseUri());

            testRequest(httpRequest, request -> assertEquals(method, request.method()));
        }

        @Nested
        class UriTest {

            @Test
            void testSimpleUri() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                testRequest(httpRequest, request -> assertEquals(server.baseUri().resolve("/"), request.uri()));
            }

            @Test
            void testFullUri() throws IOException {
                URI uri = URI.create(server.baseUri() + "/path?param=value");
                ClassicHttpRequest httpRequest = new HttpGet(uri);

                testRequest(httpRequest, request -> assertEquals(uri, request.uri()));
            }
        }

        @Test
        void testScheme() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

            testRequest(httpRequest, request -> assertEquals(Optional.of(server.baseUri().getScheme()), request.scheme()));
        }

        @Test
        void testHostName() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

            testRequest(httpRequest, request -> assertEquals(Optional.of(server.baseUri().getHost()), request.hostName()));
        }

        @Nested
        class PortTest {

            @Test
            void testServerPort() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                testRequest(httpRequest, request -> assertEquals(OptionalInt.of(server.baseUri().getPort()), request.port()));
            }

            @Test
            void testNoPort() {
                URI uri = URI.create("http://localhost/path");

                assertEquals(OptionalInt.empty(), JettyRequestWrapper.port(uri.getPort()));
            }

            @ParameterizedTest
            @ValueSource(ints = { 80, 443, 8080, 8443 })
            void testPort(int port) {
                URI uri = URI.create("http://localhost:" + port + "/path");

                assertEquals(OptionalInt.of(port), JettyRequestWrapper.port(uri.getPort()));
            }
        }

        @Nested
        class PathTest {

            @Test
            void testNoPath() throws IOException {
                URI uri = server.baseUri();
                ClassicHttpRequest httpRequest = new HttpGet(URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort()));

                testRequest(httpRequest, request -> assertEquals("/", request.path()));
            }

            @ParameterizedTest
            @ValueSource(strings = { "/", "/path" })
            void testPath(String path) throws IOException {
                URI uri = server.baseUri();
                ClassicHttpRequest httpRequest = new HttpGet(URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort() + path));

                testRequest(httpRequest, request -> assertEquals(path, request.path()));
            }

            @ParameterizedTest
            @ValueSource(strings = { "/", "/path" })
            void testPathWithQueryParams(String path) throws IOException {
                URI uri = server.baseUri();
                ClassicHttpRequest httpRequest = new HttpGet(
                        URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort() + path + "?param1=value1&param2=value2"));

                testRequest(httpRequest, request -> assertEquals(path, request.path()));
            }
        }

        @Test
        void testPathMatchResult() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

            testRequest(httpRequest, request -> {
                PathMatchResult pathMatchResult = request.pathMatchResult();
                assertEquals(1, pathMatchResult.groupCount());
                assertEquals(request.path(), pathMatchResult.group(0));
                assertEquals(request.path(), pathMatchResult.group(1));
                assertEquals(request.path(), pathMatchResult.group("path"));
            });
        }

        @Nested
        class QueryParametersTest {

            @ParameterizedTest
            @ValueSource(strings = "?")
            @EmptySource
            void testNoParameters(String queryString) throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri() + queryString);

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
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri()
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
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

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
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());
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
        class BodyTest {

            @Test
            void testNoBody() throws IOException {
                ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

                testRequest(httpRequest, request -> assertEquals(Optional.empty(), request.body()));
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
                    });
                }
            }

            @Test
            void testWithContentEncoding() throws IOException {
                ClassicHttpRequest httpRequest = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN, "gzip", false)) {
                    httpRequest.setEntity(entity);

                    testRequest(httpRequest, request -> {
                        Request.RawBody body = assertInstanceOf(Request.RawBody.class, assertIsPresent(request.body()));

                        assertEqualContent("test", body.content());
                        assertEquals("text/plain", assertIsPresent(body.contentType()).mimeType());
                        assertEquals(OptionalLong.of(4), body.contentLength());
                        assertEquals(Optional.of("gzip"), body.contentEncoding());
                        assertChunked(entity.isChunked(), body);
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
                    });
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

        @Test
        void testRemoteAddress() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());

            testRequest(httpRequest, request -> {
                String remoteAddress = OptionalAssertions.assertIsPresent(request.remoteAddress());
                InetAddress inetAddress = InetAddress.getByName(remoteAddress);
                assertEquals(remoteAddress, inetAddress.getHostAddress());
            });
        }

        @Test
        void testToString() throws IOException {
            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri() + "/some-path?param=value");

            testRequest(httpRequest, request -> assertEquals("GET " + server.baseUri() + "/some-path?param=value", request.toString()));
        }

        private void testRequest(ClassicHttpRequest httpRequest, IOConsumer<Request> requestAsserter) throws IOException {
            FailureCaptor captor = FailureCaptor.create();

            server.addEndpoint("(?<path>.*)", captor.captureFailure((request, response) -> {
                requestAsserter.accept(request);
                response.setStatusCode(204);
            }));

            sendRequest(httpRequest, httpResponse -> captor.throwFailure());
        }
    }

    @Nested
    class JettyResponseWrapperTest {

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
                    HttpTestServerTestBase.assertHeaders(response, "header1", "value1", "VALUE1");
                    HttpTestServerTestBase.assertHeaders(response, "header2", "value2", "value2a");
                    HttpTestServerTestBase.assertHeader(response, "header3", "");
                    HttpTestServerTestBase.assertHeaders(response, "HEADER1", "value1", "VALUE1");
                });
            }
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
                HttpTestServerTestBase.assertHeaders(response, "header1", "value1", "VALUE1", "1", "3");
                HttpTestServerTestBase.assertHeaders(response, "header2", "value2", "value2a", "2");
                HttpTestServerTestBase.assertHeader(response, "header3", "");
                HttpTestServerTestBase.assertHeaders(response, "HEADER1", "value1", "VALUE1", "1", "3");
                HttpTestServerTestBase.assertHeader(response, "newHeader", "0");
            });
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
                HttpTestServerTestBase.assertHeader(response, "header1", "3");
                HttpTestServerTestBase.assertHeader(response, "header2", "2");
                HttpTestServerTestBase.assertHeader(response, "header3", "");
                HttpTestServerTestBase.assertHeader(response, "newHeader", "0");
            });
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
                HttpTestServerTestBase.assertHeader(response, "header3", "");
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
                    Response.Body body = new RawContentBody(content, Optional.empty(), OptionalLong.of(4), Optional.empty(), Optional.empty());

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

            server.addEndpoint("(?<path>.*)", captor.captureFailure(requestHandler));

            ClassicHttpRequest httpRequest = new HttpGet(server.baseUri());
            sendRequest(httpRequest, httpResponse -> {
                captor.throwFailure();

                httpResponseAsserter.accept(httpResponse);
            });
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

        List<String> values = headers.values(name).toList();
        assertEquals(expectedValues, values);
    }

    private void assertHeaders(Headers headers, List<Header> expectedHeaders) {
        Set<String> httpHeaderNames = Arrays.stream(HttpHeader.values())
                .map(HttpHeader::asString)
                .collect(Collectors.toCollection(TreeSet::new));

        Map<String, String> defaultHeaders = headers.stream()
                .filter(header -> httpHeaderNames.contains(header.name()))
                .collect(Collectors.toMap(Header::name, Header::value));

        assertEquals(expectedHeaders.size() + defaultHeaders.size(), headers.headerCount());

        List<Header> headerList = new ArrayList<>();
        for (Header header : headers) {
            if (!httpHeaderNames.contains(header.name())) {
                headerList.add(header);
            }
        }
        assertEquals(expectedHeaders, headerList);

        headerList = headers.stream()
                .filter(header -> !httpHeaderNames.contains(header.name()))
                .toList();
        assertEquals(expectedHeaders, headerList);

        BiConsumer<String, String> action = mock();
        headers.forEach(action);

        Consumer<Header> headerAction = mock();
        headers.forEach(headerAction);

        expectedHeaders.forEach(header -> verify(action).accept(header.name(), header.value()));
        expectedHeaders.forEach(header -> verify(headerAction).accept(header));

        defaultHeaders.forEach((name, value) -> verify(action).accept(name, value));
        defaultHeaders.forEach((name, value) -> verify(headerAction).accept(new Header(name, value)));

        verifyNoMoreInteractions(action, headerAction);

        String expectedStringValue = headers.stream()
                .map(header -> header.name() + ": " + header.value())
                .toList()
                .toString();
        assertEquals(expectedStringValue, headers.toString());
    }

    private void assertHeaderNames(Headers headers, List<String> expectedNames) {
        Set<String> httpHeaderNames = Arrays.stream(HttpHeader.values())
                .map(HttpHeader::asString)
                .collect(Collectors.toCollection(TreeSet::new));

        List<String> names = headers.names()
                .filter(Predicate.not(httpHeaderNames::contains))
                .toList();
        assertEquals(expectedNames, names);
    }
}
