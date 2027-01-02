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
package de.datenente.cyberente.updater.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.updater.Candidate;
import de.datenente.cyberente.updater.Checksum;
import de.datenente.cyberente.updater.FileInstaller;
import de.datenente.cyberente.updater.HashAlgorithm;
import de.datenente.cyberente.updater.InstallOutcome;
import de.datenente.cyberente.updater.Installed;
import de.datenente.cyberente.updater.MessageLine;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.UpdateCandidates;
import de.datenente.cyberente.updater.UpdateHttp;
import de.datenente.cyberente.updater.UpdateRequest;
import de.datenente.cyberente.updater.UpdateStatus;
import de.datenente.cyberente.updater.Version;
import de.datenente.cyberente.updater.signature.ReleaseSignatures;
import de.datenente.cyberente.updater.signature.TestSigner;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResourcePackTargetTest {

    static final Logger LOGGER = Logger.getLogger(ResourcePackTargetTest.class.getName());
    static final String BASE =
            "https://github.com/CyberDuckSpace/minecraft-cyberente-resource-pack/releases/download/v3.0.2/";
    static final byte[] ZIP = "java zip".getBytes(StandardCharsets.UTF_8);
    static final byte[] MCPACK = "bedrock pack".getBytes(StandardCharsets.UTF_8);
    static final byte[] MAPPINGS = "{}".getBytes(StandardCharsets.UTF_8);
    static final byte[] FORMS = "forms".getBytes(StandardCharsets.UTF_8);
    static final byte[] BLOCK_MAPPINGS = "{\"blocks\":{}}".getBytes(StandardCharsets.UTF_8);

    /** Answers from a map instead of the network. */
    static final class Http implements UpdateHttp {
        final Map<URI, byte[]> answers = new HashMap<>();

        @Override
        public String text(UpdateRequest request, long maxBytes) {
            return new String(this.answers.get(request.uri()), StandardCharsets.UTF_8);
        }

        @Override
        public void download(UpdateRequest request, Path target, long maxBytes) throws IOException {
            byte[] body = this.answers.get(request.uri());
            if (body == null) throw new IOException("HTTP 404 for " + request.uri());
            Files.write(target, body);
        }
    }

    /** Remembers the active pack in memory. */
    static final class Store implements ActivePackStore {
        ActivePack pack;

        @Override
        public Optional<ActivePack> activePack() {
            return Optional.ofNullable(this.pack);
        }

        @Override
        public void activate(ActivePack pack) {
            this.pack = pack;
        }
    }

    @TempDir
    Path folder;

    Http http;
    Store store;
    Path geyser;

    @BeforeEach
    void setUp() {
        this.http = new Http();
        this.store = new Store();
        this.geyser = this.folder.resolve("Geyser-Spigot");
        this.http.answers.put(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), ZIP);
        this.http.answers.put(URI.create(BASE + ResourcePackTarget.BEDROCK_PACK), MCPACK);
        this.http.answers.put(URI.create(BASE + ResourcePackTarget.MAPPINGS), MAPPINGS);
        this.http.answers.put(URI.create(BASE + ResourcePackTarget.BLOCK_MAPPINGS), BLOCK_MAPPINGS);
        this.http.answers.put(URI.create(BASE + ResourcePackTarget.FORMS_PACK), FORMS);
    }

    ResourcePackTarget target() {
        return target(true, true);
    }

    ResourcePackTarget target(boolean autoJava, boolean autoBedrock) {
        return target(autoJava, autoBedrock, false, 3);
    }

    ResourcePackTarget target(boolean autoJava, boolean autoBedrock, boolean majorUpdates, int coreMajor) {
        ResourcePackSettings settings = new ResourcePackSettings(
                true,
                "CyberDuckSpace/minecraft-cyberente-resource-pack",
                PreReleases.NONE,
                majorUpdates,
                false,
                new ResourcePackSettings.Java(true, autoJava, false),
                new ResourcePackSettings.Bedrock(true, autoBedrock, this.geyser));
        FileInstaller installer = new FileInstaller(LOGGER, this.http, this.folder.resolve("backup"));
        return new ResourcePackTarget(
                LOGGER,
                settings,
                this.http,
                new ReleaseSignatures(List.of()),
                installer,
                this.store,
                this.folder,
                coreMajor,
                "26.3");
    }

    static String hex(String algorithm, byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static Candidate.Artifact file(String name, byte[] content, boolean sha256) {
        List<Checksum> checksums = new ArrayList<>();
        checksums.add(new Checksum(HashAlgorithm.SHA1, hex("SHA-1", content)));
        if (sha256) checksums.add(new Checksum(HashAlgorithm.SHA256, hex("SHA-256", content)));
        return new Candidate.Artifact(name, URI.create(BASE + name), checksums);
    }

    static Candidate release(boolean sha256) {
        return new Candidate(
                "3.0.2",
                Version.of(3, 0, 2),
                URI.create("https://github.com/CyberDuckSpace/minecraft-cyberente-resource-pack/releases/tag/v3.0.2"),
                List.of(
                        file(ResourcePackTarget.JAVA_ZIP, ZIP, sha256),
                        file(ResourcePackTarget.BEDROCK_PACK, MCPACK, sha256),
                        file(ResourcePackTarget.MAPPINGS, MAPPINGS, sha256),
                        file(ResourcePackTarget.BLOCK_MAPPINGS, BLOCK_MAPPINGS, sha256),
                        file(ResourcePackTarget.FORMS_PACK, FORMS, sha256)));
    }

    @Test
    void aNewerPackOfAnOlderMajorIsReportedButNeverInstallable() {
        this.store.pack = new ActivePack(URI.create(BASE + "old.zip"), hex("SHA-1", MAPPINGS), "3.0.1");
        for (boolean majorUpdates : List.of(true, false)) {
            ResourcePackTarget target = target(true, false, majorUpdates, 4);
            Installed installed = target.installed();
            UpdateCandidates offered =
                    target.withChangedJavaPack(UpdateCandidates.select(installed, List.of(release(true))));
            assertNull(offered.compatible());
            assertNull(offered.major());
            MessageLine row = UpdateStatus.initial(target, installed)
                    .checked(installed, offered)
                    .row();
            assertEquals("3.0.2", row.values().get(2));
            assertEquals(
                    MessageLine.of("updater.state.incompatible"), row.values().get(3));
        }
    }

    @Test
    void javaIsActivatedWithSha1AndBedrockNeedsSha256() throws IOException {
        Files.createDirectories(this.geyser);
        ResourcePackTarget target = target();
        assertTrue(target.verifiable(release(false)));
        InstallOutcome outcome = target.install(release(false));
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertFalse(outcome.restartNeeded());
        assertEquals("3.0.2", this.store.pack.version());
        assertEquals(hex("SHA-1", ZIP), this.store.pack.sha1());
        assertTrue(outcome.notes().contains(MessageLine.of("updater.pack.bedrock-no-checksum", "3.0.2")));
        assertFalse(Files.exists(this.geyser.resolve("packs")));
        // Java is done, Bedrock still lacks SHA-256: nothing left that may be installed
        assertFalse(target.verifiable(release(false)));
    }

    @Test
    void bedrockFilesGoToGeyserWithBackup() throws IOException {
        Path oldMappings = this.geyser.resolve("custom_mappings").resolve(ResourcePackTarget.MAPPINGS);
        Files.createDirectories(oldMappings.getParent());
        Files.writeString(oldMappings, "alt", StandardCharsets.UTF_8);
        InstallOutcome outcome = target().install(release(true));
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertTrue(outcome.restartNeeded());
        assertEquals(
                "bedrock pack",
                Files.readString(this.geyser.resolve("packs").resolve(ResourcePackTarget.BEDROCK_PACK)));
        assertEquals("{}", Files.readString(oldMappings));
        assertEquals("alt", Files.readString(this.folder.resolve("backup").resolve("geyser_mappings-unknown.json")));
    }

    /** CyberEnte up to 3.10.9 installed the same pack without the blocks. */
    @Test
    void missingBlockMappingsAreInstalledLater() throws IOException {
        Files.createDirectories(this.geyser);
        ResourcePackTarget target = target();
        target.install(release(true));
        Path blocks = this.geyser.resolve("custom_mappings").resolve(ResourcePackTarget.BLOCK_MAPPINGS);
        assertEquals("{\"blocks\":{}}", Files.readString(blocks));
        assertTrue(target.hasAllFiles());

        Files.delete(blocks);

        assertNull(target.installed().version());
        assertTrue(target.verifiable(release(true)));
        assertTrue(target.install(release(true)).restartNeeded());
        assertTrue(Files.exists(blocks));
    }

    /** Geyser gives everything in its folder to all players, but forms only change while an admin wants it. */
    @Test
    void thePackForFormsStaysOutOfTheFolderOfGeyser() throws IOException {
        Files.createDirectories(this.geyser);
        ResourcePackTarget target = target();
        target.install(release(true));
        Path forms = ResourcePackTarget.formsPack(this.folder);
        assertEquals("forms", Files.readString(forms));
        assertFalse(Files.exists(this.geyser.resolve("packs").resolve(ResourcePackTarget.FORMS_PACK)));

        // Core before 5.1.0 installed the same version without it
        Files.delete(forms);
        assertNull(target.installed().version());
        assertTrue(target.verifiable(release(true)));
        target.install(release(true));
        assertTrue(Files.exists(forms));
    }

    @Test
    void automaticInstallOnlyTouchesTheAutoParts() throws IOException {
        Files.createDirectories(this.geyser);
        ResourcePackTarget javaOnly = target(true, false);
        assertTrue(javaOnly.autoUpdate());
        assertEquals("ResourcePack (Java)", javaOnly.autoUpdateText());
        InstallOutcome outcome = javaOnly.installAutomatically(release(true));
        assertEquals("3.0.2", this.store.pack.version());
        assertFalse(outcome.restartNeeded());
        assertFalse(Files.exists(this.geyser.resolve("packs")));
        // The command still installs both parts
        assertTrue(javaOnly.install(release(true)).restartNeeded());
        assertTrue(Files.exists(this.geyser.resolve("packs").resolve(ResourcePackTarget.BEDROCK_PACK)));
        assertFalse(target(false, false).autoUpdate());
    }

    @Test
    void withoutGeyserOnlyJava() throws IOException {
        InstallOutcome outcome = target().install(release(true));
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertFalse(outcome.restartNeeded());
        assertTrue(outcome.notes().contains(MessageLine.of("updater.pack.no-geyser", this.geyser)));
    }

    @Test
    void installedTakesTheOldestPart() {
        assertEquals(Installed.NOTHING, new Installed(Installed.NOTHING, null, 3).text());
        assertNull(ResourcePackTarget.oldest(new ArrayList<>(java.util.Arrays.asList(Version.of(3, 0, 2), null))));
        assertEquals(Version.of(3, 0, 1), ResourcePackTarget.oldest(List.of(Version.of(3, 0, 2), Version.of(3, 0, 1))));
        this.store.pack = new ActivePack(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), hex("SHA-1", ZIP), "3.0.2");
        Installed installed = target().installed();
        assertEquals("Java 3.0.2", installed.text());
        assertEquals(Version.of(3, 0, 2), installed.version());
        assertEquals(3, installed.compatibleMajor());
    }

    @Test
    void detailsCompareTheSha1() {
        ResourcePackTarget target = target();
        UpdateCandidates offered = new UpdateCandidates(null, null, release(false));
        assertEquals(List.of(MessageLine.of("updater.pack.java-none")), target.details(offered));
        this.store.pack = new ActivePack(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), hex("SHA-1", ZIP), "3.0.2");
        MessageLine line = target.details(offered).getFirst();
        assertEquals(MessageLine.of("updater.pack.sha1-match"), line.values().get(4));
        this.store.pack = new ActivePack(URI.create(BASE), "e".repeat(40), "3.0.2");
        assertEquals(
                MessageLine.of("updater.pack.sha1-mismatch"),
                target.details(offered).getFirst().values().get(4));
    }

    @Test
    void sameVersionWithOtherSha1IsAnUpdate() throws IOException {
        ResourcePackTarget target = target();
        this.store.pack = new ActivePack(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), "a".repeat(40), "3.0.2");
        UpdateCandidates none = new UpdateCandidates(null, null, release(false));

        UpdateCandidates changed = target.withChangedJavaPack(none);

        assertEquals("3.0.2", changed.compatible().versionText());
        assertTrue(target.javaNeeded(release(false)));
        // same SHA-1: nothing to do
        this.store.pack = new ActivePack(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), hex("SHA-1", ZIP), "3.0.2");
        assertEquals(none, target.withChangedJavaPack(none));
        assertFalse(target.javaNeeded(release(false)));
    }

    /** The SHA-1 is in the description, which nobody signs: a new zip under the same version needs the signature too. */
    @Test
    void aZipUploadedAgainNeedsTheSignature() throws IOException {
        String repository = "CyberDuckSpace/minecraft-cyberente-resource-pack";
        TestSigner signer = new TestSigner();
        ResourcePackSettings settings = new ResourcePackSettings(
                true,
                repository,
                PreReleases.NONE,
                true,
                true,
                new ResourcePackSettings.Java(true, true, false),
                new ResourcePackSettings.Bedrock(false, false, this.geyser));
        ResourcePackTarget target = new ResourcePackTarget(
                LOGGER,
                settings,
                this.http,
                new ReleaseSignatures(List.of(signer.publicKey())),
                new FileInstaller(LOGGER, this.http, this.folder.resolve("backup")),
                this.store,
                this.folder,
                3,
                "26.3");
        List<String> files = new ArrayList<>(List.of(ResourcePackTarget.JAVA_ZIP));
        files.addAll(ResourcePackTarget.BACKUP_FILES);
        StringBuilder sums = new StringBuilder();
        for (String file : files) {
            sums.append(hex("SHA-256", this.http.answers.get(URI.create(BASE + file))))
                    .append("  ")
                    .append(file)
                    .append('\n');
        }
        files.addAll(List.of("SHA256SUMS.txt", "SHA256SUMS.txt.sig"));
        String assets = String.join(
                ",",
                files.stream()
                        .map(file -> "{\"name\": \"" + file + "\", \"browser_download_url\": \"" + BASE + file + "\"}")
                        .toList());
        String release = "[{\"tag_name\": \"v3.0.2\", \"html_url\": \"https://github.com/x\", \"body\": \"| `"
                + ResourcePackTarget.JAVA_ZIP + "` | `" + hex("SHA-1", ZIP) + "` |\", \"assets\": [" + assets + "]}]";
        put("https://api.github.com/repos/" + repository + "/releases?per_page=30", release);
        put(BASE + "SHA256SUMS.txt", sums.toString());
        this.store.pack = new ActivePack(URI.create(BASE + ResourcePackTarget.JAVA_ZIP), "a".repeat(40), "3.0.2");

        put(BASE + "SHA256SUMS.txt.sig", signer.sign(repository, "v3.0.1", sums.toString()));
        assertEquals(UpdateStatus.State.NO_SIGNATURE, check(target).state());

        put(BASE + "SHA256SUMS.txt.sig", signer.sign(repository, "v3.0.2", sums.toString()));
        UpdateStatus signed = check(target);
        assertEquals(UpdateStatus.State.INSTALLABLE, signed.state());
        target.install(signed.candidates().compatible());
        assertEquals(hex("SHA-1", ZIP), this.store.pack.sha1());
    }

    private void put(String link, String text) {
        this.http.answers.put(URI.create(link), text.getBytes(StandardCharsets.UTF_8));
    }

    private static UpdateStatus check(ResourcePackTarget target) throws IOException {
        Installed installed = target.installed();
        return UpdateStatus.initial(target, installed)
                .checked(installed, target.source().check(installed));
    }
}
