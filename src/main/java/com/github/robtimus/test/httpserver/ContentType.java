/*
 * ContentType.java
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

import java.nio.charset.Charset;
import java.nio.charset.UnsupportedCharsetException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.http.message.BasicNameValuePair;

/**
 * A representation of a content-type header value.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class ContentType {

    private static final String WILDCARD_TYPE = "*";

    private static final Pattern MIME_TYPE_PATTERN = Pattern.compile("([^/]+)/([^/]+)");

    /**
     * A content type constant for {@code application/atom+xml}.
     */
    public static final ContentType APPLICATION_ATOM_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_ATOM_XML);
    /**
     * A content type constant for {@code application/x-www-form-urlencoded}.
     */
    public static final ContentType APPLICATION_FORM_URLENCODED = create(org.apache.hc.core5.http.ContentType.APPLICATION_FORM_URLENCODED);
    /**
     * A content type constant for {@code application/json}.
     */
    public static final ContentType APPLICATION_JSON = create(org.apache.hc.core5.http.ContentType.APPLICATION_JSON);
    /**
     * A content type constant for {@code application/x-ndjson}.
     */
    public static final ContentType APPLICATION_NDJSON = create(org.apache.hc.core5.http.ContentType.APPLICATION_NDJSON);
    /**
     * A content type constant for {@code application/octet-stream}.
     */
    public static final ContentType APPLICATION_OCTET_STREAM = create(org.apache.hc.core5.http.ContentType.APPLICATION_OCTET_STREAM);
    /**
     * A content type constant for {@code application/pdf}.
     */
    public static final ContentType APPLICATION_PDF = create(org.apache.hc.core5.http.ContentType.APPLICATION_PDF);
    /**
     * A content type constant for {@code application/problem+json}.
     *
     * @see <a href="https://tools.ietf.org/html/rfc7807#section-6.1">Problem Details for HTTP APIs, 6.1. application/problem+json</a>
     */
    public static final ContentType APPLICATION_PROBLEM_JSON = create(org.apache.hc.core5.http.ContentType.APPLICATION_PROBLEM_JSON);
    /**
     * A content type constant for {@code application/problem+xml}.
     *
     * @see <a href="https://tools.ietf.org/html/rfc7807#section-6.2">Problem Details for HTTP APIs, 6.2. application/problem+xml</a>
     */
    public static final ContentType APPLICATION_PROBLEM_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_PROBLEM_XML);
    /**
     * A content type constant for {@code application/x-protobuf}.
     */
    public static final ContentType APPLICATION_PROTOBUF = parse("application/x-protobuf");
    /**
     * A content type constant for {@code application/rss+xml}.
     */
    public static final ContentType APPLICATION_RSS_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_RSS_XML);
    /**
     * A content type constant for {@code application/soap+xml}.
     */
    public static final ContentType APPLICATION_SOAP_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_SOAP_XML);
    /**
     * A content type constant for {@code application/svg+xml}.
     */
    public static final ContentType APPLICATION_SVG_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_SVG_XML);
    /**
     * A content type constant for {@code application/xhtml+xml}.
     */
    public static final ContentType APPLICATION_XHTML_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_XHTML_XML);
    /**
     * A content type constant for {@code application/xml}.
     */
    public static final ContentType APPLICATION_XML = create(org.apache.hc.core5.http.ContentType.APPLICATION_XML);

    /**
     * A content type constant for {@code image/bmp}.
     */
    public static final ContentType IMAGE_BMP = create(org.apache.hc.core5.http.ContentType.IMAGE_BMP);
    /**
     * A content type constant for {@code image/gif}.
     */
    public static final ContentType IMAGE_GIF = create(org.apache.hc.core5.http.ContentType.IMAGE_GIF);
    /**
     * A content type constant for {@code image/jpeg}.
     */
    public static final ContentType IMAGE_JPEG = create(org.apache.hc.core5.http.ContentType.IMAGE_JPEG);
    /**
     * A content type constant for {@code image/png}.
     */
    public static final ContentType IMAGE_PNG = create(org.apache.hc.core5.http.ContentType.IMAGE_PNG);
    /**
     * A content type constant for {@code image/svg+xml}.
     */
    public static final ContentType IMAGE_SVG = create(org.apache.hc.core5.http.ContentType.IMAGE_SVG);
    /**
     * A content type constant for {@code image/tiff}.
     */
    public static final ContentType IMAGE_TIFF = create(org.apache.hc.core5.http.ContentType.IMAGE_TIFF);
    /**
     * A content type constant for {@code image/webp}.
     */
    public static final ContentType IMAGE_WEBP = create(org.apache.hc.core5.http.ContentType.IMAGE_WEBP);

    /**
     * A content type constant for {@code multipart/form-data}.
     */
    public static final ContentType MULTIPART_FORM_DATA = create(org.apache.hc.core5.http.ContentType.MULTIPART_FORM_DATA);
    /**
     * A content type constant for {@code multipart/mixed}.
     */
    public static final ContentType MULTIPART_MIXED = create(org.apache.hc.core5.http.ContentType.MULTIPART_MIXED);
    /**
     * A content type constant for {@code multipart/related}.
     */
    public static final ContentType MULTIPART_RELATED = create(org.apache.hc.core5.http.ContentType.MULTIPART_RELATED);

    /**
     * A content type constant for {@code text/html}.
     */
    public static final ContentType TEXT_HTML = create(org.apache.hc.core5.http.ContentType.TEXT_HTML);
    /**
     * A content type constant for {@code text/markdown}.
     */
    public static final ContentType TEXT_MARKDOWN = create(org.apache.hc.core5.http.ContentType.TEXT_MARKDOWN);
    /**
     * A content type constant for {@code text/plain}.
     */
    public static final ContentType TEXT_PLAIN = create(org.apache.hc.core5.http.ContentType.TEXT_PLAIN);
    /**
     * A content type constant for {@code text/xml}.
     */
    public static final ContentType TEXT_XML = create(org.apache.hc.core5.http.ContentType.TEXT_XML);
    /**
     * A content type constant for {@code text/event-stream}.
     *
     * @see <a href="https://www.w3.org/TR/eventsource/">Server-Sent Events W3C recommendation</a>
     */
    public static final ContentType TEXT_EVENT_STREAM = create(org.apache.hc.core5.http.ContentType.TEXT_EVENT_STREAM);

    /**
     * A content type constant for <code>&#42;/&#42;</code>.
     */
    public static final ContentType WILDCARD = create(org.apache.hc.core5.http.ContentType.WILDCARD);

    private final org.apache.hc.core5.http.ContentType delegate;
    private final String type;
    private final String subType;

    private ContentType(org.apache.hc.core5.http.ContentType delegate, String type, String subType) {
        this.delegate = delegate;
        this.type = type;
        this.subType = subType;
    }

    /**
     * Parses a {@link CharSequence} into a content type.
     *
     * @param s The {@link CharSequence} to parse.
     * @return The parsed content type.
     * @throws UnsupportedCharsetException If the given parameters contain a {@code charset} parameter with a value that is not supported.
     */
    public static ContentType parse(CharSequence s) {
        return create(org.apache.hc.core5.http.ContentType.parse(s));
    }

    /**
     * Parses a {@link CharSequence} into a content type. This method is like {@link #parse(CharSequence)} except it does not throw an
     * {@link UnsupportedCharsetException} if a non-supported charset parameter is present.
     *
     * @param s The {@link CharSequence} to parse.
     * @return The parsed content type.
     */
    public static ContentType parseLenient(CharSequence s) {
        return create(org.apache.hc.core5.http.ContentType.parseLenient(s));
    }

    private static ContentType create(org.apache.hc.core5.http.ContentType delegate) {
        String mimeType = delegate.getMimeType();
        Matcher matcher = MIME_TYPE_PATTERN.matcher(mimeType);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("invalid mime type: " + mimeType);
        }
        String type = matcher.group(1);
        String subType = matcher.group(2);

        return new ContentType(delegate, type, subType);
    }

    /**
     * Returns the content type's MIME type. This is the content type without any parameters.
     *
     * @return The content type's MIME type.
     */
    public String mimeType() {
        return delegate.getMimeType();
    }

    /**
     * Returns the content type's primary type. This is the part of the MIME type before the {@code /}.
     *
     * @return The content type's primary type.
     */
    public String type() {
        return type;
    }

    /**
     * Returns the content type's sub type. This is the part of the MIME type after the {@code /}.
     *
     * @return The content type's sub type.
     */
    public String subType() {
        return subType;
    }

    /**
     * Returns the content type's charset, as indicated by the {@code charset} parameter.
     *
     * @return An {@link Optional} describing the content type's charset, or {@link Optional#empty()} if no charset is specified.
     */
    public Optional<Charset> charset() {
        return Optional.ofNullable(delegate.getCharset());
    }

    /**
     * Returns the value of a parameter of the content type.
     *
     * @param name The parameter name.
     * @return An {@link Optional} describing the value of the given parameter, or {@link Optional#empty()} if the parameter is not specified.
     */
    public Optional<String> parameter(String name) {
        return Optional.ofNullable(delegate.getParameter(name));
    }

    /**
     * Creates a new content type with the same MIME type and the given charset.
     *
     * @param charset The charset for the new content type.
     * @return The created content type.
     */
    public ContentType withCharset(Charset charset) {
        return new ContentType(delegate.withCharset(charset), type, subType);
    }

    /**
     * Creates a new content type with the same MIME type and the given charset.
     *
     * @param charset The charset for the new content type.
     * @return The created content type.
     * @throws UnsupportedCharsetException If the given charset is not supported.
     */
    public ContentType withCharset(String charset) {
        return new ContentType(delegate.withCharset(charset), type, subType);
    }

    /**
     * Creates a new content type with the same MIME type and the given parameters.
     *
     * @param parameters The parameters for the new content type.
     * @return The created content type.
     * @throws UnsupportedCharsetException If the given parameters contain a {@code charset} parameter with a value that is not supported.
     */
    public ContentType withParameters(Parameter... parameters) {
        NameValuePair[] nameValuePairs = Arrays.stream(parameters)
                .map(parameter -> new BasicNameValuePair(parameter.name(), parameter.value().orElse(null)))
                .toArray(NameValuePair[]::new);

        return new ContentType(delegate.withParameters(nameValuePairs), type, subType);
    }

    /**
     * Checks whether this content type matches another content type. For example, {@code text/plain}, {@code text/html} and {@code text/xml} all
     * match {@code text/*}, and {@code application/problem+json} matches {@code application/*+json}.
     *
     * @param other The content type to check against.
     * @return {@code true} if this content type matches the given content type, or {@code false} otherwise.
     */
    public boolean matches(ContentType other) {
        if (other == null) {
            return false;
        }
        if (WILDCARD_TYPE.equals(other.type)) {
            // Wildcard matches anything
            return true;
        }
        if (!type.equals(other.type)) {
            return false;
        }
        // Same type, check sub type
        if (subType.equals(other.subType) || WILDCARD_TYPE.equals(other.subType)) {
            // Either an equal match or a wildcard match
            return true;
        }
        // Different sub type, still allow if this sub type is *+xxx and ohter ends with the same +xxx
        // This allows application/*+json to match any application/xxx+json
        if (other.subType.startsWith("*+")) {
            // application/*+json etc.
            int indexOfPlus = subType.lastIndexOf('+');
            if (indexOfPlus != -1) {
                int otherIndexOfPlus = other.subType.lastIndexOf('+');

                String subTypeSuffix = subType.substring(indexOfPlus + 1);
                String otherSubTypeSuffix = other.subType.substring(otherIndexOfPlus + 1);
                // otherIndexOfPlus == 1 means other.subType without suffix is *
                return subTypeSuffix.equals(otherSubTypeSuffix) && otherIndexOfPlus == 1;
            }
        }
        return false;
    }

    /**
     * Checks whether this content type matches any of a collection of content types. This is a bulk version of {@link #matches(ContentType)}.
     *
     * @param contentTypes The content types to check against.
     * @return {@code true} if this content type matches any of the given content types, or {@code false} otherwise.
     */
    public boolean matchesAny(ContentType... contentTypes) {
        return matchesAny(Arrays.asList(contentTypes));
    }

    /**
     * Checks whether this content type matches any of a collection of content types. This is a bulk version of {@link #matches(ContentType)}.
     *
     * @param contentTypes The content types to check against.
     * @return {@code true} if this content type matches any of the given content types, or {@code false} otherwise.
     */
    public boolean matchesAny(Collection<ContentType> contentTypes) {
        for (ContentType other : contentTypes) {
            if (matches(other)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return delegate.toString();
    }
}
