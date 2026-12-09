package com.weatherplan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.weatherplan.app.ui.plan.WeatherPlanScreen
import com.weatherplan.app.ui.plan.WeatherPlanViewModel
import com.weatherplan.app.ui.theme.WeatherPlanTheme

class MainActivity : ComponentActivity() {
    private val viewModel: WeatherPlanViewModel by viewModels {
        viewModelFactory {
            initializer {
                WeatherPlanViewModel((application as WeatherPlanApp).container.weatherRepository)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeatherPlanTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    WeatherPlanScreen(
                        state = state,
                        onSearch = viewModel::onSearch,
                        onQueryChanged = viewModel::onQueryChanged,
                        onCitySelected = viewModel::onCitySelected,
                        modifier = Modifier.padding(innerPadding),
                        onRetry = viewModel::onRetry,
                        onRefresh = viewModel::onRefresh
                    )
                }
            }
        }
    }
}

