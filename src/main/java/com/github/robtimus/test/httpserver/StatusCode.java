/*
 * StatusCode.java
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

import java.util.Optional;

/**
 * A collection of known HTTP status codes.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public enum StatusCode {

    // 1xx

    /**
     * {@code 100 Continue}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.2.1">HTTP Semantics, section 15.2.1</a>
     */
    CONTINUE(100, "Continue"),

    /**
     * {@code 101 Switching Protocols}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.2.2">HTTP Semantics, section 15.2.2</a>
     */
    SWITCHING_PROTOCOLS(101, "Switching Protocols"),

    /**
     * {@code 102 Processing}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2518#section-10.1">WebDAV, section 10.1</a>
     */
    PROCESSING(102, "Processing"),

    /**
     * {@code 103 Early Hints}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc8297#section-2">An HTTP Status Code for Indicating Hints, section 2</a>
     */
    EARLY_HINTS(103, "Early Hints"),

    // 2xx

    /**
     * {@code 200 OK}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.1">HTTP Semantics, section 15.3.1</a>
     */
    OK(200, "OK"),

    /**
     * {@code 201 Created}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.2">HTTP Semantics, section 15.3.2</a>
     */
    CREATED(201, "Created"),

    /**
     * {@code 202 Accepted}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.3">HTTP Semantics, section 15.3.3</a>
     */
    ACCEPTED(202, "Accepted"),

    /**
     * {@code 203 Non-Authoritative Information}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.4">HTTP Semantics, section 15.3.4</a>
     */
    NON_AUTHORITATIVE_INFORMATION(203, "Non-Authoritative Information"),

    /**
     * {@code 204 No Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.5">HTTP Semantics, section 15.3.5</a>
     */
    NO_CONTENT(204, "No Content"),

    /**
     * {@code 205 Reset Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.6">HTTP Semantics, section 15.3.6</a>
     */
    RESET_CONTENT(205, "Reset Content"),

    /**
     * {@code 206 Partial Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.7">HTTP Semantics, section 15.3.7</a>
     */
    PARTIAL_CONTENT(206, "Partial Content"),

    /**
     * {@code 207 Multi-Status}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-13">WebDAV, section 13</a>
     */
    MULTI_STATUS(207, "Multi-Status"),

    /**
     * {@code 208 Already Reported}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc5842#section-7.1">WebDAV Binding Extensions, section 7.1</a>
     */
    ALREADY_REPORTED(208, "Already Reported"),

    /**
     * {@code 226 IM Used}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc3229#section-10.4.1">Delta encoding in HTTP, section 10.4.1</a>
     */
    IM_USED(226, "IM Used"),

    // 3xx

    /**
     * {@code 300 Multiple Choices}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.1">HTTP Semantics, section 15.4.1</a>
     */
    MULTIPLE_CHOICES(300, "Multiple Choices"),

    /**
     * {@code 301 Moved Permanently}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.2">HTTP Semantics, section 15.4.2</a>
     */
    MOVED_PERMANENTLY(301, "Moved Permanently"),

    /**
     * {@code 302 Found}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.3">HTTP Semantics, section 15.4.3</a>
     */
    FOUND(302, "Found"),

    /**
     * {@code 303 See Other}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.4">HTTP Semantics, section 15.4.4</a>
     */
    SEE_OTHER(303, "See Other"),

    /**
     * {@code 304 Not Modified}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.5">HTTP Semantics, section 15.4.5</a>
     */
    NOT_MODIFIED(304, "Not Modified"),

    /**
     * {@code 307 Temporary Redirect}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.8">HTTP Semantics, section 15.4.8</a>
     */
    TEMPORARY_REDIRECT(307, "Temporary Redirect"),

    /**
     * {@code 308 Permanent Redirect}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.9">HTTP Semantics, section 15.4.9</a>
     */
    PERMANENT_REDIRECT(308, "Permanent Redirect"),

    // 4xx

    /**
     * {@code 400 Bad Request}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.1">HTTP Semantics, section 15.5.1</a>
     */
    BAD_REQUEST(400, "Bad Request"),

    /**
     * {@code 401 Unauthorized}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.2">HTTP Semantics, section 15.5.2</a>
     */
    UNAUTHORIZED(401, "Unauthorized"),

    /**
     * {@code 402 Payment Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.3">HTTP Semantics, section 15.5.3</a>
     */
    PAYMENT_REQUIRED(402, "Payment Required"),

    /**
     * {@code 403 Forbidden}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.4">HTTP Semantics, section 15.5.4</a>
     */
    FORBIDDEN(403, "Forbidden"),

    /**
     * {@code 404 Not Found}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.5">HTTP Semantics, section 15.5.5</a>
     */
    NOT_FOUND(404, "Not Found"),

    /**
     * {@code 405 Method Not Allowed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.6">HTTP Semantics, section 15.5.6</a>
     */
    METHOD_NOT_ALLOWED(405, "Method Not Allowed"),

    /**
     * {@code 406 Not Acceptable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.7">HTTP Semantics, section 15.5.7</a>
     */
    NOT_ACCEPTABLE(406, "Not Acceptable"),

    /**
     * {@code 407 Proxy Authentication Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.8">HTTP Semantics, section 15.5.8</a>
     */
    PROXY_AUTHENTICATION_REQUIRED(407, "Proxy Authentication Required"),

    /**
     * {@code 408 Request Timeout}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.9">HTTP Semantics, section 15.5.9</a>
     */
    REQUEST_TIMEOUT(408, "Request Timeout"),

    /**
     * {@code 409 Conflict}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.10">HTTP Semantics, section 15.5.10</a>
     */
    CONFLICT(409, "Conflict"),

    /**
     * {@code 410 Gone}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.11">HTTP Semantics, section 15.5.11</a>
     */
    GONE(410, "Gone"),

    /**
     * {@code 411 Length Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.12">HTTP Semantics, section 15.5.12</a>
     */
    LENGTH_REQUIRED(411, "Length Required"),

    /**
     * {@code 412 Precondition Failed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.13">HTTP Semantics, section 15.5.13</a>
     */
    PRECONDITION_FAILED(412, "Precondition Failed"),

    /**
     * {@code 413 Content Too Large}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.14">HTTP Semantics, section 15.5.14</a>
     */
    CONTENT_TOO_LARGE(413, "Content Too Large"),

    /**
     * {@code 414 URI Too Long}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.15">HTTP Semantics, section 15.5.15</a>
     */
    URI_TOO_LONG(414, "URI Too Long"),

    /**
     * {@code 415 Unsupported Media Type}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.16">HTTP Semantics, section 15.5.16</a>
     */
    UNSUPPORTED_MEDIA_TYPE(415, "Unsupported Media Type"),

    /**
     * {@code 416 Range Not Satisfiable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.17">HTTP Semantics, section 15.5.17</a>
     */
    RANGE_NOT_SATISFIABLE(416, "Range Not Satisfiable"),

    /**
     * {@code 417 Expectation Failed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.18">HTTP Semantics, section 15.5.18</a>
     */
    EXPECTATION_FAILED(417, "Expectation Failed"),

    /**
     * {@code 421 Misdirected Request}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.20">HTTP Semantics, section 15.5.20</a>
     */
    MISDIRECTED_REQUEST(421, "Misdirected Request"),

    /**
     * {@code 422 Unprocessable Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.21">HTTP Semantics, section 15.5.21</a>
     */
    UNPROCESSABLE_CONTENT(422, "Unprocessable Content"),

    /**
     * {@code 423 Locked}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.3">WebDAV, section 11.3</a>
     */
    LOCKED(423, "Locked"),

    /**
     * {@code 424 Failed Dependency}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.4">WebDAV, section 11.4</a>
     */
    FAILED_DEPENDENCY(424, "Failed Dependency"),

    /**
     * {@code 425 Too Early}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc8470#section-5.2">Using Early Data in HTTP, section 5.2</a>
     */
    TOO_EARLY(425, "Too Early"),

    /**
     * {@code 426 Upgrade Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.22">HTTP Semantics, section 15.5.22</a>
     */
    UPGRADE_REQUIRED(426, "Upgrade Required"),

    /**
     * {@code 428 Precondition Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-3">Additional HTTP Status Codes, section 3</a>
     */
    PRECONDITION_REQUIRED(428, "Precondition Required"),

    /**
     * {@code 429 Too Many Requests}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-4">Additional HTTP Status Codes, section 4</a>
     */
    TOO_MANY_REQUESTS(429, "Too Many Requests"),

    /**
     * {@code 431 Request Header Fields Too Large}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-5">Additional HTTP Status Codes, section 5</a>
     */
    REQUEST_HEADER_FIELDS_TOO_LARGE(431, "Request Header Fields Too Large"),

    /**
     * {@code 451 Unavailable For Legal Reasons}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc7725#section-3">An HTTP Status Code to Report Legal Obstacles, section 3</a>
     */
    UNAVAILABLE_FOR_LEGAL_REASONS(451, "Unavailable For Legal Reasons"),

    // 5xx

    /**
     * {@code 500 Internal Server Error}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.1">HTTP Semantics, section 15.6.1</a>
     */
    INTERNAL_SERVER_ERROR(500, "Internal Server Error"),

    /**
     * {@code 501 Not Implemented}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.2">HTTP Semantics, section 15.6.2</a>
     */
    NOT_IMPLEMENTED(501, "Not Implemented"),

    /**
     * {@code 502 Bad Gateway}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.3">HTTP Semantics, section 15.6.3</a>
     */
    BAD_GATEWAY(502, "Bad Gateway"),

    /**
     * {@code 503 Service Unavailable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.4">HTTP Semantics, section 15.6.4</a>
     */
    SERVICE_UNAVAILABLE(503, "Service Unavailable"),

    /**
     * {@code 504 Gateway Timeout}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.5">HTTP Semantics, section 15.6.5</a>
     */
    GATEWAY_TIMEOUT(504, "Gateway Timeout"),

    /**
     * {@code 505 HTTP Version Not Supported}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.6">HTTP Semantics, section 15.6.6</a>
     */
    HTTP_VERSION_NOT_SUPPORTED(505, "HTTP Version Not Supported"),

    /**
     * {@code 506 Variant Also Negotiates}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2295#section-8.1">Transparent Content Negotiation, section 8.1</a>
     */
    VARIANT_ALSO_NEGOTIATES(506, "Variant Also Negotiates"),

    /**
     * {@code 507 Insufficient Storage}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.5">WebDAV, section 11.5</a>
     */
    INSUFFICIENT_STORAGE(507, "Insufficient Storage"),

    /**
     * {@code 508 Loop Detected}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc5842#section-7.2">WebDAV Binding Extensions, section 7.2</a>
     */
    LOOP_DETECTED(508, "Loop Detected"),

    /**
     * {@code 510 Not Extended}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2774#section-7">HTTP Extension Framework, section 7</a>
     */
    NOT_EXTENDED(510, "Not Extended"),

    /**
     * {@code 511 Network Authentication Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-6">Additional HTTP Status Codes, section 6</a>
     */
    NETWORK_AUTHENTICATION_REQUIRED(511, "Network Authentication Required"),
    ;

    private static final StatusCode[][] STATUS_CODES = {
            // 0xx
            {},
            {
                /* 100 */ CONTINUE,
                /* 101 */ SWITCHING_PROTOCOLS,
                /* 102 */ PROCESSING,
                /* 103 */ EARLY_HINTS,
            },
            {
                /* 200 */ OK,
                /* 201 */ CREATED,
                /* 202 */ ACCEPTED,
                /* 203 */ NON_AUTHORITATIVE_INFORMATION,
                /* 204 */ NO_CONTENT,
                /* 205 */ RESET_CONTENT,
                /* 206 */ PARTIAL_CONTENT,
                /* 207 */ MULTI_STATUS,
                /* 208 */ ALREADY_REPORTED,
                /* 209 */ null,
                /* 210 */ null,
                /* 211 */ null,
                /* 212 */ null,
                /* 213 */ null,
                /* 214 */ null,
                /* 215 */ null,
                /* 216 */ null,
                /* 217 */ null,
                /* 218 */ null,
                /* 219 */ null,
                /* 220 */ null,
                /* 221 */ null,
                /* 222 */ null,
                /* 223 */ null,
                /* 224 */ null,
                /* 225 */ null,
                /* 226 */ IM_USED,
            },
            {
                /* 300 */ MULTIPLE_CHOICES,
                /* 301 */ MOVED_PERMANENTLY,
                /* 302 */ FOUND,
                /* 303 */ SEE_OTHER,
                /* 304 */ NOT_MODIFIED,
                /* 305 */ null,
                /* 306 */ null,
                /* 307 */ TEMPORARY_REDIRECT,
                /* 308 */ PERMANENT_REDIRECT,
            },
            {
                /* 400 */ BAD_REQUEST,
                /* 401 */ UNAUTHORIZED,
                /* 402 */ PAYMENT_REQUIRED,
                /* 403 */ FORBIDDEN,
                /* 404 */ NOT_FOUND,
                /* 405 */ METHOD_NOT_ALLOWED,
                /* 406 */ NOT_ACCEPTABLE,
                /* 407 */ PROXY_AUTHENTICATION_REQUIRED,
                /* 408 */ REQUEST_TIMEOUT,
                /* 409 */ CONFLICT,
                /* 410 */ GONE,
                /* 411 */ LENGTH_REQUIRED,
                /* 412 */ PRECONDITION_FAILED,
                /* 413 */ CONTENT_TOO_LARGE,
                /* 414 */ URI_TOO_LONG,
                /* 415 */ UNSUPPORTED_MEDIA_TYPE,
                /* 416 */ RANGE_NOT_SATISFIABLE,
                /* 417 */ EXPECTATION_FAILED,
                /* 418 */ null,
                /* 419 */ null,
                /* 420 */ null,
                /* 421 */ MISDIRECTED_REQUEST,
                /* 422 */ UNPROCESSABLE_CONTENT,
                /* 423 */ LOCKED,
                /* 424 */ FAILED_DEPENDENCY,
                /* 425 */ TOO_EARLY,
                /* 426 */ UPGRADE_REQUIRED,
                /* 427 */ null,
                /* 428 */ PRECONDITION_REQUIRED,
                /* 429 */ TOO_MANY_REQUESTS,
                /* 430 */ null,
                /* 431 */ REQUEST_HEADER_FIELDS_TOO_LARGE,
                /* 432 */ null,
                /* 433 */ null,
                /* 434 */ null,
                /* 435 */ null,
                /* 436 */ null,
                /* 437 */ null,
                /* 438 */ null,
                /* 439 */ null,
                /* 440 */ null,
                /* 441 */ null,
                /* 442 */ null,
                /* 443 */ null,
                /* 444 */ null,
                /* 445 */ null,
                /* 446 */ null,
                /* 447 */ null,
                /* 448 */ null,
                /* 449 */ null,
                /* 450 */ null,
                /* 451 */ UNAVAILABLE_FOR_LEGAL_REASONS,
            },
            {
                /* 500 */ INTERNAL_SERVER_ERROR,
                /* 501 */ NOT_IMPLEMENTED,
                /* 502 */ BAD_GATEWAY,
                /* 503 */ SERVICE_UNAVAILABLE,
                /* 504 */ GATEWAY_TIMEOUT,
                /* 505 */ HTTP_VERSION_NOT_SUPPORTED,
                /* 506 */ VARIANT_ALSO_NEGOTIATES,
                /* 507 */ INSUFFICIENT_STORAGE,
                /* 508 */ LOOP_DETECTED,
                /* 509 */ null,
                /* 510 */ NOT_EXTENDED,
                /* 511 */ NETWORK_AUTHENTICATION_REQUIRED,
            },
    };

    private final int value;
    private final String reasonPhrase;

    StatusCode(int value, String reasonPhrase) {
        this.value = value;
        this.reasonPhrase = reasonPhrase;
    }

    /**
     * Returns the numeric value of the status code.
     *
     * @return The numeric value the status code.
     */
    public int value() {
        return value;
    }

    /**
     * Returns the reason phrase for the status code.
     *
     * @return The reason phrase for the status code.
     */
    public String reasonPhrase() {
        return reasonPhrase;
    }

    /**
     * Returns a {@code StatusCode} constant based on its numeric value.
     *
     * @param value The value to get the {@code StatusCode} constant for.
     * @return An {@link Optional} describing the {@code StatusCode} constant for the given value,
     *         or {@link Optional#empty()} if the value does not represent a valid {@code StatusCode} constant.
     */
    public static Optional<StatusCode> ofValue(int value) {
        int category = value / 100;
        if (category < 0 || category >= STATUS_CODES.length) {
            return Optional.empty();
        }
        int subCode = value % 100;
        StatusCode[] statusCodes = STATUS_CODES[category];
        if (subCode < 0 || subCode >= statusCodes.length) {
            return Optional.empty();
        }
        return Optional.ofNullable(statusCodes[subCode]);
    }
}
