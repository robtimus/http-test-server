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

import static com.github.robtimus.junit.support.OptionalAssertions.assertIsPresent;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.URI;
import java.security.KeyStore;
import java.util.Base64;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpHost;
import org.eclipse.jetty.http.HttpHeader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junitpioneer.jupiter.params.IntRangeSource;
import com.github.robtimus.junit.support.test.CovariantReturnTests;
import com.github.robtimus.test.httpserver.HttpServer.HttpsConfig;
import com.github.robtimus.test.httpserver.HttpTestProxy.Authenticator;

@SuppressWarnings("nls")
class HttpTestProxyTest extends HttpTestServerTestBase {

    private static HttpTestProxy proxy;

    @BeforeAll
    static void startServer() {
        proxy = assertDoesNotThrow(HttpTestProxy::start);
    }

    @AfterAll
    static void closeServer() throws Exception {
        proxy.close();
    }

    @BeforeEach
    void setupEchoResponse() {
        addEndpoint(".*", (request, response) -> {
            request.headers().forEach((name, value) -> {
                if (name.startsWith("X-Forwarded-") || name.startsWith("Forwarded")) {
                    response.addHeader(name, value);
                }
            });

            response.setStatusCode(200);
        });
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

    @Test
    void testProxyAuthorizationNotAllowed() throws IOException {
        HttpHost proxyHost = HttpHost.create(proxy.proxyUri());
        ClassicHttpRequest request = new HttpGet(baseUri());
        request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("user", "pass"));
        try (CloseableHttpClient httpClient = HttpClients.custom()
                .setProxy(proxyHost)
                .build()) {

            sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));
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

        @Nested
        class HttpsTest {

            @Nested
            class DefaultKeyStore {

                @Test
                void testNonHttpsTarget() throws Exception {
                    try (HttpTestProxy customProxy = HttpTestProxy.custom()
                            .withHttps()
                            .start()) {

                        testHttps(customProxy, baseUri());
                    }
                }

                @Test
                void testHttpsTarget() throws Exception {
                    try (HttpTestProxy customProxy = HttpTestProxy.custom()
                            .withHttps()
                            .start();

                            HttpTestServer customServer = HttpTestServer.custom()
                                    .withHttps(HttpsConfig.usingKeyStore(loadKeyStore(), "localhost"))
                                    .start()) {

                        customServer.addEndpoint(".*", (request, response) -> response.setStatusCode(200));

                        testHttps(customProxy, customServer.baseUri());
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

            @Nested
            class Required {

                private static HttpTestProxy customProxy;

                @BeforeAll
                static void startServer() {
                    customProxy = assertDoesNotThrow(() -> customProxy = HttpTestProxy.custom()
                            .withAuthenticator(Authenticator.Basic.withCredentials("test-user", "test-pass"))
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
                            .build()) {

                        sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));
                    }
                }

                @Test
                void testValidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "test-pass"));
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

                @Test
                void testInvalidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "wrong-password"));
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build()) {

                        sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));
                    }
                }
            }

            @Nested
            class Optional {

                private static HttpTestProxy customProxy;

                @BeforeAll
                static void startServer() {
                    customProxy = assertDoesNotThrow(() -> customProxy = HttpTestProxy.custom()
                            .withAuthenticator(Authenticator.Basic.withCredentials("test-user", "test-pass").optional())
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
                            .build()) {

                        sendRequest(httpClient, request, response -> {
                            assertEquals(200, response.getCode());
                            assertHeader(response, HttpHeader.X_FORWARDED_FOR.asString(), notNullValue());
                            assertHeader(response, HttpHeader.X_FORWARDED_PROTO.asString(), "http");
                        });
                    }
                }

                @Test
                void testValidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "test-pass"));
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

                @Test
                void testInvalidAuthorizationGiven() throws IOException {
                    HttpHost proxyHost = HttpHost.create(customProxy.proxyUri());

                    ClassicHttpRequest request = new HttpGet(baseUri());
                    request.addHeader(HttpHeader.PROXY_AUTHORIZATION.asString(), getBasicAuthorization("test-user", "wrong-password"));
                    try (CloseableHttpClient httpClient = HttpClients.custom()
                            .setProxy(proxyHost)
                            .build()) {

                        sendRequest(httpClient, request, response -> assertEquals(407, response.getCode()));
                    }
                }
            }
        }
    }

    @Nested
    class AuthenticatorTest {

        @Test
        void testBasic() {
            Authenticator.Basic authenticator = Authenticator.basic(Object::equals);
            assertTrue(authenticator.authenticate(getBasicAuthorization("test", "test")));
            assertFalse(authenticator.authenticate(getBasicAuthorization("test", "TEST")));
        }

        @Test
        void testBearer() {
            Authenticator.Bearer authenticator = Authenticator.bearer("12345"::equals);
            assertTrue(authenticator.authenticate("Bearer 12345"));
            assertFalse(authenticator.authenticate("Bearer 1234"));
        }

        @Nested
        class BasicTest {

            @Test
            void testNull() {
                Authenticator.Basic authenticator = Authenticator.Basic.withCredentials("test-user", "test-pass");

                assertFalse(authenticator.authenticate(null));
            }

            @Test
            void testNonBasic() {
                Authenticator.Basic authenticator = Authenticator.Basic.withCredentials("test-user", "test-pass");

                assertFalse(authenticator.authenticate("Bearer 12345"));
            }

            @Test
            void testUpperCase() {
                Authenticator.Basic authenticator = Authenticator.Basic.withCredentials("test-user", "test-pass");

                String authorization = getBasicAuthorization("test-user", "test-pass").replaceFirst("Basic", "BASIC");

                assertTrue(authenticator.authenticate(authorization));
            }

            @Test
            void testNoPasswordGiven() {
                Authenticator.Basic authenticator = Authenticator.Basic.withCredentials("test-user", "");

                String authorization = "Basic " + Base64.getEncoder().encodeToString("test-user".getBytes(UTF_8));

                assertFalse(authenticator.authenticate(authorization));
            }

            @Nested
            class WithCredentials {

                @Nested
                class FromUsernameAndPassword {

                    private static Authenticator.Basic authenticator = Authenticator.Basic.withCredentials("test-user", "test-pass");

                    @Test
                    void testValidCredentials() {
                        testAuthenticate("test-user", "test-pass", true);
                    }

                    @Test
                    void testInvalidUsername() {
                        testAuthenticate("TEST-USER", "test-pass", false);
                    }

                    @Test
                    void testInvalidPassword() {
                        testAuthenticate("test-user", "TEST-PASS", false);
                    }

                    private void testAuthenticate(String username, String password, boolean expected) {

                        String authorization = getBasicAuthorization(username, password);

                        assertEquals(expected, authenticator.authenticate(authorization));
                    }
                }

                @Nested
                class FromMap {

                    private static Authenticator.Basic authenticator = Authenticator.Basic.withCredentials(IntStream.range(0, 5)
                            .boxed()
                            .collect(Collectors.toMap(
                                    i -> "test-user" + i,
                                    i -> "test-pass" + i,
                                    (t, u) -> t,
                                    () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER))));

                    @ParameterizedTest
                    @IntRangeSource(from = 0, to = 5)
                    void testValidCredentials(int i) {
                        testAuthenticate("test-user" + i, "test-pass" + i, true);
                        testAuthenticate("TEST-USER" + i, "test-pass" + i, true);
                    }

                    @Test
                    void testInvalidUsername() {
                        testAuthenticate("test-user" + 5, "test-pass" + 5, false);
                    }

                    @ParameterizedTest
                    @IntRangeSource(from = 0, to = 5)
                    void testInvalidPassword(int i) {
                        testAuthenticate("test-user" + i, "TEST-PASS" + i, false);
                    }

                    private void testAuthenticate(String username, String password, boolean expected) {
                        String authorization = getBasicAuthorization(username, password);

                        assertEquals(expected, authenticator.authenticate(authorization));
                    }
                }
            }
        }

        @Nested
        class BearerTest {

            @Test
            void testNull() {
                Authenticator.Bearer authenticator = Authenticator.Bearer.withToken("12345");

                assertFalse(authenticator.authenticate(null));
            }

            @Test
            void testNonBearer() {
                Authenticator.Bearer authenticator = Authenticator.Bearer.withToken("12345");

                assertFalse(authenticator.authenticate(getBasicAuthorization("test-user", "test-pass")));
            }

            @Test
            void testLowerCase() {
                Authenticator.Bearer authenticator = Authenticator.Bearer.withToken("12345");

                String authorization = "BEARER 12345";

                assertTrue(authenticator.authenticate(authorization));
            }

            @Nested
            class WithToken {

                private static Authenticator.Bearer authenticator = Authenticator.Bearer.withToken("12345");

                @Test
                void testValidToken() {
                    testAuthenticate("12345", true);
                }

                @Test
                void testInvalidToken() {
                    testAuthenticate("123456", false);
                }

                private void testAuthenticate(String token, boolean expected) {
                    String authorization = "Bearer " + token;

                    assertEquals(expected, authenticator.authenticate(authorization));
                }
            }
        }
    }

    private String getBasicAuthorization(String username, String password) {
        String rawValue = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(rawValue.getBytes(UTF_8));
    }
}
