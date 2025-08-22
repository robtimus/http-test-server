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
public final class StatusCode {

    // 1xx

    /**
     * {@code 100 Continue}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.2.1">HTTP Semantics, section 15.2.1</a>
     */
    public static final int CONTINUE = 100;

    /**
     * {@code 101 Switching Protocols}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.2.2">HTTP Semantics, section 15.2.2</a>
     */
    public static final int SWITCHING_PROTOCOLS = 101;

    /**
     * {@code 102 Processing}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2518#section-10.1">WebDAV, section 10.1</a>
     */
    public static final int PROCESSING = 102;

    /**
     * {@code 103 Early Hints}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc8297#section-2">An HTTP Status Code for Indicating Hints, section 2</a>
     */
    public static final int EARLY_HINTS = 103;

    // 2xx

    /**
     * {@code 200 OK}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.1">HTTP Semantics, section 15.3.1</a>
     */
    public static final int OK = 200;

    /**
     * {@code 201 Created}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.2">HTTP Semantics, section 15.3.2</a>
     */
    public static final int CREATED = 201;

    /**
     * {@code 202 Accepted}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.3">HTTP Semantics, section 15.3.3</a>
     */
    public static final int ACCEPTED = 202;

    /**
     * {@code 203 Non-Authoritative Information}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.4">HTTP Semantics, section 15.3.4</a>
     */
    public static final int NON_AUTHORITATIVE_INFORMATION = 203;

    /**
     * {@code 204 No Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.5">HTTP Semantics, section 15.3.5</a>
     */
    public static final int NO_CONTENT = 204;

    /**
     * {@code 205 Reset Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.6">HTTP Semantics, section 15.3.6</a>
     */
    public static final int RESET_CONTENT = 205;

    /**
     * {@code 206 Partial Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.3.7">HTTP Semantics, section 15.3.7</a>
     */
    public static final int PARTIAL_CONTENT = 206;

    /**
     * {@code 207 Multi-Status}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-13">WebDAV, section 13</a>
     */
    public static final int MULTI_STATUS = 207;

    /**
     * {@code 208 Already Reported}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc5842#section-7.1">WebDAV Binding Extensions, section 7.1</a>
     */
    public static final int ALREADY_REPORTED = 208;

    /**
     * {@code 226 IM Used}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc3229#section-10.4.1">Delta encoding in HTTP, section 10.4.1</a>
     */
    public static final int IM_USED = 226;

    // 3xx

    /**
     * {@code 300 Multiple Choices}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.1">HTTP Semantics, section 15.4.1</a>
     */
    public static final int MULTIPLE_CHOICES = 300;

    /**
     * {@code 301 Moved Permanently}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.2">HTTP Semantics, section 15.4.2</a>
     */
    public static final int MOVED_PERMANENTLY = 301;

    /**
     * {@code 302 Found}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.3">HTTP Semantics, section 15.4.3</a>
     */
    public static final int FOUND = 302;

    /**
     * {@code 303 See Other}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.4">HTTP Semantics, section 15.4.4</a>
     */
    public static final int SEE_OTHER = 303;

    /**
     * {@code 304 Not Modified}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.5">HTTP Semantics, section 15.4.5</a>
     */
    public static final int NOT_MODIFIED = 304;

    /**
     * {@code 307 Temporary Redirect}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.8">HTTP Semantics, section 15.4.8</a>
     */
    public static final int TEMPORARY_REDIRECT = 307;

    /**
     * {@code 308 Permanent Redirect}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.4.9">HTTP Semantics, section 15.4.9</a>
     */
    public static final int PERMANENT_REDIRECT = 308;

    // 4xx

    /**
     * {@code 400 Bad Request}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.1">HTTP Semantics, section 15.5.1</a>
     */
    public static final int BAD_REQUEST = 400;

    /**
     * {@code 401 Unauthorized}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.2">HTTP Semantics, section 15.5.2</a>
     */
    public static final int UNAUTHORIZED = 401;

    /**
     * {@code 402 Payment Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.3">HTTP Semantics, section 15.5.3</a>
     */
    public static final int PAYMENT_REQUIRED = 402;

    /**
     * {@code 403 Forbidden}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.4">HTTP Semantics, section 15.5.4</a>
     */
    public static final int FORBIDDEN = 403;

    /**
     * {@code 404 Not Found}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.5">HTTP Semantics, section 15.5.5</a>
     */
    public static final int NOT_FOUND = 404;

    /**
     * {@code 405 Method Not Allowed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.6">HTTP Semantics, section 15.5.6</a>
     */
    public static final int METHOD_NOT_ALLOWED = 405;

    /**
     * {@code 406 Not Acceptable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.7">HTTP Semantics, section 15.5.7</a>
     */
    public static final int NOT_ACCEPTABLE = 406;

    /**
     * {@code 407 Proxy Authentication Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.8">HTTP Semantics, section 15.5.8</a>
     */
    public static final int PROXY_AUTHENTICATION_REQUIRED = 407;

    /**
     * {@code 408 Request Timeout}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.9">HTTP Semantics, section 15.5.9</a>
     */
    public static final int REQUEST_TIMEOUT = 408;

    /**
     * {@code 409 Conflict}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.10">HTTP Semantics, section 15.5.10</a>
     */
    public static final int CONFLICT = 409;

    /**
     * {@code 410 Gone}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.11">HTTP Semantics, section 15.5.11</a>
     */
    public static final int GONE = 410;

    /**
     * {@code 411 Length Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.12">HTTP Semantics, section 15.5.12</a>
     */
    public static final int LENGTH_REQUIRED = 411;

    /**
     * {@code 412 Precondition Failed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.13">HTTP Semantics, section 15.5.13</a>
     */
    public static final int PRECONDITION_FAILED = 412;

    /**
     * {@code 413 Content Too Large}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.14">HTTP Semantics, section 15.5.14</a>
     */
    public static final int CONTENT_TOO_LARGE = 413;

    /**
     * {@code 414 URI Too Long}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.15">HTTP Semantics, section 15.5.15</a>
     */
    public static final int URI_TOO_LONG = 414;

    /**
     * {@code 415 Unsupported Media Type}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.16">HTTP Semantics, section 15.5.16</a>
     */
    public static final int UNSUPPORTED_MEDIA_TYPE = 415;

    /**
     * {@code 416 Range Not Satisfiable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.17">HTTP Semantics, section 15.5.17</a>
     */
    public static final int RANGE_NOT_SATISFIABLE = 416;

    /**
     * {@code 417 Expectation Failed}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.18">HTTP Semantics, section 15.5.18</a>
     */
    public static final int EXPECTATION_FAILED = 417;

    /**
     * {@code 421 Misdirected Request}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.20">HTTP Semantics, section 15.5.20</a>
     */
    public static final int MISDIRECTED_REQUEST = 421;

    /**
     * {@code 422 Unprocessable Content}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.21">HTTP Semantics, section 15.5.21</a>
     */
    public static final int UNPROCESSABLE_CONTENT = 422;

    /**
     * {@code 423 Locked}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.3">WebDAV, section 11.3</a>
     */
    public static final int LOCKED = 423;

    /**
     * {@code 424 Failed Dependency}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.4">WebDAV, section 11.4</a>
     */
    public static final int FAILED_DEPENDENCY = 424;

    /**
     * {@code 425 Too Early}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc8470#section-5.2">Using Early Data in HTTP, section 5.2</a>
     */
    public static final int TOO_EARLY = 425;

    /**
     * {@code 426 Upgrade Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.5.22">HTTP Semantics, section 15.5.22</a>
     */
    public static final int UPGRADE_REQUIRED = 426;

    /**
     * {@code 428 Precondition Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-3">Additional HTTP Status Codes, section 3</a>
     */
    public static final int PRECONDITION_REQUIRED = 428;

    /**
     * {@code 429 Too Many Requests}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-4">Additional HTTP Status Codes, section 4</a>
     */
    public static final int TOO_MANY_REQUESTS = 429;

    /**
     * {@code 431 Request Header Fields Too Large}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-5">Additional HTTP Status Codes, section 5</a>
     */
    public static final int REQUEST_HEADER_FIELDS_TOO_LARGE = 431;

    /**
     * {@code 451 Unavailable For Legal Reasons}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc7725#section-3">An HTTP Status Code to Report Legal Obstacles, section 3</a>
     */
    public static final int UNAVAILABLE_FOR_LEGAL_REASONS = 451;

    // 5xx

    /**
     * {@code 500 Internal Server Error}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.1">HTTP Semantics, section 15.6.1</a>
     */
    public static final int INTERNAL_SERVER_ERROR = 500;

    /**
     * {@code 501 Not Implemented}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.2">HTTP Semantics, section 15.6.2</a>
     */
    public static final int NOT_IMPLEMENTED = 501;

    /**
     * {@code 502 Bad Gateway}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.3">HTTP Semantics, section 15.6.3</a>
     */
    public static final int BAD_GATEWAY = 502;

    /**
     * {@code 503 Service Unavailable}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.4">HTTP Semantics, section 15.6.4</a>
     */
    public static final int SERVICE_UNAVAILABLE = 503;

    /**
     * {@code 504 Gateway Timeout}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.5">HTTP Semantics, section 15.6.5</a>
     */
    public static final int GATEWAY_TIMEOUT = 504;

    /**
     * {@code 505 HTTP Version Not Supported}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc9110#section-15.6.6">HTTP Semantics, section 15.6.6</a>
     */
    public static final int HTTP_VERSION_NOT_SUPPORTED = 505;

    /**
     * {@code 506 Variant Also Negotiates}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2295#section-8.1">Transparent Content Negotiation, section 8.1</a>
     */
    public static final int VARIANT_ALSO_NEGOTIATES = 506;

    /**
     * {@code 507 Insufficient Storage}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc4918#section-11.5">WebDAV, section 11.5</a>
     */
    public static final int INSUFFICIENT_STORAGE = 507;

    /**
     * {@code 508 Loop Detected}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc5842#section-7.2">WebDAV Binding Extensions, section 7.2</a>
     */
    public static final int LOOP_DETECTED = 508;

    /**
     * {@code 510 Not Extended}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc2774#section-7">HTTP Extension Framework, section 7</a>
     */
    public static final int NOT_EXTENDED = 510;

    /**
     * {@code 511 Network Authentication Required}.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/rfc6585#section-6">Additional HTTP Status Codes, section 6</a>
     */
    public static final int NETWORK_AUTHENTICATION_REQUIRED = 511;

    private static final String[][] REASON_PHRASES = {
            // 0xx
            {},
            {
                /* 100 */ "Continue",
                /* 101 */ "Switching Protocols",
                /* 102 */ "Processing",
                /* 103 */ "Early Hints",
            },
            {
                /* 200 */ "OK",
                /* 201 */ "Created",
                /* 202 */ "Accepted",
                /* 203 */ "Non-Authoritative Information",
                /* 204 */ "No Content",
                /* 205 */ "Reset Content",
                /* 206 */ "Partial Content",
                /* 207 */ "Multi-Status",
                /* 208 */ "Already Reported",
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
                /* 226 */ "IM Used",
            },
            {
                /* 300 */ "Multiple Choices",
                /* 301 */ "Moved Permanently",
                /* 302 */ "Found",
                /* 303 */ "See Other",
                /* 304 */ "Not Modified",
                /* 305 */ null,
                /* 306 */ null,
                /* 307 */ "Temporary Redirect",
                /* 308 */ "Permanent Redirect",
            },
            {
                /* 400 */ "Bad Request",
                /* 401 */ "Unauthorized",
                /* 402 */ "Payment Required",
                /* 403 */ "Forbidden",
                /* 404 */ "Not Found",
                /* 405 */ "Method Not Allowed",
                /* 406 */ "Not Acceptable",
                /* 407 */ "Proxy Authentication Required",
                /* 408 */ "Request Timeout",
                /* 409 */ "Conflict",
                /* 410 */ "Gone",
                /* 411 */ "Length Required",
                /* 412 */ "Precondition Failed",
                /* 413 */ "Content Too Large",
                /* 414 */ "URI Too Long",
                /* 415 */ "Unsupported Media Type",
                /* 416 */ "Range Not Satisfiable",
                /* 417 */ "Expectation Failed",
                /* 418 */ null,
                /* 419 */ null,
                /* 420 */ null,
                /* 421 */ "Misdirected Request",
                /* 422 */ "Unprocessable Content",
                /* 423 */ "Locked",
                /* 424 */ "Failed Dependency",
                /* 425 */ "Too Early",
                /* 426 */ "Upgrade Required",
                /* 427 */ null,
                /* 428 */ "Precondition Required",
                /* 429 */ "Too Many Requests",
                /* 430 */ null,
                /* 431 */ "Request Header Fields Too Large",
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
                /* 451 */ "Unavailable For Legal Reasons",
            },
            {
                /* 500 */ "Internal Server Error",
                /* 501 */ "Not Implemented",
                /* 502 */ "Bad Gateway",
                /* 503 */ "Service Unavailable",
                /* 504 */ "Gateway Timeout",
                /* 505 */ "HTTP Version Not Supported",
                /* 506 */ "Variant Also Negotiates",
                /* 507 */ "Insufficient Storage",
                /* 508 */ "Loop Detected",
                /* 509 */ null,
                /* 510 */ "Not Extended",
                /* 511 */ "Network Authentication Required",
            },
    };

    private StatusCode() {
    }

    /**
     * Returns the reason phrase for a status code.
     *
     * @param statusCode The status code to get the reason phrase for.
     * @return An {@link Optional} describing the reason phrase for the given status code,
     *         or {@link Optional#empty()} if the reason phrase for the given status code could not be determined.
     */
    public static Optional<String> reasonPhrase(int statusCode) {
        int category = statusCode / 100;
        if (category < 0 || category >= REASON_PHRASES.length) {
            return Optional.empty();
        }
        int subCode = statusCode % 100;
        String[] reasonPhrases = REASON_PHRASES[category];
        if (subCode < 0 || subCode >= reasonPhrases.length) {
            return Optional.empty();
        }
        return Optional.ofNullable(reasonPhrases[subCode]);
    }

    static String internalReasonPhrase(int statusCode) {
        return REASON_PHRASES[statusCode / 100][statusCode % 100];
    }
}
