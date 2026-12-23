# Install Windloop Weather

Windloop Weather runs on Android 7.0 or later. Home-screen widgets require Android 9 or later.

## Download and install

1. Choose **Windloop Weather** for Stable or **Windloop Weather Beta** to try prerelease features. [Latest stable release](https://github.com/jsherminator18/windloop-weather/releases/latest) · [All releases, including Beta](https://github.com/jsherminator18/windloop-weather/releases)
2. Under **Assets**, download `windloop-weather.apk` for Stable or `windloop-weather-beta.apk` for Beta.
3. Open the downloaded APK on your Android device. If prompted, allow installs from the app you used to open the file and follow the installer prompts.

Stable, Beta, and official Breezy Weather can be installed side by side. Each app keeps its own locations and settings.

## Update Windloop

Open **Settings → App updates → Check for app updates**. You can also download a newer APK for your installed channel from GitHub Releases and install it over the existing app.

When **Check for updates automatically** is on, **App update notifications** and **Install updates silently** are also on unless you have changed them yourself. With silent installs on, updates download and install on Wi-Fi or another unmetered connection. Windloop waits until it is no longer on screen to install them, because installing closes the app. You are only notified if an update needs your confirmation, fails, or still hasn’t installed by the next daily check. Android must allow Windloop to install apps. If it doesn’t yet, Windloop asks when you turn on automatic checks, and **Install updates silently** stays off and greyed out until you tap **Allow app installs in Android settings** and allow it. Android may still ask you to confirm an update. To only be told about updates, turn **Install updates silently** off.

If Android reports a signature mismatch when replacing a development build or an older beta, the installed APK was signed with a different key. Uninstall that build before installing the APK from Releases. Uninstalling clears that installation’s saved locations and settings.

### Obtainium

Add `https://github.com/jsherminator18/windloop-weather` in Obtainium. Set the APK filter to `windloop-weather[.]apk$` for Stable. For Beta, enable **Include prereleases** and set the filter to `windloop-weather-beta[.]apk$`. Use the configuration for the channel you installed. [Obtainium documentation](https://github.com/ImranR98/Obtainium)

To build your own APK, see the [build and release guide](docs/BUILD_AND_RELEASE.md).
