/*
 * HttpBinEndpoints.java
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

package com.github.robtimus.test.httpserver.httpbin;

import static com.github.robtimus.test.httpserver.RequestHandler.requireMethod;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.ARGS;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.DATA;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.FILES;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.FORM;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.HEADERS;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.JSON;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.METHOD;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.ORIGIN;
import static com.github.robtimus.test.httpserver.httpbin.RequestField.URL;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.Body;
import com.github.robtimus.test.httpserver.ContentType;
import com.github.robtimus.test.httpserver.Endpoint;
import com.github.robtimus.test.httpserver.PathMatchResult;
import com.github.robtimus.test.httpserver.Request;
import com.github.robtimus.test.httpserver.RequestHandler;
import com.github.robtimus.test.httpserver.Response;
import com.github.robtimus.test.httpserver.StatusCode;

/**
 * A factory for endpoints similar to those of <a href="https://httpbin.org/">https://httpbin.org/</a>.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class HttpBinEndpoints {

    private static final HttpBinEndpoints NO_PREFIX = new HttpBinEndpoints("");

    // While technically not all, these are all that are supported by httpbin.org
    private static final Set<String> ALL_METHODS = Set.of("DELETE", "GET", "PATCH", "POST", "PUT");

    private static final Pattern COMMA_SPLIT_PATTERN = Pattern.compile(",");
    private static final Pattern ETAG_PATTERN = Pattern.compile("\\s*(?:W/)?\"?([^\"]+)\"?\\s*");

    private final String prefix;

    private HttpBinEndpoints(String prefix) {
        this.prefix = prefix;
    }

    /**
     * Returns a factory for <a href="https://httpbin.org/">https://httpbin.org/</a>-like endpoints with no prefix.
     *
     * @return A factory for <a href="https://httpbin.org/">https://httpbin.org/</a>-like endpoints with no prefix.
     */
    public static HttpBinEndpoints noPrefix() {
        return NO_PREFIX;
    }

    /**
     * Returns a factory for <a href="https://httpbin.org/">https://httpbin.org/</a>-like endpoints with a specific prefix.
     *
     * @param prefix The prefix to use. It should usually start with a {@code /} and not end with one, but this is no hard guarantee.
     * @return A factory for <a href="https://httpbin.org/">https://httpbin.org/</a>-like endpoints with the given prefix.
     * @throws NullPointerException If the given prefix is {@code null}.
     */
    public static HttpBinEndpoints withPrefix(String prefix) {
        Objects.requireNonNull(prefix);

        return new HttpBinEndpoints(prefix);
    }

    // HTTP Methods

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/delete_delete">DELETE /delete</a>.
     *
     * @return An endpoint similar to <code>DELETE /delete</code>.
     */
    public Endpoint delete() {
        return httpMethod("/delete", "DELETE", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/get_get">GET /get</a>.
     *
     * @return An endpoint similar to <code>GET /get</code>.
     */
    public Endpoint get() {
        return httpMethod("/get", "GET", URL, ARGS, HEADERS, ORIGIN);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/patch_patch">PATCH /patch</a>.
     *
     * @return An endpoint similar to <code>PATCH /patch</code>.
     */
    public Endpoint patch() {
        return httpMethod("/patch", "PATCH", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/post_post">POST /post</a>.
     *
     * @return An endpoint similar to <code>POST /post</code>.
     */
    public Endpoint post() {
        return httpMethod("/post", "POST", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/put_put">PUT /put</a>.
     *
     * @return An endpoint similar to <code>PUT /put</code>.
     */
    public Endpoint put() {
        return httpMethod("/put", "PUT", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    private Endpoint httpMethod(String path, String method, RequestField... fields) {
        return createEndpoint(path, method, (request, response) -> respondJson(request, response, fields));
    }

    // Auth; endpoints for digest-auth are omitted

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Auth/get_basic_auth__user___passwd_">GET /basic-auth/{user}/{passwd}</a>.
     *
     * @return An endpoint similar to <code>GET /basic-auth/{user}/{passwd}</code>.
     */
    public Endpoint basicAuth() {
        return createEndpoint("/basic-auth/(?<user>[^/]+)/(?<passwd>[^/]+)", "GET", basicAuth(StatusCode.UNAUTHORIZED));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Auth/get_bearer">GET /bearer</a>.
     *
     * @return An endpoint similar to <code>GET /bearer</code>.
     */
    public Endpoint bearer() {
        return createEndpoint("/bearer", "GET", (request, response) -> {
            String token = request.headers()
                    .firstValue("Authorization")
                    .filter(authorization -> authorization.startsWith("Bearer "))
                    .map(authorization -> authorization.substring(7))
                    .orElse(null);

            if (token != null) {
                respondJson(response, new JSONObject()
                        .put("authenticated", true)
                        .put("token", token));
            } else {
                response.statusCode(StatusCode.UNAUTHORIZED);
                response.addHeader("WWW-Authenticate", "Bearer");
            }
        });
    }

    /**
     * Returns an endpoint similar to
     * <a href="https://httpbin.org/#/Auth/get_hidden_basic_auth__user___passwd_">GET /hidden-basic-auth/{user}/{passwd}</a>.
     *
     * @return An endpoint similar to <code>GET /hidden-basic-auth/{user}/{passwd}</code>.
     */
    public Endpoint hiddenBasicAuth() {
        return createEndpoint("/hidden-basic-auth/(?<user>[^/]+)/(?<passwd>[^/]+)", "GET", basicAuth(StatusCode.NOT_FOUND));
    }

    private static RequestHandler basicAuth(int failureStatusCode) {
        return (request, response) -> {
            PathMatchResult pathMatchResult = request.pathMatchResult();
            String user = pathMatchResult.group("user");
            String passwd = pathMatchResult.group("passwd");

            if (hasBasicAuth(request, user, passwd)) {
                respondJson(response, new JSONObject()
                        .put("authenticated", true)
                        .put("user", user));
            } else {
                response.statusCode(failureStatusCode);
            }
        };
    }

    private static boolean hasBasicAuth(Request request, String user, String passwd) {
        String expectedCredentials = user + ":" + passwd;
        String expectedAuthorization = "Basic " + Base64.getEncoder().encodeToString(expectedCredentials.getBytes(StandardCharsets.UTF_8));

        return request.headers()
                .firstValue("Authorization")
                .filter(expectedAuthorization::equals)
                .isPresent();
    }

    // Status codes

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Status_codes/delete_status__codes_">DELETE /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/get_status__codes_">GET /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/patch_status__codes_">PATCH /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/post_status__codes_">POST /status/{codes}</a> and
     * <a href="https://httpbin.org/#/Status_codes/put_status__codes_">PUT/status/{codes}</a>. It only supports one specific code, not a comma
     * separated list of weighted codes. It allows only codes between 100 and 599, inclusive.
     *
     * @return An endpoint similar to <code>DELETE /status/{codes}</code>, <code>GET /status/{codes}</code>, <code>PATCH /status/{codes}</code>,
     *         <code>POST /status/{codes}</code> and <code>PUT/status/{codes}</code>.
     */
    public Endpoint status() {
        return createEndpoint("/status/(?<code>[1-5][0-9]{2})", ALL_METHODS, (request, response) -> {
            PathMatchResult pathMatchResult = request.pathMatchResult();
            int statusCode = Integer.parseInt(pathMatchResult.group("code"));

            response.statusCode(statusCode);
            switch (statusCode) {
                case 301:
                case 302:
                case 303:
                case 305:
                case 307:
                    response.addHeader("Location", "/redirect/1");
                    break;
                case 401:
                    response.addHeader("WWW-Authenticate", "Basic realm=\"Fake Realm\"");
                    break;
                case 402:
                    // httpbin.org is bit more crude here
                    response.body(Body.fromString("Screw you, pay me!", ContentType.TEXT_PLAIN));
                    response.addHeader("x-more-info", "http://vimeo.com/22053820");
                    break;
                case 406:
                    respondJson(response, statusCode, new JSONObject()
                            .put("message", "Client did not request a supported media type.")
                            .put("accept", new JSONArray()
                                    .put("image/webp")
                                    .put("image/svg+xml")
                                    .put("image/jpeg")
                                    .put("image/png")
                                    .put("image/*")));
                    break;
                case 407:
                    response.addHeader("Proxy-Authenticate", "Basic realm=\"Fake Realm\"");
                    break;
                case 418:
                    response.addHeader("x-more-info", "http://tools.ietf.org/html/rfc2324");
                    response.body(Body.fromResource(HttpBinEndpoints.class, "teapot.txt", ContentType.TEXT_PLAIN));
                    break;
                default:
                    // Just the status code is enough
                    break;
            }
        });
    }

    // Request inspection; ip omitted until we find a way to expose it

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_headers">GET /headers</a>.
     *
     * @return An endpoint similar to <code>GET /headers</code>.
     */
    public Endpoint headers() {
        return createEndpoint("/headers", "GET", (request, response) -> respondJson(request, response, HEADERS));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_user_agent">GET /user-agent</a>.
     *
     * @return An endpoint similar to <code>GET /user-agent</code>.
     */
    public Endpoint userAgent() {
        return createEndpoint("/user-agent", "GET", (request, response) -> {
            String userAgent = request.headers()
                    .firstValue("User-Agent")
                    .orElse(null);

            respondJson(response, new JSONObject().put("user-agent", userAgent != null ? userAgent : JSONObject.NULL));
        });
    }

    // Response inspection

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_inspection/get_cache">GET /cache</a>.
     *
     * @return An endpoint similar to <code>GET /cache</code>.
     */
    public Endpoint cache() {
        return createEndpoint("/cache", "GET", (request, response) -> {
            boolean isConditional = request.headers()
                    .firstValue("If-Modified-Since")
                    .filter(Predicate.not(String::isEmpty))
                    .or(() -> request.headers()
                            .firstValue("If-None-Match")
                            .filter(Predicate.not(String::isEmpty)))
                    .isPresent();

            if (isConditional) {
                response.statusCode(StatusCode.NOT_MODIFIED);
            } else {
                response.addHeader("Last-Modified", ZonedDateTime.now());
                response.addHeader("ETag", UUID.randomUUID().toString().replace("-", ""));
                respondJson(request, response, URL, ARGS, ORIGIN, HEADERS);
            }
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_inspection/get_cache__value_">GET /cache/{value}</a>.
     *
     * @return An endpoint similar to <code>GET /cache/{value}</code>.
     */
    public Endpoint cacheControl() {
        return createEndpoint("/cache/(?<value>-?\\d{1,10})", "GET", (request, response) -> {
            String value = request.pathMatchResult().group("value");
            response.addHeader("Cache-Control", "public, max-age=" + value);
            respondJson(request, response, URL, ARGS, ORIGIN, HEADERS);
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_inspection/get_etag__etag_">GET /etag/{etag}</a>.
     *
     * @return An endpoint similar to <code>GET /etag/{etag}</code>.
     */
    public Endpoint eTag() {
        return createEndpoint("/etag/(?<eTag>.*)", "GET", (request, response) -> {
            String eTag = request.pathMatchResult().group("eTag");

            Set<String> ifNoneMatch = findETags(request.headers()
                    .values("If-None-Match"));
            Set<String> ifMatch = findETags(request.headers()
                    .values("If-Match"));

            if (!ifNoneMatch.isEmpty()) {
                if (ifNoneMatch.contains(eTag) || ifNoneMatch.contains("*")) {
                    response.statusCode(StatusCode.NOT_MODIFIED);
                    response.addHeader("ETag", eTag);
                    return;
                }
            } else if (!ifMatch.isEmpty() && !ifMatch.contains(eTag) && !ifMatch.contains("*")) {
                response.statusCode(StatusCode.PRECONDITION_FAILED);
                return;
            }

            response.addHeader("ETag", eTag);
            respondJson(request, response, URL, ARGS, ORIGIN, HEADERS);
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_inspection/get_response_headers">GET /response-headers</a> and
     * <a href="https://httpbin.org/#/Response_inspection/post_response_headers">POST /response-headers</a>.
     *
     * @apiNote Any {@code Content-Type} or {@code Content-Length} query parameters will be ignored.
     *          Not ignoring them would lead to response headers not matching the response body.
     * @return An endpoint similar to <code>GET /response-headers</code> and <code>POST /response-headers</code>.
     */
    public Endpoint responseHeaders() {
        return createEndpoint("/response-headers", Set.of("GET", "POST"), (request, response) -> {
            request.queryParameters().forEach((name, value) -> {
                if (!"Content-Type".equalsIgnoreCase(name) && !"Content-Length".equalsIgnoreCase(name)) {
                    response.addHeader(name, value.orElse(""));
                }
            });

            JSONObject responseJson = new JSONObject();
            response.headers().forEach(responseJson::accumulate);

            ContentType contentType = ContentType.APPLICATION_JSON;
            responseJson.put("Content-Type", contentType.toString());
            Body body = Body.fromString(responseJson.toString(2), contentType);

            while (true) {
                OptionalLong originalContentLength = body.contentLength();
                responseJson.put("Content-Length", originalContentLength.orElseThrow());
                body = Body.fromString(responseJson.toString(2), contentType);
                if (body.contentLength().equals(originalContentLength)) {
                    break;
                }
            }

            response.body(body);
        });
    }

    private Set<String> findETags(Stream<String> headerValues) {
        return headerValues
                .flatMap(COMMA_SPLIT_PATTERN::splitAsStream)
                .map(value -> {
                    Matcher matcher = ETAG_PATTERN.matcher(value);
                    return matcher.matches() ? matcher.group(1) : null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    // Response formats; endpoint for brotli is omitted

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_deflate">GET /deflate</a>.
     *
     * @return An endpoint similar to <code>GET /deflate</code>.
     */
    public Endpoint deflate() {
        return createEndpoint("/deflate", "GET", (request, response) -> {
            JSONObject responseJson = RequestField.toJson(request, EnumSet.of(ORIGIN, HEADERS, METHOD));
            responseJson.put("deflated", true);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            // While most HTTP implementations would require a Deflater with nowrap set to true, httpbin.org works equivalent to nowrap set to false.
            try (OutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream)) {
                deflaterOutputStream.write(responseJson.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            response.statusCode(200);
            response.body(Body.fromBytes(outputStream.toByteArray(), ContentType.APPLICATION_JSON).withContentEncoding("deflate"));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_deny">GET /deny</a>.
     *
     * @return An endpoint similar to <code>GET /deny</code>.
     */
    public Endpoint deny() {
        return createEndpoint("/deny", "GET", (request, response) -> {
            response.statusCode(200);
            response.body(Body.fromResource(HttpBinEndpoints.class, "deny.txt", ContentType.TEXT_PLAIN));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_gzip">GET /gzip</a>.
     *
     * @return An endpoint similar to <code>GET /gzip</code>.
     */
    public Endpoint gzip() {
        return createEndpoint("/gzip", "GET", (request, response) -> {
            JSONObject responseJson = RequestField.toJson(request, EnumSet.of(ORIGIN, HEADERS, METHOD));
            responseJson.put("gzipped", true);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (OutputStream gzipOutputStream = new GZIPOutputStream(outputStream)) {
                gzipOutputStream.write(responseJson.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            response.statusCode(200);
            response.body(Body.fromBytes(outputStream.toByteArray(), ContentType.APPLICATION_JSON).withContentEncoding("gzip"));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_encoding_utf8">GET /encoding/utf8</a>.
     *
     * @return An endpoint similar to <code>GET /encoding/utf8</code>.
     */
    public Endpoint utf8Encoding() {
        return createEndpoint("/encoding/utf8", "GET", (request, response) -> {
            response.statusCode(200);
            response.body(Body.fromResource(HttpBinEndpoints.class, "UTF-8-demo.txt", ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_html">GET /html</a>.
     *
     * @return An endpoint similar to <code>GET /html</code>.
     */
    public Endpoint html() {
        return createEndpoint("/html", "GET", (request, response) -> {
            response.statusCode(200);
            response.body(Body.fromResource(HttpBinEndpoints.class, "moby.html", ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_json">GET /json</a>.
     *
     * @return An endpoint similar to <code>GET /json</code>.
     */
    public Endpoint json() {
        return createEndpoint("/json", "GET", (request, response) -> respondJson(response, new JSONObject()
                    .put("slideshow", new JSONObject()
                            .put("title", "Sample Slide Show") // NOSONAR
                            .put("date", "date of publication")
                            .put("author", "Yours Truly")
                            .put("slides", new JSONArray()
                                    .put(new JSONObject()
                                            .put("type", "all")
                                            .put("title", "Wake up to WonderWidgets!"))
                                    .put(new JSONObject()
                                            .put("type", "all")
                                            .put("title", "Overview")
                                            .put("items", new JSONArray()
                                                    .put("Why <em>WonderWidgets</em> are great")
                                                    .put("Who <em>buys</em> WonderWidgets")))))));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_robots_txt">GET /robots.txt</a>.
     *
     * @return An endpoint similar to <code>GET /robots.txt</code>.
     */
    public Endpoint robotsTxt() {
        return createEndpoint("/robots.txt", "GET", (request, response) -> {
            response.statusCode(200);
            response.body(Body.fromResource(HttpBinEndpoints.class, "robots.txt", ContentType.TEXT_PLAIN));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_xml">GET /xml</a>.
     *
     * @return An endpoint similar to <code>GET /xml</code>.
     */
    public Endpoint xml() {
        return createEndpoint("/xml", "GET", (request, response) -> {
            response.statusCode(200);
            response.body(Body.fromResource(HttpBinEndpoints.class, "sample.xml", ContentType.APPLICATION_XML));
        });
    }

    // utility

    private Endpoint createEndpoint(String path, RequestHandler requestHandler) {
        return Endpoint.of(Pattern.compile(prefix + path), requestHandler);
    }

    private Endpoint createEndpoint(String path, String method, RequestHandler requestHandler) {
        return createEndpoint(path, requireMethod(method, requestHandler));
    }

    private Endpoint createEndpoint(String path, Set<String> methods, RequestHandler requestHandler) {
        return createEndpoint(path, requireMethod(methods, requestHandler));
    }

    private static void respondJson(Response response, JSONObject responseObject) {
        respondJson(response, StatusCode.OK, responseObject);
    }

    private static void respondJson(Response response, int statusCode, JSONObject responseObject) {
        response.statusCode(statusCode)
                .body(Body.fromString(responseObject.toString(2), ContentType.APPLICATION_JSON));
    }

    private static void respondJson(Request request, Response response, RequestField... fields) {
        respondJson(request, response, StatusCode.OK, fields);
    }

    private static void respondJson(Request request, Response response, int statusCode, RequestField... fields) {
        Set<RequestField> fieldSet = EnumSet.of(fields[0], fields);
        JSONObject responseJson = RequestField.toJson(request, fieldSet);
        respondJson(response, statusCode, responseJson);
    }
}
