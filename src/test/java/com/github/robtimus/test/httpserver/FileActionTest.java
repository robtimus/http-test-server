/*
 * FileActionTest.java
 * Copyright 2026 Rob Spoor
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.io.IOException;
import java.net.URI;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@SuppressWarnings("nls")
class FileActionTest {

    @Nested
    class RunForTest {

        @Test
        void testEmptyList() throws IOException {
            FileAction action = mock();

            FileAction.runFor(List.of(), action);

            verifyNoInteractions(action);
        }

        @Test
        void testNoFailures() throws IOException {
            FileAction action = mock();

            List<Path> files = IntStream.range(0, 5)
                    .mapToObj(i -> Path.of(URI.create("memory:/file" + i)))
                    .toList();

            FileAction.runFor(files, action);

            for (Path file : files) {
                verify(action).run(file);
            }
            verifyNoMoreInteractions(action);
        }

        @Test
        void testSingleFailure() throws IOException {
            FileAction action = mock();

            List<Path> files = IntStream.range(0, 5)
                    .mapToObj(i -> Path.of(URI.create("memory:/file" + i)))
                    .toList();

            doAnswer(i -> {
                Path file = i.getArgument(0);
                throw new NoSuchFileException(file.toString());
            }).when(action).run(files.get(2));

            NoSuchFileException exception = assertThrows(NoSuchFileException.class, () -> FileAction.runFor(files, action));
            assertEquals(files.get(2).toString(), exception.getFile());
            Throwable[] suppressed = exception.getSuppressed();
            assertEquals(0, suppressed.length);

            for (Path file : files) {
                verify(action).run(file);
            }
            verifyNoMoreInteractions(action);
        }

        @Test
        void testMultipleFailures() throws IOException {
            FileAction action = mock();

            List<Path> files = IntStream.range(0, 5)
                    .mapToObj(i -> Path.of(URI.create("memory:/file" + i)))
                    .toList();

            doAnswer(i -> {
                Path file = i.getArgument(0);
                throw new NoSuchFileException(file.toString());
            }).when(action).run(any());

            NoSuchFileException exception = assertThrows(NoSuchFileException.class, () -> FileAction.runFor(files, action));
            assertEquals(files.get(0).toString(), exception.getFile());
            Throwable[] suppressed = exception.getSuppressed();
            assertEquals(4, suppressed.length);
            for (int i = 1; i < 5; i++) {
                NoSuchFileException suppressedException = assertInstanceOf(NoSuchFileException.class, suppressed[i - 1]);
                assertEquals(files.get(i).toString(), suppressedException.getFile());
            }

            for (Path file : files) {
                verify(action).run(file);
            }
            verifyNoMoreInteractions(action);
        }
    }
}
