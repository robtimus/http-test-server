/*
 * ErrorHandlerTest.java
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
import java.io.IOException;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ContentType;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class ErrorHandlerTest extends HttpTestServerTestBase {

    @Test
    void testInternalServerError() throws IOException {
        RequestHandler handler = (request, response) -> {
            throw new IOException();
        };

        server.addEndpoint(".*", handler);
        server.setErrorHandler(IOException.class, ErrorHandler.internalServerError());

        ClassicHttpRequest request = new HttpGet(server.baseUri());
        sendRequest(request, response -> {
            assertEquals(500, response.getCode());
            assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
        });
    }
}
