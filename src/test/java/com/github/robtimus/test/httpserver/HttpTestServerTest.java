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
import static com.github.robtimus.test.httpserver.HttpServer.SupportedVersion.HTTP1;
import static com.github.robtimus.test.httpserver.HttpServer.SupportedVersion.HTTP2;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.security.KeyStore;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.net.ssl.SSLContext;
import org.apache.hc.client5.http.async.methods.SimpleHttpRequest;
import org.apache.hc.client5.http.async.methods.SimpleHttpResponse;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient;
import org.apache.hc.client5.http.impl.async.HttpAsyncClients;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManager;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManagerBuilder;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.apache.hc.core5.concurrent.FutureCallback;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.nio.ssl.TlsStrategy;
import org.apache.hc.core5.ssl.SSLContexts;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.junit.support.concurrent.ConcurrentRunner;
import com.github.robtimus.junit.support.test.CovariantReturnTests;
import com.github.robtimus.test.httpserver.HttpServer.HttpsConfig;
import com.github.robtimus.test.httpserver.HttpServer.SupportedVersion;

@SuppressWarnings("nls")
class HttpTestServerTest extends HttpTestServerTestBase {

    @Test
    @SuppressWarnings("resource")
    void testNoEndpoints() throws IOException {
        URI uri = baseUri();

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(501, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Test
    @SuppressWarnings("resource")
    void testClearedEndpoints() throws IOException {
        URI uri = baseUri();

        addEndpoint(".*", (request, response) -> response.setStatusCode(200));
        clearEndpoints();

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(501, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Test
    @SuppressWarnings("resource")
    void testNoMatchingEndpoints() throws IOException {
        URI uri = baseUri().resolve("/path/");

        addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(501, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @Nested
    class MultipleMatchingEndpointsTest {

        @Test
        @SuppressWarnings("resource")
        void testDefaultPriorities() throws IOException {
            URI uri = baseUri().resolve("/path/");

            addEndpoint("/path/.*", (request, response) -> response.setStatusCode(200));
            addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
            addEndpoint(".*", (request, response) -> response.setStatusCode(400));

            ClassicHttpRequest request = new HttpGet(uri);
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());
                assertEquals(0, response.getEntity().getContentLength());
            });
        }

        @Test
        @SuppressWarnings("resource")
        void testHigherPriority() throws IOException {
            URI uri = baseUri().resolve("/path/");

            addEndpoint("/path/.*", (request, response) -> response.setStatusCode(200));
            addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
            addEndpoint(".*", (request, response) -> response.setStatusCode(400), Endpoint.Config::maxPriority);

            ClassicHttpRequest request = new HttpGet(uri);
            sendRequest(request, response -> {
                assertEquals(400, response.getCode());
                assertEquals(0, response.getEntity().getContentLength());
            });
        }

        @Test
        @SuppressWarnings("resource")
        void testLowerPriority() throws IOException {
            URI uri = baseUri().resolve("/path/");

            addEndpoint("/path/.*", (request, response) -> response.setStatusCode(200), Endpoint.Config::minPriority);
            addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
            addEndpoint(".*", (request, response) -> response.setStatusCode(400));

            ClassicHttpRequest request = new HttpGet(uri);
            sendRequest(request, response -> {
                assertEquals(400, response.getCode());
                assertEquals(0, response.getEntity().getContentLength());
            });
        }
    }

    @Test
    @SuppressWarnings("resource")
    void testMatchIgnoringQueryParams() throws IOException {
        URI uri = baseUri().resolve("/path/?param=value");

        addEndpoint("/path/", (request, response) -> response.setStatusCode(200));
        addEndpoint("/non-match", (request, response) -> response.setStatusCode(500));
        addEndpoint(".*", (request, response) -> response.setStatusCode(400));

        ClassicHttpRequest request = new HttpGet(uri);
        sendRequest(request, response -> {
            assertEquals(200, response.getCode());
            assertEquals(0, response.getEntity().getContentLength());
        });
    }

    @ParameterizedTest
    @ValueSource(ints = { 10, 100, 500, 1000 })
    void testBulkRequests(int maxClientConnections) throws IOException {
        addEndpoint("/.*", (request, response) -> response.setStatusCode(StatusCode.OK).setBody(Response.Body.forStatusCode(StatusCode.OK)));

        try (HttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(maxClientConnections)
                .build();

                CloseableHttpClient httpClient = HttpClients.custom()
                        .setConnectionManager(connectionManager)
                        .build()) {

            Executable executable = () -> sendRequest(httpClient, new HttpGet(baseUri()), response -> assertEquals(200, response.getCode()));
            ConcurrentRunner.running(executable, 1000)
                    .execute()
                    .andAssertNoFailures();
        }
    }

    @Nested
    class StarterTest implements CovariantReturnTests<HttpTestServer.Starter> {

        @Override
        public Class<HttpTestServer.Starter> objectType() {
            return HttpTestServer.Starter.class;
        }

        @Test
        void testCustomPort() throws Exception {
            int port;
            try (ServerSocket socket = new ServerSocket(0)) {
                port = socket.getLocalPort();
            }

            try (HttpTestServer customServer = HttpTestServer.custom()
                    .withPort(port)
                    .start()) {

                URI baseUri = customServer.baseUri();
                assertEquals(port, baseUri.getPort());

                customServer.addEndpoint(".*", (request, response) -> response.setStatusCode(200));

                ClassicHttpRequest request = new HttpGet(baseUri);
                sendRequest(request, response -> assertEquals(200, response.getCode()));
            }
        }

        @Nested
        class HttpsTest {

            @Test
            void testDefaultKeyStore() throws Exception {
                try (HttpTestServer customServer = HttpTestServer.custom()
                        .withHttps()
                        .start()) {

                    testHttps(customServer);

                    KeyStore trustStore = HttpServer.HttpsConfig.defaultTrustStore();
                    SSLContext sslContext = SSLContexts.custom()
                            .loadTrustMaterial(trustStore, null)
                            .build();
                    testHttps(customServer, sslContext);
                }
            }

            @Test
            void testUsingKeyStore() throws Exception {
                KeyStore keyStore = loadKeyStore();

                HttpsConfig httpsConfig = HttpsConfig.usingKeyStore(keyStore, "localhost");
                assertEquals("%s#usingKeyStore(%s, ***)".formatted(HttpsConfig.class.getName(), keyStore), httpsConfig.toString());

                try (HttpTestServer customServer = HttpTestServer.custom()
                        .withHttps(httpsConfig)
                        .start()) {

                    testHttps(customServer);
                }
            }

            @Test
            void testUsingSslContext() throws Exception {
                KeyStore keyStore = loadKeyStore();
                SSLContext sslContext = createSslContext(keyStore);

                HttpsConfig httpsConfig = HttpsConfig.usingSslContext(sslContext);
                assertEquals("%s#usingSslContext(%s)".formatted(HttpsConfig.class.getName(), sslContext), httpsConfig.toString());

                try (HttpTestServer customServer = HttpTestServer.custom()
                        .withHttps(httpsConfig)
                        .start()) {

                    testHttps(customServer, context -> assertSame(sslContext, context));
                }
            }

            private void testHttps(HttpTestServer customServer) throws IOException {
                Consumer<SSLContext> sslContextAsserter = null;
                testHttps(customServer, sslContextAsserter);
            }

            private void testHttps(HttpTestServer customServer, Consumer<SSLContext> sslContextAsserter) throws IOException {
                SSLContext sslContext = assertIsPresent(customServer.sslContext());

                if (sslContextAsserter != null) {
                    sslContextAsserter.accept(sslContext);
                }

                testHttps(customServer, sslContext);
            }

            private void testHttps(HttpTestServer customServer, SSLContext sslContext) throws IOException {
                URI baseUri = customServer.baseUri();
                assertEquals("https", baseUri.getScheme());

                customServer.addEndpoint(".*", (request, response) -> response.setStatusCode(200));

                ClassicHttpRequest request = new HttpGet(baseUri);
                try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                        .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                        .build();

                        CloseableHttpClient httpClient = HttpClients.custom()
                                .setConnectionManager(connectionManager)
                                .build()) {

                    sendRequest(httpClient, request, response -> assertEquals(200, response.getCode()));
                }
            }
        }

        @Nested
        class HttpVersionsTest {

            @Test
            void testNullFirstVersion() {
                HttpTestServer.Starter starter = HttpTestServer.custom();

                assertThrows(NullPointerException.class, () -> starter.withSupportedVersions(null));
            }

            @Test
            void testNullAdditionalVersion() {
                HttpTestServer.Starter starter = HttpTestServer.custom();

                SupportedVersion[] otherVersions = { null };

                assertThrows(NullPointerException.class, () -> starter.withSupportedVersions(HTTP1, otherVersions));
            }

            @Nested
            class Http1WithoutHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.start()) {
                        testHttp1Success(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.start()) {
                        testHttp2Failure(customServer);
                    }
                }
            }

            @Nested
            class Http1WithHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withHttps()
                            .start()) {

                        testHttp1Success(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withHttps()
                            .start()) {

                        testHttp2Failure(customServer);
                    }
                }
            }

            @Nested
            class Http2WithoutHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP2)
                            .start()) {

                        testHttp1Failure(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP2)
                            .start()) {

                        testHttp2Success(customServer);
                    }
                }
            }

            @Nested
            class Http2WithHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP2)
                            .withHttps()
                            .start()) {

                        testHttp1Failure(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP2)
                            .withHttps()
                            .start()) {

                        testHttp2Success(customServer);
                    }
                }
            }

            @Nested
            class Http1AndHttp2WithoutHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP1, HTTP2)
                            .start()) {

                        testHttp1Success(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP1, HTTP2)
                            .start()) {

                        testHttp2Success(customServer);
                    }
                }
            }

            @Nested
            class Http1AndHttp2WithHttpsTest {

                @Test
                void testWithHttp1Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP1, HTTP2)
                            .withHttps()
                            .start()) {

                        testHttp1Success(customServer);
                    }
                }

                @Test
                void testWithHttp2Client() throws Exception {
                    try (HttpTestServer customServer = HttpTestServer.custom()
                            .withSupportedVersions(HTTP1, HTTP2)
                            .withHttps()
                            .start()) {

                        testHttp2Success(customServer);
                    }
                }
            }

            private void testHttp1Success(HttpTestServer customServer) throws IOException {
                URI baseUri = customServer.baseUri();

                TlsSocketStrategy tlsSocketStrategy = customServer.sslContext()
                        .map(DefaultClientTlsStrategy::new)
                        .orElse(null);

                FailureCaptor failureCaptor = FailureCaptor.create();

                customServer.addEndpoint(".*", failureCaptor.captureFailure((request, response) -> {
                    HttpVersion httpVersion = request.httpVersion();
                    assertEquals(1, httpVersion.major());
                    assertEquals(1, httpVersion.minor());

                    response.setStatusCode(200);
                }));

                ClassicHttpRequest request = new HttpGet(baseUri);
                try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                        .setTlsSocketStrategy(tlsSocketStrategy)
                        .build();

                        CloseableHttpClient httpClient = HttpClients.custom()
                                .setConnectionManager(connectionManager)
                                .build()) {

                    sendRequest(httpClient, request, response -> {
                        failureCaptor.throwFailure();

                        assertEquals(200, response.getCode());
                    });
                }
            }

            private void testHttp1Failure(HttpTestServer customServer) throws IOException {
                URI baseUri = customServer.baseUri();

                TlsSocketStrategy tlsSocketStrategy = customServer.sslContext()
                        .map(DefaultClientTlsStrategy::new)
                        .orElse(null);

                RequestHandler requestHandler = mock();
                HttpClientResponseHandler<Void> responseHandler = mock();

                customServer.addEndpoint(".*", requestHandler);

                ClassicHttpRequest request = new HttpGet(baseUri);
                try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                        .setTlsSocketStrategy(tlsSocketStrategy)
                        .build();

                        CloseableHttpClient httpClient = HttpClients.custom()
                                .setConnectionManager(connectionManager)
                                .build()) {

                    assertThrows(IOException.class, () -> httpClient.execute(request, responseHandler));

                    verifyNoInteractions(requestHandler, responseHandler);
                }
            }

            private void testHttp2Success(HttpTestServer customServer) throws IOException {
                URI baseUri = customServer.baseUri();

                TlsStrategy tlsStrategy = customServer.sslContext()
                        .map(DefaultClientTlsStrategy::new)
                        .orElse(null);

                FailureCaptor failureCaptor = FailureCaptor.create();

                customServer.addEndpoint(".*", failureCaptor.captureFailure((request, response) -> {
                    HttpVersion httpVersion = request.httpVersion();
                    assertEquals(2, httpVersion.major());
                    assertEquals(0, httpVersion.minor());

                    response.setStatusCode(200);
                }));

                SimpleHttpRequest request = new SimpleHttpRequest("GET", baseUri);
                try (PoolingAsyncClientConnectionManager connectionManager = PoolingAsyncClientConnectionManagerBuilder.create()
                        .setTlsStrategy(tlsStrategy)
                        .build();

                        CloseableHttpAsyncClient httpClient = HttpAsyncClients.customHttp2()
                                .setTlsStrategy(tlsStrategy)
                                .build()) {

                    httpClient.start();

                    Future<SimpleHttpResponse> responseFuture = httpClient.execute(request, null);
                    SimpleHttpResponse response = assertDoesNotThrow(() -> responseFuture.get(1, TimeUnit.SECONDS));

                    failureCaptor.throwFailure();

                    assertEquals(200, response.getCode());
                }
            }

            private void testHttp2Failure(HttpTestServer customServer) throws IOException {
                URI baseUri = customServer.baseUri();

                TlsStrategy tlsStrategy = customServer.sslContext()
                        .map(DefaultClientTlsStrategy::new)
                        .orElse(null);

                RequestHandler requestHandler = mock();
                FutureCallback<SimpleHttpResponse> callback = mock();

                customServer.addEndpoint(".*", requestHandler);

                SimpleHttpRequest request = new SimpleHttpRequest("GET", baseUri);
                try (PoolingAsyncClientConnectionManager connectionManager = PoolingAsyncClientConnectionManagerBuilder.create()
                        .setTlsStrategy(tlsStrategy)
                        .build();

                        CloseableHttpAsyncClient httpClient = HttpAsyncClients.customHttp2()
                                .setTlsStrategy(tlsStrategy)
                                .build()) {

                    httpClient.start();

                    Future<SimpleHttpResponse> responseFuture = httpClient.execute(request, callback);
                    ExecutionException exception = assertThrows(ExecutionException.class, () -> responseFuture.get(2, TimeUnit.SECONDS));
                    assertInstanceOf(IOException.class, exception.getCause());

                    verifyNoInteractions(requestHandler);
                }
            }
        }
    }

    @Nested
    class ErrorHandlerTest {

        @Test
        void testNoErrorHandlerFound() throws IOException {
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault()));
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                throw new IOException();
            });

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response);
                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
        }

        @Test
        void testErrorHandlersCleared() throws IOException {
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault()));
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                throw new IOException();
            });

            setErrorHandler(Throwable.class, ErrorHandler.internalServerError());
            clearErrorHandlers();

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response);
                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
        }

        @ParameterizedTest
        @ValueSource(classes = { IOException.class, IllegalArgumentException.class, AssertionError.class })
        void testDirectMatch(Class<? extends Throwable> errorType) throws IOException {
            RequestHandler requestHandler = mock(RequestHandler.class);
            doThrow(errorType).when(requestHandler).handle(any(), any());
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault()));
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                requestHandler.handle(request, response);
            });

            setErrorHandler(errorType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response);
                assertNoHeader(response, "x-test");

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Internal Server Error");
            });

            verify(requestHandler).handle(any(), any());
            verifyNoMoreInteractions(requestHandler);
        }

        @ParameterizedTest
        @ValueSource(classes = { IOException.class, Exception.class, Throwable.class })
        void testSuperTypeMatch(Class<? extends Throwable> superType) throws IOException {
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault()));
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                throw new IOException();
            });

            setErrorHandler(superType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response);
                assertNoHeader(response, "x-test");

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Internal Server Error");
            });
        }

        @Test
        void testErrorHandlerThrows() throws IOException {
            IOException exception = new IOException();
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault()));
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                throw exception;
            });

            ErrorHandler<IOException> errorHandler = (e, request, response) -> {
                response.setStatusCode(599);
                response.addHeader("x-test", "1");
                throw new IllegalStateException();
            };

            setErrorHandler(IOException.class, errorHandler);

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response);
                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
        }

        @Test
        void testPreserveResetResponse() throws IOException {
            ZonedDateTime date = ZonedDateTime.ofInstant(Instant.EPOCH, ZoneId.systemDefault());

            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.setHeader("Date", date);
                response.addHeader("x-test", "1");

                response.setBody(Response.Body.fromString("test", ContentType.TEXT_PLAIN));

                throw new IOException();
            });

            setErrorHandler(IOException.class, (error, request, response) -> response.setStatusCode(500), ErrorHandler.Config::preserveResponse);

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertDateHeader(response, d -> assertEquals(0, ChronoUnit.SECONDS.between(date, d)));
                assertHeader(response, "x-test", "1");

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "test");
            });
        }
    }
}
