/*
 * NoCloseOutputStreamWrapperTest.java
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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import com.github.robtimus.junit.support.test.DelegateTests;

@SuppressWarnings("nls")
class NoCloseOutputStreamWrapperTest implements DelegateTests<OutputStream> {

    @Override
    public Class<OutputStream> delegateType() {
        return OutputStream.class;
    }

    @Override
    public OutputStream wrap(OutputStream delegate) {
        return new NoCloseOutputStreamWrapper(delegate);
    }

    @Override
    public Stream<DelegateMethod<OutputStream>> methods() {
        return Arrays.stream(OutputStream.class.getMethods())
                .filter(method -> method.getDeclaringClass() != Object.class)
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                // Include all methods except for close()
                // If OutputStream gets new methods in later Java versions this may need to be revised
                .filter(method -> !"close".equals(method.getName()) || method.getParameterCount() > 0)
                .map(method -> method(method.getName(), method.getParameterTypes()));
    }

    @Test
    void closeDoesNotDelegate() throws IOException {
        @SuppressWarnings("resource")
        OutputStream delegate = mock();

        try (NoCloseOutputStreamWrapper wrapper = new NoCloseOutputStreamWrapper(delegate)) {
            // do nothing
        }

        verify(delegate, never()).close();
    }
}
