# Radar in Windloop Weather Beta

The **Radar** card on the main weather screen shows recent precipitation from LibreWXR, centered on the selected location. Press **Play radar** to animate the history or drag the slider to an individual time. Tap the map or **Open weather map** to expand it.

Radar and basemap credits are listed under **More → Data sources** at the bottom of the main weather screen.

Use the homepage card settings to reorder or hide the card. The native map defaults to NEXRAD colors when LibreWXR offers that palette and stays oriented north. Changes to **Radar colors** apply to both the expanded map and the home card. The expanded map’s source menu also offers Windy, Blitzortung, and WunderMap as in-app web maps.

Tap **Radar legend** in the expanded map’s top bar to see the active LibreWXR palette’s reflectivity scale in dBZ. Windloop shows the scale when the published table matches the server’s active palette version. [LibreWXR color table](https://github.com/JoshuaKimsey/LibreWXR/blob/main/src/librewxr/colors/color_table.csv)

See the [beta guide](radar-preview.md) for installation and [data attribution](radar-preview.md#data-and-attribution). For upstream radar development, see [Breezy Weather pull request #2928](https://github.com/breezy-weather/breezy-weather/pull/2928).

## Other radar and weather maps

The following alternatives are listed in the upstream Breezy Weather documentation.

### Open source apps and websites

Websites below often offer closed source apps as well, but adding a bookmark to your home screen is usually more privacy-conscious.

<table>
<thead>
    <tr>
        <th>Name</th>
        <th>Model</th>
        <th>Forecast length</th>
        <th>Sources</th>
    </tr>
</thead>
<tbody>
    <tr>
        <td><a href="https://osmand.net/">OsmAnd</a><br />(<a href="https://osmand.net/docs/user/plugins/weather/">Weather plugin</a>)</td>
        <td>Paid, subscription</td>
        <td>
            <ul>
                <li>1-hour step</li>
                <li>7 days</li>
            </ul>
        </td>
        <td>
            <ul>
                <li>GFS</li>
                <li>ECMWF</li>
            </ul>
        </td>
    </tr>
    <tr>
        <td><a href="https://www.rainviewer.com/weather-radar-map-live.html">RainViewer</a></td>
        <td>Free</td>
        <td>
            <ul>
                <li>10-min step</li>
                <li>Past 2 hours</li>
            </ul>
        </td>
        <td>
            <a href="https://www.rainviewer.com/sources.html">Full list</a>
        </td>
    </tr>
    <tr>
        <td><a href="https://www.ventusky.com/">Ventusky</a></td>
        <td>Free</td>
        <td>
            <ul>
                <li>1-hour step (3-hour and 6-hour steps after a few days)</li>
                <li>15 days</li>
                <li>Archive back to 1979</li>
            </ul>
        </td>
        <td>
            <ul>
                <li><strong>NOAA</strong>: GFS, HRRR, RTOFS, NBM</li>
                <li><strong>DWD</strong>: ICON, ICON (EU), ICON (DE)</li>
                <li>CMC: GEM</li>
                <li>FMI: SILAM</li>
                <li>ECMWF</li>
                <li>Met Office: UKMO, UKMO (UK)</li>
                <li>Météo France: AROME</li>
                <li>Meteorologisk institutt: MEPS (NO), WAVEWATCH (NO)</li>
            </ul>
        </td>
    </tr>
    <tr>
        <td><a href="https://www.windy.com/">Windy.com</a></td>
        <td>Freemium</td>
        <td>
            <ul>
                <li>Free:
                    <ul>
                        <li>3-hour step</li>
                        <li>6 days</li>
                    </ul>
                </li>
                <li>Paid:
                    <ul>
                        <li>1-hour step</li>
                        <li>10 days</li>
                        <li>1-year archive</li>
                    </ul>
                </li>
            </ul>
        </td>
        <td>
            <ul>
                <li>ECMWF 9 km</li>
                <li>UKV 2 km</li>
                <li>GFS 22 km</li>
                <li>ICON-D2 2.2 km, ICON-EU 7 km, ICON 13 km</li>
                <li>NEMS 4 km</li>
                <li>AROME 1.3 km</li>
            </ul>
        </td>
    </tr>
    <tr>
        <td><a href="https://severeweather.wmo.int/">WMO Severe Weather Information Centre</a></td>
        <td>Free</td>
        <td>N/A</td>
        <td><a href="https://severeweather.wmo.int/sources.html">136 issuing organizations</a></td>
    </tr>
</tbody>
</table>


### Features

| Name                                                                    | Precipitation | Temperature | Wind | Clouds | Pressure | Waves | Air quality | Other                                                                            |
|-------------------------------------------------------------------------|---------------|-------------|------|--------|----------|-------|-------------|----------------------------------------------------------------------------------|
| [OsmAnd](https://osmand.net/)                                           | ✅             | ✅           | ✅    | ✅      | ✅        | ❌     | ❌           |                                                                                  |
| [RainViewer](https://www.rainviewer.com/weather-radar-map-live.html)    | ✅             | ❌           | ❌    | ❌      | ❌        | ❌     | ❌           |                                                                                  |
| [Ventusky](https://www.ventusky.com/)                                   | ✅             | ✅           | ✅    | ✅      | ✅        | ✅     | ✅           |                                                                                  |
| [Windy.com](https://www.windy.com/)                                     | ✅             | ✅           | ✅    | ✅      | ✅        | ✅     | ✅           | Extreme forecast, Weather warnings, Outdoor map, Drought monitoring, Fire danger |
| [WMO Severe Weather Information Centre](https://severeweather.wmo.int/) | ❌             | ❌           | ❌    | ❌      | ❌        | ❌     | ❌           | Severe Weather                                                                   |
