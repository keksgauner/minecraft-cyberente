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

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Releases of a GitHub repository (REST API, no token). Drafts are skipped, pre-releases and tags with a suffix too
 * unless the entry has {@code preReleases}; the order is the version in the tag. Checksums: SHA-256 from {@code SHA256SUMS.txt} (only fetched for the
 * compatible version; without it a plugin is not installable) and the SHA-1 the release workflows write into the
 * description (enough for the Java resource pack).
 */
public final class GitHubSource implements UpdateSource {

    static final String API = "https://api.github.com/repos/";

    /** Tags start with {@code v} ({@code v3.1.0}). */
    static final String TAG_PREFIX = "v";

    /** Releases per request; enough to find the newest of the current and the next major version. */
    static final int RELEASES_PER_PAGE = 30;

    /** Largest release list accepted. */
    static final long MAX_LIST_BYTES = 2L * 1024 * 1024;

    /** Largest checksum file accepted. */
    static final long MAX_CHECKSUM_BYTES = 64L * 1024;

    /** {@code owner/name}, only characters GitHub allows. */
    public static final Pattern REPOSITORY = Pattern.compile("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+");

    final UpdateHttp http;
    final String repository;
    /** File name patterns of the release files; a release needs all of them. */
    final List<String> assetGlobs;

    /** Token for {@code api.github.com} (private repositories, higher rate limit); {@code null} = anonymous. */
    final @Nullable Credential credential;

    /** The kinds of pre-releases offered besides stable releases ({@code preReleases}). */
    final PreReleases preReleases;

    public GitHubSource(UpdateHttp http, String repository, List<String> assetGlobs) {
        this(http, repository, assetGlobs, null);
    }

    public GitHubSource(UpdateHttp http, String repository, List<String> assetGlobs, @Nullable Credential credential) {
        this(http, repository, assetGlobs, credential, PreReleases.NONE);
    }

    /**
     * @param credential with it, the release files are downloaded over the API (works for private repositories)
     * @param preReleases the kinds of pre-releases offered as well
     */
    public GitHubSource(
            UpdateHttp http,
            String repository,
            List<String> assetGlobs,
            @Nullable Credential credential,
            PreReleases preReleases) {
        if (!REPOSITORY.matcher(repository).matches()) {
            throw new IllegalArgumentException("Not a GitHub repository: " + repository);
        }
        this.http = http;
        this.repository = repository;
        this.assetGlobs = List.copyOf(assetGlobs);
        this.credential = credential;
        this.preReleases = preReleases;
    }

    public URI releasesUri() {
        return URI.create(API + this.repository + "/releases?per_page=" + RELEASES_PER_PAGE);
    }

    @Override
    public UpdateCandidates check(Installed installed) throws IOException {
        String json = this.http.text(UpdateRequest.of(releasesUri(), this.credential), MAX_LIST_BYTES);
        List<Release> releases;
        try {
            releases = ReleaseParser.parse(json);
        } catch (RuntimeException ex) {
            // Gson throws unchecked exceptions for unexpected answers (e.g. an error object)
            throw new IOException("Unexpected release list from " + releasesUri(), ex);
        }
        List<Release> offered = releases.stream()
                .filter(release -> release.isOffered(this.preReleases))
                .toList();
        List<Candidate> available = new ArrayList<>();
        for (Release release : offered) candidate(release).ifPresent(available::add);
        UpdateCandidates selected = UpdateCandidates.select(installed, available);
        Candidate compatible = selected.compatible();
        if (compatible == null) return selected;
        Optional<Release> release = offered.stream()
                .filter(candidate -> candidate.tag().equals(TAG_PREFIX + compatible.versionText())
                        || candidate.tag().equals(compatible.versionText()))
                .findFirst();
        if (release.isEmpty()) return selected;
        return selected.replace(withSha256(release.get(), compatible));
    }

    @Override
    public String describe() {
        return "GitHub " + this.repository;
    }

    /** The release as a candidate with all files and the SHA-1 from the description; empty if a file is missing. */
    Optional<Candidate> candidate(Release release) {
        Optional<Version> version = release.version();
        if (version.isEmpty()) return Optional.empty();
        List<Candidate.Artifact> files = new ArrayList<>();
        for (String glob : this.assetGlobs) {
            Optional<Release.Asset> asset = release.assetMatching(glob);
            if (asset.isEmpty()) return Optional.empty();
            List<Checksum> checksums = new ArrayList<>();
            Checksums.sha1InDescription(release.body(), asset.get().name()).ifPresent(checksums::add);
            files.add(new Candidate.Artifact(
                    asset.get().name(), asset.get().downloadUrl(), checksums, fetch(asset.get())));
        }
        return Optional.of(new Candidate(versionText(release.tag()), version.get(), release.pageUrl(), files));
    }

    /** How a release file is downloaded: with a token over the API (private repositories), else its public link. */
    UpdateRequest fetch(Release.Asset asset) {
        URI api = asset.apiUrl();
        if (this.credential == null || api == null) return UpdateRequest.of(asset.downloadUrl());
        return new UpdateRequest(api, this.credential, UpdateRequest.OCTET_STREAM);
    }

    /** The tag without the leading {@code v}. */
    static String versionText(String tag) {
        return tag.startsWith(TAG_PREFIX) ? tag.substring(TAG_PREFIX.length()) : tag;
    }

    /** Adds the SHA-256 from {@code SHA256SUMS.txt}, if the release has one. */
    Candidate withSha256(Release release, Candidate candidate) throws IOException {
        Optional<Release.Asset> sums = release.asset(Checksums.FILE_NAME);
        if (sums.isEmpty()) return candidate;
        String content = this.http.text(fetch(sums.get()), MAX_CHECKSUM_BYTES);
        List<Candidate.Artifact> files = new ArrayList<>();
        for (Candidate.Artifact file : candidate.files()) {
            files.add(file.with(Checksums.sha256(content, file.name()).stream().toList()));
        }
        return candidate.withFiles(files);
    }
}
