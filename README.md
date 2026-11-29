# Breezy Weather Radar Fork

**Weather Radar Preview** is a personal fork of [Breezy Weather](https://github.com/breezy-weather/breezy-weather) for Android. It adds an animated precipitation radar card to the main weather screen and builds on the full-screen map from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

## Download the preview

Open the latest successful run of **Weather Radar Preview APK** while signed in to GitHub. Under **Artifacts**, download and extract **weather-radar-preview**, then open `weather-radar-preview.apk` on your Android device. [GitHub Actions](https://github.com/jsherminator18/breezy-weather-radar/actions/workflows/radar-preview.yml)

The Standard preview installs as **Weather Radar Preview** alongside the official app. GitHub builds currently use a separate signing key for each run, so Android may require uninstalling the previous preview first. Uninstalling clears the preview’s settings. [Install guide](INSTALL.md)

## Radar and weather sources

- The radar card centers on the selected location and lets you play or pause recent precipitation and scrub the timeline. Tap the card to expand the map, or use the existing homepage settings to reorder or hide it. [Radar guide](docs/RADAR.md)
- LibreWXR provides the native radar without an API key. Windy, Blitzortung, and WunderMap are available as in-app web maps on the expanded screen. [Radar data and attribution](docs/radar-preview.md#data-and-attribution)
- The preview comes without the upstream release’s built-in weather provider keys. Providers that require a key stay disabled until configured. [Weather source help](HELP.md#weather-sources-in-the-preview)

## Source code and support

- Radar development and signed preview builds come from [`radar/upstream-preview`](https://github.com/jsherminator18/breezy-weather-radar/tree/radar/upstream-preview).
- For a problem specific to **Weather Radar Preview**, use the [fork’s issue tracker](https://github.com/jsherminator18/breezy-weather-radar/issues).
- For the official app, releases, and upstream contributions, use the [Breezy Weather project](https://github.com/breezy-weather/breezy-weather).
- See the [build and maintenance guide](docs/radar-preview.md), [privacy policy](PRIVACY.md), and [contribution guide](CONTRIBUTING.md).

The fork retains Breezy Weather’s copyright and licensing under the [LGPL-3.0](LICENSE) and the [additional license terms](LICENSE_ADDITIONAL).
