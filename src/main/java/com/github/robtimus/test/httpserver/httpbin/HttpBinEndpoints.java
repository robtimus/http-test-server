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
import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpHeaderValue;
import org.json.JSONArray;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.ContentType;
import com.github.robtimus.test.httpserver.Cookie;
import com.github.robtimus.test.httpserver.Endpoint;
import com.github.robtimus.test.httpserver.Header;
import com.github.robtimus.test.httpserver.Headers;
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

    // While technically not all, these are all that are supported by httpbin.org
    private static final Set<String> ALL_METHODS = Set.of("DELETE", "GET", "PATCH", "POST", "PUT");

    private static final String LOCATION_HEADER = "Location";

    private static final Pattern ETAG_PATTERN = Pattern.compile("(?:W/)?\"?([^\"]+)\"?");
    private static final Pattern RANGE_PATTERN = Pattern.compile("bytes=(?<first>\\d*)-(?<last>\\d*)");

    private static final Set<String> ENV_COOKIES = Set.of(
            "_gauges_unique",
            "_gauges_unique_year",
            "_gauges_unique_month",
            "_gauges_unique_day",
            "_gauges_unique_hour",
            "__utmz",
            "__utma",
            "__utmb");

    private HttpBinEndpoints() {
    }

    // HTTP Methods

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/delete_delete">DELETE /delete</a>.
     *
     * @return An endpoint similar to <code>DELETE /delete</code>.
     */
    public static Endpoint delete() {
        return httpMethod("/delete", "DELETE", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/get_get">GET /get</a>.
     *
     * @return An endpoint similar to <code>GET /get</code>.
     */
    public static Endpoint get() {
        return httpMethod("/get", "GET", URL, ARGS, HEADERS, ORIGIN);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/patch_patch">PATCH /patch</a>.
     *
     * @return An endpoint similar to <code>PATCH /patch</code>.
     */
    public static Endpoint patch() {
        return httpMethod("/patch", "PATCH", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/post_post">POST /post</a>.
     *
     * @return An endpoint similar to <code>POST /post</code>.
     */
    public static Endpoint post() {
        return httpMethod("/post", "POST", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/HTTP_Methods/put_put">PUT /put</a>.
     *
     * @return An endpoint similar to <code>PUT /put</code>.
     */
    public static Endpoint put() {
        return httpMethod("/put", "PUT", URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES, JSON);
    }

    private static Endpoint httpMethod(String path, String method, RequestField... fields) {
        return createEndpoint(path, method, (request, response) -> respondJson(request, response, fields));
    }

    // Auth
    // digest-auth is omitted due to its complexity and the probable lack of an actual need

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Auth/get_basic_auth__user___passwd_">GET /basic-auth/{user}/{passwd}</a>.
     *
     * @return An endpoint similar to <code>GET /basic-auth/{user}/{passwd}</code>.
     */
    public static Endpoint basicAuth() {
        return createEndpoint("/basic-auth/(?<user>[^/]+)/(?<passwd>[^/]+)", "GET", basicAuth(StatusCode.UNAUTHORIZED));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Auth/get_bearer">GET /bearer</a>.
     *
     * @return An endpoint similar to <code>GET /bearer</code>.
     */
    public static Endpoint bearer() {
        return createEndpoint("/bearer", "GET", (request, response) -> {
            String token = request.headers()
                    .firstValue(HttpHeader.AUTHORIZATION.asString())
                    .filter(authorization -> authorization.startsWith("Bearer "))
                    .map(authorization -> authorization.substring(7))
                    .orElse(null);

            if (token != null) {
                respondJson(response, new JSONObject()
                        .put("authenticated", true)
                        .put("token", token));
            } else {
                response.setStatusCode(StatusCode.UNAUTHORIZED);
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
    public static Endpoint hiddenBasicAuth() {
        return createEndpoint("/hidden-basic-auth/(?<user>[^/]+)/(?<passwd>[^/]+)", "GET", basicAuth(StatusCode.NOT_FOUND));
    }

    private static RequestHandler basicAuth(StatusCode failureStatusCode) {
        return (request, response) -> {
            String user = request.pathMatchResult().group("user");
            String passwd = request.pathMatchResult().group("passwd");

            if (hasBasicAuth(request, user, passwd)) {
                respondJson(response, new JSONObject()
                        .put("authenticated", true)
                        .put("user", user));
            } else {
                response.setStatusCode(failureStatusCode);
            }
        };
    }

    private static boolean hasBasicAuth(Request request, String user, String passwd) {
        String expectedCredentials = user + ":" + passwd;
        String expectedAuthorization = "Basic " + Base64.getEncoder().encodeToString(expectedCredentials.getBytes(UTF_8));

        return request.headers()
                .firstValue(HttpHeader.AUTHORIZATION.asString())
                .filter(expectedAuthorization::equals)
                .isPresent();
    }

    // Status codes

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Status_codes/delete_status__codes_">DELETE /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/get_status__codes_">GET /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/patch_status__codes_">PATCH /status/{codes}</a>,
     * <a href="https://httpbin.org/#/Status_codes/post_status__codes_">POST /status/{codes}</a> and
     * <a href="https://httpbin.org/#/Status_codes/put_status__codes_">PUT /status/{codes}</a>. It only supports one specific code, not a comma
     * separated list of weighted codes. It allows only codes between 100 and 599, inclusive.
     *
     * @return An endpoint similar to <code>DELETE /status/{codes}</code>, <code>GET /status/{codes}</code>, <code>PATCH /status/{codes}</code>,
     *         <code>POST /status/{codes}</code> and <code>PUT /status/{codes}</code>.
     */
    public static Endpoint status() {
        return createEndpoint("/status/(?<code>[1-5][0-9]{2})", ALL_METHODS, (request, response) -> {
            int statusCode = Integer.parseInt(request.pathMatchResult().group("code"));

            response.setStatusCode(statusCode);
            switch (statusCode) {
                case 301, 302, 303, 305, 307 -> response.addHeader(LOCATION_HEADER, "/redirect/1");
                case 401 -> response.addHeader("WWW-Authenticate", "Basic realm=\"Fake Realm\"");
                case 402 -> {
                    // httpbin.org is bit more crude here
                    response.setBody(Response.Body.fromString("Screw you, pay me!", ContentType.TEXT_PLAIN));
                    response.addHeader("x-more-info", "http://vimeo.com/22053820");
                }
                case 406 -> respondJson(response, statusCode, notAcceptableBody());
                case 407 -> response.addHeader("Proxy-Authenticate", "Basic realm=\"Fake Realm\"");
                case 418 -> {
                    response.addHeader("x-more-info", "http://tools.ietf.org/html/rfc2324");
                    response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "teapot.txt", ContentType.TEXT_PLAIN));
                }
                default -> {
                    // Just the status code is enough
                }
            }
        });
    }

    private static JSONObject notAcceptableBody() {
        return new JSONObject()
                .put("message", "Client did not request a supported media type.")
                .put("accept", new JSONArray()
                        .put("image/webp")
                        .put("image/svg+xml")
                        .put("image/jpeg")
                        .put("image/png")
                        .put("image/*"));
    }

    // Request inspection

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_headers">GET /headers</a>.
     *
     * @return An endpoint similar to <code>GET /headers</code>.
     */
    public static Endpoint headers() {
        return createEndpoint("/headers", "GET", (request, response) -> respondJson(request, response, HEADERS));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_ip">GET /ip</a>.
     *
     * @return An endpoint similar to <code>GET /ip</code>.
     */
    public static Endpoint ip() {
        return createEndpoint("/ip", "GET", (request, response) -> respondJson(request, response, ORIGIN));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_user_agent">GET /user-agent</a>.
     *
     * @return An endpoint similar to <code>GET /user-agent</code>.
     */
    public static Endpoint userAgent() {
        return createEndpoint("/user-agent", "GET", (request, response) -> {
            String userAgent = request.headers()
                    .firstValue(HttpHeader.USER_AGENT.asString())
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
    @SuppressWarnings("squid:S8688")
    public static Endpoint cache() {
        return createEndpoint("/cache", "GET", (request, response) -> {
            boolean isConditional = request.headers()
                    .firstValue(HttpHeader.IF_MODIFIED_SINCE.asString())
                    .filter(Predicate.not(String::isEmpty))
                    .or(() -> request.headers()
                            .firstValue(HttpHeader.IF_NONE_MATCH.asString())
                            .filter(Predicate.not(String::isEmpty)))
                    .isPresent();

            if (isConditional) {
                response.setStatusCode(StatusCode.NOT_MODIFIED);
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
    public static Endpoint cacheControl() {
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
    public static Endpoint eTag() {
        return createEndpoint("/etag/(?<eTag>.*)", "GET", (request, response) -> {
            String eTag = request.pathMatchResult().group("eTag");

            Set<String> ifNoneMatch = findETags(request.headers()
                    .values("If-None-Match"));
            Set<String> ifMatch = findETags(request.headers()
                    .values("If-Match"));

            if (!ifNoneMatch.isEmpty()) {
                if (ifNoneMatch.contains(eTag) || ifNoneMatch.contains("*")) {
                    response.setStatusCode(StatusCode.NOT_MODIFIED);
                    response.addHeader("ETag", eTag);
                    return;
                }
            } else if (!ifMatch.isEmpty() && !ifMatch.contains(eTag) && !ifMatch.contains("*")) {
                response.setStatusCode(StatusCode.PRECONDITION_FAILED);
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
    public static Endpoint responseHeaders() {
        return createEndpoint("/response-headers", Set.of("GET", "POST"), (request, response) -> {
            request.queryParameters().forEach((name, value) -> {
                if (!"Content-Type".equalsIgnoreCase(name) && !"Content-Length".equalsIgnoreCase(name)) {
                    response.addHeader(name, value.orElse(""));
                }
            });

            JSONObject responseJson = new JSONObject();
            response.headers().stream()
                    .filter(header -> !"Date".equalsIgnoreCase(header.name()) && !"Server".equalsIgnoreCase(header.name()))
                    .forEach(header -> responseJson.accumulate(header.name(), header.value()));

            ContentType contentType = ContentType.APPLICATION_JSON;
            responseJson.put("Content-Type", contentType.toString());
            Response.Body body = Response.Body.fromString(responseJson.toString(2), contentType).build();

            while (true) {
                OptionalLong originalContentLength = body.contentLength();
                responseJson.put("Content-Length", originalContentLength.orElseThrow());
                body = Response.Body.fromString(responseJson.toString(2), contentType).build();
                if (body.contentLength().equals(originalContentLength)) {
                    break;
                }
            }

            response.setBody(body);
        });
    }

    private static Set<String> findETags(Stream<String> headerValues) {
        return headerValues
                .flatMap(Header::splitValue)
                .map(value -> {
                    Matcher matcher = ETAG_PATTERN.matcher(value);
                    return matcher.matches() ? matcher.group(1) : null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    // Response formats
    // brotli is omitted because it cannot be implemented in pure Java

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_deflate">GET /deflate</a>.
     *
     * @return An endpoint similar to <code>GET /deflate</code>.
     */
    public static Endpoint deflate() {
        return createEndpoint("/deflate", "GET", (request, response) -> {
            JSONObject responseJson = RequestField.toJson(request, EnumSet.of(ORIGIN, HEADERS, METHOD));
            responseJson.put("deflated", true);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            // While most HTTP implementations would require a Deflater with nowrap set to true, httpbin.org works equivalent to nowrap set to false.
            try (OutputStream deflaterOutputStream = new DeflaterOutputStream(outputStream)) {
                deflaterOutputStream.write(responseJson.toString(2).getBytes(UTF_8));
            }
            response.setStatusCode(200);
            response.setBody(Response.Body.fromBytes(outputStream.toByteArray(), ContentType.APPLICATION_JSON).withContentEncoding("deflate"));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_deny">GET /deny</a>.
     *
     * @return An endpoint similar to <code>GET /deny</code>.
     */
    public static Endpoint deny() {
        return createEndpoint("/deny", "GET", (request, response) -> {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "deny.txt", ContentType.TEXT_PLAIN));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_gzip">GET /gzip</a>.
     *
     * @return An endpoint similar to <code>GET /gzip</code>.
     */
    public static Endpoint gzip() {
        return createEndpoint("/gzip", "GET", (request, response) -> {
            JSONObject responseJson = RequestField.toJson(request, EnumSet.of(ORIGIN, HEADERS, METHOD));
            responseJson.put("gzipped", true);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (OutputStream gzipOutputStream = new GZIPOutputStream(outputStream)) {
                gzipOutputStream.write(responseJson.toString(2).getBytes(UTF_8));
            }
            response.setStatusCode(200);
            response.setBody(Response.Body.fromBytes(outputStream.toByteArray(), ContentType.APPLICATION_JSON).withContentEncoding("gzip"));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_encoding_utf8">GET /encoding/utf8</a>.
     *
     * @return An endpoint similar to <code>GET /encoding/utf8</code>.
     */
    public static Endpoint utf8Encoding() {
        return createEndpoint("/encoding/utf8", "GET", (request, response) -> {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "UTF-8-demo.txt", ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_html">GET /html</a>.
     *
     * @return An endpoint similar to <code>GET /html</code>.
     */
    public static Endpoint html() {
        return createEndpoint("/html", "GET", (request, response) -> {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "moby.html", ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_json">GET /json</a>.
     *
     * @return An endpoint similar to <code>GET /json</code>.
     */
    public static Endpoint json() {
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
    public static Endpoint robotsTxt() {
        return createEndpoint("/robots.txt", "GET", (request, response) -> {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "robots.txt", ContentType.TEXT_PLAIN));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_xml">GET /xml</a>.
     *
     * @return An endpoint similar to <code>GET /xml</code>.
     */
    public static Endpoint xml() {
        return createEndpoint("/xml", "GET", (request, response) -> {
            response.setStatusCode(200);
            response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, "sample.xml", ContentType.APPLICATION_XML));
        });
    }

    // Dynamic data

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_base64__value_">GET /base64/{value}</a>.
     * There are some differences though:
     * <ul>
     *   <li>This endpoint supports decoding to binary data. To facilitate this, responses will have an {@code application/octet-stream} content
     *       type.</li>
     *   <li>If the URL contains invalid base64 data, the endpoint will return a 400 response with a {@code text/plain} content type,
     *       not a 200 response with a {@code text/html} content type.</li>
     * </ul>
     *
     * @return An endpoint similar to <code>GET /base64/{value}</code>.
     */
    public static Endpoint base64() {
        return createEndpoint("/base64/(?<value>.*)", "GET", (request, response) -> {
            String value = request.pathMatchResult().group("value");

            try {
                byte[] decoded = Base64.getUrlDecoder().decode(value);
                response.setStatusCode(200);
                response.setBody(Response.Body.fromBytes(decoded, ContentType.APPLICATION_OCTET_STREAM));
            } catch (@SuppressWarnings("unused") IllegalArgumentException e) {
                response.setStatusCode(400);
                response.setBody(Response.Body.fromString("Incorrect Base64 data try: SFRUUEJJTiBpcyBhd2Vzb21l", ContentType.TEXT_PLAIN));
            }
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_bytes__n_">GET /bytes/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /bytes/{n}</code>.
     */
    public static Endpoint bytes() {
        return createEndpoint("/bytes/(?<n>\\d{1,6})", "GET", (request, response) -> {
            int n = Math.min(Integer.parseInt(request.pathMatchResult().group("n")), 100 * 1024);

            Random random = request.queryParameters()
                    .firstValue("seed")
                    .map(Long::valueOf)
                    .map(Random::new)
                    .orElseGet(Random::new);

            byte[] bytes = new byte[n];
            random.nextBytes(bytes);

            response.setStatusCode(200);
            response.setBody(Response.Body.fromBytes(bytes, ContentType.APPLICATION_OCTET_STREAM));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/delete_delay__delay_">DELETE /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Dynamic_data/get_delay__delay_">GET /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Dynamic_data/patch_delay__delay_">PATCH /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Dynamic_data/post_delay__delay_">POST /delay/{delay}</a> and
     * <a href="https://httpbin.org/#/Dynamic_data/put_delay__delay_">PUT /delay/{delay}</a>.
     *
     * @return An endpoint similar to <code>DELETE /delay/{delay}</code>, <code>GET /delay/{delay}</code>, <code>PATCH /delay/{delay}</code>,
     *         <code>POST /delay/{delay}</code> and <code>PUT /delay/{delay}</code>.
     */
    public static Endpoint delay() {
        return createEndpoint("/delay/(?<delay>\\d+(?:.\\d+))", ALL_METHODS, (request, response) -> {
            BigDecimal delayInSeconds = new BigDecimal(request.pathMatchResult().group("delay"));
            long delayInMillis = delayInMillis(delayInSeconds);

            sleepMillis(delayInMillis);

            respondJson(request, response, URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES);
        });
    }

    static long delayInMillis(BigDecimal delayInSeconds) {
        return Math.min(10_000, toMillis(delayInSeconds));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_drip">GET /drip</a>.
     * Note that the default delay is 0 seconds, also on httpbin.org, not the documented 2 seconds.
     *
     * @return An endpoint similar to <code>GET /drip</code>.
     */
    public static Endpoint drip() {
        return createEndpoint("/drip", "GET", (request, response) -> {
            BigDecimal durationInSeconds = request.queryParameters()
                    .firstValue("duration")
                    .map(BigDecimal::new)
                    .orElseGet(() -> BigDecimal.valueOf(2));
            long durationInNanos = toNanos(durationInSeconds);

            int numBytes = Math.min(10 * 1024 * 1024, request.queryParameters()
                    .firstValue("numbytes")
                    .map(Integer::valueOf)
                    .orElse(10));
            int code = request.queryParameters()
                    .firstValue("code")
                    .map(Integer::valueOf)
                    .orElse(200);

            if (numBytes <= 0) {
                response.setStatusCode(StatusCode.BAD_REQUEST);
                response.setBody(Response.Body.fromString("number of bytes must be positive", ContentType.TEXT_PLAIN));
                return;
            }

            request.queryParameters()
                    .firstValue("delay")
                    .map(BigDecimal::new)
                    .ifPresent(delay -> sleepNanos(toNanos(delay)));

            long pause = (long) ((double) durationInNanos / numBytes);

            response.setStatusCode(code);
            response.setBody(Response.Body.providedBy(outputStream -> {
                outputStream.write('*');
                outputStream.flush();
                for (int i = 1; i < numBytes; i++) {
                    sleepNanos(pause);
                    outputStream.write('*');
                    outputStream.flush();
                }
            }, ContentType.APPLICATION_OCTET_STREAM).withContentLength(numBytes));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_links__n___offset_">GET /links/{n}/{offset}</a>.
     *
     * @return An endpoint similar to <code>GET /links/{n}/{offset}</code>.
     */
    public static Endpoint links() {
        return createEndpoint("/links/(?<n>\\d{1,3})/(?<offset>\\d{1,5})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));
            int offset = Integer.parseInt(request.pathMatchResult().group("offset"));

            List<String> html = new ArrayList<>();
            html.add("<html><head><title>Links</title></head><body>");
            for (int i = 0; i < n; i++) {
                if (i == offset) {
                    html.add("%d ".formatted(i));
                } else {
                    html.add("<a href='/links/%1$d/%2$d'>%2$d</a> ".formatted(n, i));
                }
            }
            html.add("</body></html>");

            response.setStatusCode(200);
            response.setBody(Response.Body.fromString(String.join("", html), ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_range__numbytes_">GET /range/{numbytes}</a>.
     * It does not support specifying a duration.
     *
     * @return An endpoint similar to <code>GET /range/{numbytes}</code>.
     */
    public static Endpoint range() {
        return createEndpoint("/range/(?<numbytes>\\d+)", "GET", (request, response) -> {
            long numBytesAsLong = Long.parseLong(request.pathMatchResult().group("numbytes"));

            response.addHeader("ETag", "range" + numBytesAsLong);
            response.addHeader("Accept-Ranges", "bytes");

            if (numBytesAsLong <= 0 || numBytesAsLong > 100 * 1024) {
                response.setStatusCode(404);
                response.setBody(Response.Body.fromString("number of bytes must be in the range (0, 102400]", ContentType.TEXT_PLAIN));
                return;
            }

            int numBytes = (int) numBytesAsLong;

            int chunkSize = Math.max(1, request.queryParameters()
                    .firstValue("chunk_size")
                    .map(Integer::valueOf)
                    .orElse(10 * 1024));

            RequestRange requestRange = getRequestRange(request.headers(), numBytes);
            int firstBytePosition = requestRange.firstBytePosition;
            int lastBytePosition = requestRange.lastBytePosition;
            int rangeLength = lastBytePosition + 1 - firstBytePosition;

            // No need to check for null, the pattern will have taken care of that
            if (firstBytePosition > lastBytePosition
                    || firstBytePosition >= numBytes
                    || lastBytePosition >= numBytes) {

                response.setStatusCode(StatusCode.RANGE_NOT_SATISFIABLE);
                response.addHeader("Content-Range", "bytes */" + numBytes);
                return;
            }

            if (firstBytePosition == 0 && lastBytePosition == numBytes - 1) {
                response.setStatusCode(StatusCode.OK);
            } else {
                response.setStatusCode(StatusCode.PARTIAL_CONTENT);
            }
            response.addHeader("Content-Range", "bytes %d-%d/%d".formatted(firstBytePosition, lastBytePosition, numBytes));

            Response.Body.ContentProvider contentProvider = outputStream ->
                    writeChunks(outputStream, firstBytePosition, lastBytePosition, rangeLength, chunkSize);
            response.setBody(Response.Body.providedBy(contentProvider, ContentType.APPLICATION_OCTET_STREAM)
                    .withContentLength(rangeLength));
        });
    }

    private static void writeChunks(OutputStream outputStream, int firstBytePosition, int lastBytePosition, int rangeLength, int chunkSize)
            throws IOException {

        byte[] chunk = new byte[Math.min(chunkSize, rangeLength)];
        for (int offset = firstBytePosition; offset <= lastBytePosition; offset += chunkSize) {
            int currentChunkSize = Math.min(lastBytePosition + 1 - offset, chunkSize);
            for (int i = 0, j = offset; i < currentChunkSize; i++, j++) {
                // We don't want the resource to change across requests, so we need to use a predictable data generation function
                chunk[i] = (byte) ('A' + j % 26);
            }
            outputStream.write(chunk, 0, currentChunkSize);
            outputStream.flush();
        }
    }

    private static RequestRange getRequestRange(Headers headers, int upperBound) {
        String rangeHeader = headers.firstValue(HttpHeader.RANGE.asString()).orElse(null);

        OptionalInt optionalFirstBytePosition = OptionalInt.empty();
        OptionalInt optionalLastBytePosition = OptionalInt.empty();

        if (rangeHeader != null) {
            Matcher matcher = RANGE_PATTERN.matcher(rangeHeader);
            if (!matcher.matches()) {
                // This range will cause a 416 response to be sent later
                return new RequestRange(1, 0);
            }
            String firstBytePositionValue = matcher.group("first");
            String lastBytePositionValue = matcher.group("last");

            if (!firstBytePositionValue.isEmpty()) {
                optionalFirstBytePosition = OptionalInt.of(Integer.parseInt(firstBytePositionValue));
            }
            if (!lastBytePositionValue.isEmpty()) {
                optionalLastBytePosition = OptionalInt.of(Integer.parseInt(lastBytePositionValue));
            }
        }

        int firstBytePosition;
        int lastBytePosition;

        if (optionalFirstBytePosition.isEmpty() && optionalLastBytePosition.isEmpty()) {
            // Request full range
            firstBytePosition = 0;
            lastBytePosition = upperBound - 1;
        } else if (optionalFirstBytePosition.isEmpty()) {
            // Request the last X bytes
            int count = optionalLastBytePosition.getAsInt();
            firstBytePosition = Math.max(0, upperBound - count);
            lastBytePosition = upperBound - 1;
        } else if (optionalLastBytePosition.isEmpty()) {
            // Request the last X bytes
            firstBytePosition = optionalFirstBytePosition.getAsInt();
            lastBytePosition = upperBound - 1;
        } else {
            firstBytePosition = optionalFirstBytePosition.getAsInt();
            lastBytePosition = optionalLastBytePosition.getAsInt();
        }
        return new RequestRange(firstBytePosition, lastBytePosition);
    }

    private record RequestRange(int firstBytePosition, int lastBytePosition) {
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_stream_bytes__n_">GET /stream-bytes/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /stream-bytes/{n}</code>.
     */
    public static Endpoint streamBytes() {
        return createEndpoint("/stream-bytes/(?<n>\\d{1,6})", "GET", (request, response) -> {
            int n = Math.min(Integer.parseInt(request.pathMatchResult().group("n")), 100 * 1024);

            Random random = request.queryParameters()
                    .firstValue("seed")
                    .map(Long::valueOf)
                    .map(Random::new)
                    .orElseGet(Random::new);

            int chunkSize = Math.max(1, request.queryParameters()
                    .firstValue("chunk_size")
                    .map(Integer::valueOf)
                    .orElse(10 * 1024));

            response.setStatusCode(200);
            response.setBody(Response.Body.providedBy(outputStream -> {
                byte[] chunk = new byte[Math.min(chunkSize, n)];
                for (int offset = 0; offset < n; offset += chunkSize) {
                    random.nextBytes(chunk);
                    int currentChunkSize = Math.min(n - offset, chunkSize);
                    outputStream.write(chunk, 0, currentChunkSize);
                    outputStream.flush();
                }
            }, ContentType.APPLICATION_OCTET_STREAM));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_stream__n_">GET /stream/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /stream/{n}</code>.
     */
    public static Endpoint stream() {
        return createEndpoint("/stream/(?<n>\\d{1,3})", "GET", (request, response) -> {
            int n = Math.min(Integer.parseInt(request.pathMatchResult().group("n")), 100);

            JSONObject json = RequestField.toJson(request, EnumSet.of(URL, ARGS, HEADERS, ORIGIN));
            response.setStatusCode(200);
            response.setBody(Response.Body.providedBy(outputStream -> {
                for (int i = 0; i < n; i++) {
                    json.put("id", i);
                    String jsonString = json.toString(0) + "\n";
                    outputStream.write(jsonString.getBytes(StandardCharsets.UTF_8));
                    outputStream.flush();
                }
            }, ContentType.APPLICATION_JSON).withContentEncoding(HttpHeaderValue.CHUNKED.asString()));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Dynamic_data/get_uuid">GET /uuid</a>.
     *
     * @return An endpoint similar to <code>GET /uuid</code>.
     */
    public static Endpoint uuid() {
        return createEndpoint("/uuid", "GET", (request, response) ->
                respondJson(response, new JSONObject()
                        .put("uuid", UUID.randomUUID().toString())));
    }

    // Cookies

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Cookies/get_cookies">GET /cookies</a>.
     *
     * @return An endpoint similar to <code>GET /cookies</code>.
     */
    public static Endpoint cookies() {
        return createEndpoint("/cookies", "GET", (request, response) -> {
            JSONObject cookies = new JSONObject();
            request.cookies().forEach(cookie -> cookies.put(cookie.name(), cookie.value()));

            boolean showEnv = request.queryParameters().contains("show_env");

            if (!showEnv) {
                cookies.keySet().removeAll(ENV_COOKIES);
            }

            respondJson(response, new JSONObject()
                    .put("cookies", cookies));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Cookies/get_cookies_delete">GET /cookies/delete</a>.
     *
     * @return An endpoint similar to <code>GET /cookies/delete</code>.
     */
    public static Endpoint deleteCookies() {
        return createEndpoint("/cookies/delete", "GET", (request, response) -> {
            cookiesRedirect(response);
            request.queryParameters()
                    .names()
                    .forEach(name -> response.addCookie(Cookie.builder(name, "")
                            .withExpires(Instant.EPOCH)
                            .withMaxAge(0)
                            .withPath("/")));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Cookies/get_cookies_set">GET /cookies/set</a>.
     *
     * @return An endpoint similar to <code>GET /cookies/set</code>.
     */
    public static Endpoint setCookies() {
        return createEndpoint("/cookies/set", "GET", (request, response) -> {
            boolean secure = "https".equalsIgnoreCase(request.scheme().orElse(null));

            cookiesRedirect(response);
            request.queryParameters()
                    .forEach((name, value) -> response.addCookie(createCookie(name, value.orElse(""), secure)));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Cookies/get_cookies_set__name___value_">GET /cookies/set/{name}/{value}</a>.
     *
     * @return An endpoint similar to <code>GET /cookies/set/{name}/{value}</code>.
     */
    public static Endpoint setCookie() {
        return createEndpoint("/cookies/set/(?<name>[^/]+)/(?<value>[^/]+)", "GET", (request, response) -> {
            String name = request.pathMatchResult().group("name");
            String value = request.pathMatchResult().group("value");

            boolean secure = "https".equalsIgnoreCase(request.scheme().orElse(null));

            cookiesRedirect(response);

            response.addCookie(createCookie(name, value, secure));
        });
    }

    private static void cookiesRedirect(Response response) {
        response.setStatusCode(StatusCode.FOUND);
        response.addHeader(LOCATION_HEADER, "/cookies");
    }

    private static Cookie.Builder createCookie(String name, String value, boolean secure) {
        return Cookie.builder(name, value)
                .withPath("/")
                .withSecure(secure)
                .withHttpOnly(false);
    }

    // Images

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Images/get_image">GET /image</a>.
     *
     * @return An endpoint similar to <code>GET /image</code>.
     */
    public static Endpoint image() {
        return createEndpoint("/image", "GET", RequestHandler.switchAccept()
                .caseWhen(null, ContentType.IMAGE_PNG, ContentType.wildcard("image")).then((request, response) -> pngImage(response))
                .caseWhen(ContentType.IMAGE_WEBP).then((request, response) -> webpImage(response))
                .caseWhen(ContentType.IMAGE_SVG).then((request, response) -> svgImage(response))
                .caseWhen(ContentType.IMAGE_JPEG).then((request, response) -> jpegImage(response))
                .orElse((request, response) -> respondJson(response, StatusCode.NOT_ACCEPTABLE, notAcceptableBody())));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Images/get_image">GET /image/jpeg</a>.
     *
     * @return An endpoint similar to <code>GET /image/jpeg</code>.
     */
    public static Endpoint jpegImage() {
        return createEndpoint("/image/jpeg", "GET", (request, response) -> jpegImage(response));
    }

    private static void jpegImage(Response response) throws IOException {
        image(response, "images/jackal.jpg", ContentType.IMAGE_JPEG);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Images/get_image">GET /image/png</a>.
     *
     * @return An endpoint similar to <code>GET /image/png</code>.
     */
    public static Endpoint pngImage() {
        return createEndpoint("/image/png", "GET", (request, response) -> pngImage(response));
    }

    private static void pngImage(Response response) throws IOException {
        image(response, "images/pig_icon.png", ContentType.IMAGE_PNG);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Images/get_image">GET /image/svg</a>.
     *
     * @return An endpoint similar to <code>GET /image/svg</code>.
     */
    public static Endpoint svgImage() {
        return createEndpoint("/image/svg", "GET", (request, response) -> svgImage(response));
    }

    private static void svgImage(Response response) throws IOException {
        image(response, "images/svg_logo.svg", ContentType.IMAGE_SVG);
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Images/get_image_webp">GET /image/webp</a>.
     *
     * @return An endpoint similar to <code>GET /image/webp</code>.
     */
    public static Endpoint webpImage() {
        return createEndpoint("/image/webp", "GET", (request, response) -> webpImage(response));
    }

    private static void webpImage(Response response) throws IOException {
        image(response, "images/wolf_1.webp", ContentType.IMAGE_WEBP);
    }

    private static void image(Response response, String resource, ContentType contentType) throws IOException {
        response.setStatusCode(200);
        response.setBody(Response.Body.fromResource(HttpBinEndpoints.class, resource, contentType));
    }

    // Redirects

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Redirects/get_absolute_redirect__n_">GET /absolute-redirect/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /absolute-redirect/{n}</code>.
     */
    public static Endpoint absoluteRedirect() {
        return createEndpoint("/absolute-redirect/(?<n>[1-9]\\d{0,3})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));

            redirect(request, response, n, true);
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Redirects/delete_redirect_to">DELETE /redirect-to</a>,
     * <a href="https://httpbin.org/#/Redirects/get_redirect_to">GET /redirect-to</a>,
     * <a href="https://httpbin.org/#/Redirects/patch_redirect_to">PATCH /redirect-to</a>,
     * <a href="https://httpbin.org/#/Redirects/post_redirect_to">POST /redirect-to</a> and
     * <a href="https://httpbin.org/#/Redirects/put_redirect_to">PUT /redirect-to</a>.
     *
     * @return An endpoint similar to <code>DELETE /redirect-to</code>, <code>GET /redirect-to</code>, <code>PATCH /redirect-to</code>,
     *         <code>POST /redirect-to</code> and <code>PUT /redirect-to</code>.
     */
    public static Endpoint redirectTo() {
        return createEndpoint("/redirect-to", ALL_METHODS, (request, response) -> {
            String url = request.body()
                    .filter(Request.UrlEncodedFormBody.class::isInstance)
                    .map(Request.UrlEncodedFormBody.class::cast)
                    .flatMap(body -> body.parameters().firstValue("url"))
                    .or(() -> request.queryParameters()
                            .firstValue("url"))
                    .orElseThrow();

            int statusCode = request.body()
                    .filter(Request.UrlEncodedFormBody.class::isInstance)
                    .map(Request.UrlEncodedFormBody.class::cast)
                    .flatMap(body -> body.parameters().firstValue("status_code"))
                    .or(() -> request.queryParameters()
                            .firstValue("status_code"))
                    .map(Integer::valueOf)
                    .filter(code -> code >= 300 && code < 400)
                    .orElse(StatusCode.FOUND.value());

            response.setStatusCode(statusCode);
            response.addHeader(LOCATION_HEADER, url);
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Redirects/get_redirect__n_">GET /redirect/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /redirect/{n}</code>.
     */
    public static Endpoint redirect() {
        return createEndpoint("/redirect/(?<n>[1-9]\\d{0,3})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));

            boolean absolute = request.queryParameters()
                    .firstValue("absolute")
                    .map(Boolean::valueOf)
                    .orElse(false);

            redirect(request, response, n, absolute);
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Redirects/get_relative_redirect__n_">GET /relative-redirect/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /relative-redirect/{n}</code>.
     */
    public static Endpoint relativeRedirect() {
        return createEndpoint("/relative-redirect/(?<n>[1-9]\\d{0,3})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));

            redirect(request, response, n, false);
        });
    }

    private static void redirect(Request request, Response response, int n, boolean absolute) {
        // n > 1, enforced by the pattern
        String kind = absolute ? "absolute" : "relative";

        String relativeLocation = n == 1
                ? "/get"
                : "/%s-redirect/%d".formatted(kind, n - 1);

        String location = absolute
                ? request.uri().resolve(relativeLocation).toString()
                : relativeLocation;

        response.setStatusCode(StatusCode.FOUND);
        response.addHeader(LOCATION_HEADER, location);
        // Don't include any response body like httpbin.org does
    }

    // Anything

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Anything/delete_anything">DELETE /anything</a>,
     * <a href="https://httpbin.org/#/Anything/get_anything">GET /anything</a>,
     * <a href="https://httpbin.org/#/Anything/patch_anything">PATCH /anything</a>,
     * <a href="https://httpbin.org/#/Anything/post_anything">POST /anything</a>,
     * <a href="https://httpbin.org/#/Anything/put_anything">PUT /anything</a>,
     * <a href="https://httpbin.org/#/Anything/delete_anything__anything_">DELETE /anything/{anything}</a>,
     * <a href="https://httpbin.org/#/Anything/get_anything__anything_">GET /anything/{anything}</a>,
     * <a href="https://httpbin.org/#/Anything/patch_anything__anything_">PATCH /anything/{anything}</a>,
     * <a href="https://httpbin.org/#/Anything/post_anything__anything_">POST /anything/{anything}</a> and
     * <a href="https://httpbin.org/#/Anything/put_anything__anything_">PUT /anything/{anything}</a>.
     *
     * @return An endpoint similar to <code>DELETE /anything</code>, <code>GET /anything</code>, <code>PATCH /anything</code>,
     *         <code>POST /anything</code>, <code>PUT /anything</code>, <code>DELETE /anything/{anything}</code>,
     *         <code>GET /anything/{anything}</code>, <code>PATCH /anything/{anything}</code>, <code>POST /anything/{anything}</code> and
     *         <code>PUT /anything/{anything}</code>.
     */
    public static Endpoint anything() {
        return createEndpoint("/anything(?:/(?<anything>.*))?", ALL_METHODS, (request, response) ->
                respondJson(request, response, URL, ARGS, HEADERS, ORIGIN, METHOD, FORM, DATA, FILES, JSON));
    }

    // utility

    private static Endpoint createEndpoint(String path, RequestHandler requestHandler) {
        return Endpoint.of(Pattern.compile(path), requestHandler);
    }

    private static Endpoint createEndpoint(String path, String method, RequestHandler requestHandler) {
        return createEndpoint(path, requireMethod(method, requestHandler));
    }

    private static Endpoint createEndpoint(String path, Set<String> methods, RequestHandler requestHandler) {
        return createEndpoint(path, requireMethod(methods, requestHandler));
    }

    private static void respondJson(Response response, JSONObject responseObject) {
        respondJson(response, StatusCode.OK, responseObject);
    }

    private static void respondJson(Response response, StatusCode statusCode, JSONObject responseObject) {
        respondJson(response, statusCode.value(), responseObject);
    }

    private static void respondJson(Response response, int statusCode, JSONObject responseObject) {
        response.setStatusCode(statusCode);
        response.setBody(Response.Body.fromString(responseObject.toString(2), ContentType.APPLICATION_JSON));
    }

    private static void respondJson(Request request, Response response, RequestField... fields) throws IOException {
        respondJson(request, response, StatusCode.OK, fields);
    }

    private static void respondJson(Request request, Response response, StatusCode statusCode, RequestField... fields) throws IOException {
        Set<RequestField> fieldSet = EnumSet.of(fields[0], fields);
        JSONObject responseJson = RequestField.toJson(request, fieldSet);
        respondJson(response, statusCode, responseJson);
    }

    private static long toMillis(BigDecimal seconds) {
        return seconds.multiply(BigDecimal.valueOf(TimeUnit.SECONDS.toMillis(1))).longValue();
    }

    private static long toNanos(BigDecimal seconds) {
        return seconds.multiply(BigDecimal.valueOf(TimeUnit.SECONDS.toNanos(1))).longValue();
    }

    private static void sleepMillis(long millis) {
        sleepNanos(TimeUnit.MILLISECONDS.toNanos(millis));
    }

    static void sleepNanos(long nanos) {
        try {
            TimeUnit.NANOSECONDS.sleep(nanos);
        } catch (@SuppressWarnings("unused") InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
