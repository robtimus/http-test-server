/*
 * RequestFieldTest.java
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@SuppressWarnings("nls")
class RequestFieldTest extends HttpBinTestBase {

    /*
     * Already tested as part of HttpBinEndpointsTest:
     * - URL
     * - HEADERS
     * - METHOD
     *
     * DATA is not tested well enough, so do that here as well.
     * Test using HttpBinEndpoints.post as much as possible since that allows most request fields to be submitted
     */

    @Test
    void testArgs() throws IOException {
        addEndpoint(HttpBinEndpoints.post());

        ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri())
                + "?param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1");
        sendRequest(request, response -> {
            assertEquals(200, response.getCode());

            JSONObject responseJson = assertJsonEntity(response);

            assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

            assertArgs(responseJson, new JSONObject()
                    .put("param1", "value1")
                    .put("param2", new JSONArray()
                            .put("value2")
                            .put("value2a"))
                    .put("param3", "")
                    .put("param4", "")
                    .put("PARAM1", "VALUE1"));
        });
    }

    @Nested
    class ContentTest {

        @Nested
        class MultipartTest {

            @Test
            void testWithAllContentTypes() throws IOException {
                addEndpoint(HttpBinEndpoints.post());

                byte[] file1 = new byte[1024];
                byte[] file2 = new byte[1024];
                byte[] file1a = new byte[1024];
                Random random = new SecureRandom();
                random.nextBytes(file1);
                random.nextBytes(file2);
                random.nextBytes(file1a);

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
                try (HttpEntity entity = MultipartEntityBuilder.create()
                        .addTextBody("param1", "value1")
                        .addTextBody("param2", "value2")
                        .addTextBody("param3", "")
                        .addTextBody("param2", "value2a")
                        .addTextBody("PARAM1", "VALUE1")
                        .addBinaryBody("file1", file1, ContentType.APPLICATION_PDF, "file1.pdf")
                        .addBinaryBody("file2", file2, ContentType.APPLICATION_OCTET_STREAM, "file2.pdf")
                        .addBinaryBody("file1", file1a, ContentType.APPLICATION_OCTET_STREAM, "file1a.pdf")
                        .addBinaryBody("textFile", "Hello World".getBytes(), ContentType.TEXT_PLAIN, "file.txt")
                        .build()) {

                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                        assertForm(responseJson, new JSONObject()
                                .put("param1", "value1")
                                .put("param2", new JSONArray()
                                        .put("value2")
                                        .put("value2a"))
                                .put("param3", "")
                                .put("PARAM1", "VALUE1"));
                        assertData(responseJson, "");
                        assertHeaders(responseJson, Map.of(
                                "Content-Type", entity.getContentType(),
                                "Content-Length", Long.toString(entity.getContentLength())));
                        assertFiles(responseJson, new JSONObject()
                                .put("file1", new JSONArray()
                                        .put("data:application/pdf;base64," + Base64.getEncoder().encodeToString(file1))
                                        .put("data:application/octet-stream;base64," + Base64.getEncoder().encodeToString(file1a)))
                                .put("file2", "data:application/octet-stream;base64," + Base64.getEncoder().encodeToString(file2))
                                .put("textFile", "Hello World"));
                        assertJson(responseJson, null);
                    });
                }
            }

            @Test
            void testWithAllMinimalContentTypes() throws IOException {
                addEndpoint(HttpBinEndpoints.post());

                byte[] file1 = new byte[1024];
                byte[] file2 = new byte[1024];
                byte[] file1a = new byte[1024];
                Random random = new SecureRandom();
                random.nextBytes(file1);
                random.nextBytes(file2);
                random.nextBytes(file1a);

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
                // Don't use MultipartEntityBuilder, that adds a content type to every part

                String boundary = UUID.randomUUID().toString();
                byte[] boundaryBytes = boundary.getBytes(UTF_8);
                byte[] doubleDash = { '-', '-' };
                byte[] eol = { '\r', '\n' };
                ByteArrayOutputStream entityContent = new ByteArrayOutputStream();
                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"param1\"\r\n\r\nvalue1\r\n".getBytes(UTF_8));

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"param2\"\r\n\r\nvalue2\r\n".getBytes(UTF_8));

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"param3\"\r\n\r\n\r\n".getBytes(UTF_8));

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"param2\"\r\n\r\nvalue2a\r\n".getBytes(UTF_8));

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"PARAM1\"\r\n\r\nVALUE1\r\n".getBytes(UTF_8));

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"file1\"; filename=\"file1.pdf\"\r\n".getBytes(UTF_8));
                entityContent.write("Content-Type: application/pdf\r\n\r\n".getBytes(UTF_8));
                entityContent.write(file1);
                entityContent.write(eol);

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"file2\"; filename=\"file2.pdf\"\r\n\r\n".getBytes(UTF_8));
                entityContent.write(file2);
                entityContent.write(eol);

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"file1\"; filename=\"file1a.pdf\"\r\n\r\n".getBytes(UTF_8));
                entityContent.write(file1a);
                entityContent.write(eol);

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(eol);
                entityContent.write("Content-Disposition: form-data; name=\"textFile\"; filename=\"file.txt\"\r\n\r\n".getBytes(UTF_8));
                entityContent.write("Hello World".getBytes());
                entityContent.write(eol);

                entityContent.write(doubleDash);
                entityContent.write(boundaryBytes);
                entityContent.write(doubleDash);
                entityContent.write(eol);

                ContentType contentType = ContentType.MULTIPART_FORM_DATA.withParameters(new BasicNameValuePair("boundary", boundary));

                try (HttpEntity entity = new ByteArrayEntity(entityContent.toByteArray(), contentType)) {
                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                        assertForm(responseJson, new JSONObject()
                                .put("param1", "value1")
                                .put("param2", new JSONArray()
                                        .put("value2")
                                        .put("value2a"))
                                .put("param3", "")
                                .put("PARAM1", "VALUE1"));
                        assertData(responseJson, "");
                        assertHeaders(responseJson, Map.of(
                                "Content-Type", entity.getContentType(),
                                "Content-Length", Long.toString(entity.getContentLength())));
                        assertFiles(responseJson, new JSONObject()
                                .put("file1", new JSONArray()
                                        .put("data:application/pdf;base64," + Base64.getEncoder().encodeToString(file1))
                                        .put("data:application/octet-stream;base64," + Base64.getEncoder().encodeToString(file1a)))
                                .put("file2", "data:application/octet-stream;base64," + Base64.getEncoder().encodeToString(file2))
                                .put("textFile", "Hello World"));
                        assertJson(responseJson, null);
                    });
                }
            }
        }

        @Test
        void testFormData() throws IOException {
            addEndpoint(HttpBinEndpoints.post());

            ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
            List<NameValuePair> parameters = List.of(
                    new BasicNameValuePair("param1", "value1"),
                    new BasicNameValuePair("param2", "value2"),
                    new BasicNameValuePair("param3", ""),
                    new BasicNameValuePair("param4", null),
                    new BasicNameValuePair("param2", "value2a"),
                    new BasicNameValuePair("PARAM1", "VALUE1"));
            try (HttpEntity entity = new UrlEncodedFormEntity(parameters)) {
                request.setEntity(entity);
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertForm(responseJson, new JSONObject()
                            .put("param1", "value1")
                            .put("param2", new JSONArray()
                                    .put("value2")
                                    .put("value2a"))
                            .put("param3", "")
                            .put("param4", "")
                            .put("PARAM1", "VALUE1"));
                    assertData(responseJson, "");
                    assertHeaders(responseJson, Map.of(
                            "Content-Type", entity.getContentType().toLowerCase(),
                            "Content-Length", Long.toString(entity.getContentLength())));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }

        @Test
        void testJson() throws IOException {
            addEndpoint(HttpBinEndpoints.post());

            ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
            JSONObject requestBody = new JSONObject()
                    .put("id", 1)
                    .put("name", "test");
            try (HttpEntity entity = new StringEntity(requestBody.toString(2), ContentType.APPLICATION_JSON)) {
                request.setEntity(entity);
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, requestBody.toString(2));
                    assertHeaders(responseJson, Map.of(
                            "Content-Type", entity.getContentType().toLowerCase(),
                            "Content-Length", Long.toString(entity.getContentLength())));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, requestBody);
                });
            }
        }

        @Nested
        class BinaryTest {

            @ParameterizedTest
            @ValueSource(strings = { "application/octet-stream", "application/pdf" })
            void testWithContentType(String mimeType) throws IOException {
                addEndpoint(HttpBinEndpoints.post());

                byte[] requestBody = new byte[1024];
                new SecureRandom().nextBytes(requestBody);

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
                try (HttpEntity entity = new ByteArrayEntity(requestBody, ContentType.parse(mimeType))) {
                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                        assertForm(responseJson, new JSONObject());
                        assertData(responseJson, "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(requestBody));
                        assertHeaders(responseJson, Map.of(
                                "Content-Type", entity.getContentType(),
                                "Content-Length", Long.toString(entity.getContentLength())));
                        assertFiles(responseJson, new JSONObject());
                        assertJson(responseJson, null);
                    });
                }
            }

            @Test
            void testWithoutContentType() throws IOException {
                addEndpoint(HttpBinEndpoints.post());

                byte[] requestBody = new byte[1024];
                new SecureRandom().nextBytes(requestBody);

                ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
                try (HttpEntity entity = new ByteArrayEntity(requestBody, null)) {
                    request.setEntity(entity);
                    sendRequest(request, response -> {
                        assertEquals(200, response.getCode());

                        JSONObject responseJson = assertJsonEntity(response);

                        assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                        assertForm(responseJson, new JSONObject());
                        assertData(responseJson, "data:application/octet-stream;base64," + Base64.getEncoder().encodeToString(requestBody));
                        assertHeaders(responseJson, Map.of(
                                "Content-Length", Long.toString(entity.getContentLength())));
                        assertFiles(responseJson, new JSONObject());
                        assertJson(responseJson, null);
                    });
                }
            }
        }

        @Test
        void testEmptyBody() throws IOException {
            addEndpoint(HttpBinEndpoints.post());

            ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
            try (HttpEntity entity = new StringEntity("", ContentType.TEXT_PLAIN)) {
                request.setEntity(entity);
                sendRequest(request, response -> {
                    assertEquals(200, response.getCode());

                    JSONObject responseJson = assertJsonEntity(response);

                    assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                    assertForm(responseJson, new JSONObject());
                    assertData(responseJson, "");
                    assertHeaders(responseJson, Map.of(
                            "Content-Type", entity.getContentType().toLowerCase(),
                            "Content-Length", Long.toString(entity.getContentLength())));
                    assertFiles(responseJson, new JSONObject());
                    assertJson(responseJson, null);
                });
            }
        }
    }

    @Nested
    class OriginTest {

        @Test
        void testWithoutXForwardedFor() throws IOException {
            addEndpoint(HttpBinEndpoints.post());

            ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                JSONObject responseJson = assertJsonEntity(response);

                assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                assertOrigin(responseJson);
            });
        }

        @Test
        void testWithXForwardedFor() throws IOException {
            addEndpoint(HttpBinEndpoints.post());

            ClassicHttpRequest request = new HttpPost(HttpBinUris.post(baseUri()));
            request.addHeader("X-Forwarded-For", "127.0.0.10");
            sendRequest(request, response -> {
                assertEquals(200, response.getCode());

                JSONObject responseJson = assertJsonEntity(response);

                assertKeys(responseJson, Set.of("url", "args", "form", "data", "origin", "headers", "files", "json"));

                assertOrigin(responseJson, "127.0.0.10");
            });
        }
    }
}
