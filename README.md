# ConfigTrace for Spring Boot

[![Build](https://github.com/pavanraotk/ConfigTrace-for-Spring-Boot/actions/workflows/build.yml/badge.svg)](https://github.com/pavanraotk/ConfigTrace-for-Spring-Boot/actions/workflows/build.yml)

An IntelliJ IDEA plugin that gives you a trustworthy, read-only view of your Spring Boot configuration: see where every value comes from across every profile, and know exactly what could not be analysed.

> **Status:** pre-release, in design. Nothing is published yet. See the [product requirements](docs/product-requirements.md) for the planned scope.

![ConfigTrace comparison matrix for a payments service with dev, prod and uat profiles](docs/images/matrix.png)

## What it does

ConfigTrace reads the `application.yml`, `application.yaml` and `application.properties` files in a configuration folder, plus their `application-{profile}.*` variants. It builds a snapshot for each profile on top of the base configuration and shows them all in one comparison matrix:

| Property | Base | dev | uat | prod |
|---|---|---|---|---|
| server.port | 8080 | 8080 *(inherited)* | 8080 *(inherited)* | 8080 *(inherited)* |
| payment.timeout | 5000 | 5000 *(inherited)* | 5000 *(inherited)* | 30000 *(override)* |
| payment.api-url | *absent* | dev-api *(profile-only)* | *absent* | prod-api *(profile-only)* |

Planned for v0.1.0:

- **Origin of every value:** Inherited, Override, Profile-only, Absent or Unsupported, shown separately from the row's comparison status (Same, Different, Absent or Unknown).
- **Spring relaxed binding:** `apiUrl`, `api-url` and `api_url` are treated as the same property.
- **Go to source:** jump from any cell to the line that declares the value.
- **Choose profiles:** compare all profiles or just the ones you pick; your choice survives a refresh.
- **Search and filters:** search by key, and filter by absent, differing, inherited or unsupported values.
- **Secrets masked by default:** in the matrix, in search, and in anything you copy.
- **Copy to clipboard:** copy rows as a Markdown table or tab-separated values, ready to paste into a PR or spreadsheet.
- **Honest diagnostics:** invalid files, ambiguous precedence and Spring features ConfigTrace doesn't support are always reported, never silently ignored.
- **Unsaved edits included:** reads what's open in the editor, not just what's saved to disk.

### Diagnostics

When something can't be analysed reliably, ConfigTrace says so instead of guessing. Affected cells show **Unsupported**, the row status is **Unknown**, and each diagnostic points to a file and line:

![Unsupported cells and the diagnostics list for a project with invalid YAML, a list, multi-document YAML and spring.config.import](docs/images/diagnostics.png)

### Masked secrets

Sensitive values are masked by default. You can reveal one row at a time, but anything you copy stays masked:

![A password row masked by default, then revealed on request](docs/images/masked-secrets.png)

### Copy as Markdown

Copying gives a table ready to paste into a pull request (excerpt):

```markdown
ConfigTrace: payments-service (values reflect supported local configuration files only)

| Property | Base | dev | prod | uat | Status |
| --- | --- | --- | --- | --- | --- |
| logging.level.root | Absent | DEBUG (profile-only) | Absent | Absent | Absent |
| payment.timeout | 5000 | 5000 (inherited) | 30000 (override) | 5000 (override) | Different |
| spring.datasource.password | ****** | ****** (inherited) | ****** (override) | ****** (inherited) | Different |
```

All examples use the synthetic projects in [`examples/`](examples/).

## Principles

- **Read-only.** ConfigTrace never modifies your configuration files.
- **Offline.** No network access, no telemetry, and it never runs your application.
- **Static analysis of local files.** It shows what your local configuration files declare, not the full runtime environment. It does not evaluate environment variables, Config Server, secret managers or placeholders.

## Roadmap

| Version | Focus |
|---|---|
| v0.1.0 | Configuration comparison matrix in IntelliJ |
| v0.1.x | Multi-document YAML support |
| v0.2.0 | Standalone CLI (Markdown and JSON output for pull requests and CI) and report export |
| v0.3.0 | Automatic refresh, profile groups, local config imports, multi-module analysis |

Full detail is in [docs/product-requirements.md](docs/product-requirements.md). The market context is in [docs/competitor-analysis.md](docs/competitor-analysis.md).

## Building

Requires JDK 21. The Gradle wrapper downloads everything else, including the IntelliJ Platform SDK on first run.

| Module | Contents |
|---|---|
| `core` | Platform-independent analysis engine: parsing, key normalisation, resolution, comparison, masking and export. No IntelliJ dependencies. |
| `intellij-plugin` | The ConfigTrace tool window, file discovery, background analysis and source navigation. |

```sh
./gradlew test                           # all tests: engine unit + fixture tests, plugin integration tests
./gradlew :core:test                     # engine tests only (fast, no IDE download)
./gradlew :core:test -PupdateGolden=true # regenerate golden files after an intended output change; review the diff
./gradlew :intellij-plugin:runIde        # start a sandbox IDE with the plugin installed
./gradlew :intellij-plugin:buildPlugin   # build intellij-plugin/build/distributions/ConfigTrace-<version>.zip
./gradlew :intellij-plugin:verifyPlugin  # run the IntelliJ Plugin Verifier
```

To try the plugin in your own IntelliJ IDEA (2025.3 or newer), build the ZIP, then go to **Settings → Plugins → ⚙ → Install Plugin from Disk…** and restart. With no Spring Boot project to hand, run `./gradlew :intellij-plugin:runIdeExample`, which opens [`examples/payments-service`](examples/) in a sandbox IDE (add `-Pexample=broken-service` for the diagnostics example).

Releases are built, signed and published to the JetBrains Marketplace by GitHub Actions. See [docs/releasing.md](docs/releasing.md).

## Licence

[Apache License 2.0](LICENSE)

*Spring and Spring Boot are trademarks of Broadcom Inc. ConfigTrace is an independent project and is not affiliated with or endorsed by Broadcom or the Spring project.*
