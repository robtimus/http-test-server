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
import static com.github.robtimus.test.httpserver.HttpTestServer.SupportedVersion.HTTP1;
import static com.github.robtimus.test.httpserver.HttpTestServer.SupportedVersion.HTTP2;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.KeyStore;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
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
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.apache.hc.core5.concurrent.FutureCallback;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.nio.ssl.TlsStrategy;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.test.httpserver.HttpTestServer.HttpsConfig;
import com.github.robtimus.test.httpserver.HttpTestServer.SupportedVersion;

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

    @Test
    @SuppressWarnings("resource")
    void testMultipleMatchingEndpoints() throws IOException {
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

    @Nested
    class StarterTest {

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

            private KeyStore loadKeyStore() {
                return assertDoesNotThrow(() -> {
                    KeyStore keyStore = KeyStore.getInstance("PKCS12");
                    try (InputStream inputStream = getClass().getResourceAsStream("localhost.p12")) {
                        keyStore.load(inputStream, "localhost".toCharArray());
                    }
                    return keyStore;
                });
            }

            private SSLContext createSslContext(KeyStore keyStore) {
                return assertDoesNotThrow(() -> {
                    KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                    keyManagerFactory.init(keyStore, "localhost".toCharArray());

                    TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                    trustManagerFactory.init(keyStore);

                    SSLContext sslContext = SSLContext.getInstance("TLS");
                    sslContext.init(keyManagerFactory.getKeyManagers(), trustManagerFactory.getTrustManagers(), null);
                    return sslContext;
                });
            }

            private void testHttps(HttpTestServer customServer) throws IOException {
                testHttps(customServer, null);
            }

            private void testHttps(HttpTestServer customServer, Consumer<SSLContext> sslContextAsserter) throws IOException {
                URI baseUri = customServer.baseUri();
                assertEquals("https", baseUri.getScheme());

                SSLContext sslContext = assertIsPresent(customServer.sslContext());

                if (sslContextAsserter != null) {
                    sslContextAsserter.accept(sslContext);
                }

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
                    ExecutionException exception = assertThrows(ExecutionException.class, () -> responseFuture.get(1, TimeUnit.SECONDS));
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

                response.addHeader("x-test", "1");

                throw new IOException();
            });

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());

                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
        }

        @Test
        void testErrorHandlersCleared() throws IOException {
            addEndpoint(".*", (request, response) -> {
                response.setStatusCode(204);

                response.addHeader("x-test", "1");

                throw new IOException();
            });

            setErrorHandler(Throwable.class, ErrorHandler.internalServerError());
            clearErrorHandlers();

            ClassicHttpRequest request = new HttpGet(baseUri());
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
            addEndpoint(".*", requestHandler);

            setErrorHandler(errorType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(baseUri());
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
            addEndpoint(".*", (request, response) -> {
                throw new IOException();
            });

            setErrorHandler(superType, ErrorHandler.internalServerError());

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(500, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Internal Server Error");
            });
        }

        @Test
        void testErrorHandlerThrows() throws IOException {
            IOException exception = new IOException();
            addEndpoint(".*", (request, response) -> {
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

                assertNoHeader(response, "x-test");

                assertNoEntity(response);
            });
        }
    }

    @Nested
    class CreateUriTest {

        @Test
        void testValid() {
            // Valid URLs are created for baseUri(), use that

            URI baseUri = baseUri();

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
