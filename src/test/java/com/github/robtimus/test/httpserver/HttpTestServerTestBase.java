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

import java.io.IOException;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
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
}
