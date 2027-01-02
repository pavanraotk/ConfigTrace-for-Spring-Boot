# ConfigTrace for Spring Boot

[![JetBrains Marketplace](https://img.shields.io/jetbrains/plugin/v/37833?label=JetBrains%20Marketplace)](https://plugins.jetbrains.com/plugin/37833-configtrace-for-spring-boot)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/37833)](https://plugins.jetbrains.com/plugin/37833-configtrace-for-spring-boot)
[![Build](https://github.com/pavanraotk/ConfigTrace-for-Spring-Boot/actions/workflows/build.yml/badge.svg)](https://github.com/pavanraotk/ConfigTrace-for-Spring-Boot/actions/workflows/build.yml)

An IntelliJ IDEA plugin that gives you a trustworthy, read-only view of your Spring Boot configuration: see where every value comes from across every profile, and know exactly what could not be analysed.

> **Install:** in IntelliJ IDEA 2025.3 or newer, go to **Settings → Plugins → Marketplace**, search for **ConfigTrace**, and click **Install**. Or get it from the [JetBrains Marketplace page](https://plugins.jetbrains.com/plugin/37833-configtrace-for-spring-boot). Then open **View → Tool Windows → ConfigTrace**.

![ConfigTrace comparison matrix for a payments service with dev, prod and uat profiles](docs/images/matrix.png)

## What it does

ConfigTrace has two modes. Choose one with **Compare** at the top of the tool window:

| Mode | Compares | Relationship between columns |
|---|---|---|
| **Profiles in a folder (automatic)**, the default | The `application*` files found in one configuration folder | Each profile inherits from Base |
| **Selected files (manual)** | Any `.yml`, `.yaml` or `.properties` files you pick, from any folder or module | None: every file stands alone |

Both modes analyse **files only**. Runtime overrides from environment variables, system properties, command-line arguments and external configuration sources are not evaluated, and a notice above the matrix says so.

### Automatic: profiles in a folder

ConfigTrace reads the `application.yml`, `application.yaml` and `application.properties` files in a configuration folder, plus their `application-{profile}.*` variants. It builds a snapshot for each profile on top of the base configuration and shows them all in one comparison matrix:

| Property | Base | dev | uat | prod |
|---|---|---|---|---|
| server.port | 8080 | 8080 *(inherited)* | 8080 *(inherited)* | 8080 *(inherited)* |
| payment.timeout | 5000 | 5000 *(inherited)* | 5000 *(inherited)* | 30000 *(override)* |
| payment.api-url | *absent* | dev-api *(profile-only)* | *absent* | prod-api *(profile-only)* |

### Manual: selected files

Use this when files share a name but serve different purposes, such as the main, unit test and component test `application.yml` of one service:

| Property | Main | Unit Test | Component Test | Status |
|---|---|---|---|---|
| logging.level.root | INFO | DEBUG | DEBUG | Different |
| payment.timeout | 5000 | 1000 | *absent* | Different, Absent |
| server.port | 8080 | 0 | 9090 | Different |

![Main, Unit Test and Component Test application.yml files compared side by side, below the file-based configuration notice](docs/images/manual-comparison.png)

1. Set **Compare** to **Selected files (manual)** and click **Select files…**.
2. Click **+** to add files; repeat for other folders. File names don't have to follow Spring's naming. The same physical file can be added only once.
3. Rename columns by double-clicking **Column name**, and reorder them with the arrows. Names must be unique and not blank.
4. Click **Compare**. Use **Refresh** later to re-read the files, including unsaved edits.

![The Select Configuration Files dialog, with three application.yml files and their editable column names](docs/images/select-files.png)

How to read the result:

- Each cell shows what that file itself declares. **Nothing is inherited or overridden between files**, even if one is called `application.yml` and another `application-dev.yml`, so the Inherited filter is turned off.
- **Absent** means the file does not declare the property. It is not an error, and says nothing about the value at runtime.
- A missing, unreadable or invalid file keeps its column, shows **Unsupported** and is listed in the diagnostics. It is never treated as empty.
- Column names are labels only. Naming a column `prod` does not activate a profile.
- Hover over a column header for the file's full path.

The mode, files, column names and order are remembered per project in your local workspace settings (`.idea/workspace.xml`), as paths and names only, never configuration values.

### Features

- **Origin of every value** (automatic mode): Inherited, Override, Profile-only, Absent or Unsupported, shown separately from the row's comparison status (Same, Different, Absent or Unknown).
- **Spring relaxed binding:** `apiUrl`, `api-url` and `api_url` are treated as the same property.
- **Go to source:** jump from any cell to the line that declares the value.
- **Choose profiles:** compare all profiles or just the ones you pick; your choice survives a refresh.
- **Flat or tree view:** one row per property, or an expandable hierarchy for large files. See [Tree view](#tree-view).
- **Search and filters:** search by all or part of a key, such as `spring.datasource`, and filter by absent, differing, inherited or unsupported values. Case is ignored, and only keys are searched, never values.
- **Secrets masked by default:** in the matrix, in search, and in anything you copy.
- **Copy to clipboard:** copy rows as a Markdown table or tab-separated values, ready to paste into a PR or spreadsheet.
- **Honest diagnostics:** invalid files, ambiguous precedence and Spring features ConfigTrace doesn't support are always reported, never silently ignored.
- **Unsaved edits included:** reads what's open in the editor, not just what's saved to disk.

### Tree view

Set **View** to **Tree** to group properties by the parts of their keys. It works in both modes, with the same columns, values, filters and masking as the flat table:

![The tree view with spring.datasource open, a masked password, and other groups closed with their number of differences](docs/images/tree-view.png)

- Closed groups show how many properties inside them are Different. The count covers the whole group, whatever filters are on.
- A property that is both a value and a parent, such as `logging.level` next to `logging.level.root`, shows its own value as **(value)** inside the group.
- While you search, every group that leads to a match is open and stays open. Clearing the search restores the groups as they were.
- Copying a selected group copies the matching properties inside it. With nothing selected, every matching property is copied, including those in closed groups.
- Flat is the default. Your choice is remembered per project.

![Searching for datasource in the tree view: 2 of 10 properties match, and only the spring.datasource branch is shown, opened](docs/images/tree-search.png)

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

## Limitations

ConfigTrace shows what your local configuration files declare. It is not a Spring Boot runtime, so its results can differ from what your running application sees. Whenever it meets something it can't analyse, it says so in the diagnostics list and marks the value as Unsupported or the row as Unknown, instead of guessing.

**Files it reads**

- Automatic mode: `application.yml`, `application.yaml` and `application.properties`, and their `application-{profile}.*` variants, directly inside one configuration folder (by default `src/main/resources`). Subfolders, `config/` folders, `bootstrap.*` files and test resources are not read.
- Automatic mode reads one folder at a time. To compare files from several modules or source sets, use manual mode.
- Manual mode: the local `.yml`, `.yaml` and `.properties` files you select. It shows what each file declares, not how Spring Boot would combine them.
- Files over 2 MB are reported and skipped.

**Not supported yet** (reported as a diagnostic)

- Multi-document files (`---` in YAML, `#---` in properties).
- YAML lists, anchors and aliases, merge keys (`<<`) and custom tags.
- `spring.config.import`, `spring.config.location`, `spring.config.additional-location` and `spring.config.activate.on-profile`.
- `spring.profiles.active`, `spring.profiles.include` and `spring.profiles.group`: each profile is compared on its own, on top of the base files.

**Never evaluated**

- Environment variables, system properties and command-line arguments.
- Placeholders such as `${DB_PASSWORD}`, which are shown as written.
- Config Server, Vault and other secret managers, and defaults in `@ConfigurationProperties` classes or `@Value` annotations.

**Comparison**

- Values are compared as written, after removing YAML quoting, so `5000` and `5_000` count as different.
- Secrets are detected by key name (for example `password`, `secret`, `token`, `api-key`), not by value. A secret under an unusual key name is not masked.

## Roadmap

| Version | Focus |
|---|---|
| v0.1.0 | Configuration comparison matrix in IntelliJ |
| v0.1.1 | Manual comparison of selected files, custom column names, configuration scope notice |
| v0.1.2 | Tree view and better search for large configurations |
| v0.1.x | Multi-document YAML support |
| v0.2.0 | Standalone CLI (Markdown and JSON output for pull requests and CI) and report export |
| v0.3.0 | Automatic refresh, profile groups, local config imports, multi-module analysis |

Full detail is in [docs/product-requirements.md](docs/product-requirements.md).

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

To try the plugin in your own IntelliJ IDEA (2025.3 or newer), build the ZIP, then go to **Settings → Plugins → ⚙ → Install Plugin from Disk…** and restart. With no Spring Boot project to hand, run `./gradlew :intellij-plugin:runIdeExample`, which opens [`examples/payments-service`](examples/) in a sandbox IDE (add `-Pexample=broken-service` for the diagnostics example, or `-Pexample=multi-module-service` for manual comparison).

Releases are built, signed and published to the JetBrains Marketplace by GitHub Actions. See [docs/releasing.md](docs/releasing.md).

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Licence

[Apache License 2.0](LICENSE)

*Spring and Spring Boot are trademarks of Broadcom Inc. ConfigTrace is an independent project and is not affiliated with or endorsed by Broadcom or the Spring project.*
