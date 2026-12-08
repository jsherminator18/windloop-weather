# Windloop Weather integrations

Windloop can share weather data with Gadgetbridge when you enable the integration. Gadgetbridge can pass that data to compatible watches and other wearables. [Gadgetbridge](https://gadgetbridge.org/)

Windloop also exposes a weather content provider for Android apps that support it. The authority uses the installed app’s package ID followed by `.provider.weather`. Integration developers can refer to the provider implementation and the upstream documentation for the inherited interface. [Windloop provider implementation](app/src/main/kotlin/org/breezyweather/background/provider/WeatherContentProvider.kt) · [Upstream interface notes](https://github.com/breezy-weather/breezy-weather/discussions/2089)
