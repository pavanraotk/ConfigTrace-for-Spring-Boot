# Changelog

The Marketplace release notes are in `<change-notes>` in `intellij-plugin/src/main/resources/META-INF/plugin.xml`.

## 0.1.2 (unreleased)

### Added

- Tree view: **View → Tree** groups properties by the parts of their keys, next to the same Base, profile or file columns. Flat remains the default, and the choice is remembered per project.
- Closed groups show how many properties inside them differ, and the toolbar has **Expand All** and **Collapse All**.
- Searching in the tree view opens the groups that lead to a match. Clearing the search restores the groups as they were.
- The number of matching properties is shown next to the search field, and an empty result offers to clear the search.
- Double-clicking a property's name opens the first file that declares it. Double-clicking a value works as before.

### Changed

- Search also finds a key as it is written in your files, such as `apiUrl` for `payment.api-url`.
- The filters wrap onto a second line when the tool window is narrow.

### Security

- Swing's built-in table copy, which could have included unmasked values, is turned off. Copy as Markdown and Copy as TSV are unchanged and always masked.

Analysis, inheritance and comparison results are unchanged. Supported IDEs are unchanged (IntelliJ 2025.3 and newer).

## 0.1.1 (2026-12-31)

### Added

- Manual comparison: select individual `.yml`, `.yaml` and `.properties` files from any folder or module, with any file name, and compare them independently, with no inheritance or overrides between them.
- Editable, unique column names with suggested defaults, and column reordering. Names appear in the matrix, diagnostics and copied Markdown and TSV.
- A notice above the matrix, in both modes, that runtime overrides are not evaluated.
- The analysis mode, selected files, column names and order are remembered per project in the local workspace settings. Configuration values are never stored.
- `examples/multi-module-service`, a synthetic example with main, unit test and component test configuration.

### Changed

- The profile and summary labels moved to their own row, below the new mode selector.

### Fixed

- A configuration value that starts with `<html>` is shown as plain text instead of being rendered.

Automatic discovery and profile inheritance are unchanged and remain the default. Supported IDEs are unchanged (IntelliJ 2025.3 and newer).

## 0.1.0 (2026-12-30)

- First release: comparison matrix for Base and every profile, value origins, profile selection, search and filters, go to source, masked secrets, copy as Markdown or TSV, and diagnostics.
