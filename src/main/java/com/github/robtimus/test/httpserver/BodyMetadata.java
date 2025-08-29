/*
 * BodyMetadata.java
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

import java.util.Optional;
import java.util.OptionalLong;

// Extending a non-visible abstract base class will not properly link implemented methods to the matching interface methods.
// Therefore, this class acts as a container that can be delegated to instead.
@SuppressWarnings("nls")
record BodyMetadata(
        Optional<ContentType> contentType,
        OptionalLong contentLength,
        Optional<String> contentEncoding,
        Optional<String> transferEncoding
) {

    @Override
    public String toString() {
        return "contentType=" + contentType().map(ContentType::toString).orElse("<unknown>")
                + ", contentLength=" + (contentLength().isPresent() ? Long.toString(contentLength().getAsLong()) : "<unknown>");
    }
}
