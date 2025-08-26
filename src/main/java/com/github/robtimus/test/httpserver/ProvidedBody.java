/*
 * ProvidedBody.java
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

import static java.nio.charset.StandardCharsets.US_ASCII;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Base64.Encoder;
import java.util.Optional;
import java.util.OptionalLong;

final class ProvidedBody extends Body {

    private final ContentProvider contentProvider;

    ProvidedBody(ContentProvider contentProvider, Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding,
                  boolean chunked) {

        super(contentType, contentLength, contentEncoding, chunked);
        this.contentProvider = contentProvider;
    }

    @Override
    public InputStream content() throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        contentProvider.writeTo(outputStream);
        byte[] content = outputStream.toByteArray();
        return new ByteArrayInputStream(content);
    }

    @Override
    public String content(Encoder encoder) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (OutputStream base64OutputStream = encoder.wrap(outputStream)) {
            contentProvider.writeTo(base64OutputStream);
        }
        return outputStream.toString(US_ASCII);
    }

    @Override
    String contentString(Charset charset) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        contentProvider.writeTo(outputStream);
        return outputStream.toString(charset);
    }

    @Override
    void writeTo(OutputStream outputStream) throws IOException {
        contentProvider.writeTo(outputStream);
    }

    @Override
    Body copy(Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, boolean chunked) {
        return new ProvidedBody(contentProvider, contentType, contentLength, contentEncoding, chunked);
    }
}
