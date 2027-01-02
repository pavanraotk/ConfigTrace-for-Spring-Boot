# Images

Screenshots and short GIFs for the main README and the JetBrains Marketplace listing (PRD section 14).

## Captures

| File | Shows | Example |
|---|---|---|
| `matrix.png` | The IDE with `application-dev.yml` open and ConfigTrace below: every row and profile, with inherited, override, profile-only and absent values and a masked secret | `payments-service` |
| `tree-view.png` | Tree view: some groups open, others closed with their number of differences, and a masked secret | `payments-service`, **View** set to **Tree** |
| `inherited-vs-override.png` | `payment.timeout` selected after a double-click on its prod cell: the editor has jumped to the override in `application-prod.properties` | `payments-service` |
| `masked-secrets.png` | Composite of two crops of the matrix (Property to prod columns): the password row masked by default, then revealed on request | `payments-service`, password row selected |
| `diagnostics.png` | The IDE with the invalid `application-dev.yml` open: Unsupported cells, Unknown status and the diagnostics list | `broken-service` |
| `tree-search.png` | Tree view while searching for `datasource`: the number of matches, and only the matching branch, opened | `payments-service`, **View** set to **Tree** |
| `manual-comparison.png` | Manual mode: the main, unit test and component test `application.yml` side by side, with the notice that runtime overrides are not evaluated | `multi-module-service`, the three files named Main, Unit Test and Component Test |
| `select-files.png` | The Select Configuration Files dialog over the IDE window: composite of the two windows, captured separately, at their real positions | `multi-module-service` |
| `demo.gif` | *To do (by hand, after US-010):* 10–20 s showing open, search, filter Different, double-click to jump to source | `payments-service` |

The copied-Markdown example in the main README is text taken from the engine's output, not an image.

### Retaking them

Marketplace previews are close to 16:10, so capture the whole IDE window, not a strip of the tool window.

1. Run `./gradlew :intellij-plugin:runIdeExample` (add `-Pexample=broken-service` for diagnostics). The window opens at about 1400×950 points.
2. Hide the Project tool window, open the file named above in the editor, and open ConfigTrace docked at the bottom. Drag the divider so the editor shows the whole file and the table shows every row.
3. Capture the window without its shadow (on macOS, `screencapture -o -l <window-id>`), then crop off the window's title bar (the top 84 pixels on a Retina display) so the IDE's own toolbar is not shown.
4. Move the mouse pointer out of the window first, and click away from the search field so no text cursor shows.

The listing order on the Marketplace is matrix, tree-view, tree-search, manual-comparison, select-files, inherited-vs-override, masked-secrets, diagnostics.

## Guidelines

- **Use synthetic data only.** No real hostnames, credentials or company-specific values.
- **Format:** PNG for screenshots; GIF under about 5 MB for animations. Crop to the tool window and use the default Light or Dark theme.
- **No video files here.** Git keeps every version of a binary in history. Upload longer videos by dragging them into the README editor on github.com, which hosts them outside the repository, or use a YouTube link for the Marketplace.
- **Re-capture** when the UI changes. Replacing a file keeps the old one in history, so avoid frequent re-captures of large images.
