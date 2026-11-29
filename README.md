# Windloop Weather Beta

Windloop Weather is a personal fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather) for Android. It adds an animated precipitation radar card to the main weather screen and builds on the full-screen map from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

## Download the beta

Open the newest beta under **Releases** and download `windloop-weather-beta.apk` from **Assets**. Open the APK on your Android device. No GitHub account is needed. [Download from GitHub Releases](https://github.com/jsherminator18/breezy-weather-radar/releases)

The Standard beta installs as **Windloop Weather Beta** alongside the official app. Beta releases currently use a separate signing key for each build, so Android may require uninstalling the previous beta first. Uninstalling clears the beta’s settings. [Install guide](INSTALL.md)

## Radar and weather sources

- The radar card centers on the selected location and lets you play or pause recent precipitation and scrub the timeline. Tap the card to expand the map, or use the existing homepage settings to reorder or hide it. [Radar guide](docs/RADAR.md)
- LibreWXR provides the native radar without an API key. Windy, Blitzortung, and WunderMap are available as in-app web maps on the expanded screen. [Radar data and attribution](docs/radar-preview.md#data-and-attribution)
- The beta comes without the upstream release’s built-in weather provider keys. Providers that require a key stay disabled until configured. [Weather source help](HELP.md#weather-sources-in-the-beta)

## Source code and support

- Radar development and signed beta builds come from [`radar-dev`](https://github.com/jsherminator18/breezy-weather-radar/tree/radar-dev).
- For a problem specific to **Windloop Weather Beta**, use the [fork’s issue tracker](https://github.com/jsherminator18/breezy-weather-radar/issues).
- For the official app, releases, and upstream contributions, use the [Breezy Weather project](https://github.com/breezy-weather/breezy-weather).
- See the [build and maintenance guide](docs/radar-preview.md), [privacy policy](PRIVACY.md), and [contribution guide](CONTRIBUTING.md).

The fork retains Breezy Weather’s copyright and licensing under the [LGPL-3.0](LICENSE) and the [additional license terms](LICENSE_ADDITIONAL).
