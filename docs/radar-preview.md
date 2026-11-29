# Weather Radar Preview

This personal Breezy Weather fork uses the full-screen radar from [upstream pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928). The preview uses the Standard variant, which includes the native LibreWXR map plus the Windy, Blitzortung, and WunderMap WebViews.

1. Open the latest successful [Weather Radar Preview APK workflow run](https://github.com/jsherminator18/breezy-weather-radar/actions?query=branch%3Aradar%2Fupstream-preview) while signed in to GitHub.
2. In **Artifacts**, download and extract **weather-radar-preview**. Open `weather-radar-preview.apk` on your phone.
3. Add or select a location, then scroll to the **Radar** card on the weather screen. Press **Play radar** to loop recent precipitation or drag the timeline to pick a frame. Tap the map or **Open weather map** to expand it. The top bar also has a **Radar** shortcut. Use the existing card settings to change its order or hide it.

LibreWXR uses NEXRAD colors when the provider offers that palette and keeps north at the top while you zoom. In Standard, choose **WunderMap** in the expanded map's source menu to view Weather Underground's map within the app. The external-open button also lets you open the same map in your browser.

The app uses its own Android package ID and can be installed beside Breezy Weather. GitHub uses a separate test signing key for each run. Android may require uninstalling an earlier **Weather Radar Preview** build before installing a newer one, which clears the preview's settings.

To build in Codex Cloud, run `bash scripts/package-radar-preview.sh` from the checkout root. The script uses the existing Android setup and writes a signed APK to `app/build/outputs/apk/basic/release/weather-radar-preview.apk`. The local test key stays in the Android tool directory for subsequent builds.

The fork retains Breezy Weather's LGPL-3.0 license and upstream attribution. Radar imagery is provided by [LibreWXR](https://librewxr.net/#licensing) under CC BY 4.0. Italian radar imagery is credited to Radar-DPC and uses CC BY-SA 4.0. Satellite-derived observed precipitation is from NOAA Enterprise Rain Rate (RRQPE). The basemap is [OpenFreeMap](https://openfreemap.org/) with data from OpenStreetMap contributors.

## Check the preview before pushing

Run `bash scripts/check-radar-preview.sh` in Codex Cloud. It checks formatting and shell script syntax, validates the preview workflow YAML when PyYAML is available, and compiles Kotlin for Standard and Freenet. GitHub Actions uses the packaging script to build and verify the signed Standard APK, including the Radar label in both packaged home toolbars.

Enable the tracked pre-push hook in each clone with `git config --local core.hooksPath .githooks`. A push to `radar/upstream-preview` runs the check from the clean checkout of the commit being pushed. Live tile delivery is checked separately because it depends on the provider and network.
