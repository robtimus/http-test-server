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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpEntityContainer;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@SuppressWarnings("nls")
class RequestHandlerTest extends HttpTestServerTestBase {

    @Nested
    class RequireMethodTest {

        @Nested
        class SingleMethodTest {

            @ParameterizedTest
            @ValueSource(strings = { "GET", "get" })
            void testMethodAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireMethod("GET", handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(200, response.getCode());
                    return null;
                });

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "POST", "post", "PUT", "put", "DELETE", "delete" })
            void testMethodNotAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireMethod("GET", handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                    return null;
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

                server.addEndpoint(".*", RequestHandler.requireMethod(Set.of("GET", "POST"), handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(200, response.getCode());
                    return null;
                });

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "PUT", "put", "DELETE", "delete" })
            void testMethodNotAllowed(String method) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireMethod(Set.of("GET", "POST"), handler));

                ClassicHttpRequest request = new HttpUriRequestBase(method, server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(405, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Method Not Allowed");
                    return null;
                });

                verifyNoInteractions(handler);
            }
        }
    }

    @Nested
    class RequireContentTypeTest {

        @Nested
        class SingleContentMethodTest {

            @Test
            void testNoContentType() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireContentType(ContentType.WILDCARD, handler));

                ClassicHttpRequest request = new HttpGet(server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Unsupported Media Type");
                    return null;
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml" })
            void testContentTypeAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireContentType(ContentType.parse("text/*"), handler));

                ClassicHttpRequest request = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(200, response.getCode());
                        return null;
                    });
                }

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml", "image/png" })
            void testContentTypeNotAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireContentType(ContentType.parse("text/*"), handler));

                ClassicHttpRequest request = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(415, response.getCode());
                        assertEntity(response, ContentType.TEXT_PLAIN, "Unsupported Media Type");
                        return null;
                    });
                }

                verifyNoInteractions(handler);
            }
        }

        @Nested
        class MultipleContentMethodsTest {

            @Test
            void testNoContentType() throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                server.addEndpoint(".*", RequestHandler.requireContentType(Set.of(ContentType.WILDCARD, ContentType.parse("text/*")), handler));

                ClassicHttpRequest request = new HttpGet(server.baseUri());
                httpClient.execute(request, response -> {
                    assertEquals(415, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Unsupported Media Type");
                    return null;
                });

                verifyNoInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "text/plain", "text/html", "text/xml", "image/png", "image/jpeg" })
            void testContentTypeAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                Set<ContentType> contentTypes = Set.of(ContentType.parse("text/*"), ContentType.parse("image/*"));
                server.addEndpoint(".*", RequestHandler.requireContentType(contentTypes, handler));

                ClassicHttpRequest request = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(200, response.getCode());
                        return null;
                    });
                }

                verify(handler).handle(any(), any());
                verifyNoMoreInteractions(handler);
            }

            @ParameterizedTest
            @ValueSource(strings = { "application/xml", "application/xml" })
            void testContentTypeNotAllowed(String contentType) throws IOException {
                RequestHandler handler = mock(RequestHandler.class);

                Set<ContentType> contentTypes = Set.of(ContentType.parse("text/*"), ContentType.parse("image/*"));
                server.addEndpoint(".*", RequestHandler.requireContentType(contentTypes, handler));

                ClassicHttpRequest request = new HttpPost(server.baseUri());
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.parse(contentType))) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(415, response.getCode());
                        assertEntity(response, ContentType.TEXT_PLAIN, "Unsupported Media Type");
                        return null;
                    });
                }

                verifyNoInteractions(handler);
            }
        }
    }

    @SuppressWarnings("resource")
    private static void assertEntity(HttpEntityContainer response, ContentType expectedContentType, String expectedContent) throws IOException {
        HttpEntity responseEntity = response.getEntity();
        assertNotNull(responseEntity);

        String contentType = responseEntity.getContentType();
        assertNotNull(contentType);
        assertEquals(expectedContentType.mimeType(), ContentType.parse(contentType).mimeType());

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = responseEntity.getContent()) {
            inputStream.transferTo(outputStream);
        }
        assertEquals(expectedContent, outputStream.toString(StandardCharsets.US_ASCII));
    }
}
