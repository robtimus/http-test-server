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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import java.io.IOException;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class ErrorHandlerTest extends HttpTestServerTestBase {

    @Test
    void testInternalServerError() throws IOException {
        RequestHandler handler = (request, response) -> {
            throw new IOException();
        };

        addEndpoint(".*", handler);
        setErrorHandler(IOException.class, ErrorHandler.internalServerError());

        ClassicHttpRequest request = new HttpGet(baseUri());
        sendRequest(request, response -> {
            assertEquals(500, response.getCode());
            assertEntity(response, org.apache.hc.core5.http.ContentType.TEXT_PLAIN, "Internal Server Error");
        });
    }

    @Nested
    class ResetResponseTest {

        @Test
        void testAlreadyResetsResponse() {
            ErrorHandler<?> errorHandler = ErrorHandler.internalServerError();

            assertTrue(errorHandler.resetResponse());
            assertSame(errorHandler, errorHandler.resetResponse(true));
        }

        @Test
        @SuppressWarnings("squid:S9357") // lambdas cannot be spied
        void testResetResponseTurnedOffAndOn() {
            ErrorHandler<IOException> errorHandler = spy(new ErrorHandler<>() {

                @Override
                public void handle(IOException throwable, Request request, Response response) {
                    // does nothing
                }
            });

            IOException exception = new IOException();
            Request request = mock();
            Response response = mock();

            assertTrue(errorHandler.resetResponse());

            ErrorHandler<IOException> noResetResponseErrorHandler = errorHandler.resetResponse(false);

            assertNotSame(errorHandler, noResetResponseErrorHandler);
            assertFalse(noResetResponseErrorHandler.resetResponse());

            noResetResponseErrorHandler.handle(exception, request, response);
            verify(errorHandler).handle(exception, request, response);

            assertSame(noResetResponseErrorHandler, noResetResponseErrorHandler.resetResponse(false));

            ErrorHandler<IOException> resetResponseErrorHandler = noResetResponseErrorHandler.resetResponse(true);

            assertNotSame(errorHandler, resetResponseErrorHandler);
            assertNotSame(noResetResponseErrorHandler, resetResponseErrorHandler);
            assertTrue(resetResponseErrorHandler.resetResponse());

            resetResponseErrorHandler.handle(exception, request, response);
            verify(errorHandler, times(2)).handle(exception, request, response);
        }
    }
}
