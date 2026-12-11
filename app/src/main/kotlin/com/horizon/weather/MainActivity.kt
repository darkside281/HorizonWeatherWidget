package com.horizon.weather

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.horizon.weather.ui.theme.HorizonWeatherTheme
import com.horizon.weather.ui.weather.WeatherScreen
import com.horizon.weather.ui.weather.WeatherViewModel
import com.horizon.weather.widget.WidgetRefreshScheduler

class MainActivity : ComponentActivity() {
    private val weatherViewModel: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WidgetRefreshScheduler.schedule(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            HorizonWeatherTheme {
                WeatherScreen(viewModel = weatherViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        weatherViewModel.refreshIfStale()
    }
}
