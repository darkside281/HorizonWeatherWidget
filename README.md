# Horizon Weather -- Many Features Broken Still getting core functions to work --


A modern Android weather app and 6-widget Jetpack Glance suite built with Jetpack Compose.

## Features
- **Dynamic Illustrated Weather Landscapes**: Animated painterly sky, drifting clouds, rolling hills, pine silhouettes, ridge cabin, rain streaks, snow flurries, stars, and golden-hour sun reacting to live conditions.
- **Forecasts & Tracking**: Hourly forecast with Bezier temperature curve & sunset marker, 10-day daily outlook, and hourly precipitation bar chart (`mm/hr`).
- **Live Animated Weather Radar**: Interactive RainViewer + Leaflet precipitation radar with full-screen pan/zoom and Play/Pause timeline.
- **Severe Weather Alerts**: Color-coded Yellow / Amber / Red warning banners for storms, heavy rain, high gusts, and snow/ice.
- **Environmental & Health**: Live European AQI, PM2.5, **Tree / Grass / Weed pollen** breakdown, sunrise/sunset solar arc, and moon phase.
- **Flexible Location Options**: Automatic GPS/network location pickup, manual city/postcode search, exact `lat, lon` coordinate input, and independent widget location pinning.
- **6 Home Screen Widgets (Jetpack Glance)** with background WorkManager auto-refresh (`15m`, `30m`, `1h`, `Off`):
  1. **Horizon Scenic (4×2)**
  2. **Horizon Frosted Pill (4×1)**
  3. **Horizon Clock + Weather (4×2)**
  4. **Horizon Radar + Alerts (4×2)**
  5. **Horizon Transparent (4×3)**
  6. **Horizon Transparent Compact (4×2)**

## Data Sources (No API Key Required)
- **Open-Meteo** — Weather forecasts, air quality, and pollen data
- **RainViewer & Leaflet** — Animated precipitation radar
- **OpenStreetMap Nominatim** — Reverse geocoding
