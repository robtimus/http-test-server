/*
 * FailureCaptor.java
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
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A class that can capture failures that occur within a {@link RequestHandler}.
 * <p>
 * Any failure inside a {@link RequestHandler} will not be visible outside of that {@link RequestHandler}, apart from an error response or connection
 * reset. This class makes it possible to capture failures inside a {@link RequestHandler}, then re-throw that failure outside of it. For instance,
 * the following will throw an {@link AssertionError} <em>after</em> the client call if the request had no body:
 * <pre><code>
 * FailureCaptor failureCaptor = FailureCaptor.create();
 * server.addEndpoint("/test/.*", (request, response) -> {
 *     failureCaptor.captureFailure(() -> {
 *         assertNotEquals(Optional.empty(), request.body());
 *         Body body = request.body().orElseThrow();
 *         // Do things with the body
 *     });
 * });
 *
 * // Make a client call to the endpoint
 * // Afterwards, re-throw any failure from the RequestHandler:
 * failureCaptor.throwFailure();
 * </code></pre>
 * If the entire {@link RequestHandler} body is captured like above, the entire {@link RequestHandler} can be wrapped instead:
 * <pre><code>
 * FailureCaptor failureCaptor = FailureCaptor.create();
 * server.addEndpoint("/test/.*", failureCapture.captureFailure((request, response) -> {
 *     assertNotEquals(Optional.empty(), request.body());
 *     Body body = request.body().orElseThrow();
 *     // Do things with the body
 * });
 *
 * // Make a client call to the endpoint
 * // Afterwards, re-throw any failure from the RequestHandler:
 * failureCaptor.throwFailure();
 * </code></pre>
 * <h2>Combining with clients that throw on non-success responses</h2>
 * Some clients will throw an exception if they receive a non-success response. If this is the case, such clients will throw an exception before
 * {@code failureCaptor.throwFailure()} can be called, and captured failures will not be reported. To overcome this issue, use mechanisms like JUnit's
 * {@code Assertions.assertAll}. For instance:
 * <pre><code>
 * FailureCaptor failureCaptor = FailureCaptor.create();
 * server.addEndpoint("/test/.*", failureCapture.captureFailure((request, response) -> {
 *     assertNotEquals(Optional.empty(), request.body());
 *     Body body = request.body().orElseThrow();
 *     // Do things with the body
 * });
 *
 * assertAll(
 *     () -> {
 *         // Make a client call to the endpoint and add assertions for the result
 *     },
 *     failureCaptor::throwFailure
 * );
 * </code></pre>
 *
 * @author Rob Spoor
 */
public final class FailureCaptor {

    // Error, RuntimeException or IOException
    private final AtomicReference<Throwable> throwable;

    private FailureCaptor() {
        this.throwable = new AtomicReference<>();
    }

    /**
     * Creates a new {@link FailureCaptor}.
     *
     * @return The created {@link FailureCaptor}.
     */
    public static FailureCaptor create() {
        return new FailureCaptor();
    }

    /**
     * Runs an action, capturing and re-throwing any failure.
     *
     * @param action The action to run.
     * @throws NullPointerException If the given action is {@code null}.
     * @throws IOException If an I/O error occurred.
     */
    public void captureFailure(Action action) throws IOException {
        Objects.requireNonNull(action);

        try {
            action.run();
        } catch (OutOfMemoryError e) {
            throw e;
        } catch (Error | RuntimeException | IOException e) { // NOSONAR
            throwable.set(e);
            throw e;
        }
    }

    /**
     * Runs an action, capturing and re-throwing any failure.
     *
     * @param <R> The action's result type.
     * @param action The action to run.
     * @return The result of running the action.
     * @throws NullPointerException If the given action is {@code null}.
     * @throws IOException If an I/O error occurred.
     */
    public <R> R captureFailure(Callable<? extends R> action) throws IOException {
        Objects.requireNonNull(action);

        try {
            return action.call();
        } catch (OutOfMemoryError e) {
            throw e;
        } catch (Error | RuntimeException | IOException e) { // NOSONAR
            throwable.set(e);
            throw e;
        }
    }

    /**
     * Returns a {@link RequestHandler} that captures any failure from another {@link RequestHandler}.
     *
     * @param requestHandler The request handler to capture any failure from.
     * @return A {@link RequestHandler} that captures any failure from the given {@link RequestHandler}.
     * @throws NullPointerException If the given {@link RequestHandler} is {@code null}.
     */
    public RequestHandler captureFailure(RequestHandler requestHandler) {
        Objects.requireNonNull(requestHandler);

        return (request, response) -> captureFailure(() -> requestHandler.handle(request, response));
    }

    /**
     * Re-throws any failure that was captured.
     *
     * @throws Error If the captured failure was an {@link Error}.
     * @throws RuntimeException If the captured failure was a {@link RuntimeException}.
     * @throws IOException If the captured failure was an {@link IOException}.
     */
    public void throwFailure() throws IOException {
        Throwable t = throwable.get();
        if (t == null) {
            return;
        }
        if (t instanceof Error error) {
            throw error;
        }
        if (t instanceof RuntimeException exception) {
            throw exception;
        }
        throw (IOException) t;
    }

    /**
     * Re-throws any failure that was captured.
     *
     * @throws Error If the captured failure was an {@link Error}.
     * @throws RuntimeException If the captured failure was a {@link RuntimeException}.
     * @throws UncheckedIOException If the captured failure was an {@link IOException}.
     */
    public void throwUncheckedFailure() {
        Throwable t = throwable.get();
        if (t == null) {
            return;
        }
        if (t instanceof Error error) {
            throw error;
        }
        if (t instanceof RuntimeException exception) {
            throw exception;
        }
        throw new UncheckedIOException((IOException) t);
    }

    /**
     * An action for which to capture the failure.
     *
     * @author Rob Spoor
     */
    @FunctionalInterface
    public interface Action {

        /**
         * Runs the action.
         *
         * @throws IOException If an I/O error occurs.
         */
        void run() throws IOException;
    }

    /**
     * An action for which to capture the failure and that can return a result.
     *
     * @author Rob Spoor
     * @param <R> The result type.
     */
    @FunctionalInterface
    public interface Callable<R> {

        /**
         * Runs the action.
         *
         * @return The result of calling the action.
         * @throws IOException If an I/O error occurs.
         */
        R call() throws IOException;
    }
}
