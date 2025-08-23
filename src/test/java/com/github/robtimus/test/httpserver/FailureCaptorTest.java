/*
 * FailureCaptorTest.java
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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.SocketException;
import java.util.Optional;
import java.util.OptionalLong;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

@SuppressWarnings("nls")
class FailureCaptorTest extends HttpTestServerTestBase {

    @BeforeEach
    void setupErrorHandler() {
        server.setErrorHandler(Throwable.class, ErrorHandler.internalServerError());
    }

    @Nested
    class CaptureFailureTest {

        @Nested
        class ActionTest {

            // The tests below contain explicit casts to FailureCaptor.Action, to prevent accidentally using FailureCaptor.Callable

            @Test
            void testNoFailure() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    failureCaptor.captureFailure((FailureCaptor.Action) () -> {
                        assertNotEquals(Optional.empty(), request.body());
                        Body body = request.body().orElseThrow();
                        assertEquals(OptionalLong.of(4), body.contentLength());
                    });
                });

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(200, response.getCode());
                        return null;
                    });
                }

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testOutOfMemoryError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    failureCaptor.captureFailure((FailureCaptor.Action) () -> {
                        throw new OutOfMemoryError();
                    });
                });

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                assertThrows(SocketException.class, () -> httpClient.execute(request, response -> {
                    assertEquals(200, response.getCode());
                    return null;
                }));

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    failureCaptor.captureFailure((FailureCaptor.Action) () -> {
                        assertNotEquals(Optional.empty(), request.body());
                    });
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                AssertionFailedError failure = assertThrows(AssertionFailedError.class, failureCaptor::throwUncheckedFailure);
                assertThat(failure.getMessage(), containsString("Optional.empty"));

                assertSame(failure, assertThrows(AssertionFailedError.class, failureCaptor::throwFailure));
            }

            @Test
            void testRuntimeException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    failureCaptor.captureFailure((FailureCaptor.Action) () -> {
                        throw new IllegalStateException();
                    });
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                IllegalStateException failure = assertThrows(IllegalStateException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure, assertThrows(IllegalStateException.class, failureCaptor::throwFailure));
            }

            @Test
            void testIOException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    failureCaptor.captureFailure((FailureCaptor.Action) () -> {
                        throw new IOException();
                    });
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                UncheckedIOException failure = assertThrows(UncheckedIOException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure.getCause(), assertThrows(IOException.class, failureCaptor::throwFailure));
            }
        }

        @Nested
        class CallableTest {

            @Test
            void testNoFailure() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    int statusCode = failureCaptor.captureFailure(() -> {
                        assertNotEquals(Optional.empty(), request.body());
                        Body body = request.body().orElseThrow();
                        assertEquals(OptionalLong.of(4), body.contentLength());
                        return 204;
                    });
                    response.statusCode(statusCode);
                });

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(204, response.getCode());
                        return null;
                    });
                }

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testOutOfMemoryError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    int statusCode = failureCaptor.captureFailure(() -> {
                        throw new OutOfMemoryError();
                    });
                    response.statusCode(statusCode);
                });

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                assertThrows(SocketException.class, () -> httpClient.execute(request, response -> {
                    assertEquals(200, response.getCode());
                    return null;
                }));

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    int statusCode = failureCaptor.captureFailure(() -> {
                        assertNotEquals(Optional.empty(), request.body());
                        return 204;
                    });
                    response.statusCode(statusCode);
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                AssertionFailedError failure = assertThrows(AssertionFailedError.class, failureCaptor::throwUncheckedFailure);
                assertThat(failure.getMessage(), containsString("Optional.empty"));

                assertSame(failure, assertThrows(AssertionFailedError.class, failureCaptor::throwFailure));
            }

            @Test
            void testRuntimeException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    int statusCode = failureCaptor.captureFailure(() -> {
                        throw new IllegalStateException();
                    });
                    response.statusCode(statusCode);
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                IllegalStateException failure = assertThrows(IllegalStateException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure, assertThrows(IllegalStateException.class, failureCaptor::throwFailure));
            }

            @Test
            void testIOException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", (request, response) -> {
                    int statusCode = failureCaptor.captureFailure(() -> {
                        throw new IOException();
                    });
                    response.statusCode(statusCode);
                });

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                UncheckedIOException failure = assertThrows(UncheckedIOException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure.getCause(), assertThrows(IOException.class, failureCaptor::throwFailure));
            }
        }

        @Nested
        class RequestHandlerTest {

            @Test
            void testNoFailure() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", failureCaptor.captureFailure((request, response) -> {
                    assertNotEquals(Optional.empty(), request.body());
                    Body body = request.body().orElseThrow();
                    assertEquals(OptionalLong.of(4), body.contentLength());
                }));

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                try (HttpEntity entity = new StringEntity("test", org.apache.hc.core5.http.ContentType.TEXT_PLAIN)) {
                    request.setEntity(entity);
                    httpClient.execute(request, response -> {
                        assertEquals(200, response.getCode());
                        return null;
                    });
                }

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testOutOfMemoryError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", failureCaptor.captureFailure((request, response) -> {
                    throw new OutOfMemoryError();
                }));

                ClassicHttpRequest request = new HttpPost(server.baseUri().resolve("/test/"));
                assertThrows(SocketException.class, () -> httpClient.execute(request, response -> {
                    assertEquals(200, response.getCode());
                    return null;
                }));

                failureCaptor.throwUncheckedFailure();

                failureCaptor.throwFailure();
            }

            @Test
            void testError() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", failureCaptor.captureFailure((request, response) -> {
                    assertNotEquals(Optional.empty(), request.body());
                }));

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                AssertionFailedError failure = assertThrows(AssertionFailedError.class, failureCaptor::throwUncheckedFailure);
                assertThat(failure.getMessage(), containsString("Optional.empty"));

                assertSame(failure, assertThrows(AssertionFailedError.class, failureCaptor::throwFailure));
            }

            @Test
            void testRuntimeException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", failureCaptor.captureFailure((request, response) -> {
                    throw new IllegalStateException();
                }));

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                IllegalStateException failure = assertThrows(IllegalStateException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure, assertThrows(IllegalStateException.class, failureCaptor::throwFailure));
            }

            @Test
            void testIOException() throws IOException {
                FailureCaptor failureCaptor = FailureCaptor.create();
                server.addEndpoint("/test/.*", failureCaptor.captureFailure((request, response) -> {
                    throw new IOException();
                }));

                ClassicHttpRequest request = new HttpGet(server.baseUri().resolve("/test/"));
                httpClient.execute(request, response -> {
                    assertEquals(500, response.getCode());
                    assertEntity(response, ContentType.TEXT_PLAIN, "Internal Server Error");
                    return null;
                });

                UncheckedIOException failure = assertThrows(UncheckedIOException.class, failureCaptor::throwUncheckedFailure);

                assertSame(failure.getCause(), assertThrows(IOException.class, failureCaptor::throwFailure));
            }
        }
    }
}
