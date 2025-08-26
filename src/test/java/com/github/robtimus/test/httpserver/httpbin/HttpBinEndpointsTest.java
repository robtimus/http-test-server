/*
 * HttpBinEndpointsTest.java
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

package com.github.robtimus.test.httpserver.httpbin;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.matchesRegex;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpOptions;
import org.apache.hc.client5.http.classic.methods.HttpPatch;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.json.JSONObject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junitpioneer.jupiter.cartesian.CartesianTest;
import com.github.robtimus.junit.support.extension.testresource.Encoding;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.Header;
import com.github.robtimus.test.httpserver.StatusCode;

@SuppressWarnings("nls")
class HttpBinEndpointsTest extends HttpBinTestBase {

    @Nested
    class HttpMethodsTest {

        @Nested
        class DeleteTest {

            @ParameterizedTest
            @ValueSource(strings = { "GET", "PATCH", "POST", "PUT" })
            void testNoDelete(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().delete());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.delete(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDelete() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().delete());

                ClassicHttpRequest request = new HttpDelete(HttpBinUris.delete(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }

        @Nested
        class GetTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().get());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.get(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testGet() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().get());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.get(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }
        }

        @Nested
        class PatchTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "GET", "POST", "PUT" })
            void testNoPatch(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().patch());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.patch(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().patch());

                ClassicHttpRequest request = new HttpPatch(HttpBinUris.patch(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }

        @Nested
        class PostTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "GET", "PATCH", "PUT" })
            void testNoPost(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().post());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.post(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPost() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().post());

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }

        @Nested
        class PutTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "GET", "PATCH", "POST" })
            void testNoPut(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().put());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.put(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPut() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().put());

                ClassicHttpRequest request = new HttpPut(HttpBinUris.put(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }
    }

    @Nested
    class AuthTest {

        @Nested
        class BasicAuthTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().basicAuth());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.basicAuth(server.baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testValidCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("authenticated", "user"));

                    assertEquals(true, responseJson.getBoolean("authenticated"));
                    assertEquals("test-user", responseJson.get("user"));
                });
            }

            @Test
            void testMissingCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(server.baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testInvalidCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-passx".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBasicAuthorization() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization", "Bearer abcdefg");
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class BearerTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bearer());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.bearer(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testWithBearerToken() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(server.baseUri()));
                request.addHeader("Authorization", "Bearer abcdefg");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("authenticated", "token"));

                    assertEquals(true, responseJson.getBoolean("authenticated"));
                    assertEquals("abcdefg", responseJson.get("token"));
                });
            }

            @Test
            void testMissingAuthorization() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertHeader(response, "WWW-Authenticate", "Bearer");
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBearerAuthorization() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(server.baseUri()));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertHeader(response, "WWW-Authenticate", "Bearer");
                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class HiddenBasicAuthTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testValidCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("authenticated", "user"));

                    assertEquals(true, responseJson.getBoolean("authenticated"));
                    assertEquals("test-user", responseJson.get("user"));
                });
            }

            @Test
            void testMissingCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testInvalidCredentials() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-passx".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBasicAuthorization() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization", "Bearer abcdefg");
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());
                    assertNoEntity(response);
                });
            }
        }
    }

    @Nested
    class StatusCodesTest {

        @Test
        void testUnsupportedMethod() throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().hiddenBasicAuth());

            ClassicHttpRequest request = new HttpOptions(HttpBinUris.hiddenBasicAuth(server.baseUri(), "test-user", "test-pass"));
            sendRequest(request, response -> {
                assertEquals(405, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
            });
        }

        // Don't include status code 100, as that causes the test to hang.
        // This is also what httpbin.org does.
        @CartesianTest
        void testValidCode(@CartesianTest.Values(strings = { "DELETE", "GET", "PATCH", "POST", "PUT" }) String method,
                           @CartesianTest.Values(ints = { 200, 300, 304, 400, 500 }) int code)
                                   throws IOException {

            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.status(server.baseUri(), code));
            sendRequest(request, response -> {
                assertEquals(code, response.getCode());
                assertNoHeader(response, "Location");
                assertNoEntity(response);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 301, 302, 303, 305, 307 })
        void testRedirect(int code) throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), code));
            sendRequest(request, response -> {
                assertEquals(code, response.getCode());
                assertHeader(response, "Location", "/redirect/1");
                assertNoEntity(response);
            });
        }

        @Test
        void testUnauthorized() throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), StatusCode.UNAUTHORIZED));
            sendRequest(request, response -> {
                assertEquals(401, response.getCode());
                assertHeader(response, "WWW-Authenticate", "Basic realm=\"Fake Realm\"");
                assertNoEntity(response);
            });
        }

        @Test
        void testPaymentRequired() throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), StatusCode.PAYMENT_REQUIRED));
            sendRequest(request, response -> {
                assertEquals(402, response.getCode());
                assertHeader(response, "x-more-info", "http://vimeo.com/22053820");
                assertEntity(response, ContentType.TEXT_PLAIN, "Screw you, pay me!");
            });
        }

        @Test
        void testNotAcceptable() throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), StatusCode.NOT_ACCEPTABLE));
            sendRequest(request, response -> {
                assertEquals(406, response.getCode());

                JSONObject responseJson = assertJsonEntity(response);

                assertKeys(responseJson, Set.of("message", "accept"));

                assertEquals("Client did not request a supported media type.", responseJson.get("message"));
                assertEquals(List.of("image/webp", "image/svg+xml", "image/jpeg", "image/png", "image/*"),
                        responseJson.getJSONArray("accept").toList());
            });
        }

        @Test
        void testProxyAuthenticationRequired() throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), StatusCode.PROXY_AUTHENTICATION_REQUIRED));
            sendRequest(request, response -> {
                assertEquals(407, response.getCode());
                assertHeader(response, "Proxy-Authenticate", "Basic realm=\"Fake Realm\"");
                assertNoEntity(response);
            });
        }

        @Test
        void testImATeapot(@TestResource("teapot.txt") String teapot) throws IOException {
            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), 418));
            sendRequest(request, response -> {
                assertEquals(418, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN, teapot);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 99, 600 })
        void testInvalidCode(int code) throws IOException {

            server.addEndpoint(HttpBinEndpoints.noPrefix().status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(server.baseUri(), code));
            sendRequest(request, response -> {
                assertEquals(501, response.getCode());
                assertNoEntity(response);
            });
        }
    }

    @Nested
    class RequestInspectionTest {

        @Nested
        class HeadersTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().headers());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.headers(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHeaders() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().headers());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.headers(server.baseUri()));
                request.addHeader("x-test", "1");
                request.addHeader("x-test", "2");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("headers"));

                    assertHeaders(responseJson, Map.of(
                            "Host", server.baseUri().getAuthority(),
                            "x-test", "1,2"));
                });
            }
        }

        @Nested
        class IpTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().ip());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.ip(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testIp() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().ip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.ip(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("origin"));

                    assertOrigin(responseJson);
                });
            }
        }

        @Nested
        class UserAgentTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().userAgent());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.userAgent(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testWithUserAgent() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().userAgent());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.userAgent(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("user-agent"));

                    String userAgent = assertInstanceOf(String.class, responseJson.get("user-agent"));
                    assertThat(userAgent, containsString("HttpClient"));
                });
            }

            @Test
            void testWithoutUserAgent() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().userAgent());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.userAgent(server.baseUri()));
                // Don't use sendRequest because that uses httpClient, which always sends a user agent.
                try (CloseableHttpClient customHttpClient = HttpClients.custom()
                        .disableDefaultUserAgent()
                        .build()) {

                    sendRequest(customHttpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("user-agent"));

                        assertEquals(JSONObject.NULL, responseJson.get("user-agent"));
                    });
                }
            }
        }
    }

    @Nested
    class ResponseInspectionTest {

        @Nested
        class CacheTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.cache(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testNoCacheHeaders() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "Last-Modified", dateHeaderValueMatcher(ZonedDateTime.now()));
                    assertHeader(response, "ETag", matchesRegex("[A-Za-z0-9]{32}"));

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @ParameterizedTest
            @ValueSource(strings = { "If-Modified-Since", "If-None-Match" })
            void testEmptyCacheHeader(String headerName) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                request.addHeader(headerName, "");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "Last-Modified", dateHeaderValueMatcher(ZonedDateTime.now()));
                    assertHeader(response, "ETag", matchesRegex("[A-Za-z0-9]{32}"));

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @Test
            void testNonEmptyIfModifiedSince() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                request.addHeader("If-Modified-Since", "Wed, 21 Oct 2015 07:28:00 GMT");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertNoHeader(response, "Last-Modified");
                    assertNoHeader(response, "ETag");

                    assertNoEntity(response);
                });
            }

            @Test
            void testNonEmptyIfNoneMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                request.addHeader("If-None-Match", "0f3885cfa2b04a7bbe5981fdb8a5195c");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertNoHeader(response, "Last-Modified");
                    assertNoHeader(response, "ETag");

                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class CacheControlTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cacheControl());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.cacheControl(server.baseUri(), 0));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { Integer.MIN_VALUE, -1, 0, 3600, Integer.MAX_VALUE })
            void testCacheControl(int value) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cacheControl());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cacheControl(server.baseUri(), value));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "Cache-Control", "public, max-age=" + value);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @Test
            void testNonEmptyIfModifiedSince() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                request.addHeader("If-Modified-Since", "Wed, 21 Oct 2015 07:28:00 GMT");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertNoHeader(response, "Last-Modified");
                    assertNoHeader(response, "ETag");

                    assertNoEntity(response);
                });
            }

            @Test
            void testNonEmptyIfNoneMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(server.baseUri()));
                request.addHeader("If-None-Match", "0f3885cfa2b04a7bbe5981fdb8a5195c");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertNoHeader(response, "Last-Modified");
                    assertNoHeader(response, "ETag");

                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class ETagTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.eTag(server.baseUri(), UUID.randomUUID().toString()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testETagInIfNoneMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-None-Match", "1234, " + eTag);
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    assertNoEntity(response);
                });
            }

            @Test
            void testWildcardIfNoneMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-None-Match", "*");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    assertNoEntity(response);
                });
            }

            @Test
            void testETagNotInIfNoneMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-None-Match", "1234, W/\"\"");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @Test
            void testETagInIfMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-Match", "1234, " + eTag);
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @Test
            void testWildcardIfMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-Match", "*");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }

            @Test
            void testETagNotInIfMatch() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                request.addHeader("If-Match", "1234, W/\"\"");
                sendRequest(request, response -> {
                    assertEquals(412, response.getCode());

                    assertNoHeader(request, "ETag");

                    assertNoEntity(response);
                });
            }

            @Test
            void testNoMatchHeaders() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(server.baseUri(), eTag));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                });
            }
        }

        @Nested
        class ResponseHeadersTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "PUT" })
            void testNoGetOrPost(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().responseHeaders());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.responseHeaders(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(strings = { "GET", "POST" })
            void testResponseHeaders(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().responseHeaders());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.responseHeaders(server.baseUri(),
                        new Header("x-test", "1"),
                        new Header("x-test", "2"),
                        new Header("content-type", "text/plain"),
                        new Header("content-length", "13"),
                        new Header("x-test2", "foo")));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeaders(response, "x-test", "1", "2");
                    assertHeader(response, "x-test2", "foo");

                    String json = assertEntity(response, ContentType.APPLICATION_JSON);
                    JSONObject responseJson = new JSONObject(json);

                    assertKeys(responseJson, Set.of("Content-Type", "Content-Length", "x-test", "x-test2"));

                    assertEquals(ContentType.APPLICATION_JSON.toString(), responseJson.get("Content-Type"));
                    assertEquals(json.length(), responseJson.getLong("Content-Length"));
                    assertEquals(List.of("1", "2"), responseJson.getJSONArray("x-test").toList());
                    assertEquals("foo", responseJson.get("x-test2"));
                });
            }
        }
    }

    @Nested
    class ResponseFormatsTest {

        @Nested
        class DeflateTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deflate());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.deflate(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testAutoDeflate() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deflate());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deflate(server.baseUri()));

                try (CloseableHttpClient customHttpClient = HttpClients.createDefault()) {
                    sendRequest(customHttpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("origin", "headers", "method", "deflated"));

                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                        assertMethod(responseJson, "GET");
                        assertEquals(true, responseJson.get("deflated"));
                    });
                }
            }

            @Test
            @SuppressWarnings("resource")
            void testManualDeflate() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deflate());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deflate(server.baseUri()));

                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    HttpEntity responseEntity = response.getEntity();
                    assertNotNull(responseEntity);

                    String contentType = responseEntity.getContentType();
                    assertNotNull(contentType);
                    assertEquals("application/json", ContentType.parse(contentType).getMimeType());

                    assertEquals("deflate", responseEntity.getContentEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    try (InputStream inputStream = responseEntity.getContent();
                            InputStream deflaterInputStream = new InflaterInputStream(inputStream)) {

                        deflaterInputStream.transferTo(outputStream);
                    }
                    String json = outputStream.toString(UTF_8);
                    JSONObject responseJson = new JSONObject(json);

                    assertKeys(responseJson, Set.of("origin", "headers", "method", "deflated"));

                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertMethod(responseJson, "GET");
                    assertEquals(true, responseJson.get("deflated"));
                });
            }
        }

        @Nested
        class DenyTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deny());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.deny(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("deny.txt") String deny) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deny());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deny(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, deny);
                });
            }
        }

        @Nested
        class Utf8EncodingTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().utf8Encoding());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.utf8Encoding(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("UTF-8-demo.txt") @Encoding("UTF-8") String utf8Demo) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().utf8Encoding());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.utf8Encoding(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());
                    assertEntity(response, ContentType.TEXT_HTML, utf8Demo);
                });
            }
        }

        @Nested
        class GzipTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().gzip());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.gzip(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testAutoDecompress() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().gzip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.gzip(server.baseUri()));

                try (CloseableHttpClient customHttpClient = HttpClients.createDefault()) {
                    sendRequest(customHttpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("origin", "headers", "method", "gzipped"));

                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                        assertMethod(responseJson, "GET");
                        assertEquals(true, responseJson.get("gzipped"));
                    });
                }
            }

            @Test
            @SuppressWarnings("resource")
            void testManualDecompress() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().gzip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.gzip(server.baseUri()));

                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    HttpEntity responseEntity = response.getEntity();
                    assertNotNull(responseEntity);

                    String contentType = responseEntity.getContentType();
                    assertNotNull(contentType);
                    assertEquals("application/json", ContentType.parse(contentType).getMimeType());

                    assertEquals("gzip", responseEntity.getContentEncoding());

                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    try (InputStream inputStream = responseEntity.getContent();
                            InputStream gzipInputStream = new GZIPInputStream(inputStream)) {

                        gzipInputStream.transferTo(outputStream);
                    }
                    String json = outputStream.toString(UTF_8);
                    JSONObject responseJson = new JSONObject(json);

                    assertKeys(responseJson, Set.of("origin", "headers", "method", "gzipped"));

                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertMethod(responseJson, "GET");
                    assertEquals(true, responseJson.get("gzipped"));
                });
            }
        }

        @Nested
        class HtmlTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().html());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.html(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHtml(@TestResource("moby.html") String html) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().html());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.html(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());
                    assertEntity(response, ContentType.TEXT_HTML, html);
                });
            }
        }

        @Nested
        class JsonTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().json());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.json(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHtml(@TestResource("sample.json") String sampleJson) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().json());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.json(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    JSONObject expectedJson = new JSONObject(sampleJson);

                    assertThat(responseJson, jsonMatcher(expectedJson));
                });
            }
        }

        @Nested
        class RobotsTxtTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().robotsTxt());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.robotsTxt(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("robots.txt") String robotsTxt) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().robotsTxt());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.robotsTxt(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, robotsTxt);
                });
            }
        }

        @Nested
        class XmlTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().xml());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.xml(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("sample.xml") String sampleXml) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().xml());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.xml(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());
                    assertEntity(response, ContentType.APPLICATION_XML, sampleXml);
                });
            }
        }
    }

    @Nested
    class DynamicDataTest {

        @Nested
        class Base64Test {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().base64());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.base64(server.baseUri(), "SFRUUEJJTiBpcyBhd2Vzb21l"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testExampleBase64() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().base64());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(server.baseUri(), "SFRUUEJJTiBpcyBhd2Vzb21l"));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, "HTTPBIN is awesome");
                });
            }

            @Test
            void testBase64EncodedBinary() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().base64());

                byte[] data = new byte[100];
                new SecureRandom().nextBytes(data);
                String base64 = Base64.getUrlEncoder().encodeToString(data);

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(server.baseUri(), base64));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertArrayEquals(data, responseBody);
                });
            }

            @Test
            void testInvalidBase64() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().base64());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(server.baseUri(), "ABCDEFG,"));
                sendRequest(request, response -> {
                    assertEquals(400, response.getCode());

                    assertEntity(response, ContentType.TEXT_PLAIN, "Incorrect Base64 data try: SFRUUEJJTiBpcyBhd2Vzb21l");
                });
            }
        }

        @Nested
        class BytesTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bytes());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.bytes(server.baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testDefaultSeed(int n) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(server.baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertEquals(n, responseBody.length);
                });
            }

            @Test
            void testLimit() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(server.baseUri(), 102401));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertEquals(102400, responseBody.length);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testCustomSeed(int n) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(server.baseUri(), n, 0));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertEquals(n, responseBody.length);
                });
            }
        }

        @Nested
        class DelayTest {

            @Test
            void testUnsupportedMethod() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().delay());

                ClassicHttpRequest request = new HttpOptions(HttpBinUris.delay(server.baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(longs = { 0, 100, 200, 300 })
            void testDelay(long delayInMillis) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().delay());

                double delay = delayInMillis / 1000.0;

                ClassicHttpRequest request = new HttpGet(HttpBinUris.delay(server.baseUri(), delay));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    long end = System.nanoTime();
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                    assertFiles(responseJson, new JSONObject());

                    assertThat(TimeUnit.NANOSECONDS.toMillis(end - start), greaterThanOrEqualTo(delayInMillis));
                });
            }

            // Let's not test that the max of 10s is used through HTTP calls, instead test the static method separately

            @ParameterizedTest
            @CsvSource({
                    "0.00, 0",
                    "5.00, 5000",
                    "9.99, 9990",
                    "10.0, 10000",
                    "10.001, 10000"
            })
            void testDelayInMillis(BigDecimal delayInSeconds, long expected) {
                assertEquals(expected, HttpBinEndpoints.delayInMillis(delayInSeconds));
            }

            @Test
            void testInterruptedSleep() throws InterruptedException {
                AtomicBoolean interrupted = new AtomicBoolean();

                long start = System.nanoTime();

                Thread thread = new Thread(() -> {
                    HttpBinEndpoints.sleep(1000);
                    interrupted.set(Thread.currentThread().isInterrupted());
                });

                thread.start();
                thread.interrupt();
                thread.join();

                long end = System.nanoTime();

                assertTrue(interrupted.get());

                assertThat(end - start, lessThan(TimeUnit.MILLISECONDS.toNanos(1000)));
            }
        }

        @Nested
        class LinksTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().links());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.links(server.baseUri(), 3, 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testLinksWithOffsetInRange() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().links());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.links(server.baseUri(), 3, 1));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    String html = assertEntity(response, ContentType.TEXT_HTML);
                    assertEquals(
                            "<html><head><title>Links</title></head><body><a href='/links/3/0'>0</a> 1 <a href='/links/3/2'>2</a> </body></html>",
                            html);
                });
            }

            @Test
            void testLinksWithOffsetNotInRange() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().links());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.links(server.baseUri(), 2, 2));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    String html = assertEntity(response, ContentType.TEXT_HTML);
                    assertEquals(
                            "<html><head><title>Links</title></head><body><a href='/links/2/0'>0</a> <a href='/links/2/1'>1</a> </body></html>",
                            html);
                });
            }
        }

        @Nested
        class StreamTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().stream());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.stream(server.baseUri(), 3));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testStream() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().stream());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.stream(server.baseUri(), 3));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    String responseBody = assertEntity(response, ContentType.APPLICATION_JSON);
                    List<String> jsons = Pattern.compile("\n")
                            .splitAsStream(responseBody)
                            .toList();
                    assertEquals(3, jsons.size());

                    for (int i = 0; i < 3; i++) {
                        JSONObject responseJson = new JSONObject(jsons.get(i));

                        assertKeys(responseJson, Set.of("url", "args", "origin", "headers", "id"));

                        assertUrl(responseJson, request);
                        assertArgs(responseJson, new JSONObject());
                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                        assertEquals(i, responseJson.get("id"));
                    }
                });
            }
        }

        @Nested
        class UuidTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().uuid());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.uuid(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testUuid() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().uuid());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.uuid(server.baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("uuid"));

                    assertDoesNotThrow(() -> UUID.fromString(responseJson.getString("uuid")));
                });
            }

            @Test
            @SuppressWarnings("resource")
            void testManualDeflate() throws IOException {
                server.addEndpoint(HttpBinEndpoints.noPrefix().deflate());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deflate(server.baseUri()));

                try (CloseableHttpClient customHttpClient = HttpClients.custom()
                        .disableContentCompression()
                        .build()) {

                    sendRequest(customHttpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        HttpEntity responseEntity = response.getEntity();
                        assertNotNull(responseEntity);

                        String contentType = responseEntity.getContentType();
                        assertNotNull(contentType);
                        assertEquals("application/json", ContentType.parse(contentType).getMimeType());

                        assertEquals("deflate", responseEntity.getContentEncoding());

                        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                        try (InputStream inputStream = responseEntity.getContent();
                                InputStream deflaterInputStream = new InflaterInputStream(inputStream)) {

                            deflaterInputStream.transferTo(outputStream);
                        }
                        String json = outputStream.toString(UTF_8);
                        JSONObject responseJson = new JSONObject(json);

                        assertKeys(responseJson, Set.of("origin", "headers", "method", "deflated"));

                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", server.baseUri().getAuthority()));
                        assertMethod(responseJson, "GET");
                        assertEquals(true, responseJson.get("deflated"));
                    });
                }
            }
        }
    }

    @Nested
    class WithPrefixTest {

        // Only test GET again, and only the success flow

        @Test
        void testEmptyPrefix() throws IOException {
            server.addEndpoint(HttpBinEndpoints.withPrefix("").get());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.get(server.baseUri()));
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());
            });
        }

        @Test
        void testNonEmptyPrefix() throws IOException {
            server.addEndpoint(HttpBinEndpoints.withPrefix("/prefix").get());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.get(server.baseUri()));
            sendRequest(request, response -> {
                assertEquals(501, response.getCode());
            });

            request = new HttpGet(HttpBinUris.get(server.baseUri().resolve("/prefix")));
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());
            });
        }
    }
}
