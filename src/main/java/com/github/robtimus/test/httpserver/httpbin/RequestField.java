/*
 * RequestField.java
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

package com.github.robtimus.test.httpserver.httpbin;

import java.io.IOException;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import org.eclipse.jetty.http.HttpHeader;
import org.json.JSONException;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.ContentType;
import com.github.robtimus.test.httpserver.RawContent;
import com.github.robtimus.test.httpserver.Request;

@SuppressWarnings("nls")
enum RequestField {
    URL(RequestField::addUrl),
    ARGS(RequestField::addArgs),
    FORM(RequestField::addForm),
    DATA(RequestField::addData),
    ORIGIN(RequestField::addOrigin),
    HEADERS(RequestField::addHeaders),
    FILES(RequestField::addFiles),
    JSON(RequestField::addJson),
    METHOD(RequestField::addMethod),
    ;

    private final Processor processor;

    RequestField(Processor processor) {
        this.processor = processor;
    }

    static JSONObject toJson(Request request, Set<RequestField> fields) throws IOException {
        JSONObject responseJson = new JSONObject();

        for (RequestField field : fields) {
            field.processor.process(responseJson, request);
        }

        return responseJson;
    }

    private static void addUrl(JSONObject responseJson, Request request) {
        responseJson.put("url", request.uri().toString());
    }

    private static void addArgs(JSONObject responseJson, Request request) {
        JSONObject args = new JSONObject();
        responseJson.put("args", args);
        request.queryParameters().forEach((name, value) -> args.accumulate(name, value.orElse("")));
    }

    private static void addForm(JSONObject responseJson, Request request) throws IOException {
        JSONObject form = new JSONObject();
        responseJson.put("form", form);

        Request.Body body = request.body().orElse(null);

        if (body instanceof Request.UrlEncodedFormBody formBody) {
            formBody.parameters()
                    .forEach((name, value) -> form.accumulate(name, value.orElse("")));
            return;
        }
        if (body instanceof Request.MultipartFormDataBody multipartBody) {
            for (Request.MultipartFormDataBody.Part part : multipartBody.parts()) {
                if (part.fileName().isEmpty()) {
                    form.accumulate(part.name(), part.content().asString());
                }
            }
        }
        // else Request.RawBody, keep it empty
    }

    private static void addData(JSONObject responseJson, Request request) throws IOException {
        responseJson.put("data", "");

        Request.Body body = request.body().orElse(null);

        if (body instanceof Request.RawBody rawBody) {
            String data = toString(rawBody.content(), body.contentType());
            responseJson.put("data", data);
        }
        // else Request.UrlEncodedFormBody or Request.MultipartFormDataBody, keep it empty
    }

    private static void addOrigin(JSONObject responseJson, Request request) {
        Object origin = request.headers()
                .firstValue(HttpHeader.X_FORWARDED_FOR.asString())
                .or(request::remoteAddress)
                .map(Object.class::cast)
                .orElse(JSONObject.NULL);

        responseJson.put("origin", origin);
    }

    private static void addHeaders(JSONObject responseJson, Request request) {
        JSONObject headers = new JSONObject();
        responseJson.put("headers", headers);
        request.headers().forEach((name, value) -> headers.put(name, Optional.ofNullable(headers.opt(name))
                .map(existing -> existing + "," + value)
                .orElse(value)));
    }

    private static void addFiles(JSONObject responseJson, Request request) throws IOException {
        JSONObject files = new JSONObject();
        responseJson.put("files", files);

        Request.Body body = request.body().orElse(null);

        if (body instanceof Request.MultipartFormDataBody multipartBody) {
            for (Request.MultipartFormDataBody.Part part : multipartBody.parts()) {
                if (part.fileName().isPresent()) {
                    files.accumulate(part.name(), toString(part.content(), part.contentType()));
                }
            }
        }
        // else Request.RawBody or Request.UrlEncodedFormBody, keep it empty for now
    }

    private static void addJson(JSONObject responseJson, Request request) throws IOException {
        // Keep it null for now
        responseJson.put("json", JSONObject.NULL);

        Request.Body body = request.body().orElse(null);

        if (body instanceof Request.RawBody rawBody) {
            String contentString = rawBody.content().asString();
            if (!contentString.isBlank()) {
                try {
                    responseJson.put("json", new JSONObject(contentString));
                } catch (@SuppressWarnings("unused") JSONException e) {
                    responseJson.put("json", JSONObject.NULL);
                }
            }
        }
        // else Request.UrlEncodedFormBody or Request.MultipartFormDataBody, keep it empty
    }

    private static void addMethod(JSONObject responseJson, Request request) {
        responseJson.put("method", request.method());
    }

    private static String toString(RawContent content, Optional<ContentType> contentType) throws IOException {
        String data = content.asString();
        if (data.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\t' && c != '\r' && c != '\n')) {
            String mimeType = contentType
                    .map(ContentType::mimeType)
                    .orElse("application/octet-stream");
            data = "data:" + mimeType + ";base64," + content.asBase64(Base64.getEncoder());
        }
        return data;
    }

    private interface Processor {

        void process(JSONObject responseJson, Request request) throws IOException;
    }
}
