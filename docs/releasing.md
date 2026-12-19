# Releasing ConfigTrace

Two GitHub Actions workflows handle builds and releases:

| Workflow | Runs on | Does |
|---|---|---|
| `.github/workflows/build.yml` | Every push to `main` and every pull request | Tests, builds the plugin ZIP (downloadable from the run), runs the Plugin Verifier |
| `.github/workflows/release.yml` | A GitHub Release being published | Tests, verifies, signs and uploads to the JetBrains Marketplace, then attaches the signed ZIP to the release |

The version comes from the release tag. `gradle.properties` keeps `0.1.0-SNAPSHOT` for local builds.

| Tag | Plugin version | Marketplace channel |
|---|---|---|
| `v0.1.0` | `0.1.0` | Stable (default) |
| `v0.2.0-beta.1` | `0.2.0-beta.1` | `beta` |
| `v0.2.0-eap.3` | `0.2.0-eap.3` | `eap` |

## Before the first release (one time)

### 1. Confirm the plugin ID and name

The plugin ID in `plugin.xml` (currently `dev.configtrace`) **can never be changed after the first upload**. Confirm the name and ID first (PRD open decision #7). The vendor shown on the Marketplace comes from `<vendor>` in `plugin.xml`.

### 2. Upload the first version by hand

The Marketplace accepts automated uploads only for plugins that already exist there.

1. Build the ZIP: `./gradlew :intellij-plugin:buildPlugin -Pversion=0.1.0`.
2. Sign in at <https://plugins.jetbrains.com>, choose **Upload plugin** and upload `intellij-plugin/build/distributions/ConfigTrace-0.1.0.zip`.
3. Wait for JetBrains' review. Approval is manual and can take a few working days.

### 3. Create a signing certificate

Marketplace plugins must be signed. Create a private key and a self-signed certificate on your own machine. Keep both out of the repository.

```sh
openssl genpkey -aes-256-cbc -algorithm RSA -out private.pem -pkeyopt rsa_keygen_bits:4096
openssl req -key private.pem -new -x509 -days 3650 -out chain.crt
```

The first command asks for a password: that is `PRIVATE_KEY_PASSWORD`. Store the key, the certificate and the password in your password manager. Losing them means later versions are signed with a different key.

### 4. Create a Marketplace token

At <https://plugins.jetbrains.com/author/me/tokens>, create a permanent token. This is `PUBLISH_TOKEN`.

### 5. Add the GitHub secrets

In the repository, go to **Settings → Environments → New environment** and create `jetbrains-marketplace`. Add these as environment secrets:

| Secret | Value |
|---|---|
| `PUBLISH_TOKEN` | The Marketplace token |
| `CERTIFICATE_CHAIN` | Full contents of `chain.crt`, including the `BEGIN`/`END` lines |
| `PRIVATE_KEY` | Full contents of `private.pem`, including the `BEGIN`/`END` lines |
| `PRIVATE_KEY_PASSWORD` | The key's password |

Optionally, add yourself under **Required reviewers** on the environment, so every publish waits for your approval.

## Each release

1. Make sure the Build workflow is green on `main`.
2. On GitHub, go to **Releases → Draft a new release**, create a tag such as `v0.1.1` on `main`, write the release notes, then choose **Publish release**.
3. Watch the **Release** workflow. When it finishes, the version is uploaded to the Marketplace (pending JetBrains' review) and the signed ZIP is attached to the release.

If the workflow fails before the **Sign and publish** step, nothing has reached the Marketplace. Fix the problem, delete the release and its tag, and publish again. A version number can be uploaded to the Marketplace only once, so if publishing itself succeeded, release the fix as the next version.

## Try signing locally

To check signing without publishing, set the three signing variables and run:

```sh
./gradlew :intellij-plugin:signPlugin -Pversion=0.1.0
```

The signed ZIP appears as `intellij-plugin/build/distributions/ConfigTrace-0.1.0-signed.zip`.
