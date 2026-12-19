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
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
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
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.math.BigDecimal;
import java.net.URI;
import java.security.SecureRandom;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
import org.apache.hc.client5.http.cookie.BasicCookieStore;
import org.apache.hc.client5.http.cookie.CookieStore;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.cookie.BasicClientCookie;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junitpioneer.jupiter.cartesian.CartesianTest;
import com.github.robtimus.junit.support.extension.testresource.Encoding;
import com.github.robtimus.junit.support.extension.testresource.ResourceLoader;
import com.github.robtimus.junit.support.extension.testresource.TestResource;
import com.github.robtimus.test.httpserver.Cookie;
import com.github.robtimus.test.httpserver.Header;
import com.github.robtimus.test.httpserver.Parameter;
import com.github.robtimus.test.httpserver.StatusCode;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris.DripOptions;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris.StreamBytesOptions;

@SuppressWarnings("nls")
class HttpBinEndpointsTest extends HttpBinTestBase {

    @Nested
    class HttpMethodsTest {

        @Nested
        class DeleteTest {

            @ParameterizedTest
            @ValueSource(strings = { "GET", "PATCH", "POST", "PUT" })
            void testNoDelete(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.delete());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.delete(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDelete() throws IOException {
                addEndpoint(HttpBinEndpoints.delete());

                ClassicHttpRequest request = new HttpDelete(HttpBinUris.delete(baseUri(), new Parameter("param", "value")));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject()
                            .put("param", "value"));
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.get());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.get(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testGet() throws IOException {
                addEndpoint(HttpBinEndpoints.get());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.get(baseUri(), new Parameter("param", "value")));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject()
                            .put("param", "value"));
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }
        }

        @Nested
        class PatchTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "GET", "POST", "PUT" })
            void testNoPatch(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.patch());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.patch(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPatch() throws IOException {
                addEndpoint(HttpBinEndpoints.patch());

                ClassicHttpRequest request = new HttpPatch(HttpBinUris.patch(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.post());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.post(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPost() throws IOException {
                addEndpoint(HttpBinEndpoints.post());

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.put());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.put(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPut() throws IOException {
                addEndpoint(HttpBinEndpoints.put());

                ClassicHttpRequest request = new HttpPut(HttpBinUris.put(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.basicAuth());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.basicAuth(baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testValidCredentials() throws IOException {
                addEndpoint(HttpBinEndpoints.basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(baseUri(), "test-user", "test-pass"));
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
                addEndpoint(HttpBinEndpoints.basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testInvalidCredentials() throws IOException {
                addEndpoint(HttpBinEndpoints.basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-passx".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBasicAuthorization() throws IOException {
                addEndpoint(HttpBinEndpoints.basicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.basicAuth(baseUri(), "test-user", "test-pass"));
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
                addEndpoint(HttpBinEndpoints.bearer());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.bearer(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testWithBearerToken() throws IOException {
                addEndpoint(HttpBinEndpoints.bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(baseUri()));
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
                addEndpoint(HttpBinEndpoints.bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(401, response.getCode());
                    assertHeader(response, "WWW-Authenticate", "Bearer");
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBearerAuthorization() throws IOException {
                addEndpoint(HttpBinEndpoints.bearer());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bearer(baseUri()));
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
                addEndpoint(HttpBinEndpoints.hiddenBasicAuth());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.hiddenBasicAuth(baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testValidCredentials() throws IOException {
                addEndpoint(HttpBinEndpoints.hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(baseUri(), "test-user", "test-pass"));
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
                addEndpoint(HttpBinEndpoints.hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(baseUri(), "test-user", "test-pass"));
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testInvalidCredentials() throws IOException {
                addEndpoint(HttpBinEndpoints.hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(baseUri(), "test-user", "test-pass"));
                request.addHeader("Authorization",
                                  "Basic " + Base64.getEncoder().encodeToString("test-user:test-passx".getBytes(UTF_8)));
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());
                    assertNoEntity(response);
                });
            }

            @Test
            void testNonBasicAuthorization() throws IOException {
                addEndpoint(HttpBinEndpoints.hiddenBasicAuth());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.hiddenBasicAuth(baseUri(), "test-user", "test-pass"));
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
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpOptions(HttpBinUris.status(baseUri(), 200));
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

            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.status(baseUri(), code));
            sendRequest(request, response -> {
                assertEquals(code, response.getCode());
                assertNoHeader(response, "Location");
                assertNoEntity(response);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 301, 302, 303, 305, 307 })
        void testRedirect(int code) throws IOException {
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), code));
            sendRequest(request, response -> {
                assertEquals(code, response.getCode());
                assertHeader(response, "Location", "/redirect/1");
                assertNoEntity(response);
            });
        }

        @Test
        void testUnauthorized() throws IOException {
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), StatusCode.UNAUTHORIZED));
            sendRequest(request, response -> {
                assertEquals(401, response.getCode());
                assertHeader(response, "WWW-Authenticate", "Basic realm=\"Fake Realm\"");
                assertNoEntity(response);
            });
        }

        @Test
        void testPaymentRequired() throws IOException {
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), StatusCode.PAYMENT_REQUIRED));
            sendRequest(request, response -> {
                assertEquals(402, response.getCode());
                assertHeader(response, "x-more-info", "http://vimeo.com/22053820");
                assertEntity(response, ContentType.TEXT_PLAIN, "Screw you, pay me!");
            });
        }

        @Test
        void testNotAcceptable() throws IOException {
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), StatusCode.NOT_ACCEPTABLE));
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
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), StatusCode.PROXY_AUTHENTICATION_REQUIRED));
            sendRequest(request, response -> {
                assertEquals(407, response.getCode());
                assertHeader(response, "Proxy-Authenticate", "Basic realm=\"Fake Realm\"");
                assertNoEntity(response);
            });
        }

        @Test
        void testImATeapot(@TestResource("teapot.txt") String teapot) throws IOException {
            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), 418));
            sendRequest(request, response -> {
                assertEquals(418, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN, teapot);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 0, 99, 600 })
        void testInvalidCode(int code) throws IOException {

            addEndpoint(HttpBinEndpoints.status());

            ClassicHttpRequest request = new HttpGet(HttpBinUris.status(baseUri(), code));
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
                addEndpoint(HttpBinEndpoints.headers());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.headers(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHeaders() throws IOException {
                addEndpoint(HttpBinEndpoints.headers());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.headers(baseUri()));
                request.addHeader("x-test", "1");
                request.addHeader("x-test", "2");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("headers"));

                    assertHeaders(responseJson, Map.of(
                            "Host", baseUri().getAuthority(),
                            "x-test", "1,2"));
                });
            }
        }

        @Nested
        class IpTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.ip());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.ip(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testIp() throws IOException {
                addEndpoint(HttpBinEndpoints.ip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.ip(baseUri()));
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
                addEndpoint(HttpBinEndpoints.userAgent());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.userAgent(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testWithUserAgent() throws IOException {
                addEndpoint(HttpBinEndpoints.userAgent());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.userAgent(baseUri()));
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
                addEndpoint(HttpBinEndpoints.userAgent());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.userAgent(baseUri()));
                // The default HTTP client always sends a user agent
                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .addRequestInterceptorLast((req, entity, context) -> req.removeHeaders("User-Agent"))
                        .build()) {

                    sendRequest(httpClient, request, response -> {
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
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.cache(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testNoCacheHeaders() throws IOException {
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "Last-Modified", dateHeaderValueMatcher(ZonedDateTime.now()));
                    assertHeader(response, "ETag", matchesRegex("[A-Za-z0-9]{32}"));

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @ParameterizedTest
            @ValueSource(strings = { "If-Modified-Since", "If-None-Match" })
            void testEmptyCacheHeader(String headerName) throws IOException {
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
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
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @Test
            void testNonEmptyIfModifiedSince() throws IOException {
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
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
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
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
                addEndpoint(HttpBinEndpoints.cacheControl());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.cacheControl(baseUri(), 0));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { Integer.MIN_VALUE, -1, 0, 3600, Integer.MAX_VALUE })
            void testCacheControl(int value) throws IOException {
                addEndpoint(HttpBinEndpoints.cacheControl());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cacheControl(baseUri(), value));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "Cache-Control", "public, max-age=" + value);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @Test
            void testNonEmptyIfModifiedSince() throws IOException {
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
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
                addEndpoint(HttpBinEndpoints.cache());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.cache(baseUri()));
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
                addEndpoint(HttpBinEndpoints.eTag());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.eTag(baseUri(), UUID.randomUUID().toString()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testETagInIfNoneMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-None-Match", "1234, " + eTag);
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    assertNoEntity(response);
                });
            }

            @Test
            void testWildcardIfNoneMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-None-Match", "*");
                sendRequest(request, response -> {
                    assertEquals(304, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    assertNoEntity(response);
                });
            }

            @Test
            void testETagNotInIfNoneMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-None-Match", "1234, W/\"\"");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @Test
            void testETagInIfMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-Match", "1234, " + eTag);
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @Test
            void testWildcardIfMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-Match", "*");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }

            @Test
            void testETagNotInIfMatch() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                request.addHeader("If-Match", "1234, W/\"\"");
                sendRequest(request, response -> {
                    assertEquals(412, response.getCode());

                    assertNoHeader(request, "ETag");

                    assertNoEntity(response);
                });
            }

            @Test
            void testNoMatchHeaders() throws IOException {
                addEndpoint(HttpBinEndpoints.eTag());

                String eTag = UUID.randomUUID().toString();

                ClassicHttpRequest request = new HttpGet(HttpBinUris.eTag(baseUri(), eTag));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", eTag);

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "origin", "headers"));

                    assertUrl(responseJson, request);
                    assertArgs(responseJson, new JSONObject());
                    assertOrigin(responseJson);
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                });
            }
        }

        @Nested
        class ResponseHeadersTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "PUT" })
            void testNoGetOrPost(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.responseHeaders());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.responseHeaders(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(strings = { "GET", "POST" })
            void testResponseHeaders(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.responseHeaders());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.responseHeaders(baseUri(),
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
                addEndpoint(HttpBinEndpoints.deflate());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.deflate(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testAutoDeflate() throws IOException {
                addEndpoint(HttpBinEndpoints.deflate());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deflate(baseUri()));

                // The default HTTP client disables automatic content compression
                try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("origin", "headers", "method", "deflated"));

                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                        assertMethod(responseJson, "GET");
                        assertEquals(true, responseJson.get("deflated"));
                    });
                }
            }

            @Test
            @SuppressWarnings("resource")
            void testManualDeflate() throws IOException {
                addEndpoint(HttpBinEndpoints.deflate());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deflate(baseUri()));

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
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.deny());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.deny(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("deny.txt") String deny) throws IOException {
                addEndpoint(HttpBinEndpoints.deny());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.deny(baseUri()));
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
                addEndpoint(HttpBinEndpoints.utf8Encoding());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.utf8Encoding(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("UTF-8-demo.txt") @Encoding("UTF-8") String utf8Demo) throws IOException {
                addEndpoint(HttpBinEndpoints.utf8Encoding());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.utf8Encoding(baseUri()));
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
                addEndpoint(HttpBinEndpoints.gzip());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.gzip(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testAutoDecompress() throws IOException {
                addEndpoint(HttpBinEndpoints.gzip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.gzip(baseUri()));

                // The default HTTP client disables automatic content compression
                try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("origin", "headers", "method", "gzipped"));

                        assertOrigin(responseJson);
                        assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                        assertMethod(responseJson, "GET");
                        assertEquals(true, responseJson.get("gzipped"));
                    });
                }
            }

            @Test
            @SuppressWarnings("resource")
            void testManualDecompress() throws IOException {
                addEndpoint(HttpBinEndpoints.gzip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.gzip(baseUri()));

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
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.html());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.html(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHtml(@TestResource("moby.html") String html) throws IOException {
                addEndpoint(HttpBinEndpoints.html());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.html(baseUri()));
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
                addEndpoint(HttpBinEndpoints.json());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.json(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testHtml(@TestResource("sample.json") String sampleJson) throws IOException {
                addEndpoint(HttpBinEndpoints.json());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.json(baseUri()));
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
                addEndpoint(HttpBinEndpoints.robotsTxt());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.robotsTxt(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("robots.txt") String robotsTxt) throws IOException {
                addEndpoint(HttpBinEndpoints.robotsTxt());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.robotsTxt(baseUri()));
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
                addEndpoint(HttpBinEndpoints.xml());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.xml(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeny(@TestResource("sample.xml") String sampleXml) throws IOException {
                addEndpoint(HttpBinEndpoints.xml());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.xml(baseUri()));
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
                addEndpoint(HttpBinEndpoints.base64());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.base64(baseUri(), "SFRUUEJJTiBpcyBhd2Vzb21l"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testExampleBase64() throws IOException {
                addEndpoint(HttpBinEndpoints.base64());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(baseUri(), "SFRUUEJJTiBpcyBhd2Vzb21l"));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, "HTTPBIN is awesome");
                });
            }

            @Test
            void testBase64EncodedBinary() throws IOException {
                addEndpoint(HttpBinEndpoints.base64());

                byte[] data = new byte[100];
                new SecureRandom().nextBytes(data);
                String base64 = Base64.getUrlEncoder().encodeToString(data);

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(baseUri(), base64));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertArrayEquals(data, responseBody);
                });
            }

            @Test
            void testInvalidBase64() throws IOException {
                addEndpoint(HttpBinEndpoints.base64());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.base64(baseUri(), "ABCDEFG,"));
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
                addEndpoint(HttpBinEndpoints.bytes());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.bytes(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testDefaultSeed(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertEquals(n, responseBody.length);
                });
            }

            @Test
            void testLimit() throws IOException {
                addEndpoint(HttpBinEndpoints.bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(baseUri(), 102401));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM);
                    assertEquals(102400, responseBody.length);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testCustomSeed(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.bytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.bytes(baseUri(), n, 0));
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
                addEndpoint(HttpBinEndpoints.delay());

                ClassicHttpRequest request = new HttpOptions(HttpBinUris.delay(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(longs = { 0, 100, 200, 300 })
            void testDelay(long delayInMillis) throws IOException {
                addEndpoint(HttpBinEndpoints.delay());

                double delay = delayInMillis / 1000.0;

                ClassicHttpRequest request = new HttpGet(HttpBinUris.delay(baseUri(), delay));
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
                    assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
        }

        @Nested
        class DripTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.drip(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testInvalidNumBytes() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri(), new DripOptions().withNumBytes(0)));
                sendRequest(request, response -> {
                    assertEquals(400, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "number of bytes must be positive");
                });
            }

            @Test
            void testDefaultOptions() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri()));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    List<ArrivedByte> arrivedBytes = ArrivedByte.capture(response, start);

                    assertThat(arrivedBytes, hasSize(10));

                    ArrivedByte.assertNoDelay(arrivedBytes);
                    ArrivedByte.assertDrip(arrivedBytes, 2000);
                });
            }

            @Test
            void testCustomDelay() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri(), new DripOptions().withDelay(0.5)));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    List<ArrivedByte> arrivedBytes = ArrivedByte.capture(response, start);

                    assertThat(arrivedBytes, hasSize(10));

                    ArrivedByte.assertDelay(arrivedBytes, 500);
                    ArrivedByte.assertDrip(arrivedBytes, 2000);
                });
            }

            @Test
            void testCustomNumBytes() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri(), new DripOptions().withNumBytes(1)));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    List<ArrivedByte> arrivedBytes = ArrivedByte.capture(response, start);

                    assertThat(arrivedBytes, hasSize(1));

                    ArrivedByte.assertNoDelay(arrivedBytes);
                });
            }

            @Test
            void testCustomCode() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri(), new DripOptions().withCode(400)));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    assertEquals(400, response.getCode());

                    List<ArrivedByte> arrivedBytes = ArrivedByte.capture(response, start);

                    assertThat(arrivedBytes, hasSize(10));

                    ArrivedByte.assertNoDelay(arrivedBytes);
                    ArrivedByte.assertDrip(arrivedBytes, 2000);
                });
            }

            @Test
            void testCustomDuration() throws IOException {
                addEndpoint(HttpBinEndpoints.drip());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.drip(baseUri(), new DripOptions().withDuration(1)));
                long start = System.nanoTime();
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    List<ArrivedByte> arrivedBytes = ArrivedByte.capture(response, start);

                    assertThat(arrivedBytes, hasSize(10));

                    ArrivedByte.assertNoDelay(arrivedBytes);
                    ArrivedByte.assertDrip(arrivedBytes, 1000);
                });
            }

            record ArrivedByte(int value, long time) {

                @SuppressWarnings("resource")
                static List<ArrivedByte> capture(ClassicHttpResponse response, long startNanos) throws IOException {
                    List<ArrivedByte> arrivedBytes = new ArrayList<>();
                    HttpEntity entity = response.getEntity();
                    try (InputStream inputStream = entity.getContent()) {
                        int b;
                        while ((b = inputStream.read()) != -1) {
                            arrivedBytes.add(new ArrivedByte(b, System.nanoTime() - startNanos));
                        }
                    }
                    return arrivedBytes;
                }

                static void assertNoDelay(List<ArrivedByte> arrivedBytes) {
                    assertThat(arrivedBytes.get(0).time, lessThanOrEqualTo(TimeUnit.MILLISECONDS.toNanos(100)));
                }

                static void assertDelay(List<ArrivedByte> arrivedBytes, int delayInMillis) {
                    assertThat(arrivedBytes.get(0).time, greaterThanOrEqualTo(TimeUnit.MILLISECONDS.toNanos(delayInMillis)));
                }

                static void assertDrip(List<ArrivedByte> arrivedBytes, long durationInMillis) {
                    long interval = TimeUnit.MILLISECONDS.toNanos(durationInMillis) / arrivedBytes.size();
                    long skew = interval / 50L;
                    for (int i = 1; i < 10; i++) {
                        assertThat(arrivedBytes.get(i).time - arrivedBytes.get(i - 1).time, greaterThanOrEqualTo(interval - skew));
                    }
                }
            }
        }

        @Nested
        class LinksTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.links());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.links(baseUri(), 3, 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testLinksWithOffsetInRange() throws IOException {
                addEndpoint(HttpBinEndpoints.links());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.links(baseUri(), 3, 1));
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
                addEndpoint(HttpBinEndpoints.links());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.links(baseUri(), 2, 2));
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
        class RangeTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.range());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.range(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 102401 })
            void testInvalidNumBytes(int numBytes) throws IOException {
                addEndpoint(HttpBinEndpoints.range());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                sendRequest(request, response -> {
                    assertEquals(404, response.getCode());

                    assertHeader(response, "ETag", "range" + numBytes);
                    assertHeader(response, "Accept-Ranges", "bytes");

                    assertEntity(response, ContentType.TEXT_PLAIN, "number of bytes must be in the range (0, 102400]");
                });
            }

            @Nested
            class DefaultOptionsTest {

                @ParameterizedTest
                @ValueSource(ints = { 1, 10, 102400 })
                void testNoRequestedRange(int numBytes) throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 0-%d/%d".formatted(numBytes - 1, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes, 0));
                    });
                }

                @ParameterizedTest
                @ValueSource(strings = { "0-100", "bytes=100-99", "bytes=100-", "bytes=100-101", "bytes=0-100" })
                void testInvalidRange(String range) throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", range);
                    sendRequest(request, response -> {
                        assertEquals(416, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes */" + numBytes);

                        assertNoEntity(response);
                    });
                }

                @ParameterizedTest
                @ValueSource(ints = { 1, 10, 102400 })
                void testFullRange(int numBytes) throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=0-%d".formatted(numBytes - 1));
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 0-%d/%d".formatted(numBytes - 1, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes, 0));
                    });
                }

                @Test
                void testSubRange() throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=%d-%d".formatted(10, numBytes - 11));
                    sendRequest(request, response -> {
                        assertEquals(206, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 10-%d/%d".formatted(numBytes - 11, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes - 20, 10));
                    });
                }

                @Test
                void testFirstTen() throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=0-9");
                    sendRequest(request, response -> {
                        assertEquals(206, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 0-9/%d".formatted(numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(10, 0));
                    });
                }

                @Test
                void testAllButFirstTen() throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=10-%d".formatted(numBytes - 1));
                    sendRequest(request, response -> {
                        assertEquals(206, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 10-%d/%d".formatted(numBytes - 1, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes - 10, 10));
                    });
                }

                @Test
                void testLastTen() throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=-10");
                    sendRequest(request, response -> {
                        assertEquals(206, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes %d-%d/%d".formatted(numBytes - 10, numBytes - 1, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(10, numBytes - 10));
                    });
                }

                @Test
                void testFinalMoreThanNumBytes() throws IOException {
                    addEndpoint(HttpBinEndpoints.range());

                    int numBytes = 100;

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes));
                    request.addHeader("Range", "bytes=-%d".formatted(numBytes + 10));
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        assertHeader(response, "ETag", "range" + numBytes);
                        assertHeader(response, "Accept-Ranges", "bytes");
                        assertHeader(response, "Content-Range", "bytes 0-%d/%d".formatted(numBytes - 1, numBytes));

                        assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes, 0));
                    });
                }
            }

            @ParameterizedTest
            @ValueSource(ints = { 1, 10, 102400 })
            void testCustomChunkSize(int numBytes) throws IOException {
                addEndpoint(HttpBinEndpoints.range());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.range(baseUri(), numBytes, 10));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    assertHeader(response, "ETag", "range" + numBytes);
                    assertHeader(response, "Accept-Ranges", "bytes");
                    assertHeader(response, "Content-Range", "bytes 0-%d/%d".formatted(numBytes - 1, numBytes));

                    assertEntity(response, ContentType.APPLICATION_OCTET_STREAM, expectedContent(numBytes, 0));
                });
            }

            // Let's not test that long max durations are used through HTTP calls, instead test the static method separately

            private String expectedContent(int length, int firstBytePosition) {
                char[] content = new char[length];
                for (int i = 0, j = firstBytePosition; i < length; i++, j++) {
                    content[i] = (char) ('A' + j % 26);
                }
                return new String(content);
            }
        }

        @Nested
        class StreamBytesTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.streamBytes());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.streamBytes(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testDefaultOptions(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.streamBytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.streamBytes(baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM,
                            entity -> assertTrue(entity.isChunked()));

                    assertEquals(n, responseBody.length);
                });
            }

            @Test
            void testLimit() throws IOException {
                addEndpoint(HttpBinEndpoints.streamBytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.streamBytes(baseUri(), 102401));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM,
                            entity -> assertTrue(entity.isChunked()));
                    assertEquals(102400, responseBody.length);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testCustomSeed(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.streamBytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.streamBytes(baseUri(), n, new StreamBytesOptions().withSeed(0)));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM,
                            entity -> assertTrue(entity.isChunked()));
                    assertEquals(n, responseBody.length);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 0, 10, 102400 })
            void testCustomChunkSize(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.streamBytes());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.streamBytes(baseUri(), n, new StreamBytesOptions().withChunkSize(10)));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] responseBody = assertBinaryEntity(response, ContentType.APPLICATION_OCTET_STREAM,
                            entity -> assertTrue(entity.isChunked()));
                    assertEquals(n, responseBody.length);
                });
            }
        }

        @Nested
        class StreamTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.stream());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.stream(baseUri(), 3));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testStream() throws IOException {
                addEndpoint(HttpBinEndpoints.stream());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.stream(baseUri(), 3));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    String responseBody = assertEntity(response, ContentType.APPLICATION_JSON, entity -> assertTrue(entity.isChunked()));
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
                        assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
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
                addEndpoint(HttpBinEndpoints.uuid());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.uuid(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testUuid() throws IOException {
                addEndpoint(HttpBinEndpoints.uuid());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.uuid(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("uuid"));

                    assertDoesNotThrow(() -> UUID.fromString(responseJson.getString("uuid")));
                });
            }
        }
    }

    @Nested
    class CookiesTest {

        @Nested
        class GetCookiesTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.cookies());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.cookies(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testGetCookies() throws IOException {
                addEndpoint(HttpBinEndpoints.cookies());

                CookieStore cookieStore = new BasicCookieStore();
                addCookie(cookieStore, "cookie1", "value1");
                addCookie(cookieStore, "cookie2", "value2");
                addCookie(cookieStore, "cookie3", "");
                addCookie(cookieStore, "COOKIE1", "VALUE1");
                addCookie(cookieStore, "__utmz", "utmz-value");
                addCookie(cookieStore, "__utma", "utma-value");
                addCookie(cookieStore, "__utmb", "utmb-value");

                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setDefaultCookieStore(cookieStore)
                        .build()) {

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.cookies(baseUri()));
                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("cookies"));

                        assertThat(responseJson, jsonMatcher(new JSONObject()
                                .put("cookies", new JSONObject()
                                        .put("cookie1", "value1")
                                        .put("cookie2", "value2")
                                        .put("cookie3", "")
                                        .put("COOKIE1", "VALUE1"))));
                    });
                }
            }

            @Test
            void testShowEnv() throws IOException {
                addEndpoint(HttpBinEndpoints.cookies());

                CookieStore cookieStore = new BasicCookieStore();
                addCookie(cookieStore, "cookie1", "value1");
                addCookie(cookieStore, "cookie2", "value2");
                addCookie(cookieStore, "cookie3", "");
                addCookie(cookieStore, "COOKIE1", "VALUE1");
                addCookie(cookieStore, "__utmz", "utmz-value");
                addCookie(cookieStore, "__utma", "utma-value");
                addCookie(cookieStore, "__utmb", "utmb-value");

                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setDefaultCookieStore(cookieStore)
                        .build()) {

                    ClassicHttpRequest request = new HttpGet(URI.create(HttpBinUris.cookies(baseUri()) + "?show_env"));
                    sendRequest(httpClient, request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("cookies"));

                        assertThat(responseJson, jsonMatcher(new JSONObject()
                                .put("cookies", new JSONObject()
                                        .put("cookie1", "value1")
                                        .put("cookie2", "value2")
                                        .put("cookie3", "")
                                        .put("COOKIE1", "VALUE1")
                                        .put("__utmz", "utmz-value")
                                        .put("__utma", "utma-value")
                                        .put("__utmb", "utmb-value"))));
                    });
                }
            }
        }

        @Nested
        class DeleteCookiesTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.deleteCookies());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.deleteCookies(baseUri(), Set.of()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testDeleteCookies() throws IOException {
                addEndpoint(HttpBinEndpoints.deleteCookies());

                CookieStore cookieStore = new BasicCookieStore();
                addCookie(cookieStore, "cookie1", "value1");
                addCookie(cookieStore, "cookie2", "value2");
                addCookie(cookieStore, "cookie3", "");
                addCookie(cookieStore, "COOKIE1", "VALUE1");
                addCookie(cookieStore, "__utmz", "utmz-value");
                addCookie(cookieStore, "__utma", "utma-value");
                addCookie(cookieStore, "__utmb", "utmb-value");

                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setDefaultCookieStore(cookieStore)
                        .disableRedirectHandling()
                        .build()) {

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.deleteCookies(baseUri(), Set.of(
                            "cookie2",
                            "COOKIE1",
                            "__utma",
                            "__utmb")));
                    sendRequest(httpClient, request, response -> {
                        assertEquals(302, response.getCode());

                        assertHeader(response, "Location", "/cookies");

                        assertNoEntity(response);

                        assertThat(cookieStore.getCookies(), containsInAnyOrder(List.of(
                                cookieMatcher(createCookie("cookie1", "value1", null)),
                                cookieMatcher(createCookie("cookie3", "", null)),
                                cookieMatcher(createCookie("__utmz", "utmz-value", null)))));
                    });
                }
            }
        }

        @Nested
        class SetCookiesTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.setCookies());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.setCookies(baseUri(), Map.of()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSetCookies() throws IOException {
                addEndpoint(HttpBinEndpoints.setCookies());

                CookieStore cookieStore = new BasicCookieStore();
                addCookie(cookieStore, "cookie1", "value1");
                addCookie(cookieStore, "cookie2", "value2");
                addCookie(cookieStore, "cookie3", "");
                addCookie(cookieStore, "COOKIE1", "VALUE1");

                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setDefaultCookieStore(cookieStore)
                        .disableRedirectHandling()
                        .build()) {

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.setCookies(baseUri(), Map.of(
                            "cookie2", "value2a",
                            "cookie3", "value3",
                            "cookie4", "")));
                    sendRequest(httpClient, request, response -> {
                        assertEquals(302, response.getCode());

                        assertHeader(response, "Location", "/cookies");

                        assertNoEntity(response);

                        assertThat(cookieStore.getCookies(), containsInAnyOrder(List.of(
                                cookieMatcher(createCookie("cookie1", "value1", null)),
                                cookieMatcher(createCookie("cookie2", "value2a", "/")),
                                cookieMatcher(createCookie("cookie3", "value3", "/")),
                                cookieMatcher(createCookie("cookie4", "", "/")),
                                cookieMatcher(createCookie("COOKIE1", "VALUE1", null)))));
                    });
                }
            }
        }

        @Nested
        class SetCookieTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.setCookie());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.setCookie(baseUri(), "cookie", "value"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSetCookie() throws IOException {
                addEndpoint(HttpBinEndpoints.setCookie());

                CookieStore cookieStore = new BasicCookieStore();
                addCookie(cookieStore, "cookie1", "value1");
                addCookie(cookieStore, "cookie2", "value2");
                addCookie(cookieStore, "cookie3", "");
                addCookie(cookieStore, "COOKIE1", "VALUE1");

                try (CloseableHttpClient httpClient = HttpClients.custom()
                        .setDefaultCookieStore(cookieStore)
                        .disableRedirectHandling()
                        .build()) {

                    ClassicHttpRequest request = new HttpGet(HttpBinUris.setCookie(baseUri(), "cookie2", "value2a"));
                    sendRequest(httpClient, request, response -> {
                        assertEquals(302, response.getCode());

                        assertHeader(response, "Location", "/cookies");

                        assertNoEntity(response);

                        assertThat(cookieStore.getCookies(), containsInAnyOrder(List.of(
                                cookieMatcher(createCookie("cookie1", "value1", null)),
                                cookieMatcher(createCookie("cookie2", "value2a", "/")),
                                cookieMatcher(createCookie("cookie3", "", null)),
                                cookieMatcher(createCookie("COOKIE1", "VALUE1", null)))));
                    });
                }
            }
        }

        private void addCookie(CookieStore cookieStore, String name, String value) {
            BasicClientCookie cookie = new BasicClientCookie(name, value);
            cookie.setDomain(baseUri().getHost());
            cookieStore.addCookie(cookie);
        }

        private Cookie.Builder createCookie(String name, String value, String path) {
            return Cookie.builder(name, value)
                    .withDomain(baseUri().getHost())
                    .withPath(path)
                    .withSecure(false)
                    .withHttpOnly(false);
        }
    }

    @Nested
    @TestResource.Loader(LocalResourceLoader.class)
    class ImagesTest {

        @Nested
        class ImageTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.image(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testNoAccept(@PngImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_PNG);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testAcceptWebp(@WebpImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/webp");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_WEBP);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testAcceptSvg(@SvgImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/svg+xml");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_SVG);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testAcceptJpeg(@JpegImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/jpeg");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_JPEG);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testAcceptPng(@PngImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/png");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_PNG);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testAcceptAllImages(@PngImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/*");
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_PNG);
                    assertArrayEquals(image, content);
                });
            }

            @Test
            void testNotAcceptable() throws IOException {
                addEndpoint(HttpBinEndpoints.image());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.image(baseUri()));
                request.addHeader("Accept", "image/bmp");
                sendRequest(request, response -> {
                    assertEquals(406, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);
                    assertThat(responseJson, jsonMatcher(new JSONObject()
                            .put("message", "Client did not request a supported media type.")
                            .put("accept", new JSONArray()
                                    .put("image/webp")
                                    .put("image/svg+xml")
                                    .put("image/jpeg")
                                    .put("image/png")
                                    .put("image/*"))));
                });
            }
        }

        @Nested
        class JpegImageTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.jpegImage());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.jpegImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testJpegImage(@JpegImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.jpegImage());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.jpegImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_JPEG);
                    assertArrayEquals(image, content);
                });
            }
        }

        @Nested
        class PngImageTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.pngImage());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.pngImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testPngImage(@PngImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.pngImage());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.pngImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_PNG);
                    assertArrayEquals(image, content);
                });
            }
        }

        @Nested
        class SvgImageTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.svgImage());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.svgImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSvgImage(@SvgImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.svgImage());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.svgImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_SVG);
                    assertArrayEquals(image, content);
                });
            }
        }

        @Nested
        class WebpImageTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.webpImage());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.webpImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testWebpImage(@WebpImageResource byte[] image) throws IOException {
                addEndpoint(HttpBinEndpoints.webpImage());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.webpImage(baseUri()));
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    byte[] content = assertBinaryEntity(response, ContentType.IMAGE_WEBP);
                    assertArrayEquals(image, content);
                });
            }
        }

        @Target(ElementType.PARAMETER)
        @Retention(RetentionPolicy.RUNTIME)
        @TestResource("images/jackal.jpg")
        @interface JpegImageResource {
            // No content necessary
        }

        @Target(ElementType.PARAMETER)
        @Retention(RetentionPolicy.RUNTIME)
        @TestResource("images/pig_icon.png")
        @interface PngImageResource {
            // No content necessary
        }

        @Target(ElementType.PARAMETER)
        @Retention(RetentionPolicy.RUNTIME)
        @TestResource("images/svg_logo.svg")
        @interface SvgImageResource {
            // No content necessary
        }

        @Target(ElementType.PARAMETER)
        @Retention(RetentionPolicy.RUNTIME)
        @TestResource("images/wolf_1.webp")
        @interface WebpImageResource {
            // No content necessary
        }
    }

    @Nested
    class RedirectsTest {

        @Nested
        class AbsoluteRedirectTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.absoluteRedirect());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.absoluteRedirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSingleRedirect() throws IOException {
                addEndpoint(HttpBinEndpoints.absoluteRedirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.absoluteRedirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", baseUri() + "/get");

                    assertNoEntity(response);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 2, 5, 10 })
            void testMultipleRedirects(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.absoluteRedirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.absoluteRedirect(baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", baseUri() + "/absolute-redirect/" + (n - 1));

                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class RedirectToTest {

            @Test
            void testUnsupportedMethod() throws IOException {
                addEndpoint(HttpBinEndpoints.redirectTo());

                ClassicHttpRequest request = new HttpOptions(HttpBinUris.redirectTo(baseUri(), baseUri() + "/status/200"));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Nested
            class WithDefaultStatusCodeTest {

                @ParameterizedTest
                @ValueSource(strings = { "DELETE", "GET", "PATCH", "POST", "PUT" })
                void testUsingQueryParameters(String method) throws IOException {
                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri(), url));
                    sendRequest(request, response -> {
                        assertEquals(302, response.getCode());

                        assertHeader(response, "Location", url);

                        assertNoEntity(response);
                    });
                }

                @ParameterizedTest
                @ValueSource(strings = { "PATCH", "POST", "PUT" })
                void testUsingFormPost(String method) throws IOException {
                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri()));
                    List<NameValuePair> parameters = List.of(new BasicNameValuePair("url", url));
                    try (HttpEntity entity = new UrlEncodedFormEntity(parameters)) {
                        request.setEntity(entity);

                        sendRequest(request, response -> {
                            assertEquals(302, response.getCode());

                            assertHeader(response, "Location", url);

                            assertNoEntity(response);
                        });
                    }
                }
            }

            @Nested
            class WithCustomStatusCodeInRangeTest {

                @ParameterizedTest
                @ValueSource(strings = { "DELETE", "GET", "PATCH", "POST", "PUT" })
                void testUsingQueryParameters(String method) throws IOException {
                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri(), url, 301));
                    sendRequest(request, response -> {
                        assertEquals(301, response.getCode());

                        assertHeader(response, "Location", url);

                        assertNoEntity(response);
                    });
                }

                @ParameterizedTest
                @ValueSource(strings = { "PATCH", "POST", "PUT" })
                void testUsingFormPost(String method) throws IOException {
                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri()));
                    List<NameValuePair> parameters = List.of(new BasicNameValuePair("url", url), new BasicNameValuePair("status_code", "301"));
                    try (HttpEntity entity = new UrlEncodedFormEntity(parameters)) {
                        request.setEntity(entity);

                        sendRequest(request, response -> {
                            assertEquals(301, response.getCode());

                            assertHeader(response, "Location", url);

                            assertNoEntity(response);
                        });
                    }
                }
            }

            @Nested
            class WithCustomStatusCodeNotInRangeTest {

                @CartesianTest
                void testUsingQueryParameters(
                        @CartesianTest.Values(strings = { "DELETE", "GET", "PATCH", "POST", "PUT" }) String method,
                        @CartesianTest.Values(ints = { 299, 400 }) int statusCode) throws IOException {

                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri(), url, statusCode));
                    sendRequest(request, response -> {
                        assertEquals(302, response.getCode());

                        assertHeader(response, "Location", url);

                        assertNoEntity(response);
                    });
                }

                @CartesianTest
                void testUsingFormPost(
                        @CartesianTest.Values(strings = { "DELETE", "GET", "PATCH", "POST", "PUT" }) String method,
                        @CartesianTest.Values(strings = { "299", "400" }) String statusCode) throws IOException {

                    addEndpoint(HttpBinEndpoints.redirectTo());

                    String url = baseUri() + "/status/200";

                    ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirectTo(baseUri()));
                    List<NameValuePair> parameters = List.of(new BasicNameValuePair("url", url), new BasicNameValuePair("status_code", statusCode));
                    try (HttpEntity entity = new UrlEncodedFormEntity(parameters)) {
                        request.setEntity(entity);

                        sendRequest(request, response -> {
                            assertEquals(302, response.getCode());

                            assertHeader(response, "Location", url);

                            assertNoEntity(response);
                        });
                    }
                }
            }
        }

        @Nested
        class RedirectTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.redirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSingleDefaultRedirect() throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/get");

                    assertNoEntity(response);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 2, 5, 10 })
            void testMultipleDefaultRedirects(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/relative-redirect/" + (n - 1));

                    assertNoEntity(response);
                });
            }

            @Test
            void testSingleRelativeRedirect() throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), 1, false));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/get");

                    assertNoEntity(response);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 2, 5, 10 })
            void testMultipleRelativeRedirects(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), n, false));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/relative-redirect/" + (n - 1));

                    assertNoEntity(response);
                });
            }

            @Test
            void testSingleAbsoluteRedirect() throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), 1, true));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", baseUri() + "/get");

                    assertNoEntity(response);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 2, 5, 10 })
            void testMultipleAbsoluteRedirects(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.redirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.redirect(baseUri(), n, true));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", baseUri() + "/absolute-redirect/" + (n - 1));

                    assertNoEntity(response);
                });
            }
        }

        @Nested
        class RelativeRedirectTest {

            @ParameterizedTest
            @ValueSource(strings = { "DELETE", "PATCH", "POST", "PUT" })
            void testNoGet(String method) throws IOException {
                addEndpoint(HttpBinEndpoints.relativeRedirect());

                ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.relativeRedirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                });
            }

            @Test
            void testSingleRedirect() throws IOException {
                addEndpoint(HttpBinEndpoints.relativeRedirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.relativeRedirect(baseUri(), 1));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/get");

                    assertNoEntity(response);
                });
            }

            @ParameterizedTest
            @ValueSource(ints = { 2, 5, 10 })
            void testMultipleRedirects(int n) throws IOException {
                addEndpoint(HttpBinEndpoints.relativeRedirect());

                ClassicHttpRequest request = new HttpGet(HttpBinUris.relativeRedirect(baseUri(), n));
                sendRequest(request, response -> {
                    assertEquals(302, response.getCode());

                    assertHeader(response, "Location", "/relative-redirect/" + (n - 1));

                    assertNoEntity(response);
                });
            }
        }
    }

    @Nested
    class AnythingTest {

        @Test
        void testUnsupportedMethod() throws IOException {
            addEndpoint(HttpBinEndpoints.anything());

            ClassicHttpRequest request = new HttpOptions(HttpBinUris.anything(baseUri()));
            sendRequest(request, response -> {
                assertEquals(405, response.getCode());
                assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
            });
        }

        @ParameterizedTest
        @ValueSource(strings = { "DELETE", "GET", "PATCH", "POST", "DELETE" })
        void testWithoutPathSuffix(String method) throws IOException {
            addEndpoint(HttpBinEndpoints.anything());

            ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.anything(baseUri(),
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    new Parameter("param3", ""),
                    new Parameter("param4", null),
                    new Parameter("param2", "value2a")));
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                JSONObject responseJson = assertJsonEntity(response);

                assertKeys(responseJson, Set.of("url", "args", "headers", "origin", "method", "form", "data", "files", "json"));

                assertUrl(responseJson, request);
                assertArgs(responseJson, new JSONObject()
                        .put("param1", "value1")
                        .put("param2", new JSONArray()
                                .put("value2")
                                .put("value2a"))
                        .put("param3", "")
                        .put("param4", ""));
                assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                assertOrigin(responseJson);
                assertMethod(responseJson, method);
                assertForm(responseJson, new JSONObject());
                assertData(responseJson, "");
                assertFiles(responseJson, new JSONObject());
                assertJson(responseJson, null);
            });
        }

        @ParameterizedTest
        @ValueSource(strings = { "DELETE", "GET", "PATCH", "POST", "DELETE" })
        void testWithPathSuffix(String method) throws IOException {
            addEndpoint(HttpBinEndpoints.anything());

            ClassicHttpRequest request = new HttpUriRequestBase(method, HttpBinUris.anything(baseUri(), "suffix/parts",
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    new Parameter("param3", ""),
                    new Parameter("param4", null),
                    new Parameter("param2", "value2a")));
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                JSONObject responseJson = assertJsonEntity(response);

                assertKeys(responseJson, Set.of("url", "args", "headers", "origin", "method", "form", "data", "files", "json"));

                assertUrl(responseJson, request);
                assertThat(responseJson.getString("url"),
                        endsWith("/anything/suffix/parts?param1=value1&param2=value2&param3=&param4&param2=value2a"));
                assertArgs(responseJson, new JSONObject()
                        .put("param1", "value1")
                        .put("param2", new JSONArray()
                                .put("value2")
                                .put("value2a"))
                        .put("param3", "")
                        .put("param4", ""));
                assertHeaders(responseJson, Map.of("Host", baseUri().getAuthority()));
                assertOrigin(responseJson);
                assertMethod(responseJson, method);
                assertForm(responseJson, new JSONObject());
                assertData(responseJson, "");
                assertFiles(responseJson, new JSONObject());
                assertJson(responseJson, null);
            });
        }
    }

    @Test
    void testInterruptedSleep() throws InterruptedException {
        AtomicBoolean interrupted = new AtomicBoolean();

        long start = System.nanoTime();

        CountDownLatch latch = new CountDownLatch(1);

        Thread thread = new Thread(() -> {
            latch.countDown();
            HttpBinEndpoints.sleepNanos(TimeUnit.SECONDS.toNanos(1));
            interrupted.set(Thread.currentThread().isInterrupted());
        });

        thread.start();
        latch.await();
        thread.interrupt();
        thread.join();

        long end = System.nanoTime();

        assertTrue(interrupted.get());

        assertThat(end - start, lessThan(TimeUnit.MILLISECONDS.toNanos(1000)));
    }

    private static final class LocalResourceLoader implements ResourceLoader {

        @Override
        public InputStream loadResource(Class<?> c, String path) {
            return c.getResourceAsStream(path);
        }
    }
}
