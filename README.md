# http-test-server
[![Maven Central](https://img.shields.io/maven-central/v/com.github.robtimus/http-test-server)](https://search.maven.org/artifact/com.github.robtimus/http-test-server)
[![Build Status](https://github.com/robtimus/http-test-server/actions/workflows/build.yml/badge.svg)](https://github.com/robtimus/http-test-server/actions/workflows/build.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=com.github.robtimus%3Ahttp-test-server&metric=alert_status)](https://sonarcloud.io/summary/overall?id=com.github.robtimus%3Ahttp-test-server)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=com.github.robtimus%3Ahttp-test-server&metric=coverage)](https://sonarcloud.io/summary/overall?id=com.github.robtimus%3Ahttp-test-server)

An HTTP server that can be used in unit tests. This can be used to test your HTTP clients without the need for any external service.

## Initializing

The most common approach is to use a static [`HttpTestServer`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/HttpTestServer.html), start that before all tests run, and stop it after all tests have run. Using JUnit:

```java
private static HttpTestServer server;

@BeforeAll
static void startServer() {
    server = assertDoesNotThrow(HttpTestServer::start);
}

@AfterAll
static void closeServer() {
    assertDoesNotThrow(server::close);
}
```

### Configuring HTTP test servers

By default, an HTTP test server uses a random port and does not support HTTPS or HTTP/2.0. Using `HttpTestServer.custom()` instead of `HttpTestServer.start()` allows you to set a custom port, enable HTTPS, enable HTTP/2.0 and/or disable HTTP/1.x.

When you enable HTTPS, the `SSLContext` used by the server is available through `server.sslContext()`. When using `withHttps()`, this `SSLContext` can also be used by clients, or you can use `HttpServer.HttpsConfig.defaultTrustStore()` to get a trust store instead.

### Using HTTP test servers for single tests

Instead of using `@BeforeAll` and `@AfterAll`, an HTTP test server can also be started and stopped within the same test using a try-with-resources block:

```java
try (HttpTestServer server = HttpTestServer.start()) {
    URI baseUri = server.baseUri();
    // send requests to baseUri()
}
```

## Using HTTP test servers in tests

After an HTTP test server is started, you can retrieve its base URI using `server.baseUri()` to configure your HTTP client. However, by default, every request will result in a 501 (Not Implemented) response. You need to add an _endpoint_ to handle requests: a combination of a path pattern and a [`RequestHandler`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/RequestHandler.html). The latter gives you access to the request and response. For instance:

```java
server.addEndpoint("/.*", (request, response) -> {
    // read from request and/or configure response as needed
});
```

### Path parameters

Any named-capturing group gets turned into a path parameter which is made available in the `RequestHandler` using `request.path().parameter(name)`.
Because creating path patterns with many named-capturing groups may be tedious, `Endpoint.PathPattern.ofParameterizedPath` can be used to create a path pattern using a format that resembles paths in JAX-RS or Spring Boot. For instance:

```java
Pattern pattern = Endpoint.PathPattern.ofParameterizedPath("/path/{value}/trailing/{trailing}", Map.of("trailing", ".*"));
addEndpoint(pattern, (request, response) -> {
    // request.path().parameter("value") returns "value",
    // and request.path().parameter("trailing") returns "foo/bar".
});
```

### RequestHandler wrappers

Interface `RequestHandler` provides several wrappers around your own `RequestHandler` for enforcing authentication, HTTP methods, content types or accepted content types. Some examples:

```java
// Require basic authentication
HttpAuthenticator authenticator = HttpAuthenticator.basic("user", "pass", () -> new BasicChallenge("test-realm"));
server.addEndpoint("/.*", RequestHandler.requireAuthorization(authenticator, (request, response) -> {
    // the authenticated user can now be accessed through request.principal() or request.principal(BasicPrincipal.class)
}));
```

```java
// Require POST
server.addEndpoint("/.*", RequestHandler.requireMethod("POST", (request, response) -> {
    // request.method() will now return "POST"
}));
```

```java
// Require a JSON request
server.addEndpoint("/.*", RequestHandler.requireContentType(ContentType.APPLICATION_JSON, (request, response) -> {
    // request will now have Content-Type "application/json"
     Request.RawBody rawBody = assertInstanceOf(Request.RawBody.class, request.body().orElseThrow());
     String jsonBody = rawBody.content().asString();
}));
```

```java
// Different handling per method
server.addEndpoint("/.*", RequestHandler.switchMethod()
        .caseWhen("GET").then((request, response) -> handleGet(request, response))
        .caseWhen("PUT").then((request, response) -> handlePut(request, response))
        .caseWhen("DELETE").then((request, response) -> handleDelete(request, response))
        .orElse(RequestHandler.setErrorCode(StatusCode.METHOD_NOT_ALLOWED)));
```

```java
// Combine multiple checks
HttpAuthenticator authenticator = HttpAuthenticator.basic("user", "pass", () -> new BasicChallenge("test-realm"));
server.addEndpoint("/.*", RequestHandler.chain()
        .requireAuthorization(authenticator)
        .requireMethod("POST")
        .requireContentType(ContentType.APPLICATION_JSON)
        .endWith((request, response) -> {
            // request now has an authenticated user, method "POST" and Content-Type "application/json"
        }));
```

### httpbin.org endpoints

Class [`HttpBinEndpoints`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/httpbin/HttpBinEndpoints.html) contains several endpoints that mimic [httpbin.org](https://httpbin.org/). These can be used instead of httpbin.org itself to not be dependent on the availability of external resources.

Class [`HttpBinUris`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/httpbin/HttpBinUris.html) can be used in combination with `server.baseUri()` to return full URIs to the endpoints provided by `HttpBinEndpoints`. For example:

```java
server.addEndpoint(HttpBinEndpoints.anything());

URI anythingUri = HttpBinUris.anything(server.baseUri(), new Parameter("name", "value"));
```

### Endpoint resolution order

By default endpoints are resolved using the order they are added using `server.addEndpoint`. This means that any catch-all endpoint (with regex `.*`) will take precedence over any endpoint that is added later. This makes it tedious to register a different default handler because it would need to be repeated for every test. To prevent this, endpoints can be given a _priority_. For instance, the following can be used in a JUnit `BeforeAll` method to return a 404 response instead of the default 501 response:

```java
server.addEndpoint(".*", RequestHandler.notFound(), Endpoint.Config::minPriority);
```

Any endpoint added without an explicit priority or with a higher priority will be allowed to overrule this default.

### Error handling

By default, any exception thrown from a `RequestHandler` will be turned into a 500 response. To provide your own error responses, use `server.setErrorHandler`. For instance, to return a custom response for `FileNotFoundException`:

```java
server.setErrorHandler(FileNotFoundException.class, (ex, request, response) -> response
        .setStatusCode(StatusCode.NOT_FOUND)
        .setBody(Response.Body.fromString("Not found: " + request.path(), ContentType.TEXT_PLAIN)));
```

Any changes made to the response before the exception occurred will be discarded. To keep these, use the following instead:

```java
server.setErrorHandler(FileNotFoundException.class, (ex, request, response) -> response
        .setStatusCode(StatusCode.NOT_FOUND)
        .setBody(Response.Body.fromString("Not found: " + request.path(), ContentType.TEXT_PLAIN)),
        ErrorHandler.Config::preserveResponse);
```

### Cleanup

Both endpoints and error handlers are not removed automatically when tests end. This must be done explicitly. Using JUnit:

```java
@AfterEach
void cleanupServer() {
    server.clearEndpoints();
    server.clearErrorHandlers();
}
```

## Proxy

Class [`HttpTestProxy`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/HttpTestProxy.html) provides an HTTP proxy server similar to `HttpTestServer`. It can be initialized with default settings using `HttpTestProxy.start()`, or configured using `HttpTestProxy.custom()`. The latter allows you to set a custom port, enable HTTPS, enable HTTP/2.0 and/or disable HTTP/1.x similar to `HttpTestServer.custom()`. In addition, it allows you to define proxy authentication, or let it use the [Forwarded](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Forwarded) instead of `X-Forwarded-*` headers like [X-Forwarded-For](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/X-Forwarded-For).

## Capturing `RequestHandler` failures

If you add any assertions to your `RequestHandler` implementations, failed assertions will not be available in your test method. Instead, they result in an error response. Class [`FailureCaptor`](https://robtimus.github.io/http-test-server/apidocs/com.github.robtimus.test.httpserver/com/github/robtimus/test/httpserver/FailureCaptor.html) can be used to capture these failures and be re-thrown after the response has been received by the client. For instance:

```java
FailureCaptor failureCaptor = FailureCaptor.create();
server.addEndpoint("/.*", failureCaptor.captureFailure((request, response) -> {
    // perform assertions on request as needed
}));

// Note: HttpClient is only AutoCloseable since Java 21
try (HttpClient httpClient = HttpClient.newHttpClient()) {
    HttpRequest request = HttpRequest.newBuilder(server.baseUri()).GET().build();
    HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
    failureCaptor.throwFailure();
    assertEquals(200, response.statusCode());
}
```

Note that this example checks the status code _after_ `failureCaptor.throwFailure()`. This is necessary because if `failureCaptor` captured any failure, the status code will not be 200 but 500.

If you cannot call `failureCaptor.throwFailure()` before the client validates the response, use `Assertions.assertAll` or similar mechanisms:

```java
assertAll(
        () -> {
            HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
        },
        failureCaptor::throwFailure
);
```

This way, both `assertEquals` and `failureCaptor::throwFailure` will fail, and `assertAll` will report both failures.

## Comparison with other HTTP servers

### Apache HttpClient's ClassicTestServer

The earlier 5.x versions of `ClassicTestServer` supported registering endpoints on an already started server. In more recent 5.x versions it has become mandatory to register endpoints before starting the test server. That meant that each test needs to start its own `ClassicTestServer`.

### Jetty

A Jetty `Server` only has a single `Handler`. That means that either each test needs to start its own `Server`. 

### Spring Boot / Quarkus

Both Spring Boot and Quarkus allow defining controllers for test purposes. This requires starting up a partial or complete Spring Boot or Quarkus instance. This may be fine for multiple tests that use the same Spring Boot or Quarkus instance, but has a lot of overhead if you only need one or two tests that need to use an HTTP test server. Furthermore, if you have a lot of tests, this may require a lot of controller endpoints. These endpoints are usually not defined in the test class, making it less clear in the tests themselves what the endpoints are doing.
