/*
 * HttpBinTestBase.java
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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntityContainer;
import org.apache.hc.core5.http.HttpRequest;
import org.hamcrest.BaseMatcher;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import com.github.robtimus.test.httpserver.HttpTestServerTestBase;

@SuppressWarnings("nls")
abstract class HttpBinTestBase extends HttpTestServerTestBase {

    static JSONObject assertJsonEntity(HttpEntityContainer response) throws IOException {
        String json = assertEntity(response, ContentType.APPLICATION_JSON);
        return new JSONObject(json);
    }

    static void assertKeys(JSONObject object, Set<String> expectedKeys) {
        assertEquals(expectedKeys, object.keySet());
    }

    static void assertUrl(JSONObject responseJson, HttpRequest request) {
        URI uri = assertDoesNotThrow(request::getUri);
        assertEquals(uri.toString(), responseJson.get("url"));
    }

    static void assertArgs(JSONObject responseJson, JSONObject expectedArgs) {
        JSONObject args = responseJson.getJSONObject("args");

        assertThat(args, new JsonMatcher(expectedArgs));
    }

    static void assertForm(JSONObject responseJson, JSONObject expectedArgs) {
        JSONObject args = responseJson.getJSONObject("form");

        assertThat(args, new JsonMatcher(expectedArgs));
    }

    static void assertData(JSONObject responseJson, String expectedData) {
        assertEquals(expectedData, responseJson.get("data"));
    }

    static void assertOrigin(JSONObject responseJson) {
        String origin = responseJson.getString("origin");
        InetAddress inetAddress = assertDoesNotThrow(() -> InetAddress.getByName(origin));
        assertEquals(origin, inetAddress.getHostAddress());
    }

    static void assertOrigin(JSONObject responseJson, String expectedOrigin) {
        assertEquals(expectedOrigin, responseJson.get("origin"));
    }

    static void assertHeaders(JSONObject responseJson, Map<String, String> expectedHeaders) {
        JSONObject headers = responseJson.getJSONObject("headers");

        assertThat(headers.keySet(), hasItems(expectedHeaders.keySet().toArray(String[]::new)));
        expectedHeaders.forEach((key, value) -> assertEquals(value, headers.get(key), "file: " + key));
    }

    static void assertFiles(JSONObject responseJson, JSONObject expectedFiles) {
        JSONObject files = responseJson.getJSONObject("files");

        assertThat(files, new JsonMatcher(expectedFiles));
    }

    static void assertJson(JSONObject responseJson, JSONObject expectedJson) {
        if (expectedJson == null) {
            assertEquals(JSONObject.NULL, responseJson.get("json"));
        } else {
            assertThat(responseJson.get("json"), new JsonMatcher(expectedJson));
        }
    }

    static void assertMethod(JSONObject responseJson, String expectedMethod) {
        assertEquals(expectedMethod, responseJson.get("method"));
    }

    static Matcher<Object> jsonMatcher(JSONObject expected) {
        return new JsonMatcher(expected);
    }

    private static final class JsonMatcher extends BaseMatcher<Object> {

        private final JSONObject expected;

        private JsonMatcher(JSONObject expected) {
            this.expected = expected;
        }

        @Override
        public boolean matches(Object actual) {
            return matches(actual, expected);
        }

        private static boolean matches(Object actual, Object expected) {
            if (actual instanceof JSONArray jsonArray) {
                return matches(jsonArray, expected);
            }
            if (actual instanceof JSONObject jsonObject) {
                return matches(jsonObject, expected);
            }
            if (actual instanceof String || actual instanceof Integer) {
                return actual.equals(expected);
            }
            if (actual == null) {
                return expected == null;
            }
            return false;
        }

        private static boolean matches(JSONArray actual, Object expected) {
            return expected instanceof JSONArray jsonArray && matches(actual, jsonArray);
        }

        private static boolean matches(JSONArray actual, JSONArray expected) {
            if (actual.length() != expected.length()) {
                return false;
            }
            for (Iterator<?> i1 = actual.iterator(), i2 = expected.iterator(); i1.hasNext(); ) {
                if (!matches(i1.next(), i2.next())) {
                    return false;
                }
            }
            return true;
        }

        private static boolean matches(JSONObject actual, Object expected) {
            return expected instanceof JSONObject jsonObject && matches(actual, jsonObject);
        }

        private static boolean matches(JSONObject actual, JSONObject expected) {
            if (!actual.keySet().equals(expected.keySet())) {
                return false;
            }
            for (String key : actual.keySet()) {
                if (!matches(actual.get(key), expected.get(key))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void describeTo(Description description) {
            description.appendValue(expected);
        }
    }
}
