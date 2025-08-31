/*
 * Cookies.java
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

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jetty.http.HttpCookie;

/**
 * A representation of zero or more cookies.
 *
 * @author Rob Spoor
 */
public final class Cookies implements Iterable<Cookie> {

    private final Map<String, Cookie> cookieMap;

    Cookies(List<HttpCookie> cookies) {
        this.cookieMap = cookies.stream()
                .map(Cookie::new)
                .collect(Collectors.toMap(
                        Cookie::name,
                        Function.identity(),
                        // Use the last occurrence
                        (t, u) -> u,
                        LinkedHashMap::new));
    }

    /**
     * Returns the number of cookies.
     *
     * @return The number of cookies.
     */
    public int cookieCount() {
        return cookieMap.size();
    }

    /**
     * Returns all cookie names.
     *
     * @return A possibly empty stream with all cookie names.
     */
    public Stream<String> names() {
        return cookieMap.keySet().stream();
    }

    /**
     * Returns a specific cookie.
     *
     * @param name The name of the cookie to return.
     * @return An {@link Optional} describing the cookie with the given name, or {@link Optional#empty()} if the given cookie is not present.
     */
    public Optional<Cookie> cookie(String name) {
        return Optional.ofNullable(cookieMap.get(name));
    }

    /**
     * Returns an iterator over all cookies. This iterator does not support {@link Iterator#remove()}.
     *
     * @return An iterator over all cookies.
     */
    @Override
    public Iterator<Cookie> iterator() {
        return new Iterator<>() {
            private final Iterator<Cookie> iterator = cookieMap.values().iterator();

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public Cookie next() {
                return iterator.next();
            }
        };
    }

    /**
     * Returns all cookies.
     *
     * @return A possibly empty stream with all cookies.
     */
    public Stream<Cookie> stream() {
        return cookieMap.values().stream();
    }

    @Override
    public void forEach(Consumer<? super Cookie> action) {
        Objects.requireNonNull(action);
        cookieMap.values().forEach(action);
    }

    @Override
    public String toString() {
        return cookieMap.values().toString();
    }
}
