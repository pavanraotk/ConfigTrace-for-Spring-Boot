# Images

Screenshots and short GIFs for the main README and the JetBrains Marketplace listing (PRD section 14).

## Captures

| File | Shows | Example |
|---|---|---|
| `matrix.png` | The matrix: inherited, override, profile-only and absent values, with masked secrets | `payments-service` |
| `diagnostics.png` | Unsupported cells, Unknown status and the diagnostics list (the empty space between table and list is cropped out) | `broken-service` |
| `masked-secrets.png` | The same rows masked by default, then revealed on request | `payments-service`, search `datasource` |
| `demo.gif` | *To do (by hand, after US-010):* 10–20 s showing open, search, filter Different, double-click to jump to source | `payments-service` |

The copied-Markdown example in the main README is text taken from the engine's output, not an image.

### Retaking them

1. Run `./gradlew :intellij-plugin:runIdeExample` (add `-Pexample=broken-service` for diagnostics).
2. Hide the Project tool window, open ConfigTrace and choose **Window → Active Tool Window → Maximize Tool Window**.
3. Capture the window (on macOS, `screencapture -l <window-id> -o`) and crop to the ConfigTrace tool window, keeping the IDE's own title bar and project tree out of the image.

## Guidelines

- **Use synthetic data only.** No real hostnames, credentials or employer code (PRD section 18).
- **Format:** PNG for screenshots; GIF under about 5 MB for animations. Crop to the tool window and use the default Light or Dark theme.
- **No video files here.** Git keeps every version of a binary in history. Upload longer videos by dragging them into the README editor on github.com, which hosts them outside the repository, or use a YouTube link for the Marketplace.
- **Re-capture** when the UI changes. Replacing a file keeps the old one in history, so avoid frequent re-captures of large images.
