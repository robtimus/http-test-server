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
     * An object containing additional configuration for {@link ErrorHandler} instances.
     *
     * @author Rob Spoor
     */
    // This class is not part of the ErrorHandler contract but is still coupled very tightly to it
    @SuppressWarnings("squid:S9398")
    final class Config {

        private boolean resetResponse = true;

        Config() {
        }

        boolean resetResponse() {
            return resetResponse;
        }

        /**
         * Sets whether to {@linkplain Response#reset() reset} responses before invoking the error handler. The default is {@code true}.
         *
         * @param resetResponse {@code true} to reset responses, {@code false} to keep any existing setting.
         *                      The error handler may still override any setting.
         * @return This object.
         */
        public Config resetResponse(boolean resetResponse) {
            this.resetResponse = resetResponse;
            return this;
        }

        /**
         * Disables {@linkplain #resetResponse(boolean) resetting responses} before invoking the error handler.
         *
         * @return This object.
         */
        public Config preserveResponse() {
            return resetResponse(false);
        }
    }
}
