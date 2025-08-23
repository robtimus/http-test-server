/*
 * HttpTestServerTestBase.java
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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpEntityContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

abstract class HttpTestServerTestBase {

    static HttpTestServer server;

    static CloseableHttpClient httpClient;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpTestServer.start();
    }

    @AfterAll
    static void closeServer() throws IOException {
        server.close();
    }

    @BeforeAll
    static void setupClient() {
        httpClient = HttpClients.createMinimal();
    }

    @AfterAll
    static void closeClient() throws IOException {
        httpClient.close();
    }

    @BeforeEach
    void clearEndpoints() {
        server.clearEndpoints();
    }

    @BeforeEach
    void clearErrorHandlers() {
        server.clearErrorHandlers();
    }

    @SuppressWarnings("resource")
    static void assertEntity(HttpEntityContainer response, ContentType expectedContentType, String expectedContent) throws IOException {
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
