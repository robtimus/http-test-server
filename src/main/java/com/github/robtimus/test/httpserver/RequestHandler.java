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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.ListIterator;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.eclipse.jetty.http.HttpHeader;
import com.github.robtimus.test.httpserver.auth.AuthenticationResult;
import com.github.robtimus.test.httpserver.auth.HttpAuthenticator;

/**
 * A handler for requests.
 *
 * @author Rob Spoor
 */
@FunctionalInterface
@SuppressWarnings("nls")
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
     * Returns a {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
     * If not the handler will set a 401 status code and a plain text {@code "Unauthorized"} body.
     *
     * @param authenticator The authenticator for {@code Authorization} header values.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @return A {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
     * @throws NullPointerException If the given authenticator or request handler is {@code null}.
     */
    static RequestHandler requireAuthorization(HttpAuthenticator authenticator, RequestHandler handler) {
        return requireAuthorization(authenticator, handler, unauthorizedBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
     * If not the handler will set a 401 status code.
     *
     * @param authenticator The authenticator for {@code Authorization} header values.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @param bodySupplier A supplier for the 401 response body.
     * @return A {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
     * @throws NullPointerException If the given authenticator, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireAuthorization(HttpAuthenticator authenticator, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        Objects.requireNonNull(authenticator);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return (request, response) -> {
            String authorization = request.headers().firstValue(HttpHeader.AUTHORIZATION.asString()).orElse(null);
            AuthenticationResult authenticationResult = authenticator.authenticate(authorization);
            if (authenticationResult instanceof AuthenticationResult.Failure failure) {
                response.setStatusCode(StatusCode.UNAUTHORIZED);
                response.addHeader(HttpHeader.WWW_AUTHENTICATE.asString(), failure.challenge().value());
                response.setBody(bodySupplier.get());
            } else {
                if (authenticationResult instanceof AuthenticationResult.Success success) {
                    request.setPrincipal(success.principal());
                }
                handler.handle(request, response);
            }
        };
    }

    private static Supplier<Response.Body> unauthorizedBody() {
        return () -> Response.Body.forStatusCode(StatusCode.UNAUTHORIZED);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed method.
     * If not the handler will set a 405 status code and a plain text {@code "Method Not Allowed"} body.
     *
     * @param method The allowed method.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @return A {@code RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If the given method or request handler is {@code null}.
     */
    static RequestHandler requireMethod(String method, RequestHandler handler) {
        return requireMethod(method, handler, methodNotAllowedBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed method.
     * If not the handler will set a 405 status code.
     *
     * @param method The allowed method.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @param bodySupplier A supplier for the 405 response body.
     * @return A {@code RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If the given method, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireMethod(String method, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        Objects.requireNonNull(method);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return requireMethod(method::equalsIgnoreCase, handler, bodySupplier);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed method.
     * If not the handler will set a 405 status code and a plain text {@code "Method Not Allowed"} body.
     *
     * @param methods The allowed methods.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @return A {@code RequestHandler} that checks that requests have an allowed method.
     * @throws NullPointerException If any of the given methods or the given request handler is {@code null}.
     */
    static RequestHandler requireMethod(Collection<String> methods, RequestHandler handler) {
        return requireMethod(methods, handler, methodNotAllowedBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed method.
     * If not the handler will set a 405 status code.
     *
     * @param methods The allowed methods.
     * @param handler The handler to delegate to if the request has an allowed method.
     * @param bodySupplier A supplier for the 405 response body.
     * @return A {@code RequestHandler} that checks that requests have an allowed method.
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
        return () -> Response.Body.forStatusCode(StatusCode.METHOD_NOT_ALLOWED);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed content type.
     * If not the handler will set a 415 status code and a plain text {@code "Unsupported Media Type"} body.
     *
     * @param contentType The allowed content type.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @return A {@code RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If the given content type or request handler is {@code null}.
     */
    static RequestHandler requireContentType(ContentType contentType, RequestHandler handler) {
        return requireContentType(contentType, handler, unsupportedMediaTypeBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed content type.
     * If not the handler will set a 415 status code.
     *
     * @param contentType The allowed content type.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @param bodySupplier A supplier for the 415 response body.
     * @return A {@code RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If the given content type, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireContentType(ContentType contentType, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        Objects.requireNonNull(contentType);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return requireContentType(ct -> ct.matches(contentType), handler, bodySupplier);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed content type.
     * If not the handler will set a 415 status code and a plain text {@code "Unsupported Media Type"} body.
     *
     * @param contentTypes The allowed content types.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @return A {@code RequestHandler} that checks that requests have an allowed content type.
     * @throws NullPointerException If any of the given content types or the given request handler is {@code null}.
     */
    static RequestHandler requireContentType(Collection<ContentType> contentTypes, RequestHandler handler) {
        return requireContentType(contentTypes, handler, unsupportedMediaTypeBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an allowed content type.
     * If not the handler will set a 415 status code.
     *
     * @param contentTypes The allowed content types.
     * @param handler The handler to delegate to if the request has an allowed content type.
     * @param bodySupplier A supplier for the 415 response body.
     * @return A {@code RequestHandler} that checks that requests have an allowed content type.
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
        return () -> Response.Body.forStatusCode(StatusCode.UNSUPPORTED_MEDIA_TYPE);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts the given content type.
     * If not the handler will set a 406 status code and a plain text {@code "Not Acceptable"} body.
     *
     * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
     *          That means that you can give specific content types instead of also having to give wildcards.
     * @param contentType The acceptable content type.
     * @param handler The handler to delegate to if the request has an {@code Accept} header that accepts the given content type.
     * @return A {@code RequestHandler} that checks that requests have have an {@code Accept} header that accepts the given content type.
     * @throws NullPointerException If the given content type, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireAccept(ContentType contentType, RequestHandler handler) {
        return requireAccept(contentType, handler, notAcceptableBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts the given content type.
     * If not the handler will set a 406 status code.
     *
     * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
     *          That means that you can give specific content types instead of also having to give wildcards.
     * @param contentType The acceptable content type.
     * @param handler The handler to delegate to if the request has an {@code Accept} header that accepts the given content type.
     * @param bodySupplier A supplier for the 406 response body.
     * @return A {@code RequestHandler} that checks that requests have have an {@code Accept} header that accepts the given content type.
     * @throws NullPointerException If the given content types, request handler or body supplier is {@code null}.
     */
    static RequestHandler requireAccept(ContentType contentType, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        return requireAccept(List.of(contentType), handler, bodySupplier);
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts any of the given content types.
     * If not the handler will set a 406 status code and a plain text {@code "Not Acceptable"} body.
     *
     * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
     *          That means that you can give specific content types instead of also having to give wildcards.
     * @param contentTypes The acceptable content types.
     * @param handler The handler to delegate to if the request has an {@code Accept} header that accepts any of the given content types.
     * @return A {@code RequestHandler} that checks that requests have have an {@code Accept} header that accepts any of the given content types.
     * @throws NullPointerException If any of the given content types or the given request handler or body supplier is {@code null}.
     */
    static RequestHandler requireAccept(Collection<ContentType> contentTypes, RequestHandler handler) {
        return requireAccept(contentTypes, handler, notAcceptableBody());
    }

    /**
     * Returns a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts any of the given content types.
     * If not the handler will set a 406 status code.
     *
     * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
     *          That means that you can give specific content types instead of also having to give wildcards.
     * @param contentTypes The acceptable content types.
     * @param handler The handler to delegate to if the request has an {@code Accept} header that accepts any of the given content types.
     * @param bodySupplier A supplier for the 406 response body.
     * @return A {@code RequestHandler} that checks that requests have have an {@code Accept} header that accepts any of the given content types.
     * @throws NullPointerException If any of the given content types or the given request handler or body supplier is {@code null}.
     */
    static RequestHandler requireAccept(Collection<ContentType> contentTypes, RequestHandler handler, Supplier<Response.Body> bodySupplier) {
        contentTypes.forEach(Objects::requireNonNull);
        Objects.requireNonNull(handler);
        Objects.requireNonNull(bodySupplier);

        return (request, response) -> {
            List<ContentType> acceptableContentTypes = acceptableContentTypes(request);
            for (ContentType contentType : contentTypes) {
                if (accept(acceptableContentTypes, contentType, (act, ct) -> ct.matches(act)) > 0) {
                    handler.handle(request, response);
                    return;
                }
            }
            response.setStatusCode(StatusCode.NOT_ACCEPTABLE);
            response.setBody(bodySupplier.get());
        };
    }

    private static List<ContentType> acceptableContentTypes(Request request) {
        return request.headers()
                .firstValue(HttpHeader.ACCEPT.asString())
                .stream()
                .flatMap(Header::splitValue)
                .map(ContentType::parseLenient)
                .filter(Objects::nonNull)
                .toList();
    }

    private static double accept(Collection<ContentType> acceptableContentTypes, ContentType contentType,
                                 BiPredicate<ContentType, ContentType> contentTypeMatcher) {

        for (ContentType acceptableContentType : acceptableContentTypes) {
            if (contentTypeMatcher.test(acceptableContentType, contentType)) {
                String q = acceptableContentType.parameter("q").orElse(null);
                return q != null ? Double.parseDouble(q) : 1;
            }
        }
        return 0;
    }

    private static Supplier<Response.Body> notAcceptableBody() {
        return () -> Response.Body.forStatusCode(StatusCode.NOT_ACCEPTABLE);
    }

    /**
     * Returns a {@code RequestHandler} that sets a specific HTTP status code representing an error.
     * If the reason phrase for the status code could be determined, the response will have a plain text body containing that reason phrase.
     * Otherwise the response will not have any body.
     *
     * @param statusCode The HTTP status code to set.
     * @return A {@code RequestHandler} that sets the given HTTP status code.
     * @throws IllegalArgumentException If the given status code is less than 400 or higher than 599.
     */
    static RequestHandler setErrorCode(int statusCode) {
        if (statusCode < 400) {
            throw new IllegalArgumentException(statusCode + " < 400");
        }
        if (statusCode > 599) {
            throw new IllegalArgumentException(statusCode + " > 599");
        }
        return (request, response) -> {
            response.setStatusCode(statusCode);
            Response.Body.forStatusCode(statusCode).ifPresent(response::setBody);
        };
    }

    /**
     * Returns a {@code RequestHandler} that sets a specific HTTP status code representing an error.
     * The response will have a plain text body containing the reason phrase for the status code.
     *
     * @param statusCode The HTTP status code to set.
     * @return A {@code RequestHandler} that sets the given HTTP status code.
     * @throws NullPointerException If the given status code is {@code null}.
     * @throws IllegalArgumentException If the given status code's {@linkplain StatusCode#value() value} is less than 400.
     */
    static RequestHandler setErrorCode(StatusCode statusCode) {
        return setErrorCode(statusCode.value());
    }

    /**
     * Returns a {@code RequestHandler} that sets a 404 status code and a plain text {@code "Not Found: <request-path>"} body.
     * This method is similar to {@link #setErrorCode(StatusCode) setErrorCode(StatusCode.NOT_FOUND)}, but the response body will additionally include
     * the request path.
     *
     * @return A {@code RequestHandler} that sets a 404 status code and a plain text {@code "Not Found: <request-path>"} body.
     */
    static RequestHandler notFound() {
        return (request, response) -> {
            response.setStatusCode(StatusCode.NOT_FOUND);
            String bodyText = "%s: %s".formatted(StatusCode.NOT_FOUND.reasonPhrase(), request.path().value());
            response.setBody(Response.Body.fromString(bodyText, ContentType.TEXT_PLAIN));
        };
    }

    /**
     * Creates a builder for {@link RequestHandler} instances that perform a {@code switch}-like operation on the request's HTTP method.
     * Unlike {@link #requireMethod(String, RequestHandler)} and its overloads, this allows different handling for each HTTP method. For instance:
     * <pre>{@code
     * RequestHandler handler = RequestHandler.switchMethod()
     *         .caseWhen("GET").then((request, response) -> handleGet(request, response))
     *         .caseWhen("PUT").then((request, response) -> handlePut(request, response))
     *         .caseWhen("DELETE").then((request, response) -> handleDelete(request, response))
     *         .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED));
     * }</pre>
     * <p>
     * Any {@code null} case added to the created builder will never be matched, as a request's HTTP method will never be {@code null}.
     *
     * @return The created builder.
     */
    static SwitchBuilder<String> switchMethod() {
        return SwitchBuilder.of(Request::method, SwitchBuilder.Matcher.forPredicate(String::equalsIgnoreCase));
    }

    /**
     * Creates a builder for {@link RequestHandler} instances that perform a {@code switch}-like operation on the request's {@code Access} header,
     * if present. This allows the best matching case to be used. Any {@code null} case added to the created builder will match the absence of the
     * {@code Access} header. For instance, to default to a PNG image if no {@code Accept} header is present:
     * <pre>{@code
     * RequestHandler handler = RequestHandler.switchAccept()
     *         .caseWhen(ContentType.IMAGE_WEBP).then((request, response) -> returnWebpImage(response))
     *         .caseWhen(ContentType.IMAGE_PNG, ContentType.IMAGE_WILDCARD, null).then((request, response) -> returnPngImage(response))
     *         .caseWhen(ContentType.IMAGE_SVG).then((request, response) -> returnSvgImage(response))
     *         .orElse(RequestHandler.setErrorCode(StatusCode.NOT_ACCEPTABLE));
     * }</pre>
     *
     * @apiNote Content types will be matched on mime type. That means that to support wildcards, these must be matched as cases.
     *          The given example will lead to a 406 response if the {@code Accept} header has value <code> image/bmp,&#42;/&#42;</code>.
     * @return The created builder.
     */
    static SwitchBuilder<ContentType> switchAccept() {
        Function<Request, List<ContentType>> acceptExtractor = RequestHandler::acceptableContentTypes;

        SwitchBuilder.Matcher<List<ContentType>, ContentType> contentTypeMatcher = (contentTypes, match) -> {
            if (match == null) {
                return contentTypes.isEmpty() ? 1 : 0;
            }
            return accept(contentTypes, match, (act, ct) -> act.mimeType().equals(ct.mimeType()));
        };

        return SwitchBuilder.of(acceptExtractor, contentTypeMatcher);
    }

    /**
     * A builder for {@link RequestHandler} instances that perform a {@code switch}-like operation on an aspect of the request.
     * Created {@link RequestHandler} instances will delegate to the {@link RequestHandler} for the first case that matches, or the default
     * {@link RequestHandler} if no case matches. For example, to create a builder similar to that created by {@link RequestHandler#switchMethod()},
     * use the following:
     * <pre>{@code
     * SwitchBuilder.of(Request::method, SwitchBuilder.Matcher.forPredicate(String::equalsIgnoreCase));
     * }</pre>
     * Here, the intermediate state is the request's HTTP method itself, and it is compared to each case (which are HTTP methods) case insensitively.
     * <p>
     * The returned {@code SwitchBuilder} can then be used like this:
     * <pre>{@code
     * RequestHandler handler = RequestHandler.Switcher.of(Request::method, String::equalsIgnoreCase)
     *         .caseWhen("GET").then((request, response) -> handleGet(request, response))
     *         .caseWhen("PUT").then((request, response) -> handlePut(request, response))
     *         .caseWhen("DELETE").then((request, response) -> handleDelete(request, response))
     *         .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED));
     * }</pre>
     *
     * @author Rob Spoor
     * @param <T> The type of object to use for each case.
     */
    // This class is not part of the RequestHandler contract but a specific implementation
    @SuppressWarnings("squid:S9398")
    final class SwitchBuilder<T> {

        private final List<Case<T>> cases;
        private final BiFunction<Request, List<Case<T>>, RequestHandler> requestHandlerLookup;

        private SwitchBuilder(BiFunction<Request, List<Case<T>>, RequestHandler> requestHandlerLookup) {
            this.cases = new ArrayList<>();
            this.requestHandlerLookup = requestHandlerLookup;
        }

        /**
         * Creates a new builder. This builder will extract some intermediary state from the request, then match against that.
         *
         * @param <S> The type of the intermediary state.
         * @param <T> The type of objects to use for each case.
         * @param stateExtractor A function that extracts the intermediary state from the request.
         * @param matcher An object that determines whether a case matches. It should be able to handle {@code null} values for its second argument,
         *                otherwise any {@link RequestHandler} created by the builder will throw a {@link NullPointerException} if a {@code null}
         *                case is {@linkplain #caseWhen(Object, Object...) added}.
         * @return The created builder.
         * @throws NullPointerException If the given function or matcher is {@code null}.
         */
        public static <S, T> SwitchBuilder<T> of(Function<Request, S> stateExtractor, Matcher<S, T> matcher) {
            Objects.requireNonNull(stateExtractor);
            Objects.requireNonNull(matcher);

            return new SwitchBuilder<>((request, caseList) -> {
                S state = stateExtractor.apply(request);
                return findRequestHandler(state, caseList, matcher);
            });
        }

        /**
         * Creates a new builder. This method is a specialization of {@link #of(Function, Matcher)} that uses the request itself as intermediary
         * state.
         *
         * @param <T> The type of objects to use for each case.
         * @param matcher An object that determines whether a case matches. It should be able to handle {@code null} values for its second argument,
         *                otherwise any {@link RequestHandler} created by the builder will throw a {@link NullPointerException} if a {@code null}
         *                case is {@linkplain #caseWhen(Object, Object...) added}.
         * @return The created builder.
         * @throws NullPointerException If the given matcher is {@code null}.
         */
        public static <T> SwitchBuilder<T> of(Matcher<Request, T> matcher) {
            return of(Function.identity(), matcher);
        }

        private static <S, T> RequestHandler findRequestHandler(S state, List<Case<T>> caseList, Matcher<S, T> matcher) {
            RequestHandler bestMatch = null;
            double bestMatchWeight = 0;
            for (Case<T> c : caseList) {
                for (T match : c.matches) {
                    double weight = matcher.match(state, match);
                    if (weight >= 1) {
                        return c.requestHandler;
                    }
                    // This implicitly checks that weight > 0, as bestMatchWeight will always be >= 0
                    if (weight > bestMatchWeight) {
                        bestMatch = c.requestHandler;
                        bestMatchWeight = weight;
                    }
                }
            }
            // This will still be null if there are no matches with a weight > 0
            return bestMatch;
        }

        /**
         * Returns an object that can be used to add a case. The case will not be actually added until {@link CaseMatcher#then(RequestHandler)} is
         * called on the returned object.
         *
         * @param match The first object to match against.
         * @param additionalMatches Zero or more objects to match against.
         * @return An object that can be used to add a case.
         */
        @SafeVarargs
        public final CaseMatcher<T> caseWhen(T match, T... additionalMatches) {
            List<T> matches = new ArrayList<>();
            matches.add(match);
            Collections.addAll(matches, additionalMatches);
            return new CaseMatcher<>(this, matches);
        }

        /**
         * Creates a {@link RequestHandler} that performs a {@code switch}-like operation on requests.
         *
         * @param requestHandler The {@link RequestHandler} to use when no case matches.
         * @return The created {@link RequestHandler}.
         * @throws NullPointerException If the given {@link RequestHandler} is {@code null}.
         */
        public RequestHandler orElse(RequestHandler requestHandler) {
            Objects.requireNonNull(requestHandler);

            List<Case<T>> currentCases = List.copyOf(cases);

            return (request, response) -> {
                RequestHandler bestRequestHandler = requestHandlerLookup.apply(request, currentCases);
                if (bestRequestHandler == null) {
                    bestRequestHandler = requestHandler;
                }
                bestRequestHandler.handle(request, response);
            };
        }

        /**
         * An interface for matching intermediary state against values.
         *
         * @author Rob Spoor
         * @param <S> The type of the intermediary state.
         * @param <T> The type of objects to match against.
         */
        public interface Matcher<S, T> {

            /**
             * Matches a value against intermediary state.
             *
             * @param state The intermediary state to match against.
             * @param value The value to match.
             * @return A value that indicates the weight of the match, where a higher value indicates a better match, 0 or a negative value indicates
             *         there is no match and 1 or a higher value indicates a perfect match.
             */
            double match(S state, T value);

            /**
             * Returns a matcher that delegates to a predicate. If the input to the matcher matches the predicate the weight will be 1, otherwise 0.
             *
             * @param <S> The type of the intermediary state.
             * @param <T> The type of objects to match against.
             * @param predicate The predicate to delegate to.
             * @return A matcher that delegates to the given predicate.
             */
            static <S, T> Matcher<S, T> forPredicate(BiPredicate<? super S, ? super T> predicate) {
                Objects.requireNonNull(predicate);
                return (state, value) -> predicate.test(state, value) ? 1 : 0;
            }
        }

        /**
         * An object that specifies the matches for one specific case.
         *
         * @author Rob Spoor
         * @param <T> The type of object to use for each case.
         */
        public static final class CaseMatcher<T> {

            private final SwitchBuilder<T> switchBuilder;
            private final List<T> matches;

            private CaseMatcher(SwitchBuilder<T> switchBuilder, List<T> matches) {
                this.switchBuilder = switchBuilder;
                this.matches = matches;
            }

            /**
             * Adds the case to the {@link SwitchBuilder} from which this object was returned.
             *
             * @param requestHandler The {@link RequestHandler} to call if the case matches the request.
             * @return The {@link SwitchBuilder} from which this object was returned.
             * @throws NullPointerException If the given {@link RequestHandler} is {@code null}.
             */
            public SwitchBuilder<T> then(RequestHandler requestHandler) {
                Objects.requireNonNull(requestHandler);
                switchBuilder.cases.add(new Case<>(matches, requestHandler));
                return switchBuilder;
            }
        }

        private record Case<T>(List<T> matches, RequestHandler requestHandler) {
        }
    }

    /**
     * Returns a new builder for {@code RequestHandler} chains. {@code RequestHandler} instances are evaluated in order they are added.
     *
     * This is an alternative to nesting {@code RequestHandler} instances with methods like {@link #requireMethod(String, RequestHandler)}
     * or {@link #requireAuthorization(HttpAuthenticator, RequestHandler)}.
     * The following two code snippets are semantically equivalent:
     * <pre><code>
     * RequestHandler handler = RequestHandler.requireAuthentication(
     *         authenticator,
     *         RequestHandler.requireMethod(
     *                 "POST",
     *                 RequestHandler.requireContentType(
     *                         ContentType.APPLICATION_JSON,
     *                         RequestHandler.requireAccept(
     *                                 ContentType.APPLICATION_JSON,
     *                                 (request, response) -> {
     *                                     ...
     *                                 }
     *                         )
     *                 )
     *         )
     * );
     * </code></pre>
     * <pre><code>
     * RequestHandler handler = RequestHandler.chain()
     *         .requireAuthentication(authenticator)
     *         .requireMethod("POST")
     *         .requireContentType(ContentType.APPLICATION_JSON)
     *         .requireAccept(ContentType.APPLICATION_JSON)
     *         .endWith((request, response) -> {
     *             ...
     *         });
     * </code></pre>
     *
     * @return A new builder for {@code RequestHandler} chains.
     */
    static ChainBuilder chain() {
        return new ChainBuilder();
    }

    /**
     * A builder for {@link RequestHandler} chains. {@link RequestHandler} instances are evaluated in order they are added.
     *
     * This is an alternative to nesting {@link RequestHandler} instances with methods like
     * {@link RequestHandler#requireMethod(String, RequestHandler)} or {@link RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler)}.
     *
     * @author Rob Spoor
     */
    // This class is not part of the RequestHandler contract but a specific implementation
    @SuppressWarnings("squid:S9398")
    final class ChainBuilder {

        private final List<UnaryOperator<RequestHandler>> chain;

        private ChainBuilder() {
            this.chain = new ArrayList<>();
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
         * If not the handler will set a 401 status code and a plain text {@code "Unauthorized"} body.
         *
         * @param authenticator The authenticator for {@code Authorization} header values.
         * @return This object.
         * @throws NullPointerException If the given authenticator is {@code null}.
         * @see RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler)
         */
        public ChainBuilder requireAuthorization(HttpAuthenticator authenticator) {
            return requireAuthorization(authenticator, unauthorizedBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed {@code Authorization} header value.
         * If not the handler will set a 401 status code.
         *
         * @param authenticator The authenticator for {@code Authorization} header values.
         * @param bodySupplier A supplier for the 401 response body.
         * @return This object.
         * @throws NullPointerException If the given authenticator or body supplier is {@code null}.
         * @see RequestHandler#requireAuthorization(HttpAuthenticator, RequestHandler, Supplier)
         */
        public ChainBuilder requireAuthorization(HttpAuthenticator authenticator, Supplier<Response.Body> bodySupplier) {
            Objects.requireNonNull(authenticator);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireAuthorization(authenticator, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed method.
         * If not the handler will set a 405 status code and a plain text {@code "Method Not Allowed"} body.
         *
         * @param method The allowed method.
         * @return This object.
         * @throws NullPointerException If the given method is {@code null}.
         * @see RequestHandler#requireMethod(String, RequestHandler)
         */
        public ChainBuilder requireMethod(String method) {
            return requireMethod(method, methodNotAllowedBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed method.
         * If not the handler will set a 405 status code.
         *
         * @param method The allowed method.
         * @param bodySupplier A supplier for the 405 response body.
         * @return This object.
         * @throws NullPointerException If the given method or body supplier is {@code null}.
         * @see RequestHandler#requireMethod(String, RequestHandler, Supplier)
         */
        public ChainBuilder requireMethod(String method, Supplier<Response.Body> bodySupplier) {
            Objects.requireNonNull(method);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireMethod(method, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed method.
         * If not the handler will set a 405 status code and a plain text {@code "Method Not Allowed"} body.
         *
         * @param methods The allowed methods.
         * @return This object.
         * @throws NullPointerException If any of the given methods is {@code null}.
         * @see RequestHandler#requireMethod(Collection, RequestHandler)
         */
        public ChainBuilder requireMethod(Collection<String> methods) {
            return requireMethod(methods, methodNotAllowedBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed method.
         * If not the handler will set a 405 status code.
         *
         * @param methods The allowed methods.
         * @param bodySupplier A supplier for the 405 response body.
         * @return This object.
         * @throws NullPointerException If any of the given methods or the given body supplier is {@code null}.
         * @see RequestHandler#requireMethod(Collection, RequestHandler, Supplier)
         */
        public ChainBuilder requireMethod(Collection<String> methods, Supplier<Response.Body> bodySupplier) {
            methods.forEach(Objects::requireNonNull);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireMethod(methods, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed content type.
         * If not the handler will set a 415 status code and a plain text {@code "Unsupported Media Type"} body.
         *
         * @param contentType The allowed content type.
         * @return This object.
         * @throws NullPointerException If the given content type is {@code null}.
         * @see RequestHandler#requireContentType(Collection, RequestHandler)
         */
        public ChainBuilder requireContentType(ContentType contentType) {
            return requireContentType(contentType, unsupportedMediaTypeBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed content type.
         * If not the handler will set a 415 status code.
         *
         * @param contentType The allowed content type.
         * @param bodySupplier A supplier for the 415 response body.
         * @return This object.
         * @throws NullPointerException If the given content type or body supplier is {@code null}.
         * @see RequestHandler#requireContentType(ContentType, RequestHandler, Supplier)
         */
        public ChainBuilder requireContentType(ContentType contentType, Supplier<Response.Body> bodySupplier) {
            Objects.requireNonNull(contentType);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireContentType(contentType, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed content type.
         * If not the handler will set a 415 status code and a plain text {@code "Unsupported Media Type"} body.
         *
         * @param contentTypes The allowed content types.
         * @return This object.
         * @throws NullPointerException If any of the given content types is {@code null}.
         * @see RequestHandler#requireContentType(Collection, RequestHandler)
         */
        public ChainBuilder requireContentType(Collection<ContentType> contentTypes) {
            return requireContentType(contentTypes, unsupportedMediaTypeBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an allowed content type.
         * If not the handler will set a 415 status code.
         *
         * @param contentTypes The allowed content types.
         * @param bodySupplier A supplier for the 415 response body.
         * @return This object.
         * @throws NullPointerException If any of the given content types or the given body supplier is {@code null}.
         * @see RequestHandler#requireContentType(Collection, RequestHandler, Supplier)
         */
        public ChainBuilder requireContentType(Collection<ContentType> contentTypes, Supplier<Response.Body> bodySupplier) {
            contentTypes.forEach(Objects::requireNonNull);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireContentType(contentTypes, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts the given content type.
         * If not the handler will set a 406 status code and a plain text {@code "Not Acceptable"} body.
         *
         * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
         *          That means that you can give specific content types instead of also having to give wildcards.
         * @param contentType The acceptable content type.
         * @return This object.
         * @throws NullPointerException If the given content type or body supplier is {@code null}.
         * @see RequestHandler#requireAccept(ContentType, RequestHandler)
         */
        public ChainBuilder requireAccept(ContentType contentType) {
            return requireAccept(contentType, notAcceptableBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts the given content type.
         * If not the handler will set a 406 status code.
         *
         * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
         *          That means that you can give specific content types instead of also having to give wildcards.
         * @param contentType The acceptable content type.
         * @param bodySupplier A supplier for the 406 response body.
         * @return This object.
         * @throws NullPointerException If the given content types or body supplier is {@code null}.
         * @see RequestHandler#requireAccept(ContentType, RequestHandler, Supplier)
         */
        public ChainBuilder requireAccept(ContentType contentType, Supplier<Response.Body> bodySupplier) {
            Objects.requireNonNull(contentType);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireAccept(contentType, handler, bodySupplier));
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts any of the given content types.
         * If not the handler will set a 406 status code and a plain text {@code "Not Acceptable"} body.
         *
         * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
         *          That means that you can give specific content types instead of also having to give wildcards.
         * @param contentTypes The acceptable content types.
         * @return This object.
         * @throws NullPointerException If any of the given content types or the given body supplier is {@code null}.
         * @see RequestHandler#requireAccept(Collection, RequestHandler)
         */
        public ChainBuilder requireAccept(Collection<ContentType> contentTypes) {
            return requireAccept(contentTypes, notAcceptableBody());
        }

        /**
         * Adds a {@code RequestHandler} that checks that requests have an {@code Accept} header that accepts any of the given content types.
         * If not the handler will set a 406 status code.
         *
         * @apiNote Content types will be matched using {@link ContentType#matches(ContentType)}, not on mime type like {@link #switchAccept()}.
         *          That means that you can give specific content types instead of also having to give wildcards.
         * @param contentTypes The acceptable content types.
         * @param bodySupplier A supplier for the 406 response body.
         * @return This object.
         * @throws NullPointerException If any of the given content types or the given request handler or body supplier is {@code null}.
         * @see RequestHandler#requireAccept(Collection, RequestHandler, Supplier)
         */
        public ChainBuilder requireAccept(Collection<ContentType> contentTypes, Supplier<Response.Body> bodySupplier) {
            contentTypes.forEach(Objects::requireNonNull);
            Objects.requireNonNull(bodySupplier);

            return add(handler -> RequestHandler.requireAccept(contentTypes, handler, bodySupplier));
        }

        /**
         * Adds a custom non-final {@link RequestHandler} to the chain. The given operator takes the next {@link RequestHandler} in the chain and
         * should return a {@link RequestHandler} that either sends the response itself or delegates to the operator argument.
         *
         * @param next An operator that will return the next {@link RequestHandler} in the chain.
         * @return This object.
         * @throws NullPointerException If the given operator is {@code null}.
         */
        public ChainBuilder add(UnaryOperator<RequestHandler> next) {
            Objects.requireNonNull(next);
            chain.add(next);
            return this;
        }

        /**
         * Adds the final {@link RequestHandler} to the chain.
         *
         * @param handler The {@link RequestHandler} to delegate to when all other {@link RequestHandler}s in the chain delegate to the next
         *                {@link RequestHandler}.
         * @return A {@link RequestHandler} that will delegate to the first {@link RequestHandler} in the chain, which in turn may or may not delegate
         *         to the next {@link RequestHandler} in the chain, up to the given {@link RequestHandler}.
         * @throws NullPointerException If the given {@link RequestHandler} is {@code null}.
         */
        public RequestHandler endWith(RequestHandler handler) {
            Objects.requireNonNull(handler);

            RequestHandler result = handler;
            for (ListIterator<UnaryOperator<RequestHandler>> iterator = chain.listIterator(chain.size()); iterator.hasPrevious(); ) {
                result = iterator.previous().apply(result);
            }
            return result;
        }
    }
}
