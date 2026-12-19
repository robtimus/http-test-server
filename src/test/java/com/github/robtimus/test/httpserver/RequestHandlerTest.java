/*
 * RequestHandlerTest.java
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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.security.Principal;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.apache.hc.client5.http.auth.BasicUserPrincipal;
import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicHttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.support.ParameterDeclarations;
import com.github.robtimus.test.httpserver.RequestHandler.SwitchBuilder;
import com.github.robtimus.test.httpserver.auth.BasicChallenge;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

@SuppressWarnings("nls")
class RequestHandlerTest extends HttpTestServerTestBase {

    @Nested
    class RequireAuthorizationTest {

        @Test
        void testAuthorizationMissing() throws IOException {
            RequestHandler handler = mock(RequestHandler.class);

            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
            addEndpoint(".*", RequestHandler.requireAuthorization(authenticator, handler));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(401, response.getCode());
                assertHeader(response, "WWW-Authenticate", "Basic realm=\"test\"");
                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unauthorized");
            });

            verifyNoInteractions(handler);
        }

        @Test
        void testValidAuthorization() throws IOException {
            FailureCaptor failureCaptor = FailureCaptor.create();
            RequestHandler handler = spyHandler(failureCaptor.captureFailure((request, response) -> {
                assertEquals(Optional.of("test-user"), request.principal().map(Principal::getName));
                assertEquals(Optional.empty(), request.principal(BasicUserPrincipal.class));
            }));

            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
            addEndpoint(".*", RequestHandler.requireAuthorization(authenticator, handler));

            ClassicHttpRequest request = new HttpGet(baseUri());
            request.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
            sendRequest(request, response -> {
                failureCaptor.throwFailure();

                assertEquals(200, response.getCode());
                assertNoHeader(response, "WWW-Authenticate");
            });

            verify(handler).handle(any(), any());
            verifyNoMoreInteractions(handler);
        }

        @Test
        void testOptionalAuthorization() throws IOException {
            FailureCaptor failureCaptor = FailureCaptor.create();
            RequestHandler handler = spyHandler(failureCaptor.captureFailure((request, response) -> {
                assertEquals(Optional.empty(), request.principal());
                assertEquals(Optional.empty(), request.principal(BasicUserPrincipal.class));
            }));

            HttpAuthenticator authenticator = HttpAuthenticator.optional(
                    HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test")));
            addEndpoint(".*", RequestHandler.requireAuthorization(authenticator, handler));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                failureCaptor.throwFailure();

                assertEquals(200, response.getCode());
                assertNoHeader(response, "WWW-Authenticate");
            });

            verify(handler).handle(any(), any());
            verifyNoMoreInteractions(handler);
        }

        @Test
        void testInvalidAuthorization() throws IOException {
            RequestHandler handler = mock(RequestHandler.class);

            HttpAuthenticator authenticator = HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test"));
            addEndpoint(".*", RequestHandler.requireAuthorization(authenticator, handler));

            ClassicHttpRequest request = new HttpGet(baseUri());
            request.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass2".getBytes(UTF_8)));
            sendRequest(request, response -> {
                assertEquals(401, response.getCode());
                assertHeader(response, "WWW-Authenticate", "Basic realm=\"test\"");
                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unauthorized");
            });

            verifyNoInteractions(handler);
        }
    }

    @Nested
    class RequireMethodTest {

        @Nested
        class SingleMethodTest {

            @ParameterizedTest
            @ValueSource(strings = { "GET", "get" })
            void testMethodAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireMethod("GET", handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "POST", "post", "PUT", "put", "DELETE", "delete" })
            void testMethodNotAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireMethod("GET", handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Method Not Allowed");
                });

                verifyNoInteractions(handler);
            }
        }

        @Nested
        class MultipleMethodsTest {

            @ParameterizedTest
            @ValueSource(strings = { "GET", "get", "POST", "post" })
            void testMethodAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireMethod(Set.of("GET", "POST"), handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "PUT", "put", "DELETE", "delete" })
            void testMethodNotAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireMethod(Set.of("GET", "POST"), handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                sendRequest(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Method Not Allowed");
                });

                verifyNoInteractions(handler);
            }
        }
    }

    @Nested
    class RequireContentTypeTest {

        @Nested
        class SingleContentTypeTest {

            @Test
            void testNoContentType() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(ContentType.WILDCARD, handler));

                ClassicHttpRequest request = new HttpGet(baseUri());
                sendRequest(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testContentTypeAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(ContentType.parse("text/*"), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, response -> assertEquals(200, response.getCode()));
                }

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml", "image/png" })
            void testContentTypeNotAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(ContentType.parse("text/*"), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(415, response.getCode());
                        assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                    });
                }

                verifyNoInteractions(handler);
            }
        }

        @Nested
        class MultipleContentTypesTest {

            @Test
            void testNoContentType() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(Set.of(ContentType.WILDCARD, ContentType.parse("text/*")), handler));

                ClassicHttpRequest request = new HttpGet(baseUri());
                sendRequest(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml", "image/png", "image/jpeg" })
            void testContentTypeAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                Set<ContentType> contentTypes = Set.of(ContentType.parse("text/*"), ContentType.parse("image/*"));
                addEndpoint(".*", RequestHandler.requireContentType(contentTypes, handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, response -> assertEquals(200, response.getCode()));
                }

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml" })
            void testContentTypeNotAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                Set<ContentType> contentTypes = Set.of(ContentType.parse("text/*"), ContentType.parse("image/*"));
                addEndpoint(".*", RequestHandler.requireContentType(contentTypes, handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(415, response.getCode());
                        assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                    });
                }

                verifyNoInteractions(handler);
            }
        }
    }

    @Nested
    class RequireAcceptTest {

        @Nested
        class SingleContentTypeTest {

            @Test
            void testNoAccept() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(ContentType.TEXT_PLAIN, handler));

                ClassicHttpRequest request = new HttpGet(baseUri());
                sendRequest(request, response -> {
                    assertEquals(406, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Not Acceptable");
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedExactly(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(ContentType.parse(contentType), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", contentType);
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedOnTypeWildcard(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(ContentType.parse(contentType), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/xml,application/json,text/*;q=0.9");
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedOnWildcard(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(ContentType.parse(contentType), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/xml,application/json,*/*;q=0.8");
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml", "image/png" })
            void testNotAccepted(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(ContentType.parse(contentType), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/json,text/*;q=0.9");
                sendRequest(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(handler);
            }
        }

        @Nested
        class MultipleContentTypesTest {

            @Test
            void testNoAccept() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(Set.of(ContentType.IMAGE_PNG, ContentType.TEXT_PLAIN), handler));

                ClassicHttpRequest request = new HttpGet(baseUri());
                sendRequest(request, response -> {
                    assertEquals(406, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Not Acceptable");
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedExactly(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(Set.of(ContentType.IMAGE_PNG, ContentType.parse(contentType)), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", contentType);
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedOnTypeWildcard(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(Set.of(ContentType.IMAGE_PNG, ContentType.parse(contentType)), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/xml,application/json,text/*;q=0.9");
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testAcceptedOnWildcard(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireAccept(Set.of(ContentType.IMAGE_PNG, ContentType.parse(contentType)), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/xml,application/json,*/*;q=0.8");
                sendRequest(request, response -> assertEquals(200, response.getCode()));

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml", "image/png" })
            void testNotAccepted(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                addEndpoint(".*", RequestHandler.requireContentType(Set.of(ContentType.IMAGE_WILDCARD, ContentType.parse(contentType)), handler));

                ClassicHttpRequest request = new HttpPost(baseUri());
                request.addHeader("Accept", "application/json,text/*;q=0.9");
                sendRequest(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(handler);
            }
        }
    }

    @Nested
    class SetErrorCodeTest {

        @ParameterizedTest
        @ArgumentsSource(SupportedErrorStatusCodeProvider.class)
        void testSupportedErrorCode(int statusCode) throws IOException {
            addEndpoint(".*", RequestHandler.setErrorCode(statusCode));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(statusCode, response.getCode());

                String expected = new BasicHttpResponse(statusCode).getReasonPhrase();
                expected = StatusCodeTest.REASON_PHRASE_MAPPING.getOrDefault(expected, expected);

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), expected);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 499, 599 })
        void testUnknownErrorCode(int statusCode) throws IOException {
            addEndpoint(".*", RequestHandler.setErrorCode(statusCode));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(statusCode, response.getCode());

                assertNoEntity(response);
            });
        }

        @ParameterizedTest
        @ValueSource(ints = { 100, 200, 299, 300, 399, 600 })
        void testNonErrorCode(int statusCode) {
            assertThrows(IllegalArgumentException.class, () -> RequestHandler.setErrorCode(statusCode));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "/", "/foo" })
    void testNotFound(String path) throws IOException {
        addEndpoint(".*", RequestHandler.notFound());

        ClassicHttpRequest request = new HttpGet(baseUri().resolve(path));
        sendRequest(request, response -> {
            assertEquals(404, response.getCode());
            assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Not Found: " + path);
        });
    }

    @Nested
    class SwitchMethodTest {

        @Test
        void testFirstMatches() throws IOException {
            addEndpoint(".*", RequestHandler.switchMethod()
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "GET");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testSecondMatches() throws IOException {
            addEndpoint(".*", RequestHandler.switchMethod()
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpPut(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "PUT");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testThirdMatches() throws IOException {
            addEndpoint(".*", RequestHandler.switchMethod()
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpDelete(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "DELETE");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testNoMatches() throws IOException {
            addEndpoint(".*", RequestHandler.switchMethod()
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .caseWhen(null).then(RequestHandler.setErrorCode(StatusCode.UNSUPPORTED_MEDIA_TYPE))
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpPost(baseUri());
            sendRequest(request, response -> {
                assertEquals(405, response.getCode());

                assertNoHeader(response, "X-Method");
                assertNoHeader(response, "X-Path");
                assertNoHeader(response, "X-URI");

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), StatusCode.METHOD_NOT_ALLOWED.reasonPhrase());
            });
        }

        private void handleGet(Request request, Response response) {
            handle(request, response);
        }

        private void handlePut(Request request, Response response) {
            handle(request, response);
        }

        private void handleDelete(Request request, Response response) {
            handle(request, response);
        }

        private void handle(Request request, Response response) {
            response.addHeader("X-Method", request.method());
            response.addHeader("X-URI", request.uri().toString());
            response.addHeader("X-Path", request.path().toString());
        }
    }

    @Nested
    class SwitchAcceptTest {

        private RequestHandler handler = RequestHandler.switchAccept()
                .caseWhen(ContentType.IMAGE_WEBP).then((request, response) -> returnWebpImage(response))
                .caseWhen(ContentType.IMAGE_PNG, ContentType.IMAGE_WILDCARD, null).then((request, response) -> returnPngImage(response))
                .caseWhen(ContentType.IMAGE_SVG).then((request, response) -> returnSvgImage(response))
                .orElse(RequestHandler.setErrorCode(StatusCode.NOT_ACCEPTABLE));

        @Test
        void testHeaderMissing() throws IOException {
            addEndpoint(".*", handler);

            ClassicHttpRequest request = new HttpPost(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "Content-Type", ContentType.IMAGE_PNG.toString());
            });
        }

        @Test
        void testWebpMatches() throws IOException {
            testMatches("image/webp,image/png,image/svg+xml,image/*;q=0.8", ContentType.IMAGE_WEBP);
        }

        @Test
        void testPngMatches() throws IOException {
            testMatches("image/avif,image/png,image/svg+xml,image/*;q=0.8", ContentType.IMAGE_PNG);
        }

        @Test
        void testSvgMatches() throws IOException {
            testMatches("image/avif,image/bmp,image/svg+xml,image/*;q=0.8", ContentType.IMAGE_SVG);
        }

        @Test
        void testWildcardMatches() throws IOException {
            testMatches("image/avif,image/bmp,image/*;q=0.8", ContentType.IMAGE_PNG);
        }

        @Test
        void testPreferSvg() throws IOException {
            testMatches("image/avif,image/webp;q=0.9,image/png;q=0.94,image/svg+xml;q=0.95,image/*;q=0.8", ContentType.IMAGE_SVG);
        }

        private void testMatches(String accept, ContentType expectedContentType) throws IOException {
            addEndpoint(".*", handler);

            ClassicHttpRequest request = new HttpPost(baseUri());
            request.addHeader("Accept", accept);
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "Content-Type", expectedContentType.toString());
            });
        }

        @Test
        void testNoMatches() throws IOException {
            addEndpoint(".*", handler);

            ClassicHttpRequest request = new HttpPost(baseUri());
            request.addHeader("Accept", "image/bmp,*/*;q=0.5");
            sendRequest(request, response -> {
                assertEquals(406, response.getCode());

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), StatusCode.NOT_ACCEPTABLE.reasonPhrase());
            });
        }

        private void returnWebpImage(Response response) {
            returnImage(response, ContentType.IMAGE_WEBP);
        }

        private void returnPngImage(Response response) {
            returnImage(response, ContentType.IMAGE_PNG);
        }

        private void returnSvgImage(Response response) {
            returnImage(response, ContentType.IMAGE_SVG);
        }

        private void returnImage(Response response, ContentType contentType) {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromBytes(new byte[0], contentType));
        }
    }

    @Nested
    class SwitchBuilderTest {

        @Test
        void testFirstMatches() throws IOException {
            addEndpoint(".*", RequestHandler.SwitchBuilder
                    .<String>of(SwitchBuilder.Matcher.forPredicate((request, match) -> request.method().equalsIgnoreCase(match)))
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpGet(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "GET");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testSecondMatches() throws IOException {
            addEndpoint(".*", RequestHandler.SwitchBuilder
                    .<String>of(SwitchBuilder.Matcher.forPredicate((request, match) -> request.method().equalsIgnoreCase(match)))
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpPut(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "PUT");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testThirdMatches() throws IOException {
            addEndpoint(".*", RequestHandler.SwitchBuilder
                    .<String>of(SwitchBuilder.Matcher.forPredicate((request, match) -> request.method().equalsIgnoreCase(match)))
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpDelete(baseUri());
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                assertHeader(response, "X-Method", "DELETE");
                assertHeader(response, "X-Path", notNullValue());
                // The URI may or may not end with an additional slash, add the actual path from the X-Path header to the base URI
                assertHeader(response, "X-URI", baseUri().resolve(response.getHeader("X-Path").getValue()).toString());
            });
        }

        @Test
        void testNoMatches() throws IOException {
            addEndpoint(".*", RequestHandler.SwitchBuilder
                    .<String>of(SwitchBuilder.Matcher.forPredicate((request, match) -> request.method().equalsIgnoreCase(match)))
                    .caseWhen("GET").then(this::handleGet)
                    .caseWhen("PUT").then(this::handlePut)
                    .caseWhen("DELETE").then(this::handleDelete)
                    .caseWhen(null).then(RequestHandler.setErrorCode(StatusCode.UNSUPPORTED_MEDIA_TYPE))
                    .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));

            ClassicHttpRequest request = new HttpPost(baseUri());
            sendRequest(request, response -> {
                assertEquals(405, response.getCode());

                assertNoHeader(response, "X-Method");
                assertNoHeader(response, "X-Path");
                assertNoHeader(response, "X-URI");

                assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), StatusCode.METHOD_NOT_ALLOWED.reasonPhrase());
            });
        }

        private void handleGet(Request request, Response response) {
            handle(request, response);
        }

        private void handlePut(Request request, Response response) {
            handle(request, response);
        }

        private void handleDelete(Request request, Response response) {
            handle(request, response);
        }

        private void handle(Request request, Response response) {
            response.addHeader("X-Method", request.method());
            response.addHeader("X-URI", request.uri().toString());
            response.addHeader("X-Path", request.path().toString());
        }
    }

    @Nested
    class ChainBuilderTest {

        @Nested
        class SingleValues {

            private RequestHandler lastHandler;
            private RequestHandler handlerChain;

            @BeforeEach
            void setupHandlers() {
                lastHandler = mock(RequestHandler.class);
                handlerChain = RequestHandler.chain()
                        .requireAuthorization(HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test")))
                        .requireMethod("POST")
                        .requireContentType(ContentType.TEXT_PLAIN)
                        .requireAccept(ContentType.TEXT_PLAIN)
                        .endWith(lastHandler);
            }

            @Test
            void testAuthorizationHandlerAborts() throws IOException {
                testRequest(request -> request.removeHeaders("Authorization"), response -> {
                    assertEquals(401, response.getCode());
                    assertHeader(response, "WWW-Authenticate", "Basic realm=\"test\"");
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unauthorized");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testMethodHandlerAborts() throws IOException {
                testRequest("PUT", response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Method Not Allowed");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testContentTypeHandlerAborts() throws IOException {
                testRequest("POST", "application/json", response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testAcceptHandlerAborts() throws IOException {
                testRequest(request -> request.setHeader("Accept", "application/json"), response -> {
                    assertEquals(406, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Not Acceptable");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testNoHandlerAborts() throws IOException {
                testRequest(response -> assertEquals(200, response.getCode()));

                verify(lastHandler).handle(any(), any());
                verifyNoMoreInteractions(lastHandler);
            }

            private void testRequest(ResponseAsserter responseAsserter) throws IOException {
                testRequest("POST", responseAsserter);
            }

            private void testRequest(Consumer<ClassicHttpRequest> requestModifier, ResponseAsserter responseAsserter) throws IOException {
                testRequest("POST", "text/plain", requestModifier, responseAsserter);
            }

            private void testRequest(String method, ResponseAsserter responseAsserter) throws IOException {
                testRequest(method, "text/plain", responseAsserter);
            }

            private void testRequest(String method, String contentType, ResponseAsserter responseAsserter) throws IOException {
                testRequest(method, contentType, null, responseAsserter);
            }

            private void testRequest(String method, String contentType, Consumer<ClassicHttpRequest> requestModifier,
                                     ResponseAsserter responseAsserter) throws IOException {

                addEndpoint(".*", handlerChain);

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                request.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
                request.addHeader("Accept", "text/plain");
                if (requestModifier != null) {
                    requestModifier.accept(request);
                }

                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, responseAsserter);
                }
            }
        }

        @Nested
        class MultipleValues {

            private RequestHandler lastHandler;
            private RequestHandler handlerChain;

            @BeforeEach
            void setupHandlers() {
                lastHandler = mock(RequestHandler.class);
                handlerChain = RequestHandler.chain()
                        .requireAuthorization(HttpAuthenticator.basic("test-user", "test-pass", () -> new BasicChallenge("test")))
                        .requireMethod(Set.of("POST", "GET"))
                        .requireContentType(Set.of(ContentType.TEXT_PLAIN, ContentType.APPLICATION_XML))
                        .requireAccept(Set.of(ContentType.TEXT_PLAIN, ContentType.APPLICATION_XML))
                        .endWith(lastHandler);
            }

            @Test
            void testAuthorizationHandlerAborts() throws IOException {
                testRequest(request -> request.removeHeaders("Authorization"), response -> {
                    assertEquals(401, response.getCode());
                    assertHeader(response, "WWW-Authenticate", "Basic realm=\"test\"");
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unauthorized");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testMethodHandlerAborts() throws IOException {
                testRequest("PUT", response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Method Not Allowed");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testContentTypeHandlerAborts() throws IOException {
                testRequest("POST", "application/json", response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Unsupported Media Type");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testAcceptHandlerAborts() throws IOException {
                testRequest(request -> request.setHeader("Accept", "application/json"), response -> {
                    assertEquals(406, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN.mimeType(), "Not Acceptable");
                });

                verifyNoInteractions(lastHandler);
            }

            @Test
            void testNoHandlerAborts() throws IOException {
                testRequest(response -> assertEquals(200, response.getCode()));

                verify(lastHandler).handle(any(), any());
                verifyNoMoreInteractions(lastHandler);
            }

            private void testRequest(ResponseAsserter responseAsserter) throws IOException {
                testRequest("POST", responseAsserter);
            }

            private void testRequest(Consumer<ClassicHttpRequest> requestModifier, ResponseAsserter responseAsserter) throws IOException {
                testRequest("POST", "text/plain", requestModifier, responseAsserter);
            }

            private void testRequest(String method, ResponseAsserter responseAsserter) throws IOException {
                testRequest(method, "text/plain", responseAsserter);
            }

            private void testRequest(String method, String contentType, ResponseAsserter responseAsserter) throws IOException {
                testRequest(method, contentType, null, responseAsserter);
            }

            private void testRequest(String method, String contentType, Consumer<ClassicHttpRequest> requestModifier,
                                     ResponseAsserter responseAsserter) throws IOException {

                addEndpoint(".*", handlerChain);

                ClassicHttpRequest request = new HttpUriRequestBase(method, baseUri());
                request.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("test-user:test-pass".getBytes(UTF_8)));
                request.addHeader("Accept", "text/plain");
                if (requestModifier != null) {
                    requestModifier.accept(request);
                }

                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    sendRequest(request, responseAsserter);
                }
            }
        }
    }

    private static final class SupportedErrorStatusCodeProvider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters, ExtensionContext context) {
            return Arrays.stream(StatusCode.values())
                    .map(StatusCode::value)
                    .filter(code -> code >= 400 && code <= 599)
                    .map(Arguments::of);
        }
    }

    private static RequestHandler spyHandler(RequestHandler handler) {
        class SpyableRequestHandler implements RequestHandler {

            @Override
            public void handle(Request request, Response response) throws IOException {
                handler.handle(request, response);
            }
        }

        return spy(new SpyableRequestHandler());
    }
}
