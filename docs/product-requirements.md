# Product Requirements Document
# ConfigTrace for Spring Boot

| Attribute | Details |
|---|---|
| Product ID | CT-001 |
| Product name | ConfigTrace for Spring Boot (short form: ConfigTrace) |
| PRD version | 1.4 |
| Target release | v0.1.2 |
| Date | 2 January 2027 |
| Status | v0.1.1 released; v0.1.2 implemented |
| Platform | IntelliJ IDEA |
| Product category | Developer productivity |
| Distribution | JetBrains Marketplace |
| Repository | ConfigTrace-for-Spring-Boot |
| Business model | Free and open-source |
| Proposed licence | Apache 2.0 |

## 1. Executive summary

ConfigTrace is an IntelliJ IDEA plugin that allows developers to visualise, compare and analyse Spring Boot configuration properties across multiple application profiles through a unified interface.

The plugin eliminates the need to manually navigate and compare multiple YAML and properties files when investigating configuration differences.

It provides a consolidated configuration matrix, identifies properties that are absent or different across profiles, displays inherited configuration values and enables navigation to their original source.

All analysis is performed locally, without external services, application execution or AI dependencies.

## 2. Problem statement

Spring Boot applications frequently maintain multiple configuration files representing different deployment environments.

Examples include:

- application.yml
- application-local.yml
- application-dev.yml
- application-test.yml
- application-uat.yml
- application-prod.yml

As applications grow, managing configuration consistently across environments becomes increasingly difficult.

Developers currently encounter the following challenges:

- Manually comparing multiple configuration files.
- Identifying properties absent from individual profiles.
- Understanding which properties are inherited from base configuration.
- Investigating unexpected configuration differences.
- Identifying where a particular value originates.
- Reviewing configuration changes across multiple environments.
- Distinguishing explicit configuration from inherited configuration.

Existing file comparison tools primarily compare files individually rather than presenting a consolidated property-level view across multiple profiles.

### Problem hypothesis

Developers working with configuration-heavy Spring Boot applications would benefit from a dedicated, profile-aware configuration comparison tool embedded within their IDE.

Direct customer demand and willingness to pay remain to be validated.

## 3. Product vision

Become a lightweight configuration intelligence tool for Spring Boot developers, enabling them to understand and review application configuration without manually traversing multiple files.

Long-term, ConfigTrace should provide reusable configuration analysis capabilities across IDEs, CI/CD pipelines and AI-assisted development workflows.

### Value proposition

**The trustworthy, read-only view of your Spring Boot configuration: see where every value comes from across every profile, and know exactly what could not be analysed.**

### Positioning

Several Marketplace plugins already offer a cross-profile property table. A comparison grid alone is therefore not a differentiator. ConfigTrace shall compete on:

1. **Trustworthy results.** Origin (Inherited / Override / Profile-only) is kept separate from comparison status, Absent is neutral rather than an error, and incomplete or unsupported analysis is always disclosed.
2. **Read-only by design.** ConfigTrace never modifies configuration files, in any release. This makes it easier to adopt in cautious or regulated teams.
3. **Secure defaults.** Sensitive values are masked everywhere, search covers keys only, and anything copied or exported is sanitised.
4. **Equal YAML and `.properties` support.** Both formats are fully supported, including precedence between them.
5. **An engine that works outside the IDE.** The same analysis is reusable from a CLI, so the matrix can appear in pull requests and CI, not just in the IDE.

## 4. Target users

### Primary users

- Java developers.
- Kotlin developers.
- Spring Boot engineers.
- Backend and microservice developers.

### Secondary users

- DevOps engineers.
- Site reliability engineers.
- Technical leads.
- Platform engineers.
- Software architects.

### Primary user persona

A backend developer maintaining a Spring Boot microservice deployed across multiple environments.

The developer frequently modifies application configuration, investigates environment-specific behaviour and reviews configuration changes introduced by other developers.

They want to understand configuration differences quickly without starting the application or accessing deployment infrastructure.

## 5. Product goals

1. Provide a unified view of Spring Boot configuration properties.
2. Reduce manual configuration comparison effort.
3. Identify properties absent from selected profile configurations.
4. Highlight differences across profile values.
5. Clearly distinguish inherited and overridden values.
6. Enable immediate navigation to configuration sources.
7. Operate entirely offline.
8. Support IntelliJ installations without requiring paid Spring-specific functionality.
9. Establish a reusable configuration analysis engine.
10. Treat YAML and `.properties` files as equally supported formats.
11. Remain strictly read-only with respect to project files.

## 6. Non-goals for MVP

The initial release will not:

- Resolve the application's complete runtime configuration.
- Connect to running Spring Boot applications.
- Access Kubernetes, AWS or Azure environments.
- Connect to Spring Cloud Config Server.
- Retrieve secrets from external secret managers.
- Evaluate environment variables.
- Resolve configuration placeholders.
- Execute application code.
- Modify configuration files, automatically or through inline editing. This is a permanent product principle, not only an MVP restriction.
- Determine whether a configuration is production-safe.
- Validate properties against Java configuration classes or `spring-configuration-metadata.json`.
- Analyse `.env`, `docker-compose` or other non-Spring configuration files.
- Provide AI-generated recommendations.
- Require authentication, subscriptions or external hosting.

## 7. Core user stories

| ID | User story | Priority |
|---|---|---|
| US-001 | As a developer, I want to discover configuration profiles within my project. | P0 |
| US-002 | As a developer, I want to view configuration properties across profiles in a single table. | P0 |
| US-003 | As a developer, I want to identify properties absent from a selected profile. | P0 |
| US-004 | As a developer, I want to identify properties with different values across profiles. | P0 |
| US-005 | As a developer, I want to understand whether a value is inherited or explicitly configured. | P0 |
| US-006 | As a developer, I want to navigate directly to a property's source. | P0 |
| US-007 | As a developer, I want to search and filter configuration properties. | P0 |
| US-008 | As a developer, I want sensitive configuration values masked by default. | P0 |
| US-009 | As a developer, I want to refresh the analysis after modifying configuration. | P0 |
| US-010 | As a developer, I want to select which profiles to compare. | P0 |
| US-011 | As a developer, I want to export a sanitised comparison report. | P1 |
| US-012 | As a developer, I want configuration analysis to refresh automatically. | P1 |
| US-013 | As a developer, I want to compare multiple microservices. | P2 |
| US-014 | As a developer, I want to copy selected matrix rows to the clipboard with sensitive values masked. | P0 |

| US-015 | As a developer, I want to know that runtime overrides are not part of the comparison. | P0 (v0.1.1) |
| US-016 | As a developer, I want to compare configuration files I pick from different folders and modules. | P0 (v0.1.1) |
| US-017 | As a developer, I want to browse large configurations as a collapsible hierarchy. | P0 (v0.1.2) |

P0: Required for MVP.
P1: Post-MVP enhancement.
P2: Future consideration.

## 8. Functional requirements

### FR-001: Configuration file discovery

The plugin shall discover supported configuration files within a selected configuration root.

Supported formats:

- `.yml`
- `.yaml`
- `.properties`

Supported naming conventions:

- `application.yml`
- `application.yaml`
- `application.properties`
- `application-{profile}.yml`
- `application-{profile}.yaml`
- `application-{profile}.properties`

The default discovery location shall be `src/main/resources`.

Users shall be able to select an alternative configuration directory.

Automatic discovery shall analyse one configuration root at a time. Files from several folders can be compared with manual selection (FR-015). Configuration files from different microservices must not be silently merged.

Generated files and build output directories shall be excluded from automatic discovery.

### FR-002: Profile identification

The plugin shall identify profiles from supported filenames.

For example:

| Filename | Identified profile |
|---|---|
| application.yml | Base |
| application-dev.yml | dev |
| application-uat.yml | uat |
| application-prod.yml | prod |
| application-local-dev.yml | local-dev |

Profile names shall not be restricted to predefined environment names.

Profile selection represents an independent, single-profile comparison scenario and does not imply the profile is currently active.

### FR-003: Configuration parsing

The plugin shall parse supported configuration files into a common internal property representation.

Nested YAML objects shall be converted into flattened property paths.

Example input:

```yaml
payment:
  api:
    url: https://example.com
    timeout: 5000
```

Expected representation:

```properties
payment.api.url=https://example.com
payment.api.timeout=5000
```

Each parsed property shall retain:

- Property key.
- Parsed value.
- Source file.
- Source line number.
- Associated profile.
- Value type, where supported.
- Canonical key (see key normalisation below) alongside the key exactly as written.

#### Key normalisation

Spring Boot relaxed binding treats different spellings of a key as the same property. For example, `payment.apiUrl`, `payment.api-url` and `payment.api_url` all bind to the same field.

The plugin shall normalise every parsed key to Spring's canonical form before resolution and comparison:

- Split the key on `.` into segments.
- Convert camelCase boundaries to `-` (for example, `apiUrl` becomes `api-url`).
- Convert `_` to `-`.
- Lower-case each segment.
- Preserve the contents of bracketed map keys and list indices (for example, `[X-Custom-Header]`) exactly as written.

Rules:

- The matrix shall display the canonical key, and show the original spelling(s) in a tooltip.
- Resolution (FR-004) and comparison (FR-005, FR-006) shall match properties by canonical key, so a base `apiUrl` overridden by a profile `api-url` is classified as Override.
- Source navigation (FR-008) shall open the declaration as originally written.
- If two different spellings that normalise to the same canonical key appear in the same configuration layer, the plugin shall raise a duplicate-declaration diagnostic (FR-011) rather than choosing one silently.
- Environment-variable forms (for example, `PAYMENT_API_URL`) are out of scope, because environment variables are not evaluated (see non-goals).

The MVP shall support scalar property values and nested YAML mappings.

Lists, YAML anchors and other complex structures shall be marked unsupported unless explicitly implemented and tested.

Property parsing shall never instantiate arbitrary YAML-defined Java objects.

### FR-004: Static configuration resolution

For each selected profile, the plugin shall construct an effective local configuration snapshot using supported base and profile-specific files.

Resolution rules:

1. Load supported base configuration.
2. Load the selected profile's configuration.
3. Override matching base properties with explicitly defined profile properties.
4. Retain base properties not overridden by the profile.
5. Preserve the source and origin of each resulting property.

If both YAML and properties files exist in the same location for the same configuration layer, properties files shall take precedence over YAML.

Ambiguous configurations, such as simultaneous `.yml` and `.yaml` files representing the same layer, shall produce an explicit diagnostic rather than silently guessing precedence.

Example:

Base configuration:

```yaml
server:
  port: 8080

payment:
  timeout: 5000
```

Production configuration:

```yaml
payment:
  timeout: 30000
```

Expected production snapshot:

| Property | Value | Origin |
|---|---|---|
| server.port | 8080 | Inherited |
| payment.timeout | 30000 | Override |

The resulting snapshot represents supported local file configuration only, not the complete Spring runtime environment.

### FR-005: Configuration comparison matrix

The plugin shall display a comparison matrix containing:

- Property name.
- Base configuration value.
- Values for selected profiles.
- Property origin indicators.
- Comparison status.

Example:

| Property | Base | Dev | UAT | Prod |
|---|---|---|---|---|
| server.port | 8080 | 8080 | 8080 | 8080 |
| payment.timeout | 5000 | 5000 | 5000 | 30000 |
| payment.api.url | Absent | dev-api | Absent | prod-api |

The matrix shall contain the union of supported property keys across base and selected profile configurations.

Rows shall be sorted alphabetically by property key by default.

### FR-006: Property classification

Each profile value shall have an origin classification:

| Origin | Definition |
|---|---|
| Inherited | Defined in base configuration and not overridden |
| Override | Defined in both base and profile configuration |
| Profile-only | Defined only in the selected profile |
| Absent | Not defined in supported local files |
| Unsupported | Cannot be analysed reliably within the supported scope |

Each comparison row shall have one or more comparison flags:

| Status | Definition |
|---|---|
| Same | Present and equivalent in Base (where defined) and all selected profiles |
| Different | At least two comparable values differ, counting Base and the selected profiles |
| Absent | At least one selected profile has no supported local definition |
| Unknown | Analysis is incomplete or unreliable |

Base takes part in the value comparison, so a single selected profile that overrides Base with a different value is Different. A key missing from Base does not set Absent, because profile-specific keys are normal; Absent refers to selected profiles only.

Origin and comparison status shall be independent.

For example, an explicitly overridden property can still have the same value across profiles.

An absent property must not automatically be classified as an error. Its value may be provided externally at runtime.

### FR-007: Search and filtering

The plugin shall support:

- Case-insensitive search by all or part of a property key, in canonical form or as written in the files, with the number of matches (CT-201, v0.1.2).
- Filtering by absent properties.
- Filtering by differing properties.
- Filtering by inherited values.
- Filtering by unknown or unsupported values.
- Selecting profiles to include in the matrix.

Search shall operate on property names rather than sensitive property values.

### FR-008: Source navigation

Users shall be able to navigate from a configuration matrix cell to its original source file and property declaration.

For inherited values, navigation shall open the base configuration declaration.

For overridden values, navigation shall open the profile-specific declaration.

Navigation shall be disabled when no valid source location is available.

### FR-009: Sensitive value masking

Sensitive configuration values shall be masked by default.

Initial key-pattern detection shall include:

- password
- passwd
- secret
- token
- credential
- api-key
- api_key
- private-key
- client-secret
- access-key

Users shall be able to explicitly reveal individual masked values.

Sensitive values shall not be included in application logs, diagnostics, clipboard exports or persistent plugin settings.

Comparison of sensitive values may occur locally in memory, while the displayed value remains masked.

Masking is a best-effort safeguard and does not guarantee detection of every possible secret.

### FR-010: Refresh configuration

Users shall be able to manually refresh the configuration matrix.

Refresh shall:

1. Discover supported configuration files.
2. Parse current file contents, including unsaved changes in open editors.
3. Rebuild profile snapshots.
4. Recalculate comparison results.
5. Update the UI.

Refresh shall preserve search and profile selections where possible.

For files open in an editor, the plugin shall read the IntelliJ in-memory document so that unsaved edits are reflected. Files not open in an editor shall be read from disk. The core module receives file contents as text and shall stay unaware of where they came from.

### FR-011: Error handling

The plugin shall handle:

- Invalid YAML.
- Invalid properties syntax.
- Duplicate property declarations.
- Unreadable files.
- Empty configuration files.
- Missing base configuration.
- Unsupported configuration structures.
- Ambiguous configuration precedence.
- Files exceeding configured safety limits.

Errors shall identify the affected file without exposing sensitive property values.

A parsing failure shall never be interpreted as an empty, valid configuration.

A missing base configuration is not a failure. The plugin shall show an informational diagnostic and analyse the available profile files, classifying every profile value as Profile-only and showing the Base column as Absent.

Where reliable partial analysis is possible, the plugin may display valid results with an explicit incomplete-analysis warning.

### FR-012: Unsupported Spring configuration features

The initial release shall detect and disclose unsupported features where practical, including:

- Multi-document YAML or properties files.
- `spring.config.import`.
- `spring.config.activate.on-profile`.
- `spring.profiles.group`.
- `spring.profiles.include`.
- Multiple simultaneously active profiles.
- External configuration locations.

Placeholders such as `${DATABASE_URL}` shall be displayed as unresolved expressions without consulting system environment variables.

Unsupported resolution features shall produce a visible analysis limitation. Results affected by unsupported features must not be represented as complete runtime values.

### FR-013: Copy to clipboard

Users shall be able to copy selected matrix rows, or all currently visible rows, to the system clipboard.

Supported formats:

- Markdown table, for pasting into pull requests, issues and chat.
- Tab-separated values, for pasting into spreadsheets.

The copied content shall:

- Include only the profiles and rows currently selected or visible, with active search and filters applied.
- Include the property key, the Base value, each selected profile's value, and the comparison status.
- Always mask sensitive values (FR-009), even if the user has revealed them in the UI.
- Show Absent, Unsupported and Unknown cells using the same text labels as the matrix, never as empty strings.
- Include a header line naming the configuration root and noting that values reflect supported local files only.

Copying shall be available from the matrix context menu and the standard copy keyboard shortcut.

File-based report export remains a post-MVP enhancement (US-011).

### FR-014: Configuration scope notice (CT-101, v0.1.1)

A persistent notice above the matrix shall state, in both modes, that only file-based configuration is analysed and that runtime overrides from environment variables, system properties, command-line arguments and external configuration sources are not evaluated.

It shall not suggest that an override was detected, need dismissing, or be mixed with diagnostics.

### FR-015: Manual file selection (CT-102, CT-103, v0.1.1)

Users shall be able to switch from automatic discovery (the default) to a manual selection of local `.yml`, `.yaml` and `.properties` files, from any folder and with any file name.

- Files can be added, removed and reordered; the same physical file can be selected only once.
- Each file has an editable column label with a suggested default. Labels shall not be blank, or equal to another label or fixed column when ignoring case and spacing.
- Labels are display text. They shall never be interpreted as Spring profiles.
- The full source path is shown in the column header tooltip.

### FR-016: Independent comparison semantics (CT-104, v0.1.1)

Each selected file is an independent source. Its column shows what the file declares, not the effective configuration of a running application.

- Rows are the union of supported keys across the files, matched with the same key normalisation as FR-003.
- A cell is Declared, Absent or Unsupported. Inherited, Override and Profile-only do not apply, whatever the file names, and the Inherited filter is disabled.
- Statuses follow FR-006 with no Base: Same, Different, Absent (missing from at least one file) and Unknown.
- A missing, unreadable, invalid or unsupported file keeps its column, is Unsupported throughout, and has a diagnostic. It does not affect the other files' values.
- Masking, search, source navigation, unsaved edits and copying work as in automatic mode. Copied text names the file behind each label.

### FR-017: Project settings (CT-105, v0.1.1)

The mode, selected files, labels and column order shall be stored per project in the local workspace file. Paths inside the project are stored relative to it. Configuration values shall never be stored. Switching modes shall keep the other mode's choices.

### FR-018: Tree view (CT-202 to CT-206, v0.1.2)

Users shall be able to switch between the flat table (the default) and a hierarchy of the same rows, grouped by canonical key. The choice is stored per project.

- The tree is a presentation of the existing analysis result. Switching shall not analyse again, and both views show the same values, origins, statuses and masking.
- Groups have no values. A key that is both a value and a parent is a group whose first child, labelled "(value)", holds its value.
- A collapsed group shows how many properties inside it are Different (FR-006), whatever filters are active.
- During a search, groups that lead to a match are open and cannot be collapsed. Clearing the search restores the previous expansion.
- Copying a group copies the matching properties inside it, masked as in FR-009.

## 9. User experience requirements

### Primary interface

The plugin shall provide an IntelliJ tool window named ConfigTrace.

The interface shall contain:

1. Configuration root selector.
2. Profile selection control.
3. Refresh action.
4. Summary statistics.
5. Property search.
6. Comparison filters.
7. Configuration comparison matrix.
8. Diagnostics and analysis limitations.

### Visual indicators

- Neutral: Equivalent values.
- Amber: Different values.
- Distinct absent indicator: Property not defined locally.
- Muted indicator: Inherited value.
- Warning indicator: Unsupported or incomplete analysis.
- Masked indicator: Sensitive value.

Colours shall not be the only mechanism used to communicate status.

### Empty states

Appropriate empty states shall be displayed when:

- No supported configuration files exist.
- No profiles are discovered.
- No profiles are selected.
- No properties match the selected filters.
- Configuration analysis cannot be completed.

## 10. Non-functional requirements

### NFR-001: Performance

- Configuration analysis shall execute outside the IntelliJ Event Dispatch Thread.
- The UI shall remain responsive during analysis.
- In-progress analysis shall be cancellable.
- Target analysis time: under two seconds for 20 configuration files containing up to 5,000 scalar property declarations on a documented development machine.
- Rendering large comparison matrices shall avoid unnecessary repeated parsing.

Performance targets are initial benchmarks, subject to measurement.

### NFR-002: Security

- No external network communication.
- No execution of project code.
- Safe YAML parsing with resource limits.
- No transmission of configuration data.
- No collection of telemetry.
- No persistent storage of parsed configuration values.
- No automatic modification of project files.
- No following symbolic links outside the selected configuration root during automatic discovery.

### NFR-003: Reliability

- Identical configuration inputs shall produce deterministic comparison results.
- Unsupported configuration features shall be disclosed.
- Individual file failures shall not crash the IDE.
- Incomplete results shall not be presented as authoritative.
- Analysis resources shall be released when the project is closed.

### NFR-004: Compatibility

- Support modern IntelliJ IDEA versions.
- Target configuration files used by Spring Boot 3.x and 4.x.
- Avoid mandatory dependencies on paid Spring-specific IDE APIs.
- Define the exact supported IntelliJ build range before release.
- Verify compatibility using IntelliJ Plugin Verifier.

### NFR-005: Maintainability

- Keep configuration analysis independent of IntelliJ platform APIs.
- Separate parsing, resolution, comparison and presentation.
- Maintain automated tests for supported configuration semantics.
- Document unsupported features.
- Use synthetic configuration files for examples and testing.

### NFR-006: Accessibility

- Support IntelliJ light and dark themes.
- Provide readable text at standard IDE scaling levels.
- Support keyboard navigation.
- Provide tooltips or labels for status indicators.
- Avoid colour-only communication of configuration status.

## 11. Proposed technical architecture

The project shall contain two primary modules.

### Core module

A platform-independent Java library responsible for:

- Configuration parsing.
- Property normalisation.
- Profile resolution.
- Property comparison.
- Sensitive key detection.
- Diagnostics.

The core module shall not depend on IntelliJ APIs.

### IntelliJ plugin module

Responsible for:

- Project integration.
- Configuration file discovery.
- Background task execution.
- Tool window rendering.
- User interactions.
- Source navigation.
- Plugin lifecycle management.

### Proposed technology stack

| Component | Technology |
|---|---|
| Programming language | Java 21 |
| Build tool | Gradle |
| Build configuration | Kotlin DSL |
| Plugin SDK | IntelliJ Platform SDK |
| Gradle integration | IntelliJ Platform Gradle Plugin 2.x |
| YAML parser | SnakeYAML Engine or equivalent safe parser |
| Properties parser | Origin-aware Java properties parser |
| User interface | IntelliJ Swing components |
| Unit testing | JUnit 5 |
| CI/CD | GitHub Actions |
| Distribution | JetBrains Marketplace |

The exact SDK and Java target versions shall be confirmed against the chosen IntelliJ compatibility range.

Spring Boot itself is not required as a runtime dependency unless later technical investigation establishes a compelling reason.

## 12. Proposed domain model

The core module should expose the following conceptual domain objects.

| Object | Responsibility |
|---|---|
| ConfigurationFile | Represents a discovered configuration source |
| ConfigurationProperty | Represents a parsed property declaration |
| PropertyOrigin | Represents source location and inheritance information |
| ProfileConfiguration | Represents a selected profile's local snapshot |
| ComparisonRequest | Defines configuration sources and selected profiles |
| ComparisonResult | Contains rows, statistics and diagnostics |
| ComparisonRow | Represents a property across selected profiles |
| ComparisonCell | Represents a profile-specific value and its origin |
| Diagnostic | Represents parsing or analysis limitations |
| SensitiveValueDetector | Identifies potentially sensitive property keys |

The domain model is a design proposal and may evolve during implementation.

## 13. Acceptance test scenarios

| ID | Scenario | Expected result |
|---|---|---|
| AT-001 | Property exists only in base configuration | Display as inherited in all selected profiles |
| AT-002 | Profile overrides a base value | Display profile value with override origin |
| AT-003 | Property exists only in dev | Display as absent in other selected profiles |
| AT-004 | All selected profiles have equivalent values | Classify as same |
| AT-005 | Two selected profiles have different values | Classify as different |
| AT-006 | Nested YAML property is parsed | Produce a flattened property key |
| AT-007 | Same key exists in YAML and properties for the same layer | Properties value takes precedence |
| AT-008 | Sensitive property is displayed | Value is masked by default |
| AT-009 | User navigates to an inherited property | Open base configuration declaration |
| AT-010 | User navigates to an override | Open profile-specific declaration |
| AT-011 | YAML contains invalid syntax | Display diagnostic and incomplete analysis |
| AT-012 | No base configuration exists | Show an informational diagnostic and analyse profile files as Profile-only |
| AT-013 | Configuration contains an external placeholder | Preserve unresolved expression |
| AT-014 | Configuration uses external imports | Display unsupported-resolution warning |
| AT-015 | Two microservices contain identical property names | Analyse each configuration root independently |
| AT-016 | User refreshes after modifying a file, saved or unsaved in the editor | Updated value appears in matrix |
| AT-017 | Configuration file is deleted | Removed properties are reflected after refresh |
| AT-018 | Configuration contains unsupported lists | Mark affected values unsupported |
| AT-019 | YAML contains unsafe object construction | Reject without executing code |
| AT-020 | Configuration contains an empty string | Distinguish empty value from absent property |
| AT-021 | Explicit override equals base value | Display override origin and same comparison status |
| AT-022 | Configuration contains multiple documents | Display an unsupported-feature diagnostic |
| AT-023 | User cancels analysis | Cancel safely without freezing the IDE |
| AT-024 | Duplicate or ambiguous property definitions exist | Display a diagnostic rather than silently choosing an unreliable value |
| AT-025 | Base defines `payment.apiUrl` and a profile defines `payment.api-url` | Single row `payment.api-url`, profile value classified as Override |
| AT-026 | Same layer defines both `apiUrl` and `api-url` under one parent | Display a duplicate-declaration diagnostic |
| AT-027 | Map key in brackets contains upper-case characters | Bracketed key preserved exactly as written |
| AT-028 | User copies rows that include a revealed sensitive value | Clipboard content contains the masked value only |
| AT-029 | User copies with a filter active | Only visible rows and selected profiles are copied, as a Markdown table or TSV |

| AT-030 | User switches modes or refreshes | Scope notice stays visible; diagnostics are unaffected |
| AT-031 | Three files named `application.yml` are selected | One column each, with distinct labels, no inheritance, and path tooltips |
| AT-032 | The same file is selected twice, directly or through a symbolic link | Second selection is skipped |
| AT-033 | A selected file is deleted, renamed or invalid | Column is kept as Unsupported, with a diagnostic |
| AT-034 | Label is blank or differs from another only in case or spacing | Rejected before comparing |
| AT-035 | Project is reopened | Mode, files, labels and order are restored |

## 14. Release criteria

The MVP is considered ready for public release when:

- All P0 requirements are implemented.
- All applicable acceptance tests pass.
- The plugin operates without external network access.
- Configuration limitations are documented.
- Sensitive values are masked by default.
- No known critical or high-severity security vulnerabilities remain unresolved.
- Plugin Verifier passes for the declared supported IDE versions.
- The plugin is successfully tested in an IntelliJ sandbox.
- Automated CI builds and tests the project.
- A distributable plugin ZIP is generated.
- A synthetic example project is available.
- README, licence and contribution guidelines are published.
- Marketplace description and screenshots are prepared.

Marketplace approval is an external dependency and is not part of the internal engineering completion criteria.

## 15. Product roadmap

### v0.1.0 — Configuration comparison

- Configuration discovery.
- YAML and properties parsing.
- Profile comparison matrix.
- Base inheritance.
- Search and filtering.
- Sensitive value masking.
- Source navigation.
- Manual refresh.
- Relaxed-binding key normalisation.
- Sanitised copy to clipboard.

### v0.1.1 — Manual comparison

- Configuration scope notice.
- Manual selection and independent comparison of files from different folders and modules.
- Custom column labels and ordering.
- Per-project persistence of the mode and selection.

### v0.1.2 — Large configurations

- Tree view with expandable groups and difference counts.
- Search match count, and search within the tree.

### v0.1.x — Fast follow

- Multi-document YAML support (`---` separated documents and `spring.config.activate.on-profile`). Competitors already support it and it is common in real projects, so leaving it unsupported for long would frequently trigger unsupported-feature diagnostics.

### v0.2.0 — Analysis outside the IDE

- Standalone CLI built on the core module, producing the comparison matrix as Markdown, for example for pull request comments, and as JSON.
- Sanitised report export from the IDE, sharing the CLI's output formats.
- Indexed list handling.
- Improved property normalisation.

### v0.3.0 — Advanced Spring support

- Automatic refresh.
- Profile groups.
- Multiple active profiles.
- Supported local configuration imports.
- Configuration metadata integration (used to explain properties, not as a validation or linting feature).
- Multi-module analysis with automatic discovery (manual comparison across modules shipped in v0.1.1).

### v1.0.0 — Configuration intelligence

- Expanded configuration resolution coverage.
- Git change analysis.
- Configuration policies.
- Improved diagnostics.
- Stable public API for external integrations.

### Potential additional distribution channels

- VS Code extension.
- GitHub Action.
- MCP integration.
- CI/CD validation tool.

Future roadmap items are proposals and shall be prioritised using actual user feedback.

## 16. Risks and mitigation

| Risk | Mitigation |
|---|---|
| Spring configuration semantics become too complex | Explicitly restrict MVP scope and disclose limitations |
| False missing-property warnings | Use neutral absent status rather than error classification |
| Existing plugins provide overlapping functionality | Compete on trustworthy results, read-only design, secure defaults and the CLI rather than on the grid itself |
| Scope drifts towards competitors' feature sets | Keep `.env`/Compose analysis, metadata linting and inline editing out of scope |
| Sensitive information is exposed | Default masking, safe logging and no external transmission |
| IntelliJ SDK changes | Isolate platform integration from the core engine |
| Limited adoption | Release free, gather feedback and improve marketplace positioning |
| AI agents reduce IDE usage | Reuse the analysis engine through CLI and future integrations |
| Development scope becomes excessive | Enforce P0 requirements and defer roadmap features |

## 17. Product assumptions and open decisions

The following decisions require confirmation during technical design:

1. Exact IntelliJ SDK version and supported build range.
2. Final YAML parsing library.
3. Property value equality rules (key normalisation is defined in FR-003).
4. Handling of duplicate property keys.
5. Supported configuration file size limits.
6. Exact sensitive key detection rules.
7. ~~Confirmation that "ConfigTrace" is available on the Marketplace, GitHub and as a domain, and does not conflict with existing trademarks.~~ **Decided (2026-12-20):** keep the name. No Marketplace plugin uses it; unrelated small GitHub projects do, and `configtrace.com` is registered by someone else. Because no domain is owned, the plugin ID and Java packages use `io.github.pavanraotk.configtrace`.
8. Final open-source licence selection.
9. Validation of the positioning in section 3 through hands-on evaluation of overlapping plugins.
10. Whether the CLI (planned for v0.2.0) should ship earlier, alongside v0.1.x.

The product name is **ConfigTrace for Spring Boot** (27 characters, within the Marketplace's 30-character limit), shortened to **ConfigTrace** in the UI. The brand deliberately does not start with "Spring", to respect third-party trademark guidance in the JetBrains Marketplace approval guidelines. "for Spring Boot" is a description of what it works with. The earlier working title, "Spring Config Lens", was dropped because it was too close to the competing YamlLens and Spring Config Table products.

## 18. Official references

- Spring Boot externalised configuration: https://docs.spring.io/spring-boot/reference/features/external-config.html
- IntelliJ Platform SDK: https://plugins.jetbrains.com/docs/intellij/welcome.html
- IntelliJ tool windows: https://plugins.jetbrains.com/docs/intellij/tool-windows.html
- Plugin compatibility verification: https://plugins.jetbrains.com/docs/intellij/verifying-plugin-compatibility.html
- Plugin publishing: https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html

