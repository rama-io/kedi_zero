# Kedi Zero

**Manage app versions straight from their source.**

| Home | Versions | About |
| - | - | - |
| ![Home](./fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Versions](./fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![About](./fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) |

Designed to support Android API 21 (Android 5.0) through the latest Android versions, with zero dependencies and a focus on small size and long-term stability.

> Kedi Zero does not use accounts, tokens or trackers. It only talks to the sources you add.

---

## Usage

- Add an app: Press **ADD APP** on the Home page and paste the repository link. The source is picked from the link.
- Check for updates: Pull the list down past the top and let go. This also happens once a day on its own.
- Open an app: Click it in the list to see every file of every version the source offers.
- Switch version: Click a file and confirm. Android then asks you to approve the install.
- Change the source: Edit the link at the top of the app page and click the disk to save it.
- Backup: Export and import your list from Settings.

### Icons: What the icons tell you
- Source icon (Home): The initials of the source with a circle behind them.
  - `gh` GitHub, `gl` GitLab, `co` Codeberg, `fd` F-Droid.
  - Dimmed: Nothing new. Full color: An update is available.
- Android icon (app page): Full color is the file you have installed. Dimmed is any other file.
- Bar under a file: The download progress of that file.

> Several files can share one version (f-droid, signer or regular builds). The file name is shown so you can pick the one you want.

---

## Supported sources

| Source | Example link |
| - | - |
| GitHub | `https://github.com/owner/repo` |
| GitLab | `https://gitlab.com/owner/repo` |
| Codeberg | `https://codeberg.org/owner/repo` |
| F-Droid | `https://f-droid.org/packages/package.name` |

Pre-releases are always listed. A source with no apks can still be added; its versions page will be empty.

---

## Installation

<p>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/rama-io/kedi_zero">
    <img src="https://rama-io.github.io/img/obtainium.svg" alt="Get Kedi Zero From Obtainium">
  </a>
  &nbsp;
  <a href="https://github.com/rama-io/kedi_zero/releases/latest">
    <img src="https://rama-io.github.io/img/github.svg" alt="Get Kedi Zero From GitHub">
  </a>
</p>

---

## Acknowledgements

Built on the [Mako Zero](https://github.com/rama-io/mako_zero) base. Inspired by [Obtainium](https://github.com/ImranR98/Obtainium).