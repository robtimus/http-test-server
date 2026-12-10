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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * A representation of zero or more HTTP query or form parameters.
 *
 * @author Rob Spoor
 */
public final class Parameters implements Iterable<Parameter> {

    private final List<Parameter> parameterList;
    private final Map<String, List<String>> parameterMap;

    private Parameters(List<Parameter> parameterList, Map<String, List<String>> parameterMap) {
        this.parameterList = parameterList;
        this.parameterMap = parameterMap;
    }

    /**
     * Returns the number of parameters.
     *
     * @return The number of parameters.
     */
    public int parameterCount() {
        return parameterList.size();
    }

    /**
     * Returns all parameter names.
     *
     * @return A possibly empty stream with all parameter names.
     */
    public Stream<String> names() {
        return parameterMap.keySet().stream();
    }

    /**
     * Checks whether a specific parameter is present.
     *
     * @param name The name of the parameter to check.
     * @return {@code true} if the parameter is present, or {@code false} otherwise.
     */
    public boolean contains(String name) {
        return parameterMap.containsKey(name);
    }

    /**
     * Returns the first value for a specific parameter.
     *
     * @apiNote If this method returns {@link Optional#empty()}, {@link #contains(String)} can be used to determine whether the parameter is present
     *          or has no value.
     * @param name The name of the parameter to return the first value for.
     * @return An {@link Optional} describing the first value for the given parameter,
     *         or {@link Optional#empty()} if the given parameter is not present or has no value.
     */
    public Optional<String> firstValue(String name) {
        List<String> values = parameterMap.getOrDefault(name, List.of());
        for (String value : values) {
            if (value != null) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    /*
     * For headers, lastValue makes sense in case of chained headers like X-Forwarded-For.
     * For parameters, usually only the first or all values are needed, not the last one.
     * Therefore, this class will not get a lastValue method.
     */

    /**
     * Returns all values for a specific parameter.
     *
     * @apiNote If any occurrence of the parameter has no {@link Parameter#value()}, the result will contain {@code null} values.
     * @param name The name of the parameter to return all values for.
     * @return A possibly empty stream with all values for the given parameter.
     */
    public Stream<String> values(String name) {
        return parameterMap.getOrDefault(name, List.of())
                .stream();
    }

    /**
     * Returns an iterator over all parameters. This iterator does not support {@link Iterator#remove()}.
     *
     * @return An iterator over all parameters.
     */
    @Override
    public Iterator<Parameter> iterator() {
        return new Iterator<>() {
            private final Iterator<Parameter> iterator = parameterList.iterator();

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public Parameter next() {
                return iterator.next();
            }
        };
    }

    /**
     * Returns all parameters.
     *
     * @return A possibly empty stream with all parameters.
     */
    public Stream<Parameter> stream() {
        return parameterList.stream();
    }

    /**
     * Performs the given action for each parameter.
     *
     * @param action The action to be performed for each parameter.
     * @throws NullPointerException If the given action is {@code null}.
     */
    public void forEach(BiConsumer<? super String, ? super Optional<String>> action) {
        Objects.requireNonNull(action);
        for (Parameter parameter : parameterList) {
            action.accept(parameter.name(), parameter.value());
        }
    }

    @Override
    public void forEach(Consumer<? super Parameter> action) {
        Objects.requireNonNull(action);
        for (Parameter parameter : parameterList) {
            action.accept(parameter);
        }
    }

    /**
     * Returns all parameters as a map. In this map, the keys are the parameter names and the values are the values per parameter name.
     * If any parameter had no {@linkplain Parameter#value() value}, the map entry for that parameter's name will be a list containing {@code null}
     * values.
     * <p>
     * The returned map and its values are all unmodifiable.
     *
     * @return All parameters as a map.
     */
    public Map<String, List<String>> toMap() {
        return parameterMap;
    }

    @Override
    public String toString() {
        return parameterList.toString();
    }

    /**
     * Parses a parameter string.
     *
     * @param parameterString The parameter string to parse.
     * @return A {@link Parameters} object containing the parameters from the given parameter string;
     *         empty if the given parameter string is {@code null}.
     */
    static Parameters parse(String parameterString) {
        if (parameterString == null) {
            return new Parameters(List.of(), Map.of());
        }

        List<Parameter> parameterList = new ArrayList<>();
        Map<String, List<String>> parameterMap = new LinkedHashMap<>();

        int parameterLength = parameterString.length();

        int offset = 0;
        while (offset < parameterLength) {
            int indexOfSeparator = parameterString.indexOf('&', offset);
            if (indexOfSeparator == -1) {
                parse(parameterString, offset, parameterLength, parameterList, parameterMap);
                offset = parameterLength;
            } else {
                parse(parameterString, offset, indexOfSeparator, parameterList, parameterMap);
                offset = indexOfSeparator + 1;
            }
        }

        parameterMap.entrySet().forEach(e -> e.setValue(Collections.unmodifiableList(e.getValue())));
        parameterMap = Collections.unmodifiableMap(parameterMap);

        return new Parameters(parameterList, parameterMap);
    }

    private static void parse(String parameterString, int offset, int end, List<Parameter> parameterList, Map<String, List<String>> parameterMap) {
        String name;
        String value;

        int endOfName = parameterString.indexOf('=', offset);
        if (endOfName == -1 || endOfName >= end) {
            name = URLDecoder.decode(parameterString.substring(offset, end), UTF_8);
            value = null;
        } else {
            name = URLDecoder.decode(parameterString.substring(offset, endOfName), UTF_8);
            value = URLDecoder.decode(parameterString.substring(endOfName + 1, end), UTF_8);
        }

        parameterList.add(new Parameter(name, value));
        parameterMap.computeIfAbsent(name, k -> new ArrayList<>()).add(value);
    }
}
