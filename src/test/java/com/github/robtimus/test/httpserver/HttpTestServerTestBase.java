/*
 * HttpTestServerTestBase.java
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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContainingInAnyOrder;
import static org.hamcrest.Matchers.arrayWithSize;
import static org.hamcrest.Matchers.emptyArray;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.security.KeyStore;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpEntityContainer;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.HttpMessage;
import org.apache.hc.core5.http.message.BasicHeader;
import org.eclipse.jetty.http.HttpHeader;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import com.github.robtimus.io.function.IOConsumer;

@SuppressWarnings({ "javadoc", "nls" })
public abstract class HttpTestServerTestBase {

    private static HttpTestServer server;

    @BeforeAll
    static void startServer() {
        server = assertDoesNotThrow(HttpTestServer::start);
    }

    @AfterAll
    static void closeServer() throws Exception {
        server.close();
    }

    @BeforeEach
    void clearServer() {
        server.clearEndpoints();
        server.clearErrorHandlers();
    }

    protected static void addEndpoint(Endpoint endpoint) {
        server.addEndpoint(endpoint);
    }

    protected static void addEndpoint(String pathRegex, RequestHandler requestHandler) {
        server.addEndpoint(pathRegex, requestHandler);
    }

    protected static void addEndpoint(Pattern pattern, RequestHandler requestHandler) {
        server.addEndpoint(pattern, requestHandler);
    }

    protected static void addEndpoint(String pathRegex, RequestHandler requestHandler, Consumer<Endpoint.Config> configConfigurer) {
        server.addEndpoint(pathRegex, requestHandler, configConfigurer);
    }

    protected static void clearEndpoints() {
        server.clearEndpoints();
    }

    protected static <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler) {
        server.setErrorHandler(errorType, errorHandler);
    }

    protected static <X extends Throwable> void setErrorHandler(Class<X> errorType, ErrorHandler<? super X> errorHandler,
                                                                Consumer<ErrorHandler.Config> configConfigurer) {
        server.setErrorHandler(errorType, errorHandler, configConfigurer);
    }

    protected static void clearErrorHandlers() {
        server.clearErrorHandlers();
    }

    protected static URI baseUri() {
        return server.baseUri();
    }

    // HTTPS support

    protected static KeyStore loadKeyStore() {
        return assertDoesNotThrow(() -> {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            try (InputStream inputStream = HttpTestServerTestBase.class.getResourceAsStream("localhost.p12")) {
                keyStore.load(inputStream, "localhost".toCharArray());
            }
            return keyStore;
        });
    }

    protected static SSLContext createSslContext(KeyStore keyStore) {
        return assertDoesNotThrow(() -> {
            KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagerFactory.init(keyStore, "localhost".toCharArray());

            TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagerFactory.init(keyStore);

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(keyManagerFactory.getKeyManagers(), trustManagerFactory.getTrustManagers(), null);
            return sslContext;
        });
    }

    // Sending requests

    protected static void sendRequest(ClassicHttpRequest request, ResponseAsserter responseAsserter) throws IOException {
        try (CloseableHttpClient httpClient = HttpClients.custom()
                .disableAutomaticRetries()
                .disableRedirectHandling()
                .disableContentCompression()
                .build()) {

            sendRequest(httpClient, request, responseAsserter);
        }
    }

    protected static void sendRequest(HttpClient httpClient, ClassicHttpRequest request, ResponseAsserter responseAsserter) throws IOException {
        httpClient.execute(request, response -> {
            responseAsserter.assertResponse(response);
            return null;
        });
    }

    protected static void sendRequest(HttpClient httpClient, ClassicHttpRequest request, HttpClientContext context,
                                      ResponseAsserter responseAsserter) throws IOException {

        httpClient.execute(request, context, response -> {
            responseAsserter.assertResponse(response);
            return null;
        });
    }

    // Asserting response entities

    protected static void assertEntity(HttpEntityContainer response, ContentType expectedContentType, String expectedContent) throws IOException {
        assertEntity(response, expectedContentType, equalTo(expectedContent));
    }

    protected static void assertEntity(HttpEntityContainer response, String expectedMimeType, String expectedContent) throws IOException {
        assertEntity(response, expectedMimeType, equalTo(expectedContent));
    }

    protected static void assertEntity(HttpEntityContainer response, ContentType expectedContentType, Matcher<String> contentMatcher)
            throws IOException {

        String content = assertEntity(response, expectedContentType);
        assertThat(content, contentMatcher);
    }

    protected static void assertEntity(HttpEntityContainer response, String expectedMimeType, Matcher<String> contentMatcher)
            throws IOException {

        String content = assertEntity(response, expectedMimeType);
        assertThat(content, contentMatcher);
    }

    protected static String assertEntity(HttpEntityContainer response, ContentType expectedContentType) throws IOException {
        return assertEntity(response, expectedContentType.getMimeType());
    }

    protected static String assertEntity(HttpEntityContainer response, ContentType expectedContentType, IOConsumer<HttpEntity> entityAsserter)
            throws IOException {

        return assertEntity(response, expectedContentType.getMimeType(), entityAsserter);
    }

    protected static String assertEntity(HttpEntityContainer response, String expectedMimeType) throws IOException {
        return assertEntity(response, expectedMimeType, entity -> {
            // // does nothing
        });
    }

    @SuppressWarnings("resource")
    protected static String assertEntity(HttpEntityContainer response, String expectedMimeType, IOConsumer<HttpEntity> entityAsserter)
            throws IOException {

        HttpEntity responseEntity = response.getEntity();
        assertNotNull(responseEntity);

        String contentType = responseEntity.getContentType();
        assertNotNull(contentType);
        assertEquals(expectedMimeType, ContentType.parse(contentType).getMimeType());

        entityAsserter.accept(responseEntity);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = responseEntity.getContent()) {
            inputStream.transferTo(outputStream);
        }
        return outputStream.toString(UTF_8);
    }

    protected static byte[] assertBinaryEntity(HttpEntityContainer response, ContentType expectedContentType) throws IOException {
        return assertBinaryEntity(response, expectedContentType.getMimeType());
    }

    protected static byte[] assertBinaryEntity(HttpEntityContainer response, ContentType expectedContentType, IOConsumer<HttpEntity> entityAsserter)
            throws IOException {

        return assertBinaryEntity(response, expectedContentType.getMimeType(), entityAsserter);
    }

    protected static byte[] assertBinaryEntity(HttpEntityContainer response, String expectedMimeType) throws IOException {
        return assertBinaryEntity(response, expectedMimeType, entity -> {
            // does nothing
        });
    }

    @SuppressWarnings("resource")
    protected static byte[] assertBinaryEntity(HttpEntityContainer response, String expectedMimeType, IOConsumer<HttpEntity> entityAsserter)
            throws IOException {

        HttpEntity responseEntity = response.getEntity();
        assertNotNull(responseEntity);

        String contentType = responseEntity.getContentType();
        assertNotNull(contentType);
        assertEquals(expectedMimeType, ContentType.parse(contentType).getMimeType());

        entityAsserter.accept(responseEntity);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (InputStream inputStream = responseEntity.getContent()) {
            inputStream.transferTo(outputStream);
        }
        return outputStream.toByteArray();
    }

    protected static void assertNoEntity(HttpEntityContainer response) throws IOException {
        @SuppressWarnings("resource")
        HttpEntity responseEntity = response.getEntity();
        if (responseEntity != null) {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream inputStream = responseEntity.getContent()) {
                inputStream.transferTo(outputStream);
            }
            assertArrayEquals(new byte[0], outputStream.toByteArray());
        }
    }

    // Asserting response headers

    protected static void assertHeader(HttpMessage response, String name, String expectedValue) {
        assertHeader(response, name, equalTo(expectedValue));
    }

    protected static void assertHeader(HttpMessage response, String name, Matcher<? super String> valueMatcher) {
        org.apache.hc.core5.http.Header[] headers = response.getHeaders(name);
        assertThat(headers, arrayWithSize(1));
        assertThat(headers[0].getValue(), valueMatcher);
    }

    protected static void assertHeaders(HttpMessage response, String name, String... expectedValues) {
        assertHeaders(response, name, Arrays.asList(expectedValues));
    }

    protected static void assertHeaders(HttpMessage response, String name, List<String> expectedValues) {
        Collection<Matcher<? super org.apache.hc.core5.http.Header>> headerMatchers = expectedValues.stream()
                .map(value -> new HeaderMatcher(name, value))
                .collect(Collectors.toList());

        org.apache.hc.core5.http.Header[] headers = response.getHeaders(name);
        assertThat(headers, arrayContainingInAnyOrder(headerMatchers));
    }

    protected static void assertDateHeader(HttpMessage response) {
        assertDateHeader(response, date -> {
            Duration diff = Duration.between(date, ZonedDateTime.now());
            assertThat(diff.abs(), lessThanOrEqualTo(Duration.ofSeconds(1)));
        });
    }

    protected static void assertDateHeader(HttpMessage response, Consumer<ZonedDateTime> dateAsserter) {
        org.apache.hc.core5.http.Header[] headers = response.getHeaders("Date");
        assertThat(headers, arrayWithSize(1));
        ZonedDateTime date = assertDoesNotThrow(() -> ZonedDateTime.parse(headers[0].getValue(), DateTimeFormatter.RFC_1123_DATE_TIME));
        dateAsserter.accept(date);
    }

    protected static void assertNoHeader(HttpMessage response, String name) {
        org.apache.hc.core5.http.Header[] headers = response.getHeaders(name);
        assertThat(headers, emptyArray());
    }

    // Asserting request or response headers inside request handlers

    protected static void assertNoHeaders(Headers headers, String name) {
        assertEquals(Optional.empty(), headers.firstValue(name));

        assertEquals(Optional.empty(), headers.lastValue(name));

        assertEquals(0, headers.values(name).count());
    }

    protected static void assertHeaders(Headers headers, String name, List<String> expectedValues) {
        assertEquals(Optional.ofNullable(expectedValues.get(0)), headers.firstValue(name));

        assertEquals(Optional.ofNullable(expectedValues.get(expectedValues.size() - 1)), headers.lastValue(name));

        List<String> values = headers.values(name).toList();
        assertEquals(expectedValues, values);
    }

    protected static void assertHeaders(Headers headers, List<Header> expectedHeaders) {
        Set<String> httpHeaderNames = Arrays.stream(HttpHeader.values())
                .map(HttpHeader::asString)
                .collect(Collectors.toCollection(TreeSet::new));

        Map<String, String> defaultHeaders = headers.stream()
                .filter(header -> httpHeaderNames.contains(header.name()))
                .collect(Collectors.toMap(Header::name, Header::value));

        assertEquals(expectedHeaders.size() + defaultHeaders.size(), headers.headerCount());

        List<Header> headerList = new ArrayList<>();
        for (Header header : headers) {
            if (!httpHeaderNames.contains(header.name())) {
                headerList.add(header);
            }
        }
        assertEquals(expectedHeaders, headerList);

        headerList = headers.stream()
                .filter(header -> !httpHeaderNames.contains(header.name()))
                .toList();
        assertEquals(expectedHeaders, headerList);

        BiConsumer<String, String> action = mock();
        headers.forEach(action);

        Consumer<Header> headerAction = mock();
        headers.forEach(headerAction);

        expectedHeaders.forEach(header -> verify(action).accept(header.name(), header.value()));
        expectedHeaders.forEach(header -> verify(headerAction).accept(header));

        defaultHeaders.forEach((name, value) -> verify(action).accept(name, value));
        defaultHeaders.forEach((name, value) -> verify(headerAction).accept(new Header(name, value)));

        verifyNoMoreInteractions(action, headerAction);

        String expectedStringValue = headers.stream()
                .map(header -> header.name() + ": " + header.value())
                .toList()
                .toString();
        assertEquals(expectedStringValue, headers.toString());
    }

    protected static void assertHeaderNames(Headers headers, List<String> expectedNames) {
        Set<String> httpHeaderNames = Arrays.stream(HttpHeader.values())
                .map(HttpHeader::asString)
                .collect(Collectors.toCollection(TreeSet::new));

        List<String> names = headers.names()
                .filter(Predicate.not(httpHeaderNames::contains))
                .toList();
        assertEquals(expectedNames, names);
    }

    protected interface ResponseAsserter {

        void assertResponse(ClassicHttpResponse response) throws HttpException, IOException;
    }

    // Matchers

    protected static Matcher<org.apache.hc.core5.http.Header> headerMatcher(String expectedName, String expectedValue) {
        return new HeaderMatcher(expectedName, expectedValue);
    }

    protected static Matcher<String> dateHeaderValueMatcher(ZonedDateTime expectedValue) {
        return new DateHeaderMatcher(expectedValue);
    }

    protected static Matcher<org.apache.hc.client5.http.cookie.Cookie> cookieMatcher(Cookie.Builder expected) {
        return new CookieMatcher(expected);
    }

    private static final class HeaderMatcher extends TypeSafeMatcher<org.apache.hc.core5.http.Header> {

        private final org.apache.hc.core5.http.Header expected;

        private HeaderMatcher(org.apache.hc.core5.http.Header expected) {
            this.expected = expected;
        }

        private HeaderMatcher(String expectedName, String expectedValue) {
            this(new BasicHeader(expectedName, expectedValue));
        }

        @Override
        protected boolean matchesSafely(org.apache.hc.core5.http.Header item) {
            return expected.getName().equalsIgnoreCase(item.getName())
                    && Objects.equals(expected.getValue(), item.getValue());
        }

        @Override
        public void describeTo(Description description) {
            description.appendValue(expected);
        }
    }

    private static final class DateHeaderMatcher extends TypeSafeMatcher<String> {

        private final ZonedDateTime expected;

        private DateHeaderMatcher(ZonedDateTime expected) {
            this.expected = expected;
        }

        @Override
        protected boolean matchesSafely(String item) {
            try {
                ZonedDateTime dateTime = ZonedDateTime.parse(item, DateTimeFormatter.RFC_1123_DATE_TIME);
                Duration diff = Duration.between(dateTime, expected).abs();
                return diff.toSeconds() <= 1;
            } catch (@SuppressWarnings("unused") DateTimeParseException e) {
                return false;
            }
        }

        @Override
        public void describeTo(Description description) {
            description.appendText("a valid date within 1 second of ").appendValue(expected);
        }
    }

    private static final class CookieMatcher extends TypeSafeMatcher<org.apache.hc.client5.http.cookie.Cookie> {

        private final Cookie expected;

        private CookieMatcher(Cookie expected) {
            this.expected = expected;
        }

        private CookieMatcher(Cookie.Builder expectedBuilder) {
            this(expectedBuilder.build());
        }

        @Override
        protected boolean matchesSafely(org.apache.hc.client5.http.cookie.Cookie item) {
            return expected.name().equals(item.getName())
                    && expected.value().equals(item.getValue())
                    && expected.expires().equals(Optional.ofNullable(item.getExpiryInstant()))
                    && expected.domain().equals(Optional.ofNullable(item.getDomain()))
                    && expected.path().equals(Optional.ofNullable(item.getPath()))
                    && expected.secure() == item.isSecure()
                    && expected.httpOnly() == item.isHttpOnly();
        }

        @Override
        public void describeTo(Description description) {
            description.appendValue(expected);
        }
    }
}
