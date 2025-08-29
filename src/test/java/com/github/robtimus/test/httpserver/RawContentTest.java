/*
 * RawContentTest.java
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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.OptionalLong;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.github.robtimus.junit.support.extension.testresource.TestResource;

class RawContentTest {

    private @TestResource("lorum.txt") byte[] content;

    @Nested
    class FromBytesTest {

        @Test
        void testStream() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (InputStream inputStream = rawContent.stream()) {
                inputStream.transferTo(outputStream);
            }
            assertArrayEquals(content, outputStream.toByteArray());
        }

        @Test
        void testAsBase64() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            assertEquals(Base64.getEncoder().encodeToString(content), rawContent.asBase64(Base64.getEncoder()));
        }

        @Test
        void testConverted() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            assertArrayEquals(content, rawContent.converted(inputStream -> {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                inputStream.transferTo(outputStream);
                return outputStream.toByteArray();
            }));
        }

        @Test
        void testAsString() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            assertEquals(new String(content, UTF_8), rawContent.asString());
        }

        @Test
        void testByteSize() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            assertEquals(OptionalLong.of(content.length), rawContent.byteSize());
        }

        @Test
        void testWriteTo() throws IOException {
            RawContent rawContent = RawContent.fromBytes(content, UTF_8);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            rawContent.writeTo(outputStream);
            assertArrayEquals(content, outputStream.toByteArray());
        }
    }
}
