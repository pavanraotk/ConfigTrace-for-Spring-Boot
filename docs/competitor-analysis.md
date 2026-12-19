# Competitor Analysis — ConfigTrace for Spring Boot

| Attribute | Details |
|---|---|
| Date | 13 December 2026 |
| Related PRD | `docs/product-requirements.md` (CT-001, v1.2) |
| Method | JetBrains Marketplace listings and public API (download counts, release dates, licences), product documentation and public source repositories |

Download counts are cumulative Marketplace totals on the date above. They show the relative scale of each plugin, not how many people actively use it.

## 1. Summary

**The product idea is not unique.** At least two Marketplace plugins already show Spring Boot properties across profiles in one table, and a third does profile drift analysis that overlaps heavily with the PRD's P0 scope. They are all small (130–2,600 downloads), recent (2025–2026) and maintained by individuals, so no single tool owns the space. But the bare claim "see every profile in one view" no longer sets this product apart.

**Recommendation: go ahead only after sharpening the positioning.** Read-only analysis, strict honesty about what was and wasn't analysed, and a reusable engine are realistic ways to stand out. A plain comparison grid is not. Section 6 has the details.

## 2. Competitive landscape

### 2.1 Direct competitors (cross-profile table or matrix)

| Plugin | Vendor / licence | Downloads | Latest release | Min IDE build |
|---|---|---:|---|---|
| [Spring Config Drift Inspector](https://plugins.jetbrains.com/plugin/33357-spring-config-drift-inspector) | Individual, MIT, [open source](https://github.com/maxmode-now/spring-config-drift-inspector) | 133 | 0.2.1 (Aug 2026) | 253 |
| [Spring Profile Editor](https://plugins.jetbrains.com/plugin/30111-spring-profile-editor) | Individual, proprietary EULA, closed source | 362 | 1.1.3 (Dec 2026) | 243 |
| [Spring Config Table](https://plugins.jetbrains.com/plugin/30833-spring-config-table) | Individual, MIT, [open source](https://github.com/bgcho98/spring-config-table) | 306 | 1.3.0 (Jul 2026) | 251 |
| [YamlLens](https://plugins.jetbrains.com/plugin/21526-yamllens) | Same author as Spring Config Table, MIT | 2,631 | 1.0.8 (Mar 2026) — superseded | 251 |

### 2.2 Adjacent tools (overlap with part of the scope)

| Tool | Overlap | Notes |
|---|---|---|
| [Spring Profiles Merger](https://plugins.jetbrains.com/plugin/25327-spring-profiles-merger) (1,341 downloads) | Merges the files for chosen active profiles into one YAML | Uses the Spring Cloud Config API. One output file, no comparison. Supports builds up to 252.* only |
| [Spring Explyt](https://plugins.jetbrains.com/plugin/28675-spring-explyt) (~24,000 downloads) | Shows runtime property values in `.properties`/`.yml` files during debug sessions | Free full Spring toolkit for Community Edition. Needs a running app with its javaagent. No static cross-profile view |
| [JetBrains Spring Debugger](https://www.jetbrains.com/help/idea/spring-debugger.html) (Ultimate only) | Effective runtime value shown inline, overrides highlighted, links to the source of a value | Runtime and paid. Shows one active profile set, not a comparison |
| Spring Boot Assistant / Spring Assistant / Spring Boot Helper | Completion and documentation for config keys | No cross-profile view |
| IntelliJ built-in diff, and Spring Boot Profile Switcher | Diff of one profile file against base | Compares two files, not individual properties |

## 3. Detailed profiles of the direct competitors

### 3.1 Spring Config Drift Inspector — closest functional overlap

Positioning: "Catch broken environment configuration before it reaches production."

Features, from its listing:

- A key matrix across profiles, with default-profile inheritance handled correctly.
- Missing-key detection. Profiles that override only a few keys are recognised as partial overlays rather than reported as incomplete environments.
- **Relaxed binding:** `driver-class-name`, `driverClassName` and `DRIVER_CLASS_NAME` count as one property.
- Shape drift: the same key is a scalar in one profile and a list or object in another.
- Committed-secret detection with masking. Values are never stored, logged or written to reports.
- Unresolved `${...}` placeholders.
- Contract checks against `spring-configuration-metadata.json` and `@ConfigurationProperties` classes.
- Also covers `.env` and `docker-compose*.yml` files, kept within each config system.
- Refreshes automatically on save. Markdown export for PRs and JSON export for CI gates.
- Jumps to the exact key in the exact file. Does not modify files.
- States its limits openly: no Binder reimplementation, no SpEL, Vault or Config Server.

**Overlap with ConfigTrace P0:** very high. It covers or exceeds FR-001 to FR-009 and FR-012, plus the P1 items US-011 and US-012. It is framed as a linter and inspection tool rather than a browsing view.

**Weaknesses:** very early (v0.2.x, 133 downloads). Needs IntelliJ 2025.3+ (build 253). The broad scope (.env, Compose, metadata contracts) may make it noisy for someone who just wants to *see* the configuration.

### 3.2 Spring Profile Editor — closest UI overlap

Features: a tool window grid with one column per profile. Reads `.yml`, `.properties` **and multi-document YAML**. Inline editing that writes back to the files, with confirmation before overriding an inherited value. Go to Source. Profile filter. Search by key or value. Opens from the Project View context menu. Multi-module selector.

**Overlap with ConfigTrace P0:** very high on the UI: the matrix, profile selection, search and navigation.

**Weaknesses:** closed source under a restrictive EULA. Its listing mentions no secret masking, and its search covers values too, which can expose secrets. No explicit origin classification (Inherited/Override/Profile-only) or analysis-limitation diagnostics are described. Editing makes it a write tool, which some teams will see as a risk.

### 3.3 Spring Config Table (successor to YamlLens)

Features: a "YAML Lens" view showing multiple YAML/Markdown files as a searchable property table, with CSV export and source navigation. Its main approach is to make **a single master Markdown table the source of truth** and generate each environment's YAML from it. It also offers metadata-based type detection and multi-module support.

**Overlap:** moderate. The table view overlaps, but the product is mainly a workflow for authoring configuration.

**Weaknesses:** YAML-first, with `.properties` support not described. The Markdown master workflow asks teams to change how they work. No masking or diagnostics are described. The author also uses the name "YAML Lens", which is close to the earlier working title "Spring Config Lens".

## 4. Feature comparison

✅ = advertised, ➖ = partial, ❌ = not advertised. Based on listings only, so it may understate some competitors.

| Capability | ConfigTrace v0.1 (planned) | Drift Inspector | Profile Editor | Config Table |
|---|:-:|:-:|:-:|:-:|
| Cross-profile matrix | ✅ | ✅ | ✅ | ✅ |
| `.properties` support | ✅ | ✅ | ✅ | ❌ |
| Multi-document YAML | ❌ (v0.2) | ➖ | ✅ | ❌ |
| Explicit origin (Inherited / Override / Profile-only) | ✅ | ➖ | ➖ | ❌ |
| Origin and comparison status kept separate | ✅ | ❌ | ❌ | ❌ |
| Relaxed-binding key normalisation | ✅ | ✅ | ❌ | ❌ |
| Absent shown as neutral, not an error | ✅ | ✅ | ❌ | ❌ |
| Sensitive value masking | ✅ | ✅ | ❌ | ❌ |
| Explicit "unsupported / incomplete" diagnostics | ✅ | ➖ | ❌ | ❌ |
| Source navigation | ✅ | ✅ | ✅ | ✅ |
| Read-only (never modifies files) | ✅ | ✅ | ❌ | ❌ |
| Copy / export | ✅ clipboard | ✅ Markdown/JSON | ❌ | ✅ CSV |
| Auto refresh | ❌ (v0.2) | ✅ | ❓ | ✅ |
| Metadata / `@ConfigurationProperties` checks | ❌ (v0.3) | ✅ | ❌ | ➖ |
| Multi-module | ❌ (v0.3) | ❓ | ✅ | ✅ |
| `.env` / Compose | ❌ | ✅ | ❌ | ❌ |
| Engine reusable outside the IDE (CLI / CI / MCP) | Planned | ➖ JSON for CI | ❌ | ❌ |
| Open source | ✅ Apache 2.0 | ✅ MIT | ❌ | ✅ MIT |

## 5. Market observations

1. **Many builders, little demand so far.** Five or more plugins in this niche appeared in 2025–2026, yet none has passed roughly 2,600 downloads. Developers clearly feel the problem, since several have built tools for it independently. Users haven't adopted any of them in large numbers. That fits the PRD's note that demand is still unvalidated.
2. **Discovery is fragmented.** Searching for this topic turns up different plugins under different names: "drift", "profile editor", "config table", "lens". No tool has an established category name yet.
3. **The runtime approach is free and well funded.** Explyt (free, ~24k downloads) and JetBrains' Spring Debugger show *actual* runtime values. A static tool has to explain why it is still useful without running the app: reviewing PRs, environments you can't run locally, and comparing profiles in CI.
4. **AI assistants are a substitute.** An agent can diff configuration files when asked. The PRD's plan for a reusable engine (CLI or MCP) is a reasonable hedge.

## 6. Recommendations

### 6.1 Positioning

Move away from "see every profile in one view", which others already do, towards:

> **The trustworthy, read-only view of your Spring Boot configuration: it shows exactly where every value comes from, and tells you honestly what it couldn't analyse.**

Points of difference ConfigTrace can realistically defend:

1. **Trust and honesty.** Keep origin and comparison status separate, treat Absent as neutral, never present incomplete results as complete, and show diagnostics for unsupported features. No competitor makes this its headline.
2. **Read-only by design.** Easier to approve in regulated or enterprise environments than an editor that writes to files.
3. **Security defaults.** Masking applies everywhere, search covers keys only, and clipboard and export output is sanitised. Only Drift Inspector matches this.
4. **Engine that works outside the IDE.** A CLI or GitHub Action that posts the same matrix as a PR comment would be a clear gap in the market. Consider moving the CLI earlier: see open decision #10.

### 6.2 Changes to the PRD scope

**Status:** all five changes were adopted in PRD v1.2: the positioning in section 3, goals 10–11, the non-goals in section 6, the roadmap in section 17 and the risks in section 18.

| Change | Rationale |
|---|---|
| Treat multi-document YAML as a near-term priority (v0.1.x or early v0.2) | Profile Editor supports it. It is common in real projects, so leaving it unsupported will often trigger the "unsupported" diagnostic |
| Make `.properties` parity a stated strength | Config Table lacks it |
| Weigh the CLI or PR-comment workflow against auto refresh for v0.2 | Bigger difference from competitors than auto refresh, which they already have |
| Avoid inline editing | Keeps the read-only, trust-first positioning |
| Don't chase Drift Inspector's .env, Compose and metadata scope in the MVP | Scope creep, and you'd be competing where it's already strong |

### 6.3 Naming — decided

The earlier working title, "Spring Config Lens", was too close to *YamlLens* and the "YAML Lens" feature inside Spring Config Table, which come from the same author. It also started with a third-party trademark, which the JetBrains Marketplace approval guidelines discourage.

**Decision:** the product is renamed **ConfigTrace for Spring Boot** (short form: ConfigTrace). "Trace" reflects the positioning: showing where every value comes from. Availability was checked on 2026-12-20 (PRD decision #7): the name is free on the Marketplace, and the plugin ID uses `io.github.pavanraotk.configtrace` because no domain is owned.

### 6.4 Validation before substantial build

- Install Drift Inspector and Profile Editor and try them on a synthetic multi-profile project. Record where each falls short on trust, clarity and accuracy.
- Read their GitHub issues and Marketplace reviews to see what users actually ask for.
- Define one or two "only ConfigTrace can do this" demos for the Marketplace screenshots.

## 7. Sources

- JetBrains Marketplace listings and public API: plugins [33357](https://plugins.jetbrains.com/plugin/33357-spring-config-drift-inspector), [30111](https://plugins.jetbrains.com/plugin/30111-spring-profile-editor), [30833](https://plugins.jetbrains.com/plugin/30833-spring-config-table), [21526](https://plugins.jetbrains.com/plugin/21526-yamllens), [25327](https://plugins.jetbrains.com/plugin/25327-spring-profiles-merger), [28675](https://plugins.jetbrains.com/plugin/28675-spring-explyt)
- Spring Profile Editor licence: https://github.com/cinari4/spring-profile-editor-docs/blob/main/LICENSE.md
- Spring Config Drift Inspector source: https://github.com/maxmode-now/spring-config-drift-inspector
- Spring Config Table source: https://github.com/bgcho98/spring-config-table
- JetBrains Spring Debugger documentation: https://www.jetbrains.com/help/idea/spring-debugger.html
