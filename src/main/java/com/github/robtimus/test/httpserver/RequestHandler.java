/*
 * RequestHandler.java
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
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A handler for requests.
 *
 * @author Rob Spoor
 */
@FunctionalInterface
public interface RequestHandler {

    /**
     * Handles the given request by updating the given response.
     *
     * @param request The request to handle.
     * @param response The response to update.
     * @throws IOException If an I/O error occurs.
     */
    void handle(Request request, Response response) throws IOException;

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed method. If not the handler will set a 405 status code and a plain
     * text {@code "Method Not Allowed"} body.
     *
     * @param method The allowed method.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @return A {@link RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If the given method or request handler is {@code null}.
     */
    static RequestHandler requireMethod(String method, RequestHandler handler) {
        return requireMethod(method, handler, methodNotAllowedBody());
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed method. If not the handler will set a 405 status code.
     *
     * @param method The allowed method.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @param bodySupplier A supplier for the response body.
     * @return A {@link RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If the given method, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireMethod(String method, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        Objects.requireNonNull(method);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return requireMethod(method::equalsIgnoreCase, handler, bodySupplier);
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed method. If not the handler will set a 405 status code and a plain
     * text {@code "Method Not Allowed"} body.
     *
     * @param methods The allowed methods.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @return A {@link RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If any of the given methods or the given request handler is {@code null}.
     */
    static RequestHandler requireMethod(Collection<String> methods, RequestHandler handler) {
        return requireMethod(methods, handler, methodNotAllowedBody());
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed method. If not the handler will set a 405 status code.
     *
     * @param methods The allowed methods.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @param bodySupplier A supplier for the response body.
     * @return A {@link RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If any of the given methods or the given request handler or body supplier is {@code null}.
     */
    static RequestHandler requireMethod(Collection<String> methods, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        methods.forEach(Objects::requireNonNull);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        Set<String> caseInsensitiveMethods = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        caseInsensitiveMethods.addAll(methods);

        return requireMethod(caseInsensitiveMethods::contains, handler, bodySupplier);
    }

    private static RequestHandler requireMethod(Predicate<String> methodMatcher, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        return (request, response) -> {
            String method = request.method();
            if (methodMatcher.test(method)) {
                handler.handle(request, response);
            } else {
                response.setStatusCode(StatusCode.METHOD_NOT_ALLOWED);
                response.setBody(bodySupplier.get());
            }
        };
    }

    private static Supplier<Response.Body> methodNotAllowedBody() {
        return () -> Response.Body.fromString(StatusCode.internalReasonPhrase(StatusCode.METHOD_NOT_ALLOWED), ContentType.TEXT_PLAIN).build();
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed content type. If not the handler will set a 415 status code and a
     * plain text {@code "Unsupported Media Type"} body.
     *
     * @param contentType The allowed content type.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @return A {@link RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If the given content type or request handler is {@code null}.
     */
    static RequestHandler requireContentType(ContentType contentType, RequestHandler handler) {
        return requireContentType(contentType, handler, unsupportedMediaTypeBody());
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed content type. If not the handler will set a 415 status code.
     *
     * @param contentType The allowed content type.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @param bodySupplier A supplier for the response body.
     * @return A {@link RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If the given content type, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireContentType(ContentType contentType, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        Objects.requireNonNull(contentType);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return requireContentType(ct -> ct.matches(contentType), handler, bodySupplier);
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed content type. If not the handler will set a 415 status code and a
     * plain text {@code "Unsupported Media Type"} body.
     *
     * @param contentTypes The allowed content types.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @return A {@link RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If any of the given content types or the given request handler is {@code null}.
     */
    static RequestHandler requireContentType(Collection<ContentType> contentTypes, RequestHandler handler) {
        return requireContentType(contentTypes, handler, unsupportedMediaTypeBody());
    }

    /**
     * Returns a {@link RequestHandler} that checks that requests have an allowed content type. If not the handler will set a 415 status code.
     *
     * @param contentTypes The allowed content types.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @param bodySupplier A supplier for the response body.
     * @return A {@link RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If any of the given content types or the given request handler or body supplier is {@code null}.
     */
    static RequestHandler requireContentType(Collection<ContentType> contentTypes, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        contentTypes.forEach(Objects::requireNonNull);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return requireContentType(ct -> ct.matchesAny(contentTypes), handler, bodySupplier);
    }

    private static RequestHandler requireContentType(Predicate<ContentType> contentTypeMatcher, RequestHandler handler,
                                                     Supplier<Response.Body> bodySupplier) {
        return (request, response) -> {
            ContentType contentType = request.body()
                    .flatMap(Request.Body::contentType)
                    .orElse(null);

            if (contentType != null && contentTypeMatcher.test(contentType)) {
                handler.handle(request, response);
            } else {
                response.setStatusCode(StatusCode.UNSUPPORTED_MEDIA_TYPE);
                response.setBody(bodySupplier.get());
            }
        };
    }

    private static Supplier<Response.Body> unsupportedMediaTypeBody() {
        return () -> Response.Body.fromString(StatusCode.internalReasonPhrase(StatusCode.UNSUPPORTED_MEDIA_TYPE), ContentType.TEXT_PLAIN).build();
    }
}
