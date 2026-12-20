/*
 * HttpTestProxyTest.java
 * Copyright 2026 Rob Spoor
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

import static com.github.robtimus.junit.support.OptionalAssertions.assertIsEmpty;
import static com.github.robtimus.junit.support.OptionalAssertions.assertIsPresent;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.URI;
import java.security.KeyStore;
import java.security.Principal;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;
import javax.net.ssl.SSLContext;
import org.apache.hc.client5.http.auth.AuthCache;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.auth.BasicAuthCache;
import org.apache.hc.client5.http.impl.auth.BasicScheme;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpHost;
import org.eclipse.jetty.http.HttpHeader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.github.robtimus.junit.support.concurrent.ConcurrentRunner;
import com.github.robtimus.junit.support.test.CovariantReturnTests;
import com.github.robtimus.test.httpserver.HttpServer.HttpsConfig;
import com.github.robtimus.test.httpserver.auth.BasicChallenge;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

@SuppressWarnings("nls")
class HttpTestProxyTest extends HttpTestServerTestBase {

    private static HttpTestProxy proxy;

    @BeforeAll
    static void startProxy() {
        proxy = assertDoesNotThrow(HttpTestProxy::start);
    }

    @AfterAll
    static void closeProxy() throws Exception {
        proxy.close();
    }

    @BeforeEach
    void setupEchoResponse() {
        addEndpoint(".*", echoHandler());
    }

    private RequestHandler echoHandler() {
        return (request, response) -> {
            request.headers().forEach((name, value) -> {
                if (name.startsWith("X-Forwarded-") || name.startsWith("Forwarded")) {
                    response.addHeader(name, value);
                }
            });

            response.setStatusCode(200);
        };
    }

    @Test
    void testWithUrlConnection() throws IOException {
        URI proxyUri = proxy.proxyUri();
        Proxy httpProxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(proxyUri.getHost(), proxyUri.getPort()));

        HttpURLConnection connection = (HttpURLConnection) baseUri().toURL().openConnection(httpProxy);

        assertEquals(200, connection.getResponseCode());
        assertNotNull(connection.getHeaderField(HttpHeader.X_FORWARDED_FOR.asString()));
        assertEquals("http", connection.getHeaderField(HttpHeader.X_FORWARDED_PROTO.asString()));
        assertEquals(baseUri().getAuthority(), connection.getHeaderField(HttpHeader.X_FORWARDED_HOST.asString()));
        assertNull(connection.getHeaderField(HttpHeader.FORWARDED.asString()));
    }

    @Test
    void testWithHttpClient() throws IOException {
        HttpHost proxyHost = HttpHost.create(proxy.proxyUri());
        ClassicHttpRequest request = new HttpGet(baseUri());
        try (CloseableHttpClient httpClient = HttpClients.custom()
                .setProxy(proxyHost)
                .build()) {

            sendRequest(httpClient, request, response -> {
                assertEquals(200, response.getCode());
                assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                assertHeader(response, HttpHeader.X_FORWARDED_HOST.asString(), baseUri().getAuthority());
                assertNull(response.getHeader(HttpHeader.FORWARDED.asString()));
            });
        }
    }

    @ParameterizedTest
    @ValueSource(ints = { 10, 100, 500, 1000 })
    void testBulkRequests(int maxClientConnections) throws IOException {
        addEndpoint("/.*", (request, response) -> response.setStatusCode(StatusCode.OK).setBody(Response.Body.forStatusCode(StatusCode.OK)));

        HttpHost proxyHost = HttpHost.create(proxy.proxyUri());

        try (HttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnTotal(maxClientConnections)
                .build();

                CloseableHttpClient httpClient = HttpClients.custom()
                        .setConnectionManager(connectionManager)
                        .setProxy(proxyHost)
                        .build()) {

            Executable executable = () -> sendRequest(httpClient, new HttpGet(baseUri()), response -> assertEquals(200, response.getCode()));
            ConcurrentRunner.running(executable, 1000)
                    .execute()
                    .andAssertNoFailures();
        }
    }

    @Nested
    class NewCaptorTest {

        @Test
        void testSendAfterClose() throws IOException {
            HttpHost proxyHost = HttpHost.create(proxy.proxyUri());
            ClassicHttpRequest request = new HttpGet(baseUri());
            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setProxy(proxyHost)
                    .build();

                    ProxyRequest.Captor proxyRequestCaptor = proxy.newCaptor()) {

                proxyRequestCaptor.close();

                sendRequest(httpClient, request, response -> {
                    assertEquals(200, response.getCode());
                    assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                    assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                    assertHeader(response, HttpHeader.X_FORWARDED_HOST.asString(), baseUri().getAuthority());
                    assertNull(response.getHeader(HttpHeader.FORWARDED.asString()));
                });

                List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                assertEquals(0, capturedProxyRequests.size());
            }
        }

        @Test
        void testCloseTwice() throws IOException {
            HttpHost proxyHost = HttpHost.create(proxy.proxyUri());
            ClassicHttpRequest request = new HttpGet(baseUri());
            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setProxy(proxyHost)
                    .build();

                    ProxyRequest.Captor proxyRequestCaptor = proxy.newCaptor()) {

                sendRequest(httpClient, request, response -> {
                    assertEquals(200, response.getCode());
                    assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                    assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                    assertHeader(response, HttpHeader.X_FORWARDED_HOST.asString(), baseUri().getAuthority());
                    assertNull(response.getHeader(HttpHeader.FORWARDED.asString()));
                });

                proxyRequestCaptor.close();

                List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                assertEquals(1, capturedProxyRequests.size());

                ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                assertEquals("GET", capturedProxyRequest.method());
                assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                assertEquals("/", capturedProxyRequest.path());
                assertIsEmpty(capturedProxyRequest.principal());
            }
        }
    }

    @Nested
    class StarterTest implements CovariantReturnTests<HttpTestProxy.Starter> {

        @Override
        public Class<HttpTestProxy.Starter> objectType() {
            return HttpTestProxy.Starter.class;
        }

        @Test
        void testCustomPort() throws Exception {
            int port;
            try (ServerSocket socket = new ServerSocket(0)) {
                port = socket.getLocalPort();
            }

            try (HttpTestProxy customProxy = HttpTestProxy.custom()
                    .withPort(port)
                    .start()) {

                URI proxyUri = customProxy.proxyUri();
                assertEquals(port, proxyUri.getPort());

                HttpHost proxyHost = HttpHost.create(proxyUri);
                ClassicHttpRequest request = new HttpGet(baseUri());
                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setProxy(proxyHost)
                        .build()) {

                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());
                        assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                        assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                    });
                }
            }
        }

        private HttpClientContext newProxyContext(HttpHost proxyHost, String username, String password) {
            BasicScheme authScheme = new BasicScheme();
            authScheme.initPreemptive(new UsernamePasswordCredentials(username, password.toCharArray()));

            AuthCache authCache = new BasicAuthCache();
            authCache.put(proxyHost, authScheme);

            HttpClientContext context = new HttpClientContext();
            context.setAuthCache(authCache);

            return context;
        }

        @Nested
        class HttpsTest {

            @Nested
            class DefaultKeyStore {

                @Test
                void testNonHttpsTarget() throws Exception {
                    try (HttpTestProxy customProxy = HttpTestProxy.custom()
                            .withHttps()
                            .start();
                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        testHttps(customProxy, baseUri());

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }

                @Test
                void testHttpsTarget() throws Exception {
                    try (HttpTestProxy customProxy = HttpTestProxy.custom()
                            .withHttps()
                            .start();

                            HttpTestServer customServer = HttpTestServer.custom()
                                    .withHttps(HttpsConfig.usingKeyStore(loadKeyStore(), "localhost"))
                                    .start();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        customServer.addEndpoint(".*", echoHandler());

                        testHttps(customProxy, customServer.baseUri());

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("CONNECT", capturedProxyRequest.method());
                        assertEquals(customServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }
            }

            @Test
            void testUsingKeyStore() throws Exception {
                KeyStore keyStore = loadKeyStore();

                HttpsConfig httpsConfig = HttpsConfig.usingKeyStore(keyStore, "localhost");
                assertEquals("%s#usingKeyStore(%s, ***)".formatted(HttpsConfig.class.getName(), keyStore), httpsConfig.toString());

                try (HttpTestProxy customProxy = HttpTestProxy.custom()
                        .withHttps(httpsConfig)
                        .start()) {

                    testHttps(customProxy, baseUri());
                }
            }

            @Test
            void testUsingSslContext() throws Exception {
                KeyStore keyStore = loadKeyStore();
                SSLContext sslContext = createSslContext(keyStore);

                HttpsConfig httpsConfig = HttpsConfig.usingSslContext(sslContext);
                assertEquals("%s#usingSslContext(%s)".formatted(HttpsConfig.class.getName(), sslContext), httpsConfig.toString());

                try (HttpTestProxy customProxy = HttpTestProxy.custom()
                        .withHttps(httpsConfig)
                        .start()) {

                    testHttps(customProxy, baseUri(), context -> assertSame(sslContext, context));
                }
            }

            private void testHttps(HttpTestProxy customProxy, URI targetUri) throws IOException {
                testHttps(customProxy, targetUri, null);
            }

            private void testHttps(HttpTestProxy customProxy, URI targetUri, Consumer<SSLContext> sslContextAsserter) throws IOException {
                URI proxyUri = customProxy.proxyUri();
                assertEquals("https", proxyUri.getScheme());

                SSLContext sslContext = assertIsPresent(customProxy.sslContext());

                if (sslContextAsserter != null) {
                    sslContextAsserter.accept(sslContext);
                }

                HttpHost proxyHost = HttpHost.create(proxyUri);
                ClassicHttpRequest request = new HttpGet(targetUri);
                try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                        .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                        .build();

                        CloseableHttpClient httpClient = HttpClients.custom()
                                .setConnectionManager(connectionManager)
                                .setProxy(proxyHost)
                                .build()) {

                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());
                        // For https target URLs, ConnectHandler will go through the ConnectHandler and not the ProxyHandler
                        if ("http".equals(targetUri.getScheme())) {
                            assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                            assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                        } else {
                            assertNull(response.getHeader(HttpHeader.X_FORWARDED_FOR.asString()));
                            assertNull(response.getHeader(HttpHeader.X_FORWARDED_PROTO.asString()));
                        }
                    });
                }
            }
        }

        @Test
        void testWithForwardedHeader() throws Exception {
            try (HttpTestProxy customProxy = HttpTestProxy.custom()
                    .withFowardedHeader(true)
                    .start()) {

                HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());
                ClassicHttpRequest request = new HttpGet(baseUri());
                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setProxy(proxyHost)
                        .build()) {

                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());
                        assertNull(response.getHeader(HttpHeader.X_FORWARDED_FOR.asString()));
                        assertNull(response.getHeader(HttpHeader.X_FORWARDED_PROTO.asString()));
                        assertNull(response.getHeader(HttpHeader.X_FORWARDED_HOST.asString()));
                        // Don't test the format, that's already done by Jetty
                        assertNotNull(response.getHeader(HttpHeader.FORWARDED.asString()));
                    });
                }
            }
        }

        @Nested
        class BasicAuthentication {

            private String getBasicAuthorization(String username, String password) {
                String rawValue = username + ":" + password;
                return "Basic " + Base64.getEncoder().encodeToString(rawValue.getBytes(UTF_8));
            }

            @Nested
            class Required {

                private static HttpTestProxy customProxy;

                @BeforeAll
                static void startServer() {
                    customProxy = assertDoesNotThrow(() -> customProxy = HttpTestProxy.custom()
                            .withAuthenticator(HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test")))
                            .start());
                }

                @AfterAll
                static void closeServer() throws Exception {
                    customProxy.close();
                }

                @Test
                void testNoAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        sendRequest(httpClient, request, response -> {
                            assertEquals(407, response.getCode());

                            assertHeader(response, HttpHeader.PROXY_AUTHENTICATE.asString(), "Basic realm=\"test\"");
                        });

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }

                @Test
                void testValidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        HttpClientContext context = newProxyContext(proxyHost, "test-user", "test-pass");

                        sendRequest(httpClient, request, context, response -> {
                            assertEquals(200, response.getCode());
                            assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                            assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                        });

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertEquals(java.util.Optional.of("test-user"), capturedProxyRequest.principal().map(Principal::getName));
                    }
                }

                @Test
                void testInvalidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        HttpClientContext context = newProxyContext(proxyHost, "test-user", "wrong-password");

                        sendRequest(httpClient, request, context, response -> {
                            assertEquals(407, response.getCode());

                            assertHeader(response, HttpHeader.PROXY_AUTHENTICATE.asString(), "Basic realm=\"test\"");
                        });

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }

                @Nested
                class Https {

                    private static HttpTestProxy httpsProxy;
                    private static HttpTestServer httpsServer;

                    @BeforeAll
                    static void startServers() {
                        httpsProxy = assertDoesNotThrow(() -> HttpTestProxy.custom()
                                .withHttps()
                                .withAuthenticator(HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test")))
                                .start());

                        httpsServer = assertDoesNotThrow(() -> HttpTestServer.custom()
                                .withHttps(HttpsConfig.usingKeyStore(loadKeyStore(), "localhost"))
                                .start());
                    }

                    @AfterAll
                    static void closeServers() throws Exception {
                        httpsProxy.close();

                        httpsServer.close();
                    }

                    @BeforeEach
                    void setupEchoResponse() {
                        httpsServer.addEndpoint(".*", echoHandler());
                    }

                    @Test
                    void testNoAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertIsEmpty(capturedProxyRequest.principal());
                        }
                    }

                    @Test
                    void testValidAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            HttpClientContext context = newProxyContext(proxyHost, "test-user", "test-pass");

                            sendRequest(httpClient, request, context, response -> {
                                assertEquals(200, response.getCode());
                                // For https target URLs, ConnectHandler will go through the ConnectHandler and not the ProxyHandler
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_FOR.asString()));
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_PROTO.asString()));
                            });

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertEquals(java.util.Optional.of("test-user"), capturedProxyRequest.principal().map(Principal::getName));
                        }
                    }

                    @Test
                    void testInvalidAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            HttpClientContext context = newProxyContext(proxyHost, "test-user", "wrong-password");

                            sendRequest(httpClient, request, context, response -> assertEquals(407, response.getCode()));

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertIsEmpty(capturedProxyRequest.principal());
                        }
                    }
                }
            }

            @Nested
            class Optional {

                private static HttpTestProxy customProxy;

                @BeforeAll
                static void startServer() {
                    customProxy = assertDoesNotThrow(() -> customProxy = HttpTestProxy.custom()
                            .withAuthenticator(HttpAuthenticator.optional(HttpAuthenticator.basic("test-user", "test-pass",
                                    () -> new BasicChallenge("test"))))
                            .start());
                }

                @AfterAll
                static void closeServer() throws Exception {
                    customProxy.close();
                }

                @Test
                void testNoAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        sendRequest(httpClient, request, response -> {
                            assertEquals(200, response.getCode());
                            assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                            assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                        });

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }

                @Test
                void testValidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "test-pass"));
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        sendRequest(httpClient, request, response -> {
                            assertEquals(200, response.getCode());
                            assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                            assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                        });

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertEquals(java.util.Optional.of("test-user"), capturedProxyRequest.principal().map(Principal::getName));
                    }
                }

                @Test
                void testInvalidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "wrong-password"));
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build();

                            ProxyRequest.Captor proxyRequestCaptor = customProxy.newCaptor()) {

                        sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));

                        List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                        assertEquals(1, capturedProxyRequests.size());

                        ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                        assertEquals("GET", capturedProxyRequest.method());
                        assertEquals(baseUri().resolve("/"), capturedProxyRequest.uri());
                        assertEquals("/", capturedProxyRequest.path());
                        assertIsEmpty(capturedProxyRequest.principal());
                    }
                }

                @Nested
                class Https {

                    private static HttpTestProxy httpsProxy;
                    private static HttpTestServer httpsServer;

                    @BeforeAll
                    static void startServers() {
                        httpsProxy = assertDoesNotThrow(() -> HttpTestProxy.custom()
                                .withHttps()
                                .withAuthenticator(HttpAuthenticator.optional(HttpAuthenticator.basic("test-user", "test-pass",
                                        () -> new BasicChallenge("test"))))
                                .start());

                        httpsServer = assertDoesNotThrow(() -> HttpTestServer.custom()
                                .withHttps(HttpsConfig.usingKeyStore(loadKeyStore(), "localhost"))
                                .start());
                    }

                    @AfterAll
                    static void closeServers() throws Exception {
                        httpsProxy.close();

                        httpsServer.close();
                    }

                    @BeforeEach
                    void setupEchoResponse() {
                        httpsServer.addEndpoint(".*", echoHandler());
                    }

                    @Test
                    void testNoAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            sendRequest(httpClient, request, response -> {
                                assertEquals(200, response.getCode());
                                // For https target URLs, ConnectHandler will go through the ConnectHandler and not the ProxyHandler
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_FOR.asString()));
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_PROTO.asString()));
                            });

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertIsEmpty(capturedProxyRequest.principal());
                        }
                    }

                    @Test
                    void testValidAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            HttpClientContext context = newProxyContext(proxyHost, "test-user", "test-pass");

                            sendRequest(httpClient, request, context, response -> {
                                assertEquals(200, response.getCode());
                                // For https target URLs, ConnectHandler will go through the ConnectHandler and not the ProxyHandler
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_FOR.asString()));
                                assertNull(response.getHeader(HttpHeader.X_FORWARDED_PROTO.asString()));
                            });

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertEquals(java.util.Optional.of("test-user"), capturedProxyRequest.principal().map(Principal::getName));
                        }
                    }

                    @Test
                    void testInvalidAuthorizationGiven() throws Exception {
                        HttpHost proxyHost = HttpHost.create(httpsProxy.proxyUri());

                        SSLContext sslContext = assertIsPresent(httpsProxy.sslContext());

                        ClassicHttpRequest request = new HttpGet(httpsServer.baseUri());
                        try (PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                                .setTlsSocketStrategy(new DefaultClientTlsStrategy(sslContext))
                                .build();

                                CloseableHttpClient httpClient = HttpClients.custom()
                                        .setConnectionManager(connectionManager)
                                        .setProxy(proxyHost)
                                        .build();

                                ProxyRequest.Captor proxyRequestCaptor = httpsProxy.newCaptor()) {

                            HttpClientContext context = newProxyContext(proxyHost, "test-user", "wrong-password");

                            sendRequest(httpClient, request, context, response -> assertEquals(407, response.getCode()));

                            List<ProxyRequest> capturedProxyRequests = proxyRequestCaptor.capturedRequests();
                            assertEquals(1, capturedProxyRequests.size());

                            ProxyRequest capturedProxyRequest = capturedProxyRequests.get(0);
                            assertEquals("CONNECT", capturedProxyRequest.method());
                            assertEquals(httpsServer.baseUri().resolve("/"), capturedProxyRequest.uri());
                            assertEquals("/", capturedProxyRequest.path());
                            assertIsEmpty(capturedProxyRequest.principal());
                        }
                    }
                }
            }
        }
    }
}
