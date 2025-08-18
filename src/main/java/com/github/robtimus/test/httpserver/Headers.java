/*
 * Headers.java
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
import java.util.Objects;
import java.util.Optional;
import java.util.Spliterator;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * A representation of zero or more HTTP headers.
 *
 * @author Rob Spoor
 */
public interface Headers extends Iterable<Header> {

    /**
     * Returns the number of headers.
     *
     * @return The number of headers.
     */
    int headerCount();

    /**
     * Returns all header names.
     *
     * @return A possibly empty stream with all header names.
     */
    Stream<String> names();

    /**
     * Returns the first value for a specific header.
     *
     * @param name The name of the header to return the first value for.
     * @return An {@link Optional} describing the first value for the given header, or {@link Optional#empty()} if the given header is not present.
     */
    Optional<String> firstValue(String name);

    /**
     * Returns the last value for a specific header.
     *
     * @param name The name of the header to return the last value for.
     * @return An {@link Optional} describing the last value for the given header, or {@link Optional#empty()} if the given header is not present.
     */
    Optional<String> lastValue(String name);

    /**
     * Returns all values for a specific header.
     *
     * @param name The name of the header to return all values for.
     * @return A possibly empty stream with all values for the given header.
     */
    Stream<String> values(String name);

    /**
     * Returns an iterator over all headers. This iterator does not support {@link Iterator#remove()}.
     *
     * @return An iterator over all headers.
     */
    @Override
    Iterator<Header> iterator();

    /**
     * Returns all headers.
     *
     * @implSpec This method calls {@link StreamSupport#stream(Spliterator, boolean) StreamSupport.stream(spliterator(), false)}.
     * @return A possibly empty stream with all headers.
     */
    default Stream<Header> stream() {
        return StreamSupport.stream(spliterator(), false);
    }

    /**
     * Performs the given action for each header.
     *
     * @implSpec This method calls {@link #forEach(Consumer)} using an action that delegates to the given action.
     * @param action The action to be performed for each header.
     * @throws NullPointerException If the given action is {@code null}.
     */
    default void forEach(BiConsumer<? super String, ? super String> action) {
        Objects.requireNonNull(action);
        forEach(header -> action.accept(header.name(), header.value()));
    }
}
