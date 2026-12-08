<p align="center">
  <img src="docs/windloop-logo.webp" width="112" height="112" alt="Windloop Weather logo">
</p>

<h1 align="center">Windloop Weather</h1>

<p align="center">Animated radar, detailed forecasts, and customizable weather widgets for Android.</p>

Windloop Weather builds on [Breezy Weather](https://github.com/breezy-weather/breezy-weather), with a radar loop on the main weather screen and changes to forecasts, widgets, and weather source selection.

## Download

| Channel | APK | Where to get it |
| --- | --- | --- |
| **Windloop Weather** | `windloop-weather.apk` | [Latest stable release](https://github.com/jsherminator18/windloop-weather/releases/latest) |
| **Windloop Weather Beta** | `windloop-weather-beta.apk` | [Newest prerelease on GitHub Releases](https://github.com/jsherminator18/windloop-weather/releases) |

Open the APK on your Android device to install it. Stable, Beta, and official Breezy Weather can be installed side by side. On current releases, open **Settings → App updates → Check for app updates** to check for a newer build in your channel. [Install guide](INSTALL.md)

## What Windloop adds

- **Radar on the main weather screen.** Play or pause the loop, scrub recent precipitation, or tap the map to expand it. The card centers on your selected location and shows the closest available Nowcast frame or the latest observation. You can move or hide the card in homepage settings. [Radar guide](docs/RADAR.md)
- **Full-screen radar and weather maps.** Native LibreWXR radar works without an API key. The expanded map also offers Windy, Blitzortung, and WunderMap. [Radar data and attribution](docs/radar-preview.md#data-and-attribution)
- **Daily and hourly forecast refinements.** Forecast cards show precipitation chance trends and wind direction arrows. Swipe between days in **Daily Forecast** to see weather tiles and backgrounds for the selected day.
- **Five redesigned home-screen widgets.** Choose from current weather, forecast, trends, clock with daily weather, and multi-city. Pick locations for individual widgets and choose a Material You or transparent background. Widgets require Android 9 or later.
- **Weather sources for each location.** Set weather source defaults app-wide and override them for individual locations. Sources that require a personal API key are marked in **Settings → Weather sources**. Check **More → Data sources** on the main weather screen for attribution. [Weather source help](HELP.md#weather-sources-and-api-keys)

## Support and development

- Report Windloop-specific bugs in the [Windloop issue tracker](https://github.com/jsherminator18/windloop-weather/issues). Use the [Breezy Weather project](https://github.com/breezy-weather/breezy-weather) for issues with the official app and upstream contributions.
- Stable releases come from [`main`](https://github.com/jsherminator18/windloop-weather/tree/main), and prereleases come from [`beta`](https://github.com/jsherminator18/windloop-weather/tree/beta). See the [build and release guide](docs/radar-preview.md) and [contribution guide](CONTRIBUTING.md).
- Find answers in [Windloop help](HELP.md), browse the [release history](CHANGELOG.md), or see the [privacy policy](PRIVACY.md) and [app integrations](3RD_PARTY.md).

Windloop Weather retains Breezy Weather’s copyright and is distributed under the [LGPL-3.0](LICENSE) and [additional license terms](LICENSE_ADDITIONAL).
