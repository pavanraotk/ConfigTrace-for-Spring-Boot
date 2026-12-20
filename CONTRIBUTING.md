# Contributing to ConfigTrace

Thanks for your interest. Bug reports, examples of configuration ConfigTrace gets wrong, and pull requests are all welcome.

## Reporting a problem

Open a GitHub issue with:

- Your IntelliJ IDEA version and ConfigTrace version (**Settings → Plugins**).
- The smallest configuration files that show the problem, **with every real hostname, credential and company-specific value replaced by made-up ones**. Issues are public.
- What ConfigTrace showed and what you expected, including any diagnostics it listed.

Found a security problem, such as a secret shown unmasked or copied in clear text? Don't open a public issue. Use GitHub's **Report a vulnerability** button on the repository's Security tab instead.

## Before you start on a change

For anything bigger than a small fix, open an issue first so we can agree on the approach. ConfigTrace deliberately stays small: read-only, offline, and honest about what it cannot analyse. The scope and the reasons behind it are in [docs/product-requirements.md](docs/product-requirements.md).

## Building and testing

You need JDK 21. The Gradle wrapper downloads everything else.

```sh
./gradlew test                                # all tests
./gradlew :core:test                          # engine tests only, fast, no IDE download
./gradlew :intellij-plugin:runIdeExample      # try your change in a sandbox IDE
./gradlew :intellij-plugin:verifyPlugin       # compatibility check across IDE versions
```

The README's [Building](README.md#building) section lists more tasks.

## Where code goes

| Module | Put here |
|---|---|
| `core` | Anything about configuration itself: parsing, key normalisation, resolution, comparison, masking, export. No IntelliJ classes, so it can later back a CLI. |
| `intellij-plugin` | Only what needs the IDE: the tool window, reading files and unsaved editor changes, navigation, clipboard. |

## What a pull request needs

- **Tests.** New engine behaviour gets a unit test in `core`. If it changes the output of the example projects, update the golden file with `./gradlew :core:test -PupdateGolden=true` and check the diff by eye. UI behaviour gets a test in `intellij-plugin` (see `ConfigTracePanelTest`).
- **Never fail silently.** If ConfigTrace can't analyse something, it must show a diagnostic and mark the value as Unsupported or Unknown, not drop it or guess.
- **Never leak a secret.** Values of sensitive keys stay masked in the matrix, in search, in diagnostics and in anything copied.
- **Synthetic data only** in tests, fixtures, examples and screenshots.
- **A green build:** `./gradlew build` passes locally, and the GitHub Actions build passes on the pull request.

## Licence

ConfigTrace is licensed under the [Apache License 2.0](LICENSE). By submitting a contribution, you agree that it is licensed under the same terms (section 5 of the licence).
