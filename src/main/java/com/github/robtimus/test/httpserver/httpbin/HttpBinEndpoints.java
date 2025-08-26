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
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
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
import org.json.JSONArray;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.Body;
import com.github.robtimus.test.httpserver.ContentType;
import com.github.robtimus.test.httpserver.Endpoint;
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

    // Auth
    // digest-auth is omitted due to its complexity and the probable lack of an actual need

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
            String user = request.pathMatchResult().group("user");
            String passwd = request.pathMatchResult().group("passwd");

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
        String expectedAuthorization = "Basic " + Base64.getEncoder().encodeToString(expectedCredentials.getBytes(UTF_8));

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
            int statusCode = Integer.parseInt(request.pathMatchResult().group("code"));

            response.statusCode(statusCode);
            switch (statusCode) {
                case 301, 302, 303, 305, 307 -> response.addHeader("Location", "/redirect/1");
                case 401 -> response.addHeader("WWW-Authenticate", "Basic realm=\"Fake Realm\"");
                case 402 -> {
                    // httpbin.org is bit more crude here
                    response.body(Body.fromString("Screw you, pay me!", ContentType.TEXT_PLAIN));
                    response.addHeader("x-more-info", "http://vimeo.com/22053820");
                }
                case 406 -> respondJson(response, statusCode, new JSONObject()
                        .put("message", "Client did not request a supported media type.")
                        .put("accept", new JSONArray()
                                .put("image/webp")
                                .put("image/svg+xml")
                                .put("image/jpeg")
                                .put("image/png")
                                .put("image/*")));
                case 407 -> response.addHeader("Proxy-Authenticate", "Basic realm=\"Fake Realm\"");
                case 418 -> {
                    response.addHeader("x-more-info", "http://tools.ietf.org/html/rfc2324");
                    response.body(Body.fromResource(HttpBinEndpoints.class, "teapot.txt", ContentType.TEXT_PLAIN));
                }
                default -> {
                    // Just the status code is enough
                }
            }
        });
    }

    // Request inspection

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_headers">GET /headers</a>.
     *
     * @return An endpoint similar to <code>GET /headers</code>.
     */
    public Endpoint headers() {
        return createEndpoint("/headers", "GET", (request, response) -> respondJson(request, response, HEADERS));
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Request_inspection/get_ip">GET /ip</a>.
     *
     * @return An endpoint similar to <code>GET /ip</code>.
     */
    public Endpoint ip() {
        return createEndpoint("/ip", "GET", (request, response) -> respondJson(request, response, ORIGIN));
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
            response.headers().stream()
                    .filter(header -> !"Date".equalsIgnoreCase(header.name()) && !"Server".equalsIgnoreCase(header.name()))
                    .forEach(header -> responseJson.accumulate(header.name(), header.value()));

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

    // Response formats
    // brotli is omitted because it cannot be implemented in pure Java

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
                deflaterOutputStream.write(responseJson.toString(2).getBytes(UTF_8));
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
                gzipOutputStream.write(responseJson.toString(2).getBytes(UTF_8));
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

    // Dynamic data
    // drip and range are omitted because delayed response streams are currently not possible
    // stream-bytes is omitted because response streams in actual chunks are currently not possible

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_base64__value_">GET /base64/{value}</a>.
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
    public Endpoint base64() {
        return createEndpoint("/base64/(?<value>.*)", "GET", (request, response) -> {
            String value = request.pathMatchResult().group("value");

            try {
                byte[] decoded = Base64.getUrlDecoder().decode(value);
                response.statusCode(200);
                response.body(Body.fromBytes(decoded, ContentType.APPLICATION_OCTET_STREAM));
            } catch (@SuppressWarnings("unused") IllegalArgumentException e) {
                response.statusCode(400);
                response.body(Body.fromString("Incorrect Base64 data try: SFRUUEJJTiBpcyBhd2Vzb21l", ContentType.TEXT_PLAIN));
            }
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_bytes__n_">GET /bytes/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /bytes/{n}</code>.
     */
    public Endpoint bytes() {
        return createEndpoint("/bytes/(?<n>\\d{1,6})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));
            n = Math.min(n, 100 * 1024);

            Random random = request.queryParameters()
                    .firstValue("seed")
                    .map(Long::valueOf)
                    .map(Random::new)
                    .orElseGet(Random::new);

            byte[] bytes = new byte[n];
            random.nextBytes(bytes);

            response.statusCode(200);
            response.body(Body.fromBytes(bytes, ContentType.APPLICATION_OCTET_STREAM));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/delete_delay__delay_">DELETE /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Response_formats/get_delay__delay_">GET /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Response_formats/patch_delay__delay_">PATCH /delay/{delay}</a>,
     * <a href="https://httpbin.org/#/Response_formats/post_delay__delay_">POST /delay/{delay}</a> and
     * <a href="https://httpbin.org/#/Response_formats/put_delay__delay_">PUT /delay/{delay}</a>.
     *
     * @return An endpoint similar to <code>DELETE /delay/{delay}</code>, <code>GET /delay/{delay}</code>, <code>PATCH /delay/{delay}</code>,
     *         <code>POST /delay/{delay}</code> and <code>PUT /delay/{delay}</code>.
     */
    public Endpoint delay() {
        return createEndpoint("/delay/(?<delay>\\d+(?:.\\d+))", ALL_METHODS, (request, response) -> {
            BigDecimal delayInSeconds = new BigDecimal(request.pathMatchResult().group("delay"));
            long delayInMillis = delayInMillis(delayInSeconds);

            sleep(delayInMillis);

            respondJson(request, response, URL, ARGS, FORM, DATA, ORIGIN, HEADERS, FILES);
        });
    }

    static long delayInMillis(BigDecimal delayInSeconds) {
        return Math.min(10_000, delayInSeconds.multiply(BigDecimal.valueOf(1000)).longValue());
    }

    static void sleep(long delayInMillis) {
        try {
            TimeUnit.MILLISECONDS.sleep(delayInMillis);
        } catch (@SuppressWarnings("unused") InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_links__n___offset_">GET /links/{n}/{offset}</a>.
     *
     * @return An endpoint similar to <code>GET /links/{n}/{offset}</code>.
     */
    public Endpoint links() {
        return createEndpoint("/links/(?<n>\\d{1,3})/(?<offset>\\d{1,5})", "GET", (request, response) -> {
            int n = Integer.parseInt(request.pathMatchResult().group("n"));
            int offset = Integer.parseInt(request.pathMatchResult().group("offset"));

            String link = "<a href='/links/%1$d/%2$d'>%2$d</a> ";

            List<String> html = new ArrayList<>();
            html.add("<html><head><title>Links</title></head><body>");
            for (int i = 0; i < n; i++) {
                if (i == offset) {
                    html.add(String.format("%d ", i));
                } else {
                    html.add(String.format(link, n, i));
                }
            }
            html.add("</body></html>");

            response.statusCode(200);
            response.body(Body.fromString(String.join("", html), ContentType.TEXT_HTML));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_stream__n_">GET /stream/{n}</a>.
     *
     * @return An endpoint similar to <code>GET /stream/{n}</code>.
     */
    public Endpoint stream() {
        return createEndpoint("/stream/(?<n>\\d{1,3})", "GET", (request, response) -> {
            int n = Math.min(Integer.parseInt(request.pathMatchResult().group("n")), 100);

            JSONObject json = RequestField.toJson(request, EnumSet.of(URL, ARGS, HEADERS, ORIGIN));
            response.statusCode(200);
            response.body(Body.providedBy(outputStream -> {
                for (int i = 0; i < n; i++) {
                    json.put("id", i);
                    String jsonString = json.toString(0) + "\n";
                    outputStream.write(jsonString.getBytes(StandardCharsets.UTF_8));
                    outputStream.flush();
                }
            }, ContentType.APPLICATION_JSON).chunked(true));
        });
    }

    /**
     * Returns an endpoint similar to <a href="https://httpbin.org/#/Response_formats/get_uuid">GET /uuid</a>.
     *
     * @return An endpoint similar to <code>GET /uuid</code>.
     */
    public Endpoint uuid() {
        return createEndpoint("/uuid", "GET", (request, response) ->
                respondJson(response, new JSONObject()
                        .put("uuid", UUID.randomUUID().toString())));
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

    private static void respondJson(Request request, Response response, RequestField... fields) throws IOException {
        respondJson(request, response, StatusCode.OK, fields);
    }

    private static void respondJson(Request request, Response response, int statusCode, RequestField... fields) throws IOException {
        Set<RequestField> fieldSet = EnumSet.of(fields[0], fields);
        JSONObject responseJson = RequestField.toJson(request, fieldSet);
        respondJson(response, statusCode, responseJson);
    }
}
