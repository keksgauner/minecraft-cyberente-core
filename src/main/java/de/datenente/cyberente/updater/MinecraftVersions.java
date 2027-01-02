/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.updater;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Minecraft versions a release is for, from a line of its own in the description:
 *
 * <pre>{@code **Minecraft:** 26.3-26.4}</pre>
 *
 * Several are separated by commas. {@code 26.3} also means its patches like {@code 26.3.1}. A release without the line, or
 * with one nobody can read, counts for all servers, as before there was this line.
 */
record MinecraftVersions(List<Range> ranges) {

    private static final Pattern LINE = Pattern.compile("(?m)^\\*\\*Minecraft:\\*\\*[ \\t]+(\\S.*?)\\s*$");
    private static final String VERSION = "\\d{1,4}(?:\\.\\d{1,4}){1,2}";
    private static final Pattern RANGE = Pattern.compile("(" + VERSION + ")(?:\\s*[-\u2013]\\s*(" + VERSION + "))?");

    /** A server of a beta is called {@code 26.4-pre-1} or {@code 26.4-rc-1}. */
    private static final Pattern SERVER = Pattern.compile("(" + VERSION + ")(?:-.*)?");

    private static final int PARTS = 3;

    /** From the first version to the last one. */
    record Range(String first, String last) {

        private boolean contains(int[] server) {
            return Arrays.compare(server, numbers(this.first)) >= 0
                    && Arrays.compare(upTo(server), numbers(this.last)) <= 0;
        }

        /** The server with as many numbers as the last version: its patches belong to it. */
        private int[] upTo(int[] server) {
            int[] cut = server.clone();
            Arrays.fill(cut, this.last.split("\\.").length, PARTS, 0);
            return cut;
        }
    }

    MinecraftVersions {
        ranges = List.copyOf(ranges);
    }

    /** @param description of the release (Markdown); empty if it does not say it */
    static Optional<MinecraftVersions> of(String description) {
        Matcher line = LINE.matcher(description);
        if (!line.find()) return Optional.empty();
        List<Range> ranges = new ArrayList<>();
        for (String part : line.group(1).split(",")) {
            Matcher range = RANGE.matcher(part.strip());
            if (!range.matches()) return Optional.empty();
            ranges.add(new Range(range.group(1), range.group(2) == null ? range.group(1) : range.group(2)));
        }
        return Optional.of(new MinecraftVersions(ranges));
    }

    /** @param server its Minecraft version; one that is no number, like a snapshot, fits always */
    boolean fits(String server) {
        Matcher version = SERVER.matcher(server);
        if (!version.matches()) return true;
        int[] numbers = numbers(version.group(1));
        return this.ranges.stream().anyMatch(range -> range.contains(numbers));
    }

    /** The next Minecraft version this release runs on; empty if it fits already or the server is too new for it. */
    Optional<String> neededBy(String server) {
        if (fits(server)) return Optional.empty();
        Matcher version = SERVER.matcher(server);
        if (!version.matches()) return Optional.empty();
        int[] numbers = numbers(version.group(1));
        return this.ranges.stream()
                .map(Range::first)
                .filter(first -> Arrays.compare(numbers(first), numbers) > 0)
                .min(Comparator.comparing(MinecraftVersions::numbers, Arrays::compare));
    }

    private static int[] numbers(String version) {
        int[] numbers = new int[PARTS];
        String[] parts = version.split("\\.");
        for (int i = 0; i < parts.length; i++) numbers[i] = Integer.parseInt(parts[i]);
        return numbers;
    }
}
