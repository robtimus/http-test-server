/*
 * Parameters.java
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
 * A representation of zero or more HTTP query or form parameterss.
 *
 * @author Rob Spoor
 */
public interface Parameters extends Iterable<Parameter> {

    /**
     * Returns the number of parameters.
     *
     * @return The number of parameters.
     */
    int parameterCount();

    /**
     * Returns all parameter names.
     *
     * @return A possibly empty stream with all parameter names.
     */
    Stream<String> names();

    /**
     * Checks whether a specific parameter is present.
     *
     * @param name The name of the parameter to check.
     * @return {@code true} if the parameter is present, or {@code false} otherwise.
     */
    boolean contains(String name);

    /**
     * Returns the first value for a specific parameter.
     *
     * @apiNote If this method returns {@link Optional#empty()}, {@link #contains(String)} can be used to determine whether the parameter is present
     *          or has no value.
     * @param name The name of the parameter to return the first value for.
     * @return An {@link Optional} describing the first value for the given parameter,
     *         or {@link Optional#empty()} if the given parameter is not present or has no value.
     */
    Optional<String> firstValue(String name);

    /*
     * For headers, lastValue makes sense in case of chained headers like X-Forwarded-For.
     * For parameters, usually only the first or all values are needed, not the last one.
     * Therefore, this interface will not get a lastValue method.
     */

    /**
     * Returns all values for a specific parameter.
     *
     * @apiNote If any occurrence of the parameter has no {@link Parameter#value()}, the result will contain {@code null} values.
     * @param name The name of the parameter to return all values for.
     * @return A possibly empty stream with all values for the given parameter.
     */
    Stream<String> values(String name);

    /**
     * Returns an iterator over all parameters. This iterator does not support {@link Iterator#remove()}.
     *
     * @return An iterator over all parameters.
     */
    @Override
    Iterator<Parameter> iterator();

    /**
     * Returns all parameters.
     *
     * @implSpec This method calls {@link StreamSupport#stream(Spliterator, boolean) StreamSupport.stream(spliterator(), false)}.
     * @return A possibly empty stream with all parameters.
     */
    default Stream<Parameter> stream() {
        return StreamSupport.stream(spliterator(), false);
    }

    /**
     * Performs the given action for each parameter.
     *
     * @implSpec This method calls {@link #forEach(Consumer)} using an action that delegates to the given action.
     * @param action The action to be performed for each parameter.
     * @throws NullPointerException If the given action is {@code null}.
     */
    default void forEach(BiConsumer<? super String, ? super Optional<String>> action) {
        Objects.requireNonNull(action);
        forEach(parameter -> action.accept(parameter.name(), parameter.value()));
    }

    /**
     * Parses a parameter string.
     *
     * @param parameterString The parameter string to parse.
     * @return A {@link Parameters} object containing the parameters from the given parameter string;
     *         empty if the given parameter string is {@code null}.
     */
    static Parameters parse(String parameterString) {
        return new ParsedParameters(parameterString);
    }
}
