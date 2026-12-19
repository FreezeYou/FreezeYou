# Android releases

Push a new protected version tag to `FreezeYou/FreezeYou` to run
[Android release](workflows/release.yml). GitHub builds the tagged commit,
signs and verifies the APKs, generates release notes and publishes the release
after uploading all eight files. There is no need to create a release first.
[Android CI](workflows/android.yml) still tests and builds debug APKs separately.

## One-time setup on GitHub

Set up the protections **before adding the signing key**. A workflow runs from
the tagged commit. Anyone who can tag arbitrary code could change that workflow
to read the key. Only tag commits you have reviewed, including all workflow changes.

1. Under **Settings → Rules → Rulesets**, create an **active tag ruleset**.
   Include both `V*` and `v*`. Turn on **Restrict creations**, **Restrict updates**
   and **Restrict deletions**. Give bypass access only to trusted release
   maintainers. For stricter immutability, put the update and deletion rules in
   a separate ruleset without those bypasses. Protect `master` and review changes
   to `.github/workflows/`. The workflow checks GitHub's protected-ref flag.
   That flag alone cannot tell which restrictions you enabled.
2. Under **Settings → Environments**, create **`release`**. Choose **Selected
   branches and tags** under **Deployment branches and tags**. Add two rules of
   type **Tag**, one for `V*` and one for `v*`. Leave branch access disabled.
   For fully automatic publishing, omit required reviewers. For an independent
   signing check, add a required reviewer and prevent self-review. Signing will
   then wait for approval. Review the tagged commit before approving.
3. Under **Settings → Actions → General**, allow GitHub-hosted runners and the
   actions used in the workflow, including `android-actions/setup-android`.
   Keep the default token read-only. Only the signing and publishing job requests
   `contents: write` on the automatic `GITHUB_TOKEN`. No personal token is needed.
4. In **Environments → release → Environment secrets**, add all four secrets
   below. Use the original GitHub release signing key (**SIGNATURE P**) so users
   can upgrade existing installations. Keep the keystore outside the checkout
   and retain a secure backup.

| Environment secret | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64 of the existing binary keystore, on one line |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Release key alias inside the keystore |
| `RELEASE_KEY_PASSWORD` | Key password, even if it matches the store password |

Remove any duplicate repository secrets or organization grants of these credentials.
The environment restrictions apply only to secrets stored in that environment.
Keep the keystore, its Base64 text and passwords out of Git, logs and chat.

### Set the secrets from PowerShell

With an authenticated [GitHub CLI](https://cli.github.com/manual/gh_secret_set)
and the environment already protected, run the following locally. Replace the
example path. The pipeline sends the encoded keystore directly to the CLI.
Enter the other values at its prompts. Base64 is reversible and the encoded
value must fit GitHub's 48 KB secret limit.

```powershell
$repo = 'FreezeYou/FreezeYou'
$keystore = 'C:\private\freezeyou-release.keystore'
[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore)) |
  gh secret set RELEASE_KEYSTORE_BASE64 --env release --repo $repo
gh secret set RELEASE_STORE_PASSWORD --env release --repo $repo
gh secret set RELEASE_KEY_ALIAS --env release --repo $repo
gh secret set RELEASE_KEY_PASSWORD --env release --repo $repo
```

See GitHub's [ruleset options](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets)
and [environment protections](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments).

## Publish from a tag

1. Merge the workflow, review the release commit, and check that Android CI passed.
   Set `versionCode` and `versionName` in `app/build.gradle` before tagging.
   The workflow uses those values unchanged. The tag determines prerelease status.
2. Choose a new version tag. Start with `V` or `v`, then two or three numeric
   components. An optional hyphenated suffix marks a prerelease. A final
   parenthesized number must match the APK's `versionCode`.

   | Example tag | Result |
   | --- | --- |
   | `V12.0(157)` or `v12.0.0` | Stable release |
   | `V12.0-pre1(157)` or `v12.0.0-rc.1` | Prerelease |

3. From the reviewed commit, push just that tag. This PowerShell example assumes
   version code 157. A real push starts publication.

   ```powershell
   $tag = 'V12.0(157)'
   git tag -a $tag -m $tag
   git push origin "refs/tags/$tag"
   ```

4. Watch [Android release](https://github.com/FreezeYou/FreezeYou/actions/workflows/release.yml).
   Approve the `release` environment if configured. The publishing step checks
   that the tag still resolves to the built commit. It leaves any existing release
   or draft for the tag unchanged. For a new release,
   [`gh release create`](https://cli.github.com/manual/gh_release_create) stages
   the files in a draft and publishes after upload, including when immutable
   releases are enabled.

## Downloads and signing

| APK | Supported architectures |
| --- | --- |
| `app-universal-release.apk` | Both supported 64-bit architectures |
| `app-arm64-v8a-release.apk` | 64-bit ARM |
| `app-x86_64-release.apk` | 64-bit x86 |
| `app-release.apk` | Identical copy of the universal APK for existing download links |

Each APK has a corresponding `.apk.sha256` file. To check a download, put the APK
and checksum in the same directory and run `sha256sum --check app-release.apk.sha256`.
The universal APK omits 32-bit ABIs because MMKV 2.x only supports 64-bit ABIs here.

The read-only build job runs Gradle without signing secrets. It uploads three
unsigned APKs as one Actions artifact retained for seven days. A separate
GitHub-hosted runner downloads that artifact by ID and checks its digest, file
alignment, application ID and optional version code. It never checks out the
project, runs Gradle or restores build caches. Only the signing step receives
the four secrets. Its temporary keystore has restricted permissions and is
removed on step exit. Verification and upload run separately. The APKs contain
the public signing certificate. Only the four named APKs and checksums go to
GitHub Releases.

## Retries and existing releases

- After a failed tag run, fix the cause and use **Re-run failed jobs**. If the
  unsigned artifact has expired, re-run all jobs. Avoid moving a release tag.
- If a draft remains after an interrupted upload, inspect it first. Use the
  manual workflow below to fill in its assets, then publish it yourself.
- For compatibility, a maintainer publishing a mutable release or prerelease
  without `app-release.apk` also triggers an upload. This path leaves existing
  files intact and the release may be visible before the upload completes.
  Releases created by the workflow's `GITHUB_TOKEN` do not trigger another run.
- To explicitly **replace** the eight files on an existing mutable release or
  draft, run `gh workflow run release.yml --repo FreezeYou/FreezeYou --ref 'V12.0(157)'`
  with the actual protected tag. The tag itself is the workflow ref. Branch
  dispatches are skipped. The manual run uses `--clobber`, preserves the title,
  notes and unrelated assets, and leaves drafts unpublished. Immutable releases
  cannot be changed after publication.

Keep the workflow's JDK aligned with `gradle/gradle-daemon-jvm.properties` and
the SDK and build tools aligned with `app/build.gradle`.
