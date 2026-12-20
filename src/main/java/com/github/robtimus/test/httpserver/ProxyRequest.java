/*
 * ProxyRequest.java
 * Copyright 2026 Rob Spoor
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

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

/**
 * A representation of an HTTP request as received by an {@link HttpTestProxy}.
 * It is like {@link Request} but does not provide access to the request body.
 *
 * @author Rob Spoor
 */
public final class ProxyRequest extends AbstractRequest {

    private final String path;
    private final Optional<Principal> principal;

    ProxyRequest(org.eclipse.jetty.server.Request jettyRequest, Principal principal) {
        super(jettyRequest);
        this.path = jettyRequest.getHttpURI().getPath();
        this.principal = Optional.ofNullable(principal);
    }

    /**
     * Returns the request's path.
     *
     * @return The request's path.
     */
    public String path() {
        return path;
    }

    /**
     * {@inheritDoc}
     * User authentication will be done using the authenticator configured with {@link HttpTestProxy.Starter#withAuthenticator(HttpAuthenticator)}.
     *
     * @return {@inheritDoc}
     */
    @Override
    public Optional<Principal> principal() {
        return principal;
    }

    /**
     * An object that can be used to access HTTP requests as received by an {@link HttpTestProxy}.
     * This allows these requests to be inspected after a request has been sent through the {@link HttpTestProxy} from which a proxy request captor
     * was {@linkplain HttpTestProxy#newCaptor() created}. {@linkplain #close() Close} the object to stop capturing HTTP requests.
     *
     * @author Rob Spoor
     */
    public static final class Captor implements AutoCloseable {

        private final List<ProxyRequest> captured;
        private final AtomicBoolean closed;
        private final Consumer<Captor> onClose;

        Captor(Consumer<Captor> onClose) {
            this.captured = new ArrayList<>();
            this.closed = new AtomicBoolean();
            this.onClose = onClose;
        }

        void addCapturedRequest(ProxyRequest request) {
            synchronized (captured) {
                captured.add(request);
            }
        }

        /**
         * Returns all captured requests to the {@link HttpTestProxy}.
         *
         * @return A list with all captured requests to the {@link HttpTestProxy}.
         */
        public List<ProxyRequest> capturedRequests() {
            synchronized (captured) {
                return List.copyOf(captured);
            }
        }

        /**
         * Stops capturing requests.
         */
        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                onClose.accept(this);
            }
        }
    }
}
