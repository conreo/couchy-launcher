# Status bar and weather

[Wiki home](Home.md)

## Set up the tray

Open **Settings → Status bar** to set tray visibility, clock and date display, glass, and the optional VPN button. You can make the VPN button open Android’s VPN settings or launch an installed VPN app. The network icon opens Android’s network settings, the gear opens Couchy settings, and the bell appears when an update is available. Smart home adds its own icon when enabled and connected.

## Set a forecast location

1. Open **Settings → Weather → Show weather**. Weather starts off.
2. Choose **Find by city** to search and select a specific location, or use **Location source** for IP, coordinates, or postal code. When prompted, enable **Use your IP for location** to allow IP-based lookup.
3. Set **Units** to Celsius or Fahrenheit.
4. In **Show**, choose the tray chip’s icon and temperature format. The tray uses the current conditions and keeps the same monochrome style as its other icons.
5. In **Tap action**, choose the forecast, settings, or a weather app. Holding **OK** on the weather chip always opens Weather settings.

![Mock forecast for fictional Harbor Bay, with six hourly conditions and seven daily forecasts](images/weather.png)

In the expanded forecast, **Forecast view** lets you show hourly only, daily only, or both. **Forecast icons** lets you choose monochrome, colored, or animated icons for that view. Press **Back** to exit.

If the IP estimate is unavailable or inaccurate, use **Find by city**. If Couchy has a saved IP location, it can use that location without repeating the lookup for the current session. Weather widgets can display conditions separately from the tray. [Weather widgets](Widgets.md#choose-widget-content)

## When the forecast provider is unavailable

Couchy tries Open-Meteo first. If a forecast request fails, it can use MET Norway with the same saved location and units. The full forecast credits the active provider. Daily highs and lows from MET Norway are calculated from forecast samples. Precipitation chances are omitted when the data does not include them. Forecast times use the last known location time zone, or the TV’s time zone when that is unavailable. The next refresh tries Open-Meteo again. A recent forecast may remain visible with its age if both providers fail. [MET Norway Locationforecast](https://api.met.no/weatherapi/locationforecast/2.0/documentation) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
