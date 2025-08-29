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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.nio.charset.Charset;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.github.robtimus.junit.support.extension.testresource.Encoding;
import com.github.robtimus.junit.support.extension.testresource.TestResource;

@SuppressWarnings("nls")
class RequestTest {

    @Nested
    class RawBodyTest {

        @Test
        void testToString() {
            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromBytes(new byte[0], charset);

            Request.RawBody body = new Request.RawBody(content,
                                                       Optional.of(contentType),
                                                       OptionalLong.of(0),
                                                       Optional.empty(),
                                                       Optional.empty());

            assertEquals("contentType=" + contentType + ", contentLength=0", body.toString());
        }
    }

    @Nested
    class UrlEncodedFormBodyTest {

        @Test
        void testParameters() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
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
        void testRawContent() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            assertSame(content, body.asRawContent());
        }

        @Test
        void testToString() throws IOException {
            String parameterString = "param1=value1&param2=value2&param3=&param4&param2=value2a&PARAM1=VALUE1&name+with+spaces=value+with+spaces";

            ContentType contentType = ContentType.APPLICATION_FORM_URLENCODED;
            Charset charset = contentType.charset().orElseThrow();

            RawContent content = RawContent.fromString(parameterString, charset);

            Request.UrlEncodedFormBody body = new Request.UrlEncodedFormBody(content,
                                                                             Optional.of(contentType),
                                                                             OptionalLong.of(parameterString.length()),
                                                                             Optional.empty(),
                                                                             Optional.empty());

            String expected = "contentType=" + contentType
                    + ", contentLength=" + parameterString.length()
                    + ", parameters=[" + String.join(", ",
                            "param1=value1",
                            "param2=value2",
                            "param3=",
                            "param4",
                            "param2=value2a",
                            "PARAM1=VALUE1",
                            "name with spaces=value with spaces")
                    + "]";

            assertEquals(expected, body.toString());
        }
    }

    @Nested
    class MultipartFormDataBodyTest {

        @Test
        void testNoParts() {
            ContentType contentType = ContentType.MULTIPART_FORM_DATA.withParameters(new Parameter("boundary", UUID.randomUUID().toString()));

            Request.MultipartFormDataBody body = new Request.MultipartFormDataBody(List.of(),
                                                                                   Optional.of(contentType),
                                                                                   OptionalLong.empty(),
                                                                                   Optional.empty(),
                                                                                   Optional.empty());

            Request.MultipartFormDataBody.Parts parts = body.parts();

            assertEquals(0, parts.partCount());
            assertEquals(List.of(), parts.names().toList());
            assertEquals(Optional.empty(), parts.firstPart("param"));
            assertEquals(List.of(), parts.parts("param").toList());
            assertEquals(List.of(), parts.stream().toList());

            List<Request.MultipartFormDataBody.Part> partList = new ArrayList<>();
            for (Request.MultipartFormDataBody.Part part : parts) {
                partList.add(part);
            }
            assertEquals(List.of(), partList);

            Consumer<Request.MultipartFormDataBody.Part> action = mock();
            parts.forEach(action);

            verifyNoInteractions(action);

            assertEquals("contentType=" + contentType + ", contentLength=<unknown>, parts=[]", body.toString());
        }

        @Test
        void testMultipleParts() {
            ContentType contentType = ContentType.MULTIPART_FORM_DATA.withParameters(new Parameter("boundary", UUID.randomUUID().toString()));

            byte[] file1Content = new byte[1024];
            byte[] file2Content = new byte[1024];
            byte[] file1aContent = new byte[1024];
            Random random = new SecureRandom();
            random.nextBytes(file1Content);
            random.nextBytes(file2Content);
            random.nextBytes(file1aContent);

            Headers headers = mock(Headers.class);

            Request.MultipartFormDataBody.Part part1 = new Request.MultipartFormDataBody.Part("param1",
                                                                                              RawContent.fromString("value1", UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part2 = new Request.MultipartFormDataBody.Part("param2",
                                                                                              RawContent.fromString("value2", UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part3 = new Request.MultipartFormDataBody.Part("param3",
                                                                                              RawContent.fromBytes(new byte[0], UTF_8),
                                                                                              Optional.empty(),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part part2a = new Request.MultipartFormDataBody.Part("param2",
                                                                                               RawContent.fromString("value2a", UTF_8),
                                                                                               Optional.empty(),
                                                                                               Optional.empty(),
                                                                                               headers);

            Request.MultipartFormDataBody.Part part1u = new Request.MultipartFormDataBody.Part("PARAM1",
                                                                                               RawContent.fromString("VALUE1", UTF_8),
                                                                                               Optional.empty(),
                                                                                               Optional.empty(),
                                                                                               headers);

            Request.MultipartFormDataBody.Part file1 = new Request.MultipartFormDataBody.Part("file1",
                                                                                              RawContent.fromBytes(file1Content, UTF_8),
                                                                                              Optional.of("file1.pdf"),
                                                                                              Optional.of(ContentType.APPLICATION_PDF),
                                                                                              headers);

            Request.MultipartFormDataBody.Part file2 = new Request.MultipartFormDataBody.Part("file2",
                                                                                              RawContent.fromBytes(file2Content, UTF_8),
                                                                                              Optional.of("file2.pdf"),
                                                                                              Optional.empty(),
                                                                                              headers);

            Request.MultipartFormDataBody.Part file1a = new Request.MultipartFormDataBody.Part("file1",
                                                                                               RawContent.fromBytes(file1aContent, UTF_8),
                                                                                               Optional.of("file1a.pdf"),
                                                                                               Optional.empty(),
                                                                                               headers);

            List<Request.MultipartFormDataBody.Part> expectedParts = List.of(part1, part2, part3, part2a, part1u, file1, file2, file1a);

            Request.MultipartFormDataBody body = new Request.MultipartFormDataBody(expectedParts,
                                                                                   Optional.of(contentType),
                                                                                   OptionalLong.empty(),
                                                                                   Optional.empty(),
                                                                                   Optional.empty());

            assertEquals(Optional.of(contentType), body.contentType());

            Request.MultipartFormDataBody.Parts parts = body.parts();

            assertEquals(expectedParts.size(), parts.partCount());
            assertEquals(List.of("param1", "param2", "param3", "PARAM1", "file1", "file2"), parts.names().toList());
            assertEquals(Optional.of(part1), parts.firstPart("param1"));
            assertEquals(List.of(part1), parts.parts("param1").toList());
            assertEquals(List.of(part2, part2a), parts.parts("param2").toList());
            assertEquals(List.of(part3), parts.parts("param3").toList());
            assertEquals(List.of(part1u), parts.parts("PARAM1").toList());
            assertEquals(List.of(file1, file1a), parts.parts("file1").toList());
            assertEquals(List.of(file2), parts.parts("file2").toList());
            assertEquals(expectedParts, parts.stream().toList());

            List<Request.MultipartFormDataBody.Part> partList = new ArrayList<>();
            for (Request.MultipartFormDataBody.Part part : parts) {
                partList.add(part);
            }
            assertEquals(expectedParts, partList);

            Consumer<Request.MultipartFormDataBody.Part> action = mock();
            parts.forEach(action);

            expectedParts.forEach(part -> verify(action).accept(part));
            verifyNoMoreInteractions(action);

            assertEquals("contentType=" + contentType + ", contentLength=<unknown>, parts=" + expectedParts, body.toString());
        }

        @Nested
        class PartTest {

            @TestResource("lorum.txt")
            @Encoding("UTF-8")
            private String content;

            @Test
            void testMinimal() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.empty(),
                                                                                                 Optional.empty(),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, null, null);
                assertEquals("partName[]", part.toString());
            }

            @Test
            void testWithFileName() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.of("file.pdf"),
                                                                                                 Optional.empty(),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, "file.pdf", null);
                assertEquals("partName[fileName=file.pdf]", part.toString());
            }

            @Test
            void testWithContentType() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.empty(),
                                                                                                 Optional.of(ContentType.TEXT_PLAIN),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, null, ContentType.TEXT_PLAIN);
                assertEquals("partName[contentType=" + ContentType.TEXT_PLAIN + "]", part.toString());
            }

            @Test
            void testWithFileNameAndContentType() throws IOException {
                Request.MultipartFormDataBody.Part part = new Request.MultipartFormDataBody.Part("partName",
                                                                                                 RawContent.fromString(content, UTF_8),
                                                                                                 Optional.of("file.pdf"),
                                                                                                 Optional.of(ContentType.APPLICATION_PDF),
                                                                                                 mock(Headers.class));

                assertPart(part, "partName", content, "file.pdf", ContentType.APPLICATION_PDF);
                assertEquals("partName[fileName=file.pdf, contentType=" + ContentType.APPLICATION_PDF + "]", part.toString());
            }

            private void assertPart(Request.MultipartFormDataBody.Part part, String expectedName, String expectedContent, String expectedFileName,
                                    ContentType expectedContentType) throws IOException {

                assertEquals(expectedName, part.name());
                assertEquals(expectedContent, part.content().asString());
                assertEquals(Optional.ofNullable(expectedFileName), part.fileName());
                assertEquals(Optional.ofNullable(expectedContentType).map(ContentType::toString), part.contentType().map(ContentType::toString));
            }
        }
    }
}
