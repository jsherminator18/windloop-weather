# Contribute to Windloop Weather

Report bugs and suggest changes in the Windloop issue tracker. Include your app version and channel, steps to reproduce the issue, and the expected result. For changes to radar or weather data, include the affected provider and a location that shows the behavior. [Windloop issues](https://github.com/jsherminator18/windloop-weather/issues)

For changes that belong in the original app, see the [Breezy Weather contribution guide](https://github.com/breezy-weather/breezy-weather/blob/main/CONTRIBUTING.md).

## Prepare a pull request

1. Fork Windloop Weather and create a branch from `beta` for development changes. Stable releases are built from `main`. [Build and release guide](docs/BUILD_AND_RELEASE.md)
2. Test the affected feature. GitHub checks formatting, compiles the app, and runs unit tests on every pull request that changes code. On x86_64 Linux, you can optionally run `bash scripts/check-formatting-and-compile-kotlin.sh` first.
3. Describe what changed and how you verified it in your pull request. Include screenshots for visible changes and link any related issue.

## Add a weather source

Start with the [supported source list](docs/SOURCES.md) and [coverage research](docs/COVERAGE.md). Include a link to the API documentation, which regions and data types it covers, how the app can look up a forecast from coordinates, and any API key or subscription requirements. For a main forecast source, include details about hourly data.

- Use an existing implementation, such as [Pirate Weather](app/src/main/kotlin/org/breezyweather/sources/pirateweather), as a starting point. Choose a unique lowercase source ID and register the provider in [SourceManager](app/src/main/kotlin/org/breezyweather/sources/SourceManager.kt).
- Implement the interfaces for the features the API supplies. `LocationParametersSource` can resolve coordinates to a provider-specific city or station ID. `ConfigurableSource` handles settings such as user API keys.
- Leave unavailable fields empty so the app can handle missing data consistently. When mapping daily forecasts, check whether an overnight minimum belongs to the preceding night or the following night.
- Test valid responses, missing fields, and unsupported locations. Update the [source guide](docs/SOURCES.md) with the features, coverage, and setup steps.
