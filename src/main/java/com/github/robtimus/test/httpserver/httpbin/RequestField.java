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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.IOException;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.apache.hc.core5.net.WWWFormCodec;
import org.json.JSONException;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.Body;
import com.github.robtimus.test.httpserver.ContentType;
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

    private final BiConsumer<JSONObject, Request> processor;
    private final boolean dataField;

    RequestField(BiConsumer<JSONObject, Request> processor) {
        this.processor = processor;
        this.dataField = false;
    }

    RequestField(Consumer<JSONObject> processor) {
        this.processor = (responseJson, request) -> processor.accept(responseJson);
        this.dataField = true;
    }

    static JSONObject toJson(Request request, Set<RequestField> fields) throws IOException {
        JSONObject responseJson = new JSONObject();

        fields.forEach(field -> field.processor.accept(responseJson, request));

        // Data fields are processed separately, so the body needs to be parsed at most once
        Set<RequestField> dataFields = EnumSet.copyOf(fields);
        dataFields.removeIf(field -> !field.dataField);
        if (!dataFields.isEmpty()) {
            process(responseJson, request, dataFields);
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

    private static void addForm(JSONObject responseJson) {
        JSONObject form = new JSONObject();
        // Keep it empty for now
        responseJson.put("form", form);
    }

    private static void addData(JSONObject responseJson) {
        // Keep it empty for now
        responseJson.put("data", "");
    }

    private static void addOrigin(JSONObject responseJson, Request request) {
        Object origin = request.headers()
                .firstValue("X-Forwarded-For")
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

    private static void addFiles(JSONObject responseJson) {
        JSONObject files = new JSONObject();
        // Keep it empty for now
        responseJson.put("files", files);
    }

    private static void addJson(JSONObject responseJson) {
        // Keep it null for now
        responseJson.put("json", JSONObject.NULL);
    }

    private static void addMethod(JSONObject responseJson, Request request) {
        responseJson.put("method", request.method());
    }

    private static void process(JSONObject responseJson, Request request, Set<RequestField> dataFields) throws IOException {
        Body body = request.body().orElse(null);
        if (body != null) {
            process(responseJson, body, dataFields);
        }
    }

    private static void process(JSONObject responseJson, Body body, Set<RequestField> dataFields) throws IOException {
        ContentType contentType = body.contentType().orElse(null);
        if (contentType != null) {
            if (contentType.matches(ContentType.MULTIPART_FORM_DATA)) {
                // TODO: parse and add to form and files
                // Keep the defaults for data and json
                return;
            }
            if (contentType.matches(ContentType.APPLICATION_FORM_URLENCODED)) {
                // Keep the defaults for data, files and json
                JSONObject form = responseJson.optJSONObject("form");
                if (form != null) {
                    WWWFormCodec.parse(body.contentString(), contentType.charset().orElse(UTF_8))
                            .forEach(nameValuePair -> form.accumulate(nameValuePair.getName(), emptyIfNull(nameValuePair.getValue())));
                }
                return;
            }
        }
        // Not a multipart or form; keep the defaults for form and files, but try data and json
        if (dataFields.contains(DATA)) {
            setData(responseJson, body, contentType);
        }
        if (dataFields.contains(JSON)) {
            String contentString = body.contentString();
            if (!contentString.isBlank()) {
                try {
                    responseJson.put("json", new JSONObject(contentString));
                } catch (@SuppressWarnings("unused") JSONException e) {
                    responseJson.put("json", JSONObject.NULL);
                }
            }
        }
    }

    private static void setData(JSONObject responseJson, Body body, ContentType contentType) throws IOException {
        String data = body.contentString();
        if (data.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\t' && c != '\r' && c != '\n')) {
            String mimeType = contentType != null ? contentType.mimeType() : "application/octet-stream";
            data = "data:" + mimeType + ";base64," + body.content(Base64.getEncoder());
        }
        setData(responseJson, data);
    }

    private static void setData(JSONObject responseJson, String data) {
        responseJson.put("data", data);
    }

    private static String emptyIfNull(String value) {
        return value != null ? value : "";
    }
}
