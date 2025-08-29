/*
 * ParsedParameters.java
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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

final class ParsedParameters implements Parameters {

    private final List<Parameter> parameterList;
    private final Map<String, List<String>> parameterMap;

    ParsedParameters(String parameterString) {
        this.parameterList = new ArrayList<>();
        this.parameterMap = new LinkedHashMap<>();

        parse(parameterString);
    }

    private void parse(String parameterString) {
        if (parameterString == null) {
            return;
        }

        int parameterLength = parameterString.length();

        int offset = 0;
        while (offset < parameterLength) {
            int indexOfSeparator = parameterString.indexOf('&', offset);
            if (indexOfSeparator == -1) {
                parse(parameterString, offset, parameterLength);
                offset = parameterLength;
            } else {
                parse(parameterString, offset, indexOfSeparator);
                offset = indexOfSeparator + 1;
            }
        }
    }

    private void parse(String parameterString, int offset, int end) {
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

    @Override
    public int parameterCount() {
        return parameterList.size();
    }

    @Override
    public Stream<String> names() {
        return parameterMap.keySet().stream();
    }

    @Override
    public boolean contains(String name) {
        return parameterMap.containsKey(name);
    }

    @Override
    public Optional<String> firstValue(String name) {
        List<String> values = parameterMap.getOrDefault(name, List.of());
        for (String value : values) {
            if (value != null) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    @Override
    public Stream<String> values(String name) {
        return parameterMap.getOrDefault(name, List.of())
                .stream();
    }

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

    @Override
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

    @Override
    public Stream<Parameter> stream() {
        return parameterList.stream();
    }

    @Override
    public String toString() {
        return parameterList.toString();
    }
}
