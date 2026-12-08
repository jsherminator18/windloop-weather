<p align="center">
  <img src="docs/windloop-logo.webp" width="112" height="112" alt="Windloop Weather logo">
</p>

<h1 align="center">Windloop Weather</h1>

<p align="center">Animated radar, detailed forecasts, and customizable weather widgets for Android.</p>

Windloop Weather builds on [Breezy Weather](https://github.com/breezy-weather/breezy-weather), with a radar loop on the main weather screen and changes to forecasts, widgets, and weather source selection.

> [!NOTE]
> Windloop supports your freedom to install Android apps from sources you choose. Learn how Android’s developer verification requirements affect independent app distribution. [Keep Android Open](https://keepandroidopen.org/)

## Download

| Channel | APK | Where to get it |
| --- | --- | --- |
| **Windloop Weather** | `windloop-weather.apk` | [Latest stable release](https://github.com/jsherminator18/windloop-weather/releases/latest) |
| **Windloop Weather Beta** | `windloop-weather-beta.apk` | [Newest prerelease on GitHub Releases](https://github.com/jsherminator18/windloop-weather/releases) |

Open the APK on your Android device to install it. Stable, Beta, and official Breezy Weather can be installed side by side. On current releases, open **Settings → App updates → Check for app updates** to check for a newer build in your channel. [Install guide](INSTALL.md)

## What Windloop adds

- **A radar loop right on the forecast screen.** Play or scrub through recent precipitation and see a short-term nowcast where available. The radar follows the selected location, and the same color settings carry over when you open the full-screen map. [Radar guide](docs/RADAR.md)
- **More detail in the forecast.** Swipe between days to see each day’s weather cards and sky background. Scroll across hourly charts to see how conditions change, with rain-chance trends and wind direction shown on the forecast cards.
- **Distinct animated skies.** Mostly sunny, overcast, fog, and haze each have their own scene. With the gravity sensor setting enabled, the sky layers move as you tilt your phone.
- **Widgets with their own locations.** Show home on one widget and work on another. Reorder cities in **Multi city**, switch **Trends** between hourly and daily views, or resize **Forecast** to show more detail. [Widget setup](HELP.md#widgets)
- **Weather sources that adapt to where you are.** Set your preferred providers once. Windloop can use another provider when a preference lacks coverage, and you can choose a specific provider for any location. [Location settings](HELP.md#locations)
- **Quiet weather refreshes.** Windloop keeps the last forecast on screen while it updates older data when you open the app. If a background refresh fails, tap its notification for details. [Weather updates](HELP.md#weather-updates)

## Support and development

- Report Windloop-specific bugs in the [Windloop issue tracker](https://github.com/jsherminator18/windloop-weather/issues). Use the [Breezy Weather project](https://github.com/breezy-weather/breezy-weather) for issues with the official app and upstream contributions.
- Stable releases come from [`main`](https://github.com/jsherminator18/windloop-weather/tree/main), and prereleases come from [`beta`](https://github.com/jsherminator18/windloop-weather/tree/beta). See the [build and release guide](docs/radar-preview.md) and [contribution guide](CONTRIBUTING.md).
- Find answers in [Windloop help](HELP.md), browse the [release history](CHANGELOG.md), or see the [privacy policy](PRIVACY.md) and [app integrations](3RD_PARTY.md).

Windloop Weather retains Breezy Weather’s copyright and is distributed under the [LGPL-3.0](LICENSE) and [additional license terms](LICENSE_ADDITIONAL).
