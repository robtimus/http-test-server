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

import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jetty.http.HttpField;
import org.eclipse.jetty.http.HttpFields;

/**
 * A representation of zero or more HTTP headers.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Headers implements Iterable<Header> {

    private final HttpFields fields;

    Headers(HttpFields fields) {
        this.fields = fields;
    }

    /**
     * Returns the number of headers.
     *
     * @return The number of headers.
     */
    public int headerCount() {
        return fields.size();
    }

    /**
     * Returns all header names.
     *
     * @return A possibly empty stream with all header names.
     */
    public Stream<String> names() {
        final Set<String> seenHeaders = Collections.synchronizedSet(new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
        return fields.stream()
                .map(HttpField::getName)
                .filter(seenHeaders::add);
    }

    /**
     * Returns the first value for a specific header.
     *
     * @param name The name of the header to return the first value for.
     * @return An {@link Optional} describing the first value for the given header, or {@link Optional#empty()} if the given header is not present.
     */
    public Optional<String> firstValue(String name) {
        for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
            HttpField field = iterator.next();
            if (field.getName().equalsIgnoreCase(name)) {
                return Optional.of(field.getValue());
            }
        }
        return Optional.empty();
    }

    /**
     * Returns the last value for a specific header.
     *
     * @param name The name of the header to return the last value for.
     * @return An {@link Optional} describing the last value for the given header, or {@link Optional#empty()} if the given header is not present.
     */
    public Optional<String> lastValue(String name) {
        for (ListIterator<HttpField> iterator = fields.listIterator(fields.size()); iterator.hasPrevious(); ) {
            HttpField field = iterator.previous();
            if (field.getName().equalsIgnoreCase(name)) {
                return Optional.of(field.getValue());
            }
        }
        return Optional.empty();
    }

    /**
     * Returns all values for a specific header.
     *
     * @param name The name of the header to return all values for.
     * @return A possibly empty stream with all values for the given header.
     */
    public Stream<String> values(String name) {
        return fields.stream()
                .filter(field -> field.getName().equalsIgnoreCase(name))
                .map(HttpField::getValue);
    }

    /**
     * Returns an iterator over all headers. This iterator does not support {@link Iterator#remove()}.
     *
     * @return An iterator over all headers.
     */
    @Override
    public Iterator<Header> iterator() {
        return new Iterator<>() {
            private final Iterator<HttpField> iterator = fields.iterator();

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public Header next() {
                return toHeader(iterator.next());
            }
        };
    }

    /**
     * Returns all headers.
     *
     * @return A possibly empty stream with all headers.
     */
    public Stream<Header> stream() {
        return fields.stream()
                .map(this::toHeader);
    }

    /**
     * Performs the given action for each header.
     *
     * @param action The action to be performed for each header.
     * @throws NullPointerException If the given action is {@code null}.
     */
    public void forEach(BiConsumer<? super String, ? super String> action) {
        Objects.requireNonNull(action);
        for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
            HttpField field = iterator.next();
            action.accept(field.getName(), field.getValue());
        }
    }

    @Override
    public void forEach(Consumer<? super Header> action) {
        Objects.requireNonNull(action);
        for (Iterator<HttpField> iterator = fields.iterator(); iterator.hasNext(); ) {
            action.accept(toHeader(iterator.next()));
        }
    }

    /**
     * Returns all headers as a map. In this map, the keys are the header names and the values are the non-{@code null} values per header name.
     * <p>
     * The returned map and its values are all unmodifiable.
     *
     * @param mapType The type of map to return.
     * @return All headers as a map.
     */
    public Map<String, List<String>> toMap(MapType mapType) {
        return fields.stream()
                .collect(Collectors.collectingAndThen(toMapCollector(mapType), Collections::unmodifiableMap));
    }

    private static Collector<HttpField, ?, Map<String, List<String>>> toMapCollector(MapType mapType) {
        Collector<HttpField, ?, List<String>> valueCollector = Collectors.mapping(HttpField::getValue, Collectors.toUnmodifiableList());
        return switch (mapType) {
            case CASE_SENSITIVE_NAMES -> Collectors.groupingBy(HttpField::getName, valueCollector);
            case CASE_INSENSITIVE_NAMES -> Collectors.groupingBy(
                    HttpField::getName,
                    () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                    valueCollector);
            case LOWER_CASE_NAMES -> Collectors.groupingBy(HttpField::getLowerCaseName, valueCollector);
        };
    }

    /**
     * The available map types for {@link Headers#toMap(MapType)}.
     *
     * @author Rob Spoor
     */
    public enum MapType {
        /**
         * Maps returned from {@link Headers#toMap(MapType)} will group headers case sensitively by name.
         * As a result, two headers for which the names  differ only in case and for which {@link Headers#values(String)} would return the same
         * elements, would be split into two separate map entries.
         */
        CASE_SENSITIVE_NAMES,
        /**
         * Maps returned from {@link Headers#toMap(MapType)} will group headers case insensitively by name.
         * As a result, two headers for which the names  differ only in case and for which {@link Headers#values(String)} would return the same
         * elements, would be combined into a single map entry; the case of the entry's key is unspecified.
         * <p>
         * Maps returned for this map type do not necessarily adhere to the general contract of {@link Map#equals(Object)}, similarly to a
         * {@link TreeMap} that is constructed with a {@link Comparator} that is not consistent with object equality.
         */
        CASE_INSENSITIVE_NAMES,
        /**
         * Maps returned from {@link Headers#toMap(MapType)} will group headers by their lower case names.
         * As a result, two headers for which the names  differ only in case and for which {@link Headers#values(String)} would return the same
         * elements, would be combined into a single map entry with the common lower case name.
         */
        LOWER_CASE_NAMES,
    }

    @Override
    public String toString() {
        return stream()
                .map(Header::toString)
                .collect(Collectors.joining(", ", "[", "]"));
    }

    private Header toHeader(HttpField field) {
        return new Header(field.getName(), field.getValue());
    }
}
