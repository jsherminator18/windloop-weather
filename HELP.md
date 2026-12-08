# Windloop Weather help

[Install or update Windloop](INSTALL.md) · [Use the radar](docs/RADAR.md) · [Report a Windloop issue](https://github.com/jsherminator18/windloop-weather/issues)

## Weather sources and API keys

Windloop releases use your personal API keys for providers that require one. A source marked **Not configured** may need a key. Enter weather and search provider keys in **Settings → Weather sources**. Configure location providers such as Baidu IP Location in **Settings → Location**.

The public Open-Meteo service, the US National Weather Service, and LibreWXR radar work without an API key. [Weather source guide](docs/SOURCES.md)

## Locations

- **Change defaults for all locations.** Use **Settings → Weather sources**. Locations with no override inherit these defaults.
- **Change a single location.** Open **Edit this location → Weather sources** and choose a provider. Select **Use app default** to inherit future changes.
- **Show an address for your current location.** Choose an **Address lookup** provider in **Settings → Weather sources**. Forecasts use coordinates, so they can still work when the address is unavailable.

## Troubleshoot a refresh

| Message or symptom | What to check |
| --- | --- |
| Network unavailable or request timed out | Retry on a working connection. If it keeps happening, check your VPN, custom DNS, or firewall settings. |
| Invalid or incomplete data, or failed to parse weather data | Retry later or try a different source. If the error persists, report the source and an affected city. You can provide a nearby city if it reproduces the problem. |
| API key missing, unauthorized, or request limit reached | Check that the key is configured, the provider plan covers the feature you selected, and the account has requests remaining. |
| Source failed to find a matching location or is unavailable | Pick another provider for that location. Some sources only cover certain regions. |
| Incompatible forecast source times | Try a different forecast, air quality, or pollen provider. Some providers report data at different points within the hour. |
| Secure connection failed | Try another source or network to see where the error occurs. If it persists, include your Android version and the affected source in your report. |

When a background refresh fails, tap the notification to see the error details in Windloop.

## Weather updates

Swipe down on the main weather screen to refresh manually. To change the schedule, use **Settings → Background updates**. Android schedules background work and can delay it. If updates stop, check whether battery optimization or a paused work or private profile is restricting Windloop.

For details on caching and refresh behavior, see [Weather updates](docs/UPDATES.md). App updates are managed separately in **Settings → App updates**. [Install and update guide](INSTALL.md)

## Widgets

On Android 9 or later, open your launcher’s widget picker and find Windloop Weather. Choose **Current weather**, **Forecast**, **Trends**, **Clock + Daily**, or **Multi city**. You can select locations during setup. If readings stop updating, check the selected location in Windloop and review the background update settings.

## Report a problem

Include your Windloop version and channel, Android version, device model, and steps to reproduce the issue. For a weather issue, also include the provider and affected feature. To share crash logs, open **Settings → About → Debug → Share crash logs** and review the file before posting it. [Windloop issue tracker](https://github.com/jsherminator18/windloop-weather/issues)
