/*
 * HttpBinUrisTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.net.URI;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.github.robtimus.test.httpserver.Header;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris.DripOptions;
import com.github.robtimus.test.httpserver.httpbin.HttpBinUris.StreamBytesOptions;

@SuppressWarnings("nls")
class HttpBinUrisTest {

    // This class only tests combinations of options.
    // Other tests are done in HttpBinEndpointTests.

    private static final URI BASE_URI = URI.create("http://localhost:12345");

    @Nested
    class ResponseHeadersTest {

        @Test
        void testNoHeaders() {
            assertEquals(URI.create("http://localhost:12345/response-headers"), HttpBinUris.responseHeaders(BASE_URI));
        }

        @Test
        void testSingleHeader() {
            assertEquals(URI.create("http://localhost:12345/response-headers?x-test=1"), HttpBinUris.responseHeaders(BASE_URI,
                    new Header("x-test", "1")));
        }

        @Test
        void testMultipleHeaders() {
            assertEquals(URI.create("http://localhost:12345/response-headers?x-test=1&x-test=2&x-test2=3"), HttpBinUris.responseHeaders(BASE_URI,
                    new Header("x-test", "1"),
                    new Header("x-test", "2"),
                    new Header("x-test2", "3")));
        }
    }

    @Nested
    class DripTest {

        @Test
        void testEmptyOptions() {
            assertEquals(URI.create("http://localhost:12345/drip"), HttpBinUris.drip(BASE_URI, new DripOptions()));
        }

        @Test
        void testDuration() {
            assertEquals(URI.create("http://localhost:12345/drip?duration=0.5"), HttpBinUris.drip(BASE_URI, new DripOptions().withDuration(0.5)));
        }

        @Test
        void testNumBytes() {
            assertEquals(URI.create("http://localhost:12345/drip?numbytes=3"), HttpBinUris.drip(BASE_URI, new DripOptions().withNumBytes(3)));
        }

        @Test
        void testCode() {
            assertEquals(URI.create("http://localhost:12345/drip?code=400"), HttpBinUris.drip(BASE_URI, new DripOptions().withCode(400)));
        }

        @Test
        void testDelay() {
            assertEquals(URI.create("http://localhost:12345/drip?delay=0.5"), HttpBinUris.drip(BASE_URI, new DripOptions().withDelay(0.5)));
        }

        @Test
        void testAll() {
            assertEquals(URI.create("http://localhost:12345/drip?duration=0.5&numbytes=3&code=400&delay=0.25"),
                    HttpBinUris.drip(BASE_URI, new DripOptions().withDuration(0.5).withNumBytes(3).withCode(400).withDelay(0.25)));
        }

        @Test
        void testAllButDuration() {
            assertEquals(URI.create("http://localhost:12345/drip?numbytes=3&code=400&delay=0.25"),
                    HttpBinUris.drip(BASE_URI, new DripOptions().withNumBytes(3).withCode(400).withDelay(0.25)));
        }

        @Test
        void testAllButDurationAndNumBytes() {
            assertEquals(URI.create("http://localhost:12345/drip?code=400&delay=0.25"),
                    HttpBinUris.drip(BASE_URI, new DripOptions().withCode(400).withDelay(0.25)));
        }
    }

    @Nested
    class StreamBytesTest {

        @Test
        void testEmptyOptions() {
            assertEquals(URI.create("http://localhost:12345/stream-bytes/5"), HttpBinUris.streamBytes(BASE_URI, 5, new StreamBytesOptions()));
        }

        @Test
        void testSeed() {
            assertEquals(URI.create("http://localhost:12345/stream-bytes/5?seed=1234"),
                    HttpBinUris.streamBytes(BASE_URI, 5, new StreamBytesOptions().withSeed(1234)));
        }

        @Test
        void testChunkSize() {
            assertEquals(URI.create("http://localhost:12345/stream-bytes/5?chunk_size=1024"),
                    HttpBinUris.streamBytes(BASE_URI, 5, new StreamBytesOptions().withChunkSize(1024)));
        }

        @Test
        void testAll() {
            assertEquals(URI.create("http://localhost:12345/stream-bytes/5?seed=1234&chunk_size=1024"),
                    HttpBinUris.streamBytes(BASE_URI, 5, new StreamBytesOptions().withSeed(1234).withChunkSize(1024)));
        }
    }
}
