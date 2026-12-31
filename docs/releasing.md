# Releasing ConfigTrace

Two GitHub Actions workflows handle builds and releases:

| Workflow | Runs on | Does |
|---|---|---|
| `.github/workflows/build.yml` | Every push to `main` and every pull request | Tests, builds the plugin ZIP (downloadable from the run), runs the Plugin Verifier |
| `.github/workflows/release.yml` | A GitHub Release being published | Tests, verifies, signs and uploads to the JetBrains Marketplace, then attaches the signed ZIP to the release |

The version comes from the release tag. `gradle.properties` keeps a `-SNAPSHOT` of the next version (now `0.1.2-SNAPSHOT`) for local builds.

| Tag | Plugin version | Marketplace channel |
|---|---|---|
| `v0.1.0` | `0.1.0` | Stable (default) |
| `v0.2.0-beta.1` | `0.2.0-beta.1` | `beta` |
| `v0.2.0-eap.3` | `0.2.0-eap.3` | `eap` |

## Before the first release (one time)

The Marketplace accepts automated uploads only for plugins that already exist there, so the first version is uploaded by hand. Do these steps in order.

### 1. Check the plugin ID and name

The plugin ID in `plugin.xml` is `io.github.pavanraotk.configtrace`. It is based on the GitHub account, so no domain is needed, and it **can never be changed after the first upload**. The name shown on the Marketplace comes from `<name>`, and the vendor from `<vendor>`.

### 2. Create a signing certificate

Marketplace plugins should be signed, and every version should be signed with the same key. Create a private key and a self-signed certificate on your own machine, in a folder git ignores. `private/` is listed in `.gitignore`, and `*.pem`, `*.crt` and `*.key` are ignored everywhere as a second safeguard:

```sh
mkdir -p private/signing && cd private/signing
openssl genpkey -aes-256-cbc -algorithm RSA -out private.pem -pkeyopt rsa_keygen_bits:4096
openssl req -key private.pem -new -x509 -days 3650 -out chain.crt
cd ../..
```

The `genpkey` command asks for a password: that is `PRIVATE_KEY_PASSWORD`. Store it in a password manager (on macOS, the built-in Passwords app works). Keep a backup copy of `private.pem` and `chain.crt` outside the repository, for example in cloud storage or on a USB stick: the key is encrypted with the password, so keep the two apart. A git-ignored folder is the only local copy, and `git clean -fdx` deletes it. Losing the key means later versions are signed with a different key.

### 3. Build and sign the first version

From the repository root (the quotes keep the password out of shell expansion; type your own):

```sh
export CERTIFICATE_CHAIN="$(cat private/signing/chain.crt)"
export PRIVATE_KEY="$(cat private/signing/private.pem)"
export PRIVATE_KEY_PASSWORD='your key password'
./gradlew :intellij-plugin:signPlugin -Pversion=0.1.0
```

The signed ZIP is `intellij-plugin/build/distributions/ConfigTrace-0.1.0-signed.zip`. Install it once in your own IntelliJ IDEA 2025.3 or newer (**Settings → Plugins → ⚙ → Install Plugin from Disk…**) as a last check.

### 4. Upload it by hand

Sign in at <https://plugins.jetbrains.com>, choose **Upload plugin** and upload the signed ZIP. Fill in the license (Apache 2.0), the source code link and the tags. JetBrains reviews new plugins by hand, which can take a few working days.

### 5. Create a Marketplace token

At <https://plugins.jetbrains.com/author/me/tokens>, create a permanent token. This is `PUBLISH_TOKEN`.

### 6. Add the GitHub secrets

In the repository, go to **Settings → Environments → New environment** and create `jetbrains-marketplace`. Add these as environment secrets:

| Secret | Value |
|---|---|
| `PUBLISH_TOKEN` | The Marketplace token |
| `CERTIFICATE_CHAIN` | Full contents of `chain.crt`, including the `BEGIN`/`END` lines |
| `PRIVATE_KEY` | Full contents of `private.pem`, including the `BEGIN`/`END` lines |
| `PRIVATE_KEY_PASSWORD` | The key's password |

Optionally, add yourself under **Required reviewers** on the environment, so every publish waits for your approval.

### 7. Tag the first version on GitHub

Draft a GitHub Release with tag `v0.1.0` on the commit you uploaded and publish it. The Marketplace already has 0.1.0, so the workflow's upload step fails on the duplicate version; everything before it (tests, verification, signing with the secrets) is still checked. Upload the signed ZIP from step 3 to the release by hand. From `v0.1.1` on, releases are fully automatic.

## Each release

1. Add a section for the new version at the top of `<change-notes>` in `intellij-plugin/src/main/resources/META-INF/plugin.xml`, commit and push. The Marketplace shows these notes on the plugin page and in the IDE's update dialog. Add the same version to `CHANGELOG.md`.
2. Make sure the Build workflow is green on `main`.
3. On GitHub, go to **Releases → Draft a new release**, create a tag such as `v0.1.1` on `main`, write the release notes, then choose **Publish release**.
4. Watch the **Release** workflow. When it finishes, the version is uploaded to the Marketplace (pending JetBrains' review) and the signed ZIP is attached to the release.

If the workflow fails before the **Sign and publish** step, nothing has reached the Marketplace. Fix the problem, delete the release and its tag, and publish again. A version number can be uploaded to the Marketplace only once, so if publishing itself succeeded, release the fix as the next version.

## Try signing locally

To check signing without publishing, set the three signing variables and run:

```sh
./gradlew :intellij-plugin:signPlugin -Pversion=0.1.0
```

The signed ZIP appears as `intellij-plugin/build/distributions/ConfigTrace-0.1.0-signed.zip`.
