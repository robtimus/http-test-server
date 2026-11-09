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

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.UnsupportedCharsetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A representation of a Content-Type header value.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class ContentType {

    private static final String APPLICATION_TYPE = "application";
    private static final String IMAGE_TYPE = "image";
    private static final String MULTIPART_TYPE = "multipart";
    private static final String TEXT_TYPE = "text";
    private static final String WILDCARD_TYPE = "*";

    /**
     * A content type constant for {@code application/atom+xml}.
     */
    public static final ContentType APPLICATION_ATOM_XML = create(APPLICATION_TYPE, "atom+xml", UTF_8);
    /**
     * A content type constant for {@code application/x-www-form-urlencoded}.
     */
    public static final ContentType APPLICATION_FORM_URLENCODED = create(APPLICATION_TYPE, "x-www-form-urlencoded", ISO_8859_1);
    /**
     * A content type constant for {@code application/json}.
     */
    public static final ContentType APPLICATION_JSON = create(APPLICATION_TYPE, "json", UTF_8);
    /**
     * A content type constant for {@code application/x-ndjson}.
     */
    public static final ContentType APPLICATION_NDJSON = create(APPLICATION_TYPE, "x-ndjson", UTF_8);
    /**
     * A content type constant for {@code application/octet-stream}.
     */
    public static final ContentType APPLICATION_OCTET_STREAM = create(APPLICATION_TYPE, "octet-stream");
    /**
     * A content type constant for {@code application/pdf}.
     */
    public static final ContentType APPLICATION_PDF = create(APPLICATION_TYPE, "pdf", UTF_8);
    /**
     * A content type constant for {@code application/problem+json}.
     *
     * @see <a href="https://tools.ietf.org/html/rfc7807#section-6.1">Problem Details for HTTP APIs, 6.1. application/problem+json</a>
     */
    public static final ContentType APPLICATION_PROBLEM_JSON = create(APPLICATION_TYPE, "problem+json", UTF_8);
    /**
     * A content type constant for {@code application/problem+xml}.
     *
     * @see <a href="https://tools.ietf.org/html/rfc7807#section-6.2">Problem Details for HTTP APIs, 6.2. application/problem+xml</a>
     */
    public static final ContentType APPLICATION_PROBLEM_XML = create(APPLICATION_TYPE, "problem+xml", UTF_8);
    /**
     * A content type constant for {@code application/x-protobuf}.
     */
    public static final ContentType APPLICATION_PROTOBUF = create(APPLICATION_TYPE, "x-protobuf");
    /**
     * A content type constant for {@code application/rss+xml}.
     */
    public static final ContentType APPLICATION_RSS_XML = create(APPLICATION_TYPE, "rss+xml", UTF_8);
    /**
     * A content type constant for {@code application/soap+xml}.
     */
    public static final ContentType APPLICATION_SOAP_XML = create(APPLICATION_TYPE, "soap+xml", UTF_8);
    /**
     * A content type constant for {@code application/svg+xml}.
     */
    public static final ContentType APPLICATION_SVG_XML = create(APPLICATION_TYPE, "svg+xml", UTF_8);
    /**
     * A content type constant for {@code application/xhtml+xml}.
     */
    public static final ContentType APPLICATION_XHTML_XML = create(APPLICATION_TYPE, "xhtml+xml", UTF_8);
    /**
     * A content type constant for {@code application/xml}.
     */
    public static final ContentType APPLICATION_XML = create(APPLICATION_TYPE, "xml", UTF_8);

    /**
     * A content type constant for {@code image/bmp}.
     */
    public static final ContentType IMAGE_BMP = create(IMAGE_TYPE, "bmp");
    /**
     * A content type constant for {@code image/gif}.
     */
    public static final ContentType IMAGE_GIF = create(IMAGE_TYPE, "gif");
    /**
     * A content type constant for {@code image/jpeg}.
     */
    public static final ContentType IMAGE_JPEG = create(IMAGE_TYPE, "jpeg");
    /**
     * A content type constant for {@code image/png}.
     */
    public static final ContentType IMAGE_PNG = create(IMAGE_TYPE, "png");
    /**
     * A content type constant for {@code image/svg+xml}.
     */
    public static final ContentType IMAGE_SVG = create(IMAGE_TYPE, "svg+xml");
    /**
     * A content type constant for {@code image/tiff}.
     */
    public static final ContentType IMAGE_TIFF = create(IMAGE_TYPE, "tiff");
    /**
     * A content type constant for {@code image/webp}.
     */
    public static final ContentType IMAGE_WEBP = create(IMAGE_TYPE, "webp");

    /**
     * A content type constant for {@code multipart/form-data}.
     */
    public static final ContentType MULTIPART_FORM_DATA = create(MULTIPART_TYPE, "form-data", ISO_8859_1);
    /**
     * A content type constant for {@code multipart/mixed}.
     */
    public static final ContentType MULTIPART_MIXED = create(MULTIPART_TYPE, "mixed", ISO_8859_1);
    /**
     * A content type constant for {@code multipart/related}.
     */
    public static final ContentType MULTIPART_RELATED = create(MULTIPART_TYPE, "related", ISO_8859_1);

    /**
     * A content type constant for {@code text/html}.
     */
    public static final ContentType TEXT_HTML = create(TEXT_TYPE, "html", UTF_8);
    /**
     * A content type constant for {@code text/markdown}.
     */
    public static final ContentType TEXT_MARKDOWN = create(TEXT_TYPE, "markdown", UTF_8);
    /**
     * A content type constant for {@code text/plain}.
     */
    public static final ContentType TEXT_PLAIN = create(TEXT_TYPE, "plain", UTF_8);
    /**
     * A content type constant for {@code text/xml}.
     */
    public static final ContentType TEXT_XML = create(TEXT_TYPE, "xml", UTF_8);
    /**
     * A content type constant for {@code text/event-stream}.
     *
     * @see <a href="https://www.w3.org/TR/eventsource/">Server-Sent Events W3C recommendation</a>
     */
    public static final ContentType TEXT_EVENT_STREAM = create(TEXT_TYPE, "event-stream", UTF_8);

    /**
     * A content type constant for <code>application/&#42;</code>.
     */
    public static final ContentType APPLICATION_WILDCARD = create(APPLICATION_TYPE, WILDCARD_TYPE);

    /**
     * A content type constant for <code>image/&#42;</code>.
     */
    public static final ContentType IMAGE_WILDCARD = create(IMAGE_TYPE, WILDCARD_TYPE);

    /**
     * A content type constant for <code>multipart/&#42;</code>.
     */
    public static final ContentType MULTIPART_WILDCARD = create(MULTIPART_TYPE, WILDCARD_TYPE);

    /**
     * A content type constant for <code>text/&#42;</code>.
     */
    public static final ContentType TEXT_WILDCARD = create(TEXT_TYPE, WILDCARD_TYPE);

    /**
     * A content type constant for <code>&#42;/&#42;</code>.
     */
    public static final ContentType WILDCARD = create(WILDCARD_TYPE, WILDCARD_TYPE);

    private static final Map<String, ContentType> WILDCARDS = Map.of(
            APPLICATION_TYPE, APPLICATION_WILDCARD,
            IMAGE_TYPE, IMAGE_WILDCARD,
            MULTIPART_TYPE, MULTIPART_WILDCARD,
            TEXT_TYPE, TEXT_WILDCARD,
            WILDCARD_TYPE, WILDCARD);

    private static final String TOKEN = "[\u0021-\u007e&&[^()<>@,;:\\\\\"/\\[\\]?=]]";
    private static final Pattern MIME_TYPE_PATTERN = Pattern.compile("(?<type>" + TOKEN + "+)/(?<subType>" + TOKEN + "+)");

    private static final String CHARSET_PARAMETER = "charset";

    private final String mimeType;
    private final String type;
    private final String subType;

    private final Optional<Charset> charset;
    private final List<Parameter> parameters;

    private ContentType(String mimeType, String type, String subType, Charset charset, List<Parameter> parameters) {
        this.type = type;
        this.subType = subType;
        this.mimeType = mimeType;
        this.charset = Optional.ofNullable(charset);
        this.parameters = parameters;
    }

    /**
     * Parses a string into a content type.
     *
     * @param s The string to parse.
     * @return The parsed content type.
     * @throws UnsupportedCharsetException If the given parameters contain a {@code charset} parameter with a value that is not supported.
     * @throws IllegalArgumentException If the given string cannot be parsed into a content type for another reason.
     */
    public static ContentType parse(String s) {
        return parse(s, Charset::forName);
    }

    /**
     * Parses a string into a content type. This method is like {@link #parse(String)} except it does not throw an {@link UnsupportedCharsetException}
     * if a non-supported charset parameter is present.
     *
     * @param s The {@link CharSequence} to parse.
     * @return The parsed content type.
     * @throws IllegalArgumentException If the given string cannot be parsed into a content type.
     */
    public static ContentType parseLenient(String s) {
        return parse(s, charset -> {
            try {
                return Charset.forName(charset);
            } catch (@SuppressWarnings("unused") UnsupportedCharsetException | IllegalCharsetNameException e) {
                return null;
            }
        });
    }

    /**
     * Returns a content type that is a wildcard for a specific type. The result is equivalent to calling {@link #parse(String) parse(type + "/*")}.
     *
     * @param type The primary type for the wildcard content type.
     * @return A content type that is a wildcard for the given primary type.
     * @throws NullPointerException If the given primary type is {@code null}.
     * @throws IllegalArgumentException If the given primary type is not a valid primary type.
     */
    public static ContentType wildcard(String type) { // NOSONAR, this should not lead to with misunderstanding or clash with WILDCARD
        ContentType contentType = WILDCARDS.get(type);
        if (contentType == null) {
            String mimeType = type + "/" + WILDCARD_TYPE;
            Matcher matcher = MIME_TYPE_PATTERN.matcher(mimeType);
            if (!matcher.matches()) {
                throw new IllegalArgumentException("invalid type: " + type);
            }
            contentType = create(mimeType, type, WILDCARD_TYPE);
        }
        return contentType;
    }

    private static ContentType create(String type, String subType) {
        return create(type + "/" + subType, type, subType);
    }

    private static ContentType create(String mimeType, String type, String subType) {
        return new ContentType(mimeType, type, subType, null, List.of());
    }

    private static ContentType create(String type, String subType, Charset charset) {
        return create(type + "/" + subType, type, subType, charset);
    }

    private static ContentType create(String mimeType, String type, String subType, Charset charset) {
        return new ContentType(mimeType, type, subType, charset, List.of(
                new Parameter(CHARSET_PARAMETER, charset.name())));
    }

    /**
     * Returns the content type's MIME type. This is the content type without any parameters.
     *
     * @return The content type's MIME type.
     */
    public String mimeType() {
        return mimeType;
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
        return charset;
    }

    /**
     * Returns the value of a parameter of the content type.
     *
     * @param name The parameter name.
     * @return An {@link Optional} describing the value of the given parameter, or {@link Optional#empty()} if the parameter is not specified.
     */
    public Optional<String> parameter(String name) {
        for (Parameter parameter : parameters) {
            if (parameter.name().equalsIgnoreCase(name)) {
                return parameter.value()
                        .or(() -> Optional.of(""));
            }
        }
        return Optional.empty();
    }

    /**
     * Creates a new content type with the same MIME type and the given charset.
     *
     * @param charset The charset for the new content type.
     * @return The created content type.
     */
    public ContentType withCharset(Charset charset) {
        return charset == null
                ? create(mimeType, type, subType)
                : create(mimeType, type, subType, charset);
    }

    /**
     * Creates a new content type with the same MIME type and the given charset.
     *
     * @param charset The charset for the new content type.
     * @return The created content type.
     * @throws UnsupportedCharsetException If the given charset is not supported.
     */
    public ContentType withCharset(String charset) {
        return charset == null
                ? create(mimeType, type, subType)
                : create(mimeType, type, subType, Charset.forName(charset));
    }

    /**
     * Creates a new content type with the same MIME type and the given parameters.
     *
     * @param parameters The parameters for the new content type.
     * @return The created content type.
     * @throws UnsupportedCharsetException If the given parameters contain a {@code charset} parameter with a value that is not supported.
     */
    public ContentType withParameters(Parameter... parameters) {
        if (parameters.length == 0) {
            return this;
        }

        Map<String, Parameter> parameterMap = new LinkedHashMap<>();
        for (Parameter parameter : this.parameters) {
            parameterMap.put(parameter.name(), parameter);
        }
        for (Parameter parameter : parameters) {
            parameterMap.put(parameter.name(), parameter);
        }
        Charset newCharset = Optional.ofNullable(parameterMap.get(CHARSET_PARAMETER))
                .flatMap(Parameter::value)
                .map(Charset::forName)
                .orElse(null);
        List<Parameter> newParameters = new ArrayList<>(parameterMap.values());
        return new ContentType(mimeType, type, subType, newCharset, newParameters);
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
        // Different sub type, still allow if this sub type is *+xxx and other ends with the same +xxx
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
        StringBuilder sb = new StringBuilder();
        sb.append(mimeType);
        for (Parameter parameter : parameters) {
            sb.append("; ").append(parameter.name()).append('=');
            parameter.value().ifPresent(value -> appendParameterValue(value, sb));
        }
        return sb.toString();
    }

    private void appendParameterValue(String value, StringBuilder sb) {
        if (value.indexOf(';') == -1 && value.indexOf('"') == -1 && value.indexOf('\\') == -1) {
            sb.append(value);
            return;
        }
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') {
                sb.append('\\');
            }
            sb.append(c);
        }
        sb.append('"');
    }

    private static ContentType parse(String s, Function<String, Charset> charsetMapper) {
        int endOfMimeType = s.indexOf(';');
        if (endOfMimeType == -1) {
            return fromMimeType(s);
        }

        String mimeType = s.substring(0, endOfMimeType);
        Matcher matcher = MIME_TYPE_PATTERN.matcher(mimeType);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("invalid mime type: " + mimeType);
        }
        String type = matcher.group("type");
        String subType = matcher.group("subType");

        int paramEnd = s.length();
        int paramStart = skipStartingWhitespace(s, endOfMimeType + 1, paramEnd);

        List<Parameter> parameters = parseParameters(s, paramStart, paramEnd);
        Charset charset = parameters.stream()
                .filter(parameter -> CHARSET_PARAMETER.equalsIgnoreCase(parameter.name()))
                .flatMap(parameter -> parameter.value().stream())
                .findFirst()
                .map(charsetMapper)
                .orElse(null);

        return new ContentType(mimeType, type, subType, charset, parameters);
    }

    private static ContentType fromMimeType(String mimeTypeCandidate) {
        Matcher matcher = MIME_TYPE_PATTERN.matcher(mimeTypeCandidate);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("invalid mime type: " + mimeTypeCandidate);
        }
        String type = matcher.group("type");
        String subType = matcher.group("subType");
        return create(mimeTypeCandidate, type, subType);
    }

    private static int skipStartingWhitespace(String s, int index, int end) {
        int i = index;
        while (i < end && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static List<Parameter> parseParameters(String paramString, int start, int end) {
        if (start == end) {
            return List.of();
        }

        List<Parameter> parameters = new ArrayList<>();

        int index = start;
        while (index < end) {
            index = parseNextParameter(paramString, index, end, parameters);
            index = skipStartingWhitespace(paramString, index, end);
        }

        return parameters;
    }

    private static int parseNextParameter(String paramString, int start, int end, List<Parameter> parameters) {
        boolean quote = false;
        boolean backslash = false;

        int nameEnd = getNameEnd(paramString, start, end);
        String name = paramString.substring(start, nameEnd);
        int valueStart = getValueStart(paramString, nameEnd, end);

        StringBuilder value = new StringBuilder(end - valueStart);
        for (int i = valueStart; i < end; i++) {
            char c = paramString.charAt(i);

            switch (c) {
                case '"':
                    if (backslash) {
                        backslash = false;
                        value.append(c);
                    } else {
                        quote = !quote;
                    }
                    break;
                case '\\':
                    if (backslash) {
                        backslash = false;
                        value.append(c);
                    } else {
                        backslash = true;
                    }
                    break;
                case ';':
                    if (!quote) {
                        parameters.add(new Parameter(name, value.toString()));
                        return i + 1;
                    }
                    value.append(c);
                    break;
                default:
                    value.append(c);
                    break;
            }
        }
        parameters.add(new Parameter(name, value.toString()));
        return end;
    }

    private static int getNameEnd(String params, int start, int end) {
        int indexOfEquals = params.indexOf('=', start);
        int indexOfSemicolon = params.indexOf(';', start);
        if (indexOfEquals == -1 && indexOfSemicolon == -1) {
            return end;
        }
        if (indexOfEquals == -1) {
            return indexOfSemicolon;
        }
        if (indexOfSemicolon == -1) {
            return indexOfEquals;
        }
        return Math.min(indexOfEquals, indexOfSemicolon);
    }

    private static int getValueStart(String params, int start, int end) {
        int valueStart = start;
        if (valueStart < end && params.charAt(valueStart) == '=') {
            valueStart++;
        }
        return valueStart;
    }
}
