/*
 * CookiesTest.java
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.eclipse.jetty.http.HttpCookie;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class CookiesTest {

    @Test
    void testNoCookies() {
        Cookies cookies = new Cookies(List.of());

        assertCookies(cookies, List.of());

        assertCookieNames(cookies, List.of());

        assertEquals(Optional.empty(), cookies.cookie("cookie1"));
        assertEquals(Optional.empty(), cookies.cookie("test"));

        assertEquals("[]", cookies.toString());
    }

    @Test
    void testNonEmptyCookies() {
        HttpCookie cookie1 = HttpCookie.from("cookie1", "value1");
        HttpCookie cookie2 = HttpCookie.from("cookie2", "value2");
        HttpCookie cookie3 = HttpCookie.from("cookie3", "");
        HttpCookie cookie2a = HttpCookie.from("cookie2", "value2a");
        HttpCookie cookie1u = HttpCookie.from("COOKIE1", "VALUE1");

        Cookies cookies = new Cookies(List.of(cookie1, cookie2, cookie3, cookie2a, cookie1u));

        assertCookies(cookies, List.of(
                Cookie.builder("cookie1", "value1").build(),
                Cookie.builder("cookie2", "value2a").build(),
                Cookie.builder("cookie3", "").build(),
                Cookie.builder("COOKIE1", "VALUE1").build()));

        assertCookieNames(cookies, List.of("cookie1", "cookie2", "cookie3", "COOKIE1"));

        assertEquals(Optional.of("value1"), cookies.cookie("cookie1").map(Cookie::value));
        assertEquals(Optional.of("value2a"), cookies.cookie("cookie2").map(Cookie::value));
        assertEquals(Optional.of(""), cookies.cookie("cookie3").map(Cookie::value));
        assertEquals(Optional.of("VALUE1"), cookies.cookie("COOKIE1").map(Cookie::value));
        assertEquals(Optional.empty(), cookies.cookie("test"));

        assertEquals("[cookie1=value1, cookie2=value2a, cookie3=, COOKIE1=VALUE1]", cookies.toString());
    }

    private void assertCookies(Cookies cookies, List<Cookie> expectedCookies) {
        assertEquals(expectedCookies.size(), cookies.cookieCount());

        List<Cookie> cookieList = new ArrayList<>();
        for (Cookie cookie : cookies) {
            cookieList.add(cookie);
        }
        assertEquals(expectedCookies, cookieList);

        cookieList = cookies.stream().toList();
        assertEquals(expectedCookies, cookieList);

        Consumer<Cookie> action = mock();
        cookies.forEach(action);

        expectedCookies.forEach(parameter -> verify(action).accept(parameter));

        verifyNoMoreInteractions(action);
    }

    private void assertCookieNames(Cookies cookies, List<String> expectedNames) {
        List<String> names = cookies.names().toList();
        assertEquals(expectedNames, names);
    }
}
