/*
 * Parameter.java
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

import java.util.Objects;
import java.util.Optional;

/**
 * A representation of an HTTP query or form parameter.
 *
 * @author Rob Spoor
 */
public final class Parameter { // NOSONAR, turning this into a record exposes a constructor that takes an Optional

    private final String name;
    private final Optional<String> value;

    /**
     * Creates a new parameter.
     *
     * @param name The parameter name.
     * @param value The parameter value. It may be {@code null}, e.g. when a parameter name is not followed by an {@code =} sign.
     * @throws NullPointerException If the given parameter name is {@code null}.
     */
    public Parameter(String name, String value) {
        this.name = Objects.requireNonNull(name);
        this.value = Optional.ofNullable(value);
    }

    /**
     * Returns the parameter name.
     *
     * @return The parameter name.
     */
    public String name() {
        return name;
    }

    /**
     * Returns the parameter value.
     *
     * @return An {@link Optional} describing the parameter value, or {@link Optional#empty()} if the parameter has no value.
     */
    public Optional<String> value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || o.getClass() != getClass()) {
            return false;
        }
        Parameter other = (Parameter) o;
        return name.equals(other.name)
                && value.equals(other.value);
    }

    @Override
    public int hashCode() {
        int result = 17;
        result = 31 * result + name.hashCode();
        result = 31 * result + value.hashCode();
        return result;
    }

    @Override
    @SuppressWarnings("nls")
    public String toString() {
        return value.map(v -> name + "=" + v)
                .orElse(name);
    }
}
