# Product Requirements Document
# ConfigTrace for Spring Boot

| Attribute | Details |
|---|---|
| Product ID | CT-001 |
| Product name | ConfigTrace for Spring Boot (short form: ConfigTrace) |
| PRD version | 1.2 |
| Target release | v0.1.0 |
| Date | 13 December 2026 |
| Status | Ready for technical design |
| Platform | IntelliJ IDEA |
| Product category | Developer productivity |
| Distribution | JetBrains Marketplace |
| Repository | ConfigTrace-for-Spring-Boot |
| Business model | Free and open-source initially |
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

Several Marketplace plugins already offer a cross-profile property table (see `docs/competitor-analysis.md`). A comparison grid alone is therefore not a differentiator. ConfigTrace shall compete on:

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

The MVP shall analyse one configuration root at a time. Configuration files from different microservices must not be silently merged.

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

- Case-insensitive property-key search.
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

## 15. Success metrics

### Initial release objectives

- Publish the first GitHub release.
- Submit the plugin to JetBrains Marketplace.
- Achieve successful marketplace publication.
- Obtain feedback from developers outside the project.
- Establish a maintainable codebase and reusable analysis engine.

### First 90 days after publication

Suggested aspirational targets:

| Metric | Target |
|---|---:|
| Marketplace downloads | 100 |
| GitHub stars | 10 |
| Independent user feedback | 5 |
| Actionable improvement suggestions | 3 |
| Recurring income | Not required |

These targets are validation goals rather than revenue or adoption forecasts.

Public marketplace and GitHub statistics shall be used instead of introducing in-product telemetry.

## 16. Monetisation strategy

### Phase 1: Free and open-source

The initial product shall be released without payment requirements.

Objectives:

- Validate the problem.
- Attract early users.
- Collect feedback.
- Build a publicly demonstrable engineering portfolio.
- Learn the JetBrains publishing lifecycle.

### Phase 2: Potential commercial extensions

Subject to demand, explore paid functionality such as:

- Multi-module configuration analysis.
- Configuration policy enforcement.
- Git-based configuration change reports.
- Deployment manifest comparisons.
- Organisation-wide configuration standards.
- CI/CD integration.

No paid functionality is required for MVP.

Any future commercial model must respect the licence of previously published open-source versions.

## 17. Product roadmap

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
- Multi-module analysis.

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

## 18. Risks and mitigation

| Risk | Mitigation |
|---|---|
| Spring configuration semantics become too complex | Explicitly restrict MVP scope and disclose limitations |
| False missing-property warnings | Use neutral absent status rather than error classification |
| Existing plugins provide overlapping functionality (confirmed: see `docs/competitor-analysis.md`) | Compete on trustworthy results, read-only design, secure defaults and the CLI rather than on the grid itself. Hands-on evaluation of Drift Inspector and Profile Editor before substantial implementation |
| Scope drifts towards competitors' feature sets | Keep `.env`/Compose analysis, metadata linting and inline editing out of scope |
| Sensitive information is exposed | Default masking, safe logging and no external transmission |
| IntelliJ SDK changes | Isolate platform integration from the core engine |
| Limited adoption | Release free, gather feedback and improve marketplace positioning |
| AI agents reduce IDE usage | Reuse the analysis engine through CLI and future integrations |
| Development scope becomes excessive | Enforce P0 requirements and defer roadmap features |
| Employer intellectual property concerns | Develop independently using original code and synthetic examples |

## 19. Product assumptions and open decisions

The following decisions require confirmation during technical design:

1. Exact IntelliJ SDK version and supported build range.
2. Final YAML parsing library.
3. Property value equality rules (key normalisation is defined in FR-003).
4. Handling of duplicate property keys.
5. Supported configuration file size limits.
6. Exact sensitive key detection rules.
7. ~~Confirmation that "ConfigTrace" is available on the Marketplace, GitHub and as a domain, and does not conflict with existing trademarks.~~ **Decided (2026-12-20):** keep the name. No Marketplace plugin uses it; unrelated small GitHub projects do, and `configtrace.com` is registered by someone else. Because no domain is owned, the plugin ID and Java packages use `io.github.pavanraotk.configtrace`.
8. Final open-source licence selection.
9. Validation of the positioning in section 3 through hands-on evaluation of competing plugins (see `docs/competitor-analysis.md`, section 6.4).
10. Whether the CLI (planned for v0.2.0) should ship earlier, alongside v0.1.x.

The product name is **ConfigTrace for Spring Boot** (27 characters, within the Marketplace's 30-character limit), shortened to **ConfigTrace** in the UI. The brand deliberately does not start with "Spring", to respect third-party trademark guidance in the JetBrains Marketplace approval guidelines. "for Spring Boot" is a description of what it works with. The earlier working title, "Spring Config Lens", was dropped because it was too close to the competing YamlLens and Spring Config Table products.

## 20. Official references

- Spring Boot externalised configuration: https://docs.spring.io/spring-boot/reference/features/external-config.html
- IntelliJ Platform SDK: https://plugins.jetbrains.com/docs/intellij/welcome.html
- IntelliJ tool windows: https://plugins.jetbrains.com/docs/intellij/tool-windows.html
- Plugin compatibility verification: https://plugins.jetbrains.com/docs/intellij/verifying-plugin-compatibility.html
- Plugin publishing: https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html

## 21. Definition of product success

ConfigTrace succeeds when a developer can open a Spring Boot project, select configuration profiles and immediately understand supported local configuration differences without manually comparing individual files.

Commercial success is desirable but is not a prerequisite for the product to be considered successful.

The initial objective is to deliver a useful, trustworthy, independently owned and publicly available developer tool.

## 22. Product enhancement and lifecycle strategy

### 22.1 Objective

ConfigTrace shall follow an evidence-driven enhancement strategy.

Product enhancements shall be prioritised based on demonstrated user needs, adoption, technical reliability and strategic value rather than a predetermined feature roadmap.

The objective is to balance improving existing products with developing new products within the broader developer tools portfolio.

### 22.2 When to consider enhancements

| Trigger | Threshold | Recommended action |
|---|---|---|
| Critical security vulnerability | Any confirmed vulnerability | Prioritise immediate remediation |
| Functional defect | Any reproducible defect | Assess severity and schedule a fix |
| IDE compatibility issue | Supported IntelliJ version becomes incompatible | Prioritise compatibility update |
| Repeated feature request | At least 3 independent users requesting similar functionality | Evaluate for enhancement |
| Significant adoption | 100 marketplace downloads | Conduct initial product review |
| Growing adoption | 500 marketplace downloads | Evaluate broader functionality |
| Strong adoption | 1,000 marketplace downloads | Evaluate additional integrations and commercial potential |
| Competitive gap | A verified underserved capability | Assess differentiation opportunity |
| Personal usage | A recurring limitation discovered during independent use | Consider enhancement if broadly applicable |
| Commercial interest | At least 3 independent potential paying customers requesting advanced functionality | Evaluate paid features |
| Platform evolution | Significant changes to Spring Boot or IntelliJ APIs | Review product relevance and compatibility |

These thresholds are initial decision-making guidelines, not mandatory release commitments. Download counts alone shall not be considered evidence of active usage or commercial demand.

### 22.3 Product review schedule

The product shall undergo structured reviews after publication.

| Review | Focus |
|---|---|
| First 7 days | Installation issues, marketplace feedback and critical defects |
| First 30 days | Adoption, usability and initial feature requests |
| First 60 days | Recurring feedback and enhancement opportunities |
| First 90 days | Product viability and future investment decision |
| Quarterly thereafter | Maintenance, compatibility, adoption and strategic relevance |

Product progress and enhancement opportunities may also be discussed during the weekly Sunday Product Lab.

### 22.4 Enhancement prioritisation framework

Each proposed enhancement shall be scored against the following criteria.

| Criterion | Weight |
|---|---:|
| Demonstrated user demand | 30% |
| Value delivered to users | 25% |
| Implementation simplicity | 15% |
| Low ongoing maintenance | 15% |
| Competitive differentiation | 10% |
| Commercial potential | 5% |

Each criterion shall receive a score between 1 and 5.

The weighted score shall guide prioritisation:

- 80–100%: Strong candidate for implementation.
- 60–79%: Add to the prioritised product backlog.
- 40–59%: Requires further validation.
- Below 40%: Defer or reject.

Security fixes, critical defects and essential compatibility updates shall bypass this scoring framework.

### 22.5 Enhancement principles

Every enhancement should:

- Solve an identifiable user problem.
- Maintain or improve product reliability.
- Avoid unnecessary infrastructure.
- Preserve local processing and user privacy.
- Maintain backward compatibility where practical.
- Include appropriate automated tests.
- Be independently releasable where possible.
- Avoid introducing disproportionate maintenance costs.
- Respect the original product scope and architectural principles.

Features shall not be implemented solely because they are technically interesting.

### 22.6 Product lifecycle stages

**Stage 1 — MVP development**

Implement the minimum useful product and prepare it for public release.

**Stage 2 — Published and observing**

Collect marketplace statistics, GitHub issues, reviews and user feedback.

Avoid speculative feature expansion during the initial observation period.

**Stage 3 — Active enhancement**

Implement validated improvements when sufficient evidence demonstrates additional user value.

**Stage 4 — Maintenance mode**

Maintain security, compatibility and essential functionality while directing most development effort towards new products.

**Stage 5 — Growth and commercialisation**

Evaluate premium features, additional distribution channels and commercial opportunities when supported by actual demand.

**Stage 6 — Archived or discontinued**

Consider discontinuation when the product becomes obsolete, cannot be maintained economically or is superseded by a substantially better solution.

Discontinuation shall be communicated through the repository and marketplace listing where practical.

### 22.7 Low-adoption strategy

If the product receives limited adoption within 90 days:

1. Review marketplace discoverability.
2. Improve the product description, screenshots and documentation.
3. Reassess the original problem hypothesis.
4. Review competing products.
5. Identify whether installation or usability issues are affecting adoption.
6. Avoid substantial feature development without supporting evidence.
7. Consider transitioning to maintenance mode.

Low adoption shall not automatically be classified as product failure.

A published, well-engineered open-source product continues to provide professional portfolio value even when it does not generate revenue.

### 22.8 Portfolio resource allocation

ConfigTrace shall not prevent the development of additional independent products.

The proposed default allocation of available development time after publication is:

- 70%: New product development.
- 20%: Validated enhancements to existing products.
- 10%: Maintenance, compatibility and security.

The allocation may change based on adoption, user demand, revenue and maintenance obligations.

### 22.9 Commercialisation criteria

Paid functionality may be considered when:

- Users demonstrate a recurring need for advanced capabilities.
- The proposed functionality delivers measurable additional value.
- Existing free functionality remains useful.
- Licensing and payment costs are justified.
- Customer support requirements remain manageable.
- The commercial model complies with existing open-source licensing obligations.

Commercialisation shall not be mandatory based solely on download counts.

### 22.10 Product decision record

Each significant enhancement decision shall be documented with:

- Decision date.
- Proposed enhancement.
- Source of demand.
- Supporting evidence.
- Estimated implementation effort.
- Estimated maintenance impact.
- Prioritisation score.
- Decision: implement, defer or reject.
- Rationale.
- Target release, if applicable.

Enhancement decisions should be recorded in GitHub Issues or the product documentation.

### 22.11 Definition of sustainable product development

A product shall be considered sustainable when it delivers useful functionality, requires manageable maintenance and allows continued investment in additional products.

The long-term objective is to maintain a portfolio of independently developed products, rather than indefinitely expanding a single application.