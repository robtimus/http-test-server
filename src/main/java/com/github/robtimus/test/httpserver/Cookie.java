/*
 * Cookie.java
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

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import org.eclipse.jetty.http.HttpCookie;
import org.eclipse.jetty.http.Syntax;

/**
 * A representation of an <a href="https://datatracker.ietf.org/doc/html/rfc6265">RFC-6265</a> HTTP cookie.
 * It also supports the {@code SameSite} attribute.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class Cookie {

    private final HttpCookie httpCookie;

    Cookie(HttpCookie httpCookie) {
        this.httpCookie = httpCookie;
    }

    /**
     * Returns the cookie name.
     *
     * @return The cookie name.
     */
    public String name() {
        return httpCookie.getName();
    }

    /**
     * Returns the cookie value.
     *
     * @return The cookie value.
     */
    public String value() {
        return httpCookie.getValue();
    }

    /**
     * Returns the value of the cookie's {@code Expires} attribute.
     *
     * @return An {@link Optional} describing the value of the cookie's {@code Expires} attribute,
     *         or {@link Optional#empty()} if the attribute is not set.
     */
    public Optional<Instant> expires() {
        return Optional.ofNullable(httpCookie.getExpires());
    }

    /**
     * Returns the value of the cookie's {@code Max-Age} attribute.
     *
     * @return An {@link OptionalLong} describing the value of the cookie's {@code Max-Age} attribute,
     *         or {@link OptionalLong#empty()} if the attribute is not set.
     */
    public OptionalLong maxAge() {
        long maxAge = httpCookie.getMaxAge();
        return maxAge != -1 ? OptionalLong.of(maxAge) : OptionalLong.empty();
    }

    /**
     * Returns whether the cookie has expired.
     *
     * @return {@code true} if the cookie has expired, or {@code false} otherwise.
     */
    public boolean expired() {
        return httpCookie.isExpired();
    }

    /**
     * Returns the value of the cookie's {@code Domain} attribute.
     *
     * @return An {@link Optional} describing the value of the cookie's {@code Domain} attribute,
     *         or {@link Optional#empty()} if the attribute is not set.
     */
    public Optional<String> domain() {
        return Optional.ofNullable(httpCookie.getDomain());
    }

    /**
     * Returns the value of the cookie's {@code Path} attribute.
     *
     * @return An {@link Optional} describing the value of the cookie's {@code Path} attribute,
     *         or {@link Optional#empty()} if the attribute is not set.
     */
    public Optional<String> path() {
        return Optional.ofNullable(httpCookie.getPath());
    }

    /**
     * Returns whether the cookie has a {@code Secure} attribute.
     *
     * @return {@code true} if the cookie has a {@code Secure} attribute, or {@code false} otherwise.
     */
    public boolean secure() {
        return httpCookie.isSecure();
    }

    /**
     * Returns the value of the cookie's {@code SameSite} attribute.
     *
     * @return An {@link Optional} describing the value of the cookie's {@code SameSite} attribute,
     *         or {@link Optional#empty()} if the attribute is not set.
     */
    public Optional<SameSite> sameSite() {
        return SameSite.optionalOf(httpCookie.getSameSite());
    }

    /**
     * Returns whether the cookie has an {@code HttpOnly} attribute.
     *
     * @return {@code true} if the cookie has a {@code HttpOnly} attribute, or {@code false} otherwise.
     */
    public boolean httpOnly() {
        return httpCookie.isHttpOnly();
    }

    @Override
    public boolean equals(Object o) {
        return this == o
                || o instanceof Cookie cookie && httpCookie.equals(cookie.httpCookie);
    }

    @Override
    public int hashCode() {
        return httpCookie.hashCode();
    }

    @Override
    public String toString() {
        // Don't use HttpCookieUtils.getSetCookie, because that ignores any custom Expires value
        StringBuilder sb = new StringBuilder();
        sb.append(name()).append('=').append(value());

        String path = httpCookie.getPath();
        if (path != null && !path.isEmpty()) {
            sb.append("; Path=").append(path);
        }

        String domain = httpCookie.getDomain();
        if (domain != null && !domain.isEmpty()) {
            sb.append("; Domain=").append(domain);
        }

        Instant expires = httpCookie.getExpires();
        if (expires != null) {
            sb.append("; Expires=").append(HttpCookie.formatExpires(expires));
        }

        long maxAge = httpCookie.getMaxAge();
        if (maxAge >= 0) {
            sb.append("; Max-Age=").append(maxAge);
        }

        if (httpCookie.isSecure()) {
            sb.append("; Secure");
        }

        if (httpCookie.isHttpOnly()) {
            sb.append("; HttpOnly");
        }

        HttpCookie.SameSite sameSite = httpCookie.getSameSite();
        if (sameSite != null) {
            sb.append("; SameSite=").append(sameSite.getAttributeValue());
        }

        return sb.toString();
    }

    /**
     * An enumeration over the possible {@code SameSite} cookie attribute values.
     *
     * @author Rob Spoor
     */
    public enum SameSite {
        /** The {@code Strict} value for the {@code SameSite} attribute. */
        STRICT(HttpCookie.SameSite.STRICT),

        /** The {@code Lax} value for the {@code SameSite} attribute. */
        LAX(HttpCookie.SameSite.LAX),

        /** The {@code None} value for the {@code SameSite} attribute. */
        NONE(HttpCookie.SameSite.NONE),
        ;

        private static final Map<HttpCookie.SameSite, Optional<SameSite>> OPTIONALS = Arrays.stream(values())
                .collect(Collectors.toMap(sameSite -> sameSite.value, Optional::of));

        private final HttpCookie.SameSite value;

        SameSite(HttpCookie.SameSite value) {
            this.value = value;
        }

        HttpCookie.SameSite value() {
            return value;
        }

        private static Optional<SameSite> optionalOf(HttpCookie.SameSite value) {
            return OPTIONALS.getOrDefault(value, Optional.empty());
        }
    }

    /**
     * Creates a new builder for cookies. By default it will create cookies with the {@link Builder#withSecure(boolean) Secure} and
     * {@link Builder#withHttpOnly(boolean) HttpOnly} attributes set.
     *
     * @param name The name for the cookies to create.
     * @param value The value for the cookies to create.
     * @return The created builder.
     * @throws NullPointerException If the given name or value is {@code null}.
     * @throws IllegalArgumentException If the given name is empty, or if the given name or value is not valid according to
     *                                  <a href="https://datatracker.ietf.org/doc/html/rfc6265">RFC-6265</a>.
     */
    public static Builder builder(String name, String value) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(value);

        if (name.isEmpty()) {
            throw new IllegalArgumentException("Cookie name is empty");
        }
        Syntax.requireValidRFC2616Token(name, "RFC6265 Cookie name");
        Syntax.requireValidRFC6265CookieValue(value);

        return new Builder(name, value);
    }

    /**
     * A builder for cookies.
     *
     * @author Rob Spoor
     */
    public static final class Builder {

        // HttpCookie.Builder does not allow SameSite to be cleared, see https://github.com/jetty/jetty.project/issues/13539
        // Therefore, don't delegate to an instance until build() is called

        private final String name;
        private final String value;

        private Instant expires;
        private long maxAge;
        private String domain;
        private String path;
        private boolean secure;
        private SameSite sameSite;
        private boolean httpOnly;
        // Don't set SameSite on httpCookieBuilder

        private Builder(String name, String value) {
            this.name = name;
            this.value = value;

            this.maxAge = -1;
            this.secure = true;
            this.httpOnly = true;
        }

        /**
         * Sets or removes the value of the {@code Expires} attribute.
         *
         * @param expires The value of the {@code Expires} attribute; {@code null} to remove it.
         * @return This object.
         */
        public Builder withExpires(Instant expires) {
            this.expires = expires;
            return this;
        }

        /**
         * Sets or removes the value of the {@code Max-Age} attribute.
         *
         * @param maxAge The value of the {@code Max-Age} attribute; a negative value to remove it.
         * @return This object.
         */
        public Builder withMaxAge(long maxAge) {
            this.maxAge = maxAge;
            return this;
        }

        /**
         * Sets or removes the value of the {@code Domain} attribute.
         *
         * @param domain The value of the {@code Domain} attribute; {@code null} to remove it.
         * @return This object.
         */
        public Builder withDomain(String domain) {
            this.domain = domain;
            return this;
        }

        /**
         * Sets or removes the value of the {@code Path} attribute.
         *
         * @param path The value of the {@code Path} attribute; {@code null} to remove it.
         * @return This object.
         */
        public Builder withPath(String path) {
            this.path = path;
            return this;
        }

        /**
         * Sets or removes the {@code Secure} attribute.
         *
         * @param secure {@code true} to set the {@code Secure} attribute, or {@code false} to remove it.
         * @return This object.
         */
        public Builder withSecure(boolean secure) {
            this.secure = secure;
            return this;
        }

        /**
         * Sets or removes the value of the {@code SameSite} attribute.
         *
         * @param sameSite The value of the {@code SameSite} attribute; {@code null} to remove it.
         * @return This object.
         */
        public Builder withSameSite(SameSite sameSite) {
            this.sameSite = sameSite;
            return this;
        }

        /**
         * Sets or removes the {@code HttpOnly} attribute.
         *
         * @param httpOnly {@code true} to set the {@code HttpOnly} attribute, or {@code false} to remove it.
         * @return This object.
         */
        public Builder withHttpOnly(boolean httpOnly) {
            this.httpOnly = httpOnly;
            return this;
        }

        /**
         * Creates a new cookie with the settings from this builder.
         *
         * @return The created cookie.
         */
        public Cookie build() {
            HttpCookie.Builder httpCookieBuilder = HttpCookie.build(name, value)
                    .expires(expires)
                    .maxAge(maxAge)
                    .domain(domain)
                    .path(path)
                    .secure(secure)
                    .httpOnly(httpOnly);
            if (sameSite != null) {
                httpCookieBuilder.sameSite(sameSite.value);
            }
            return new Cookie(httpCookieBuilder.build());
        }
    }
}
