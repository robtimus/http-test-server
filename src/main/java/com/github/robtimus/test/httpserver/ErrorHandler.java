/*
 * ErrorHandler.java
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

import java.util.Objects;

/**
 * A handler for errors that occur when handling requests.
 *
 * @author Rob Spoor
 * @param <X> The type of throwable to handle.
 */
@FunctionalInterface
public interface ErrorHandler<X extends Throwable> {

    /**
     * Handles the given throwable by updating the given response.
     *
     * @param throwable The throwable to handle.
     * @param request The request to handle.
     * @param response The response to update.
     */
    void handle(X throwable, Request request, Response response);

    /**
     * Returns an {@link ErrorHandler} that will set a 500 status code and a plain text {@code "Internal Server Error"} body.
     *
     * @return An {@link ErrorHandler} that will set a 500 status code.
     */
    static ErrorHandler<Throwable> internalServerError() {
        return (throwable, request, response) -> {
            response.setStatusCode(StatusCode.INTERNAL_SERVER_ERROR);
            response.setBody(Response.Body.forStatusCode(StatusCode.INTERNAL_SERVER_ERROR));
        };
    }

    /**
     * Returns an {@link ErrorHandler} that will first {@linkplain Response#reset() reset} its response argument, then delegate to another
     * {@link ErrorHandler}.
     *
     * @param <X> The type of throwable to handle.
     * @param errorHandler The error handler to delegate to.
     * @return An {@link ErrorHandler} that will first reset its response argument, then delegate to the given {@link ErrorHandler}.
     * @throws NullPointerException If the given {@link ErrorHandler} is {@code null}.
     */
    static <X extends Throwable> ErrorHandler<X> resetResponseThen(ErrorHandler<X> errorHandler) {
        Objects.requireNonNull(errorHandler);

        return (throwable, request, response) -> {
            response.reset();
            errorHandler.handle(throwable, request, response);
        };
    }
}
