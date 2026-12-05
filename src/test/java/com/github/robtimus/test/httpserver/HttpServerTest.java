/*
 * HttpServerTest.java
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

import static com.github.robtimus.test.httpserver.HttpTestServerTestBase.loadKeyStore;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junitpioneer.jupiter.cartesian.CartesianTest;

@SuppressWarnings("nls")
class HttpServerTest {

    @Nested
    class CreateUriTest {

        @CartesianTest
        void testValid(
                @CartesianTest.Values(strings = { "http", "https" }) String scheme,
                @CartesianTest.Values(strings = { "localhost", "192.168.1.1", "::1" }) String hostname,
                @CartesianTest.Values(ints = { -1, 80 }) int port) {

            String expectedHostname = "::1".equals(hostname) ? "[::1]" : hostname;

            URI uri = HttpServer.Starter.createUri(scheme, hostname, port);

            assertEquals(scheme, uri.getScheme());
            assertEquals(expectedHostname, uri.getHost());
            assertEquals(port, uri.getPort());

            assertNull(uri.getUserInfo());
            assertEquals("", uri.getPath());
            assertNull(uri.getQuery());
            assertNull(uri.getFragment());
        }

        @Test
        void testInvalid() {
            IllegalStateException exception = assertThrows(IllegalStateException.class, () -> HttpServer.Starter.createUri("http", ":", 1));

            assertInstanceOf(URISyntaxException.class, exception.getCause());
        }
    }

    @Nested
    class HttpsConfigTest {

        @Test
        void testDefaultKeyStoreCertificate() {
            KeyStore keyStore = loadKeyStore();
            X509Certificate certificate = getSingleCertificate(keyStore);

            Date notBefore = certificate.getNotBefore();
            assertNotNull(notBefore);
            assertThat(notBefore, lessThan(new Date()));

            Date notAfter = certificate.getNotAfter();
            assertNotNull(notAfter);
            assertThat(notAfter, greaterThan(new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(365))));

            Collection<List<?>> subjectAlternativeNames = assertDoesNotThrow(certificate::getSubjectAlternativeNames);
            assertNotNull(subjectAlternativeNames);
            assertThat(subjectAlternativeNames, hasItems(
                    List.of(2, "localhost"),
                    List.of(2, "*.localhost"),
                    List.of(7, "127.0.0.1")));
        }

        private X509Certificate getSingleCertificate(KeyStore keyStore) {
            String alias = getSingleAlias(keyStore);
            Certificate certificate = assertDoesNotThrow(() -> keyStore.getCertificate(alias));
            return assertInstanceOf(X509Certificate.class, certificate);
        }

        private String getSingleAlias(KeyStore keyStore) {
            Enumeration<String> aliases = assertDoesNotThrow(keyStore::aliases);
            assertTrue(aliases.hasMoreElements(), "localhost keyStore should have exactly 1 alias");
            String alias = aliases.nextElement();
            assertFalse(aliases.hasMoreElements(), "localhost keyStore should have exactly 1 alias");
            return alias;
        }
    }
}
