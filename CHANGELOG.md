<h1 align="center">Octavia Changelog</h1>

<p align="center">
  <a href="#rc-vii--nautilus">RC VII</a> ·
  <a href="#rc-vi--kraken">RC VI</a> ·
  <a href="#rc-v--tidal">RC V</a> ·
  <a href="#rc-iv--tetrix">RC IV</a> ·
  <a href="#rc-iii--pulse">RC III</a> ·
  <a href="#rc-ii--bastion">RC II</a> ·
  <a href="#rc-i--genesis">RC I</a>
</p>

## Release Summary

| Release | Title | Date | Focus |
|---|---|---|---|
| RC VII | Nautilus | 8 Dec 2026 | Releases: draft, attach files, publish |
| RC VI | Kraken | 7 Dec 2026 | Upload files, terminal octopus icon |
| RC V | Tidal | 7 Dec 2026 | Pull to refresh on repository pages |
| RC IV | Tetrix | 7 Dec 2026 | Compact top bar, wallpaper-coloured icon |
| RC III | Pulse | 7 Dec 2026 | Tap-to-replay contribution animation |
| RC II | Bastion | 7 Dec 2026 | Crash reports, offline mode, paging, encrypted token |
| RC I | Genesis | 7 Dec 2026 | Material You GitHub client |

## RC VII · Nautilus

*8 December 2026*

**Added**
- **Releases** tab on every repository, with Draft, Pre-release and Latest badges.
- Release page with rendered notes and attached files showing size, download count and SHA-256.
- **Draft release**: tag, branch, title, notes and pre-release switch; **Import notes from .md file** fills the notes (and the title from its first heading).
- **Attach files** to a release with the same sheet as uploads: progress, replace warning and retry. Files up to 1 GB.
- **Edit**, **Publish** and **Delete** a release, each with a confirm step. Deleting keeps the tag.

## RC VI · Kraken

*7 December 2026*

**Added**
- Upload files to your repositories in three ways: the **Upload** button in the Files tab, **Share → Octavia** from any app, and **drag and drop** in split screen.
- A confirm sheet before anything is sent: folder, branch, editable commit message, and a warning when a file will be replaced.
- Progress for each file, a clear message if one fails, and **Retry failed**.

**Changed**
- New icon: the octopus now has a terminal prompt `>_` for a face, slightly smaller with more space around it. Black on white in light mode, white on black in dark mode, instead of following the wallpaper. Themed icons still work on Android 13 and newer.
- Splash screen matches: white in light mode, black in dark mode.
- Files stream straight from your phone to GitHub, so large files (up to 25 MB) don't load into memory at once.
- Upload controls only appear on repositories you can write to.

## RC V · Tidal

*7 December 2026*

**Added**
- Pull to refresh on repository pages, on the README, the Files list and the header, with a circular spinner.
- One pull reloads the repository details, licence, README, files and star state together.

**Changed**
- The current page stays on screen while it reloads, instead of going blank.
- Licences GitHub can't match to a standard one now show by name instead of being hidden.

**Fixed**
- A repository page kept showing old details, such as a changed licence, until the app was reopened.

## RC IV · Tetrix

*7 December 2026*

**Changed**
- On Android 12 and newer, the app icon and splash screen take their colours from your wallpaper, even without themed icons.
- The tall title bar on every tab is replaced by a compact one. It slides away as you scroll down and comes back as you scroll up, so more of the screen shows content.

## RC III · Pulse

*7 December 2026*

**Added**
- README in the F3Nyx layout, with new banner, How It Works and features graphics.
- Each release now includes `SHA256SUMS.txt`.
- Live contribution chart: tap it to replay. Squares pop in from today back through the year while the total counts up.
- Light haptic tap, and the chart scrolls back to the latest weeks before it plays.

**Changed**
- The animation plays only when tapped, never on its own.
- Android's "Remove animations" setting shows the chart instantly.
- The first month label shows when the chart begins early in that month.

## RC II · Bastion

*7 December 2026*

**Added**
- Crash reports: any crash is saved and shown on the next launch, with a Share button.
- Offline mode: pages you've opened are saved and shown with an "Offline" notice when there's no network.
- Readable messages for GitHub's hourly limit (with reset time), slow-down requests, missing pages and server errors.
- Repositories, stars, notifications, search and profiles now load more as you scroll instead of stopping at 100.
- Copy button in the file viewer.
- Unit tests and lint checks run on every build.

**Changed**
- New launcher icon: octopus with curled tentacles and commit-tipped branches.
- Screen data is kept in ViewModels, so it survives rotation and switching apps.
- Every request is checked against GitHub's saved copy. Unchanged pages load instantly and don't use up the hourly limit.
- The token is encrypted with the Android Keystore. RC I tokens are moved over automatically.
- Repos filter uses GitHub's own Public/Private filter.

**Fixed**
- An expired or revoked token now returns to sign-in with a clear message instead of failing on every screen.
- Duplicate items while paging could crash a list.
- Very long lines (such as minified code) are clipped so the file viewer stays responsive.
- Text selection across a long scrolling file is removed, as it could crash.
- README pages no longer reload on every redraw.
- A quick double back tap could empty the screen stack.

## RC I · Genesis

*7 December 2026*

**Added**
- Token sign-in, Home with profile and contribution chart, Repos, Stars, Inbox and Search tabs.
- Repository page with README and file browser; code, Markdown, image and SVG viewer.
- Material 3 with dynamic colour, themed adaptive icon, splash screen.
- GitHub Actions build that publishes the APK on `RC-*` tags.

<p align="center"><sub><a href="README.md">README</a> · <a href="https://github.com/Adishura-05/Octavia/releases">Releases</a></sub></p>
