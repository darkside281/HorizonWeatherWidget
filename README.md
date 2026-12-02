<div align="center">
  <img src="assets/logo.svg" alt="Horizon Weather Logo" width="110" height="110" />

  <h1>Horizon Weather</h1>

  <p><strong>-- Many Features Broken • Still getting core functions to work --</strong></p>

  <p>A modern Android weather app and 6-widget Jetpack Glance suite built with Jetpack Compose.</p>
</div>

## Features
- **Dynamic Illustrated Weather Landscapes**: Animated painterly sky, drifting clouds, rolling hills, pine silhouettes, ridge cabin, rain streaks, snow flurries, fog, stars, storm lightning, and golden-hour sun reacting to live conditions.
- **Forecasts & Tracking**: Hourly forecast with Bezier temperature curve & sunset marker, 10-day daily outlook (with wind speed & direction), and hourly precipitation bar chart (`mm/hr`).
- **Live Animated Weather Radar**: Interactive live weather radar (Radar / Rain / Wind / Clouds / Temp layers) with full-screen pan & zoom.
- **Severe Weather Alerts**: Color-coded Yellow / Amber / Red warning banners for storms, heavy rain, high gusts, and snow/ice.
- **Environmental & Health**: Live European AQI, PM2.5, **Tree / Grass / Weed pollen** breakdown, sunrise/sunset solar arc, and moon phase.
- **Flexible Location Options**: Automatic GPS/network location pickup, manual city/postcode search, exact `lat, lon` coordinate input, and independent widget location pinning.
- **6 Home Screen Widgets** with background WorkManager auto-refresh (`15m`, `30m`, `1h`, `Off`) and custom grid resizing (`5×5`, `5×6`, etc.):
  - **Horizon Scenic (4×2)**
  - **Horizon Frosted Pill (4×1)**
  - **Horizon Clock + Weather (4×2)**
  - **Horizon Radar + Alerts (4×2)**
  - **Horizon Transparent (4×3)**
  - **Horizon Transparent Compact (4×2)**

## Data Sources (No API Key Required)
- **Open-Meteo** — Weather forecasts, air quality, and pollen data
- **Windy** — Live interactive weather radar
- **OpenStreetMap Nominatim** — Reverse geocoding
