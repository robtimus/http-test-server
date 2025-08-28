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

import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;
import java.util.OptionalLong;

final class ProvidedBody implements Response.Body {

    private final ContentProvider contentProvider;
    private final Optional<ContentType> contentType;
    private final OptionalLong contentLength;
    private final Optional<String> contentEncoding;
    private final Optional<String> transferEncoding;

    ProvidedBody(ContentProvider contentProvider,
                 ContentType contentType,
                 OptionalLong contentLength,
                 Optional<String> contentEncoding,
                 Optional<String> transferEncoding) {

        this.contentProvider = contentProvider;
        this.contentType = Optional.of(contentType);
        this.contentLength = contentLength;
        this.contentEncoding = contentEncoding;
        this.transferEncoding = transferEncoding;
    }

    @Override
    public Optional<ContentType> contentType() {
        return contentType;
    }

    @Override
    public OptionalLong contentLength() {
        return contentLength;
    }

    @Override
    public Optional<String> contentEncoding() {
        return contentEncoding;
    }

    @Override
    public Optional<String> transferEncoding() {
        return transferEncoding;
    }

    @Override
    public void writeTo(OutputStream outputStream) throws IOException {
        contentProvider.writeTo(outputStream);
    }
}
