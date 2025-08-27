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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;
import java.util.stream.Collectors;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpEntityContainer;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.HttpMessage;
import org.apache.hc.core5.http.message.BasicHeader;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.github.robtimus.io.function.IOConsumer;

@SuppressWarnings({ "javadoc", "nls" })
public abstract class HttpTestServerTestBase {

    protected HttpTestServer server;

    private CloseableHttpClient httpClient;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpTestServer.start();
    }

    @AfterEach
    void closeServer() throws Exception {
        server.close();
    }

    @BeforeEach
    void setupClient() {
        httpClient = HttpClients.custom()
                .disableAutomaticRetries()
                .disableRedirectHandling()
                .disableContentCompression()
                .build();
    }

    @AfterEach
    void closeClient() throws IOException {
        httpClient.close();
    }

    @BeforeEach
    void clearEndpoints() {
        server.clearEndpoints();
    }

    @BeforeEach
    void clearErrorHandlers() {
        server.clearErrorHandlers();
    }

    protected void sendRequest(ClassicHttpRequest request, ResponseAsserter responseAsserter) throws IOException {
        sendRequest(httpClient, request, responseAsserter);
    }

    protected static void sendRequest(HttpClient httpClient, ClassicHttpRequest request, ResponseAsserter responseAsserter) throws IOException {
        httpClient.execute(request, response -> {
            responseAsserter.assertResponse(response);
            return null;
        });
    }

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

    protected static void assertHeader(HttpMessage response, String name, String expectedValue) {
        assertHeader(response, name, equalTo(expectedValue));
    }

    protected static void assertHeader(HttpMessage response, String name, Matcher<String> valueMatcher) {
        Header[] headers = response.getHeaders(name);
        assertThat(headers, arrayWithSize(1));
        assertThat(headers[0].getValue(), valueMatcher);
    }

    protected static void assertHeaders(HttpMessage response, String name, String... expectedValues) {
        Collection<Matcher<? super Header>> headerMatchers = Arrays.stream(expectedValues)
                .map(value -> new HeaderMatcher(name, value))
                .collect(Collectors.toList());

        Header[] headers = response.getHeaders(name);
        assertThat(headers, arrayContainingInAnyOrder(headerMatchers));
    }

    protected static void assertNoHeader(HttpMessage response, String name) {
        Header[] headers = response.getHeaders(name);
        assertThat(headers, emptyArray());
    }

    protected interface ResponseAsserter {

        void assertResponse(ClassicHttpResponse response) throws HttpException, IOException;
    }

    protected static Matcher<Header> headerMatcher(String expectedName, String expectedValue) {
        return new HeaderMatcher(expectedName, expectedValue);
    }

    protected static Matcher<String> dateHeaderValueMatcher(ZonedDateTime expectedValue) {
        return new DateHeaderMatcher(expectedValue);
    }

    private static final class HeaderMatcher extends TypeSafeMatcher<Header> {

        private final Header expected;

        private HeaderMatcher(Header expected) {
            this.expected = expected;
        }

        private HeaderMatcher(String expectedName, String expectedValue) {
            this(new BasicHeader(expectedName, expectedValue));
        }

        @Override
        protected boolean matchesSafely(Header item) {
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
}
