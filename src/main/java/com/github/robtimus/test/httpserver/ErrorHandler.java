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
     * Returns whether to {@linkplain Response#reset() reset} responses before invoking the error handler.
     *
     * @implSpec This implementation returns {@code true}. To return {@code false} instead, either use a class to implement this interface and
     *           override this method, or use one of {@link #resetResponse(boolean)} or {@link #resetResponse(ErrorHandler, boolean)}.
     * @return {@code true} to reset responses, or {@code false} otherwise.
     */
    default boolean resetResponse() {
        return true;
    }

    /**
     * Returns an {@link ErrorHandler} that will call this object when {@link #handle(Throwable, Request, Response)} is called but returns the given
     * value from {@link #resetResponse()}.
     *
     * @param reset The value to return from {@link #resetResponse()}.
     * @return An {@link ErrorHandler} that will call this object when {@link #handle(Throwable, Request, Response)} is called but returns the given
     *         value from {@link #resetResponse()}.
     */
    default ErrorHandler<X> resetResponse(boolean reset) {
        if (resetResponse() == reset) {
            return this;
        }
        return wrap(this, reset);
    }

    private static <X extends Throwable> ErrorHandler<X> wrap(ErrorHandler<X> delegate, boolean resetResponse) {
        return new ErrorHandler<>() {

            @Override
            public void handle(X throwable, Request request, Response response) {
                delegate.handle(throwable, request, response);
            }

            @Override
            public boolean resetResponse() {
                return resetResponse;
            }
        };
    }

    /**
     * Returns an {@link ErrorHandler} that will delegate to another {@link ErrorHandler} when {@link #handle(Throwable, Request, Response)} is called
     * but returns the given value from {@link #resetResponse()}.
     * This method allows {@link #resetResponse(boolean)} to be called on lambdas or method references.
     *
     * @param <X> The type of throwable to handle.
     * @param errorHandler The {@link ErrorHandler} to delegate to.
     * @param reset The value to return from {@link #resetResponse()}.
     * @return An {@link ErrorHandler} that will delegate to another {@link ErrorHandler} when {@link #handle(Throwable, Request, Response)} is called
     *         but returns the given value from {@link #resetResponse()}.
     */
    static <X extends Throwable> ErrorHandler<X> resetResponse(ErrorHandler<X> errorHandler, boolean reset) {
        return errorHandler.resetResponse(reset);
    }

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
}
