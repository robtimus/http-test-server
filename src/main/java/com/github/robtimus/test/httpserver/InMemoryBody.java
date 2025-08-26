/*
 * InMemoryBody.java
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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.Optional;
import java.util.OptionalLong;

final class InMemoryBody extends Body {

    private final byte[] content;

    InMemoryBody(byte[] content, Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, boolean chunked) {
        super(contentType, contentLength, contentEncoding, chunked);
        this.content = content;
    }

    @Override
    public InputStream content() {
        return new ByteArrayInputStream(content);
    }

    @Override
    public String content(Base64.Encoder encoder) {
        return encoder.encodeToString(content);
    }

    @Override
    String contentString(Charset charset) throws IOException {
        return new String(content, charset);
    }

    @Override
    void writeTo(OutputStream outputStream) throws IOException {
        outputStream.write(content);
    }

    @Override
    Body copy(Optional<ContentType> contentType, OptionalLong contentLength, Optional<String> contentEncoding, boolean chunked) {
        return new InMemoryBody(content, contentType, contentLength, contentEncoding, chunked);
    }
}
