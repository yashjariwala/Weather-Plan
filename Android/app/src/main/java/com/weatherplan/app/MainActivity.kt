package com.weatherplan.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.weatherplan.app.ui.plan.NearbyState
import com.weatherplan.app.ui.plan.WeatherPlanScreen
import com.weatherplan.app.ui.plan.WeatherPlanViewModel
import com.weatherplan.app.ui.theme.WeatherPlanTheme

class MainActivity : ComponentActivity() {
    private val viewModel: WeatherPlanViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as WeatherPlanApp).container
                WeatherPlanViewModel(container.weatherRepository, container.recentCities, container.locationProvider)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeatherPlanTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val home by viewModel.home.collectAsStateWithLifecycle()

                val requestLocation = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                    viewModel::onLocationPermissionResult
                )
                // On every resume: covers app start and coming back from Settings with access granted.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.onHomeShown()
                    if (hasLocationPermission()) viewModel.onLocationPermissionResult(true)
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    WeatherPlanScreen(
                        state = state,
                        onSearch = viewModel::onSearch,
                        onQueryChanged = viewModel::onQueryChanged,
                        onCitySelected = viewModel::onCitySelected,
                        modifier = Modifier.padding(innerPadding),
                        onRetry = viewModel::onRetry,
                        onRefresh = viewModel::onRefresh,
                        onDaySelected = viewModel::onDaySelected,
                        home = home,
                        onNearbyAction = {
                            when (home.nearby) {
                                NearbyState.NotRequested -> requestLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                // After a refusal Android may not show the dialog again, so send the user to Settings.
                                NearbyState.Denied -> openAppSettings()
                                NearbyState.Unavailable -> viewModel.onRetryNearby()
                                else -> Unit
                            }
                        }
                    )
                }
            }
        }
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }
}
