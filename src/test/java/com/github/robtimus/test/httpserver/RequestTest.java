/*
 * RequestTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.github.robtimus.junit.support.extension.testresource.EOL;
import com.github.robtimus.junit.support.extension.testresource.TestResource;

@SuppressWarnings("nls")
class RequestTest {

    @Nested
    class RawBodyTest {

        private @TestResource("lorum.txt") @EOL(EOL.LF) String content;

        @Test
        void testConvertedContent() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;
            Charset charset = contentType.charset().orElseThrow();

            Request.RawBody body = new InMemoryBody(content.getBytes(charset),
                                                    Optional.of(contentType),
                                                    OptionalLong.of(content.length()),
                                                    Optional.empty(),
                                                    Optional.empty());

            assertEquals(content, body.content(is -> {
                ByteArrayOutputStream os = new ByteArrayOutputStream();
                is.transferTo(os);
                return os.toString(charset);
            }));
        }

        @Test
        void testContentString() throws IOException {
            ContentType contentType = ContentType.TEXT_PLAIN;
            Charset charset = contentType.charset().orElseThrow();

            Request.RawBody body = new InMemoryBody(content.getBytes(charset),
                                                    Optional.of(contentType),
                                                    OptionalLong.of(content.length()),
                                                    Optional.empty(),
                                                    Optional.empty());

            assertEquals(content, body.contentString());
        }
    }

    @Nested
    class UrlEncodedFormBodyTest {

        @Test
        void testParameters() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(parameterString.getBytes(charset),
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            Parameters parameters = body.parameters();

            List<Parameter> expected = List.of(
                    new Parameter("param1", "value1"),
                    new Parameter("param2", "value2"),
                    new Parameter("param3", ""),
                    new Parameter("param4", null),
                    new Parameter("param2", "value2a"),
                    new Parameter("PARAM1", "VALUE1"),
                    new Parameter("name with spaces", "value with spaces"));

            assertEquals(expected, parameters.stream().toList());
        }

        @Test
        void testRawBody() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(parameterString.getBytes(charset),
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            Request.RawBody rawBody = body.asRawBody();

            assertEquals(parameterString, rawBody.contentString());
        }
    }
}
