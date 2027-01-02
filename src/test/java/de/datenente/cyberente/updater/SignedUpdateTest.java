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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import de.datenente.cyberente.restart.AutoRestartSettings;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.signature.ReleaseKeys;
import de.datenente.cyberente.updater.signature.ReleaseSignatures;
import de.datenente.cyberente.updater.signature.SignatureStatus;
import de.datenente.cyberente.updater.signature.TestSigner;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** From the release on GitHub to the jar in the update folder, with and without {@code requireSignature}. */
class SignedUpdateTest {

    private static final String REPOSITORY = UpdateTargets.PLUGIN_REPOSITORY;
    private static final String JAR = UpdateTargets.PLUGIN_ASSET;
    private static final String TAG = "v5.4.0";
    private static final byte[] NEW_JAR = "new".getBytes(StandardCharsets.UTF_8);
    private static final byte[] OLD_JAR = "old".getBytes(StandardCharsets.UTF_8);
    private static final String SUMS = sums(JAR);

    private final TestSigner signer = new TestSigner();
    private final FakeHttp http = new FakeHttp();

    @TempDir
    Path folder;

    private Path running;
    private Path installed;

    @BeforeEach
    void setUp() throws IOException {
        this.running = this.folder.resolve("plugins").resolve(JAR);
        this.installed = this.folder.resolve("plugins/update").resolve(JAR);
        Files.createDirectories(this.running.getParent());
        Files.write(this.running, OLD_JAR);
    }

    private static String sums(String file) {
        return HexFormat.of().formatHex(HashAlgorithm.SHA256.digest().digest(NEW_JAR)) + "  " + file + "\n";
    }

    private static URI link(String file) {
        return URI.create("https://github.com/" + REPOSITORY + "/releases/download/" + TAG + "/" + file);
    }

    /** A release with the jar and the given files; {@code null} = without it. */
    private void release(String sums, String signature) {
        StringBuilder assets = new StringBuilder(asset(JAR));
        this.http.put(link(JAR), NEW_JAR);
        if (sums != null) {
            assets.append(',').append(asset(Checksums.FILE_NAME));
            this.http.put(link(Checksums.FILE_NAME), sums);
        }
        if (signature != null) {
            assets.append(',').append(asset(ReleaseSignatures.FILE_NAME));
            this.http.put(link(ReleaseSignatures.FILE_NAME), signature);
        }
        this.http.put(
                URI.create(GitHubSource.API + REPOSITORY + "/releases?per_page=" + GitHubSource.RELEASES_PER_PAGE),
                "[{\"tag_name\": \"" + TAG + "\", \"html_url\": \"https://github.com/" + REPOSITORY
                        + "\", \"assets\": [" + assets + "]}]");
    }

    private static String asset(String name) {
        return "{\"name\": \"" + name + "\", \"browser_download_url\": \"" + link(name) + "\"}";
    }

    private PluginTarget target(boolean requireSignature, boolean requireChecksum, List<String> keys) {
        Logger logger = Logger.getLogger(SignedUpdateTest.class.getName());
        return new PluginTarget(
                "CyberEnte",
                Installed.plugin("5.3.4", Version.of(5, 3, 4)),
                new GitHubSource(
                        this.http, REPOSITORY, List.of(JAR), null, PreReleases.NONE, new ReleaseSignatures(keys), null),
                true,
                null,
                this.running,
                this.installed.getParent(),
                new FileInstaller(logger, this.http, this.folder.resolve("backup")),
                requireChecksum,
                requireSignature);
    }

    /** Runs like the check of the server with {@code autoUpdate}. */
    private UpdateStatus update(PluginTarget target) {
        Updater updater = UpdaterTest.updater(
                this.folder, mock(TaskScheduler.class), AutoRestartSettings.OFF, new CriticalWork(), target);
        updater.runAutomatically(true);
        return updater.runs.currentStatuses().getFirst();
    }

    private UpdateStatus strict() {
        return update(target(true, true, List.of(this.signer.publicKey())));
    }

    private UpdateStatus lenient() {
        return update(target(false, true, List.of(this.signer.publicKey())));
    }

    private void isRefused(UpdateStatus status, SignatureStatus reason) throws IOException {
        assertEquals(UpdateStatus.State.NO_SIGNATURE, status.state());
        assertEquals(reason, status.signatureProblem().orElseThrow());
        assertFalse(Files.exists(this.installed));
        assertArrayEquals(OLD_JAR, Files.readAllBytes(this.running));
        assertFalse(this.http.requests().contains(link(JAR)), "it was downloaded");
        // OPs see it on join, and the command says why
        assertTrue(status.isPending());
        assertEquals(
                MessageLine.of("updater.status.no-signature"),
                status.suggestion().values().get(3));
        assertEquals(
                List.of(MessageLine.of(
                        "updater.install.no-signature", "CyberEnte", "5.4.0", MessageLine.of(reason.messageKey()))),
                UpdateReport.notInstalled(status, true));
    }

    private void isInstalled(UpdateStatus status) throws IOException {
        assertEquals(UpdateStatus.State.READY, status.state());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.installed));
    }

    @Test
    void aSignedReleaseIsInstalled() throws IOException {
        release(SUMS, this.signer.sign(REPOSITORY, TAG, SUMS));
        UpdateStatus status = strict();
        isInstalled(status);
        assertTrue(status.signatureProblem().isEmpty());
    }

    @Test
    void withoutASignatureOnlyTheLenientEntryInstalls() throws IOException {
        release(SUMS, null);
        isRefused(strict(), SignatureStatus.MISSING);
        UpdateStatus status = lenient();
        isInstalled(status);
        assertEquals(SignatureStatus.MISSING, status.signatureProblem().orElseThrow());
        assertEquals(
                MessageLine.of("updater.row.signature", MessageLine.of("updater.signature.missing")),
                status.notes().getFirst());
    }

    /** Releases from before there was a key are like this. */
    @Test
    void theKeyOfThisCoreLeavesUnsignedReleasesInstallable() throws IOException {
        release(SUMS, null);
        isRefused(update(target(true, true, ReleaseKeys.TRUSTED)), SignatureStatus.MISSING);
        UpdateStatus status = update(target(false, true, ReleaseKeys.TRUSTED));
        isInstalled(status);
        assertEquals(SignatureStatus.MISSING, status.signatureProblem().orElseThrow());
    }

    @Test
    void aSignatureOfAnOldReleaseIsRefused() throws IOException {
        release(SUMS, this.signer.sign(REPOSITORY, "v5.3.0", SUMS));
        isRefused(strict(), SignatureStatus.INVALID);
    }

    @Test
    void aSignatureOfAnotherPluginIsRefused() throws IOException {
        release(SUMS, this.signer.sign(UpdateTargets.CORE_REPOSITORY, TAG, SUMS));
        isRefused(strict(), SignatureStatus.INVALID);
    }

    @Test
    void aForeignKeyIsRefused() throws IOException {
        release(SUMS, new TestSigner().sign(REPOSITORY, TAG, SUMS));
        isRefused(strict(), SignatureStatus.UNKNOWN_KEY);
        isInstalled(lenient());
    }

    /** {@code requireChecksum: false} must not be a way around the signature. */
    @Test
    void aJarThatIsNotInTheSignedChecksumsIsRefused() throws IOException {
        String others = sums("Other.jar");
        release(others, this.signer.sign(REPOSITORY, TAG, others));
        isRefused(update(target(true, false, List.of(this.signer.publicKey()))), SignatureStatus.INVALID);
        release(null, null);
        isRefused(update(target(true, false, List.of(this.signer.publicKey()))), SignatureStatus.MISSING);
    }

    @Test
    void withoutAKeyInCoreEverythingIsAsBefore() throws IOException {
        release(SUMS, "rubbish");
        UpdateStatus status = update(target(true, true, List.of()));
        isInstalled(status);
        assertTrue(status.signatureProblem().isEmpty());
        assertFalse(this.http.requests().contains(link(ReleaseSignatures.FILE_NAME)));
    }

    /** Switched on for a plugin we do not sign: better no update than one nobody vouched for. */
    @Test
    void anotherSourceIsRefusedOnlyIfAskedFor() {
        Candidate plugin = Candidates.strict("5.4.0", Candidates.sha256());
        for (boolean required : List.of(true, false)) {
            UpdateTarget target = target(required, true, List.of(this.signer.publicKey()));
            UpdateStatus status = UpdateStatus.initial(target, target.installed())
                    .checked(target.installed(), new UpdateCandidates(plugin, null, plugin));
            assertEquals(required ? UpdateStatus.State.NO_SIGNATURE : UpdateStatus.State.INSTALLABLE, status.state());
            assertEquals(required, status.signatureProblem().isPresent());
        }
    }
}
