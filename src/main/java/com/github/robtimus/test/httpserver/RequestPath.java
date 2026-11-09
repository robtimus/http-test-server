/*
 * RequestPath.java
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

import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A representation of the path of an HTTP request.
 * This includes the result of matching this request's path with an endpoint's {@link Endpoint#pathPattern() path pattern}.
 * This allows retrieving values for any capturing groups defined in the path pattern without having to parse the path.
 * The raw matched path is available through {@link #value()}.
 *
 * @author Rob Spoor
 */
@SuppressWarnings("nls")
public final class RequestPath {

    private final Matcher matcher;

    RequestPath(Matcher matcher) {
        this.matcher = matcher;
    }

    /*
     * This class is based on both Matcher and MatchResult.
     * Ideally, this class could have been replaced by MatchResult completely, but methods for working with named-capturing groups haven't been
     * added until Java 20. By creating a new class backed by a Matcher, these methods can still be exposed and used with earlier Java versions
     * without exposing a modifiable Matcher. Unfortunately, namedGroups() cannot be exposed, as that's not even available in Matcher until Java 20.
     *
     * Although Matcher is technically modifiable, using it is safe since Matchers are used only once and will not be modified afterwards.
     * This class also has no start(), end() or group() methods since the entire path is matched.
     */

    /**
     * Returns the raw matched path. This is equivalent to calling {@link #matchedGroup(int) matchedGroup(0)}.
     *
     * @return The raw matched path.
     */
    public String value() {
        return matcher.group();
    }

    /**
     * Returns the {@link Pattern} used for matching the path.
     *
     * @return The {@link Pattern} used for matching the path.
     */
    public Pattern matchedPattern() {
        return matcher.pattern();
    }

    /**
     * Returns the start index of the subsequence captured by the given group when matching the path.
     *
     * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
     * @return The index of the first character captured by the group, or -1 if the group did not match anything.
     * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
     * @see Matcher#start(int)
     */
    public int matchedStart(int group) {
        return matcher.start(group);
    }

    /**
     * Returns the start index of the subsequence captured by the given named-capturing group when matching the path.
     *
     * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
     * @return The index of the first character captured by the group, or -1 if the group did not match anything.
     * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
     * @see Matcher#start(String)
     */
    public int matchedStart(String name) {
        return matcher.start(name);
    }

    /**
     * Returns the offset after the last character of the subsequence captured by the given group when matching the path.
     *
     * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
     * @return The offset after the last character captured by the group, or -1 if the group did not match anything.
     * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
     * @see Matcher#end(int)
     */
    public int matchedEnd(int group) {
        return matcher.end(group);
    }

    /**
     * Returns the offset after the last character of the subsequence captured by the given named-capturing group when matching the path.
     *
     * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
     * @return The offset after the last character captured by the group, or -1 if the group did not match anything.
     * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
     * @see Matcher#end(String)
     */
    public int matchedEnd(String name) {
        return matcher.end(name);
    }

    /**
     * Returns the input subsequence captured by the given group when matching the path.
     *
     * @param group The index of a capturing group in the {@link Pattern} used for matching the path.
     * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
     * @throws IndexOutOfBoundsException If there is no capturing group in the pattern with the given index.
     * @see Matcher#group(int)
     */
    public String matchedGroup(int group) {
        return matcher.group(group);
    }

    /**
     * Returns the input subsequence captured by the given named-capturing group when matching the path.
     *
     * @param name The name of a named-capturing group in the {@link Pattern} used for matching the path.
     * @return The (possibly empty) subsequence captured by the group, or {@code null} if the group failed to match part of the input.
     * @throws IllegalArgumentException If there is no capturing group in the pattern with the given name.
     * @see Matcher#group(String)
     */
    public String matchedGroup(String name) {
        return matcher.group(name);
    }

    /**
     * Returns the number of capturing groups in the {@link Pattern} used for matching the path.
     *
     * @return The number of capturing groups in the {@link Pattern} used for matching the path.
     */
    public int matchedGroupCount() {
        return matcher.groupCount();
    }

    /**
     * Returns this match result as a {@link MatchResult} instance. This can be used in APIs that accept {@link MatchResult}.
     *
     * @return This match result as a {@link MatchResult} instance.
     */
    public MatchResult asMatchResult() {
        return matcher.toMatchResult();
    }

    @Override
    public String toString() {
        return getClass().getName() + "[matchedPattern=" + matchedPattern() + ", value=" + value() + "]";
    }
}
