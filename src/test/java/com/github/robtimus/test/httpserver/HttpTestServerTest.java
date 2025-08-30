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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URISyntaxException;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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
}
