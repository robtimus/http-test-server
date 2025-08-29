/*
 * RawContentBody.java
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

import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;
import java.util.OptionalLong;

final class RawContentBody implements Response.Body {

    private final RawContent content;
    private final BodyMetadata metadata;

    RawContentBody(RawContent content,
                   Optional<ContentType> contentType,
                   OptionalLong contentLength,
                   Optional<String> contentEncoding,
                   Optional<String> transferEncoding) {

        this.content = content;
        this.metadata = new BodyMetadata(contentType, contentLength, contentEncoding, transferEncoding);
    }

    @Override
    public Optional<ContentType> contentType() {
        return metadata.contentType();
    }

    @Override
    public OptionalLong contentLength() {
        return metadata.contentLength();
    }

    @Override
    public Optional<String> contentEncoding() {
        return metadata.contentEncoding();
    }

    @Override
    public Optional<String> transferEncoding() {
        return metadata.transferEncoding();
    }

    @Override
    public void writeTo(OutputStream outputStream) throws IOException {
        content.writeTo(outputStream);
    }

    @Override
    public String toString() {
        return metadata.toString();
    }
}
