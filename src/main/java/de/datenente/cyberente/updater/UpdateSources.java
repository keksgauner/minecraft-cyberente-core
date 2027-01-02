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

import de.datenente.cyberente.updater.signature.ReleaseSignatures;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Makes the {@link UpdateSource} of an entry in {@code updater.json} (strategy), with the names of the jars it gives.
 *
 * @param gameVersion Minecraft version of the server
 * @param credentials the secrets the entries may name
 * @param signatures checks our own releases
 */
record UpdateSources(UpdateHttp http, String gameVersion, Credentials credentials, ReleaseSignatures signatures) {

    private static final String PATH_SEPARATOR = "/";

    /** Characters of a plugin name not kept in a generated file name. */
    private static final Pattern UNSAFE_FILE_CHARACTERS = Pattern.compile("[^A-Za-z0-9._+-]");

    private static final String JAR = ".jar";

    /**
     * The update source for {@code entry}.
     *
     * @param installedJar the running jar (source {@code geysermc} compares its SHA-256)
     * @throws IllegalArgumentException if {@code secretKey} names a missing secret or one of another service
     */
    UpdateSource create(PluginEntry entry, @Nullable Path installedJar) {
        return switch (entry.source()) {
            case MODRINTH ->
                new ModrinthSource(
                        this.http,
                        required(entry.project()),
                        entry.loaders(),
                        entry.versionTypes(),
                        this.gameVersion,
                        credential(Credentials.Service.MODRINTH, entry, null));
            case GITHUB ->
                new GitHubSource(
                        this.http,
                        required(entry.repository()),
                        List.of(required(entry.asset())),
                        credential(Credentials.Service.GITHUB, entry, null),
                        entry.preReleases(),
                        this.signatures,
                        this.gameVersion);
            case URL -> {
                PluginEntry.Link direct = required(entry.link());
                yield new UrlSource(
                        this.http,
                        direct.url(),
                        direct.checksumUrl(),
                        direct.checksum(),
                        direct.requireChecksum(),
                        credential(Credentials.Service.URL, entry, direct.url()),
                        downloadName(entry.plugin(), direct.url()));
            }
            case GEYSERMC -> new GeyserMcSource(this.http, required(entry.project()), installedJar);
            case NONE -> new ManualSource(required(entry.page()));
        };
    }

    private @Nullable Credential credential(Credentials.Service service, PluginEntry entry, @Nullable URI link) {
        return this.credentials.forSource(service, entry.secret(), link).orElse(null);
    }

    /** The file name of the link if it is a plain jar name, else the plugin name with {@code .jar}. */
    static String downloadName(String plugin, URI url) {
        String path = url.getPath() == null ? "" : url.getPath();
        return jarName(plugin, path.substring(path.lastIndexOf(PATH_SEPARATOR) + 1));
    }

    /** {@code name} if it is a plain jar name, else the plugin name with {@code .jar}. */
    static String jarName(String plugin, String name) {
        if (PluginEntry.FILE_NAME.matcher(name).matches()) return name;
        return UNSAFE_FILE_CHARACTERS.matcher(plugin).replaceAll("_") + JAR;
    }

    private static <T> T required(@Nullable T value) {
        if (value == null) throw new IllegalStateException("Checked in PluginEntry.of(...)");
        return value;
    }
}
