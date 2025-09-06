/*
 * HttpVersion.java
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

/**
 * A representation of HTTP versions.
 *
 * @author Rob Spoor
 * @param major The major version number.
 * @param minor The minor version number.
 */
@SuppressWarnings("nls")
public record HttpVersion(int major, int minor) {

    /**
     * Creates a new HTTP version.
     *
     * @param major The major version number.
     * @param minor The minor version number.
     */
    public HttpVersion {
        if (major < 0 || minor < 0) {
            throw new IllegalArgumentException("Invalid version: %d.%d".formatted(major, minor));
        }
    }

    @Override
    public final String toString() {
        return "HTTP/%d.%d".formatted(major, minor);
    }
}
