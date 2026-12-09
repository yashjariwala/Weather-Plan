package com.weatherplan.app.di

import com.weatherplan.app.BuildConfig
import com.weatherplan.app.data.local.ForecastCache
import com.weatherplan.app.data.local.RecentCitiesStore
import com.weatherplan.app.domain.repository.RecentCitiesRepository
import com.weatherplan.app.data.remote.ApiJson
import com.weatherplan.app.data.remote.api.AirQualityApi
import com.weatherplan.app.data.remote.api.ForecastApi
import com.weatherplan.app.data.remote.api.GeoLocationApi
import com.weatherplan.app.data.remote.api.MarineApi
import com.weatherplan.app.data.repository.WeatherRepositoryImpl
import com.weatherplan.app.domain.repository.WeatherRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import android.content.Context
import com.weatherplan.app.data.location.AndroidLocationProvider
import com.weatherplan.app.domain.repository.LocationProvider
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val cacheDir: File = context.cacheDir
    private val filesDir: File = context.filesDir


    private val json = ApiJson

    private val loggingInterceptor: HttpLoggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .apply { if (BuildConfig.DEBUG) addInterceptor(loggingInterceptor) } // never log traffic in release
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val contentType = "application/json".toMediaType()

    private companion object {
        const val GEOLOCATION_BASE_URL = "https://geocoding-api.open-meteo.com/"
        const val FORECAST_BASE_URL = "https://api.open-meteo.com/"
        const val MARINE_BASE_URL = "https://marine-api.open-meteo.com/"
        const val AIR_QUALITY_BASE_URL = "https://air-quality-api.open-meteo.com/"
    }

    private val geoLocationRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(GEOLOCATION_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()

    private val forecastRetrofit : Retrofit = Retrofit.Builder()
        .baseUrl(FORECAST_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()

    private val marineRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(MARINE_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()

    private val airQualityRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(AIR_QUALITY_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()

    private val geoLocationApi: GeoLocationApi by lazy{
       geoLocationRetrofit.create(GeoLocationApi::class.java)
    }

    private val forecastApi: ForecastApi by lazy {
        forecastRetrofit.create(ForecastApi::class.java)
    }

    private val marineApi: MarineApi by lazy {
        marineRetrofit.create(MarineApi::class.java)
    }

    private val airQualityApi: AirQualityApi by lazy {
        airQualityRetrofit.create(AirQualityApi::class.java)
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepositoryImpl(geoLocationApi, forecastApi, marineApi, airQualityApi, ForecastCache(cacheDir, json))
    }

    val recentCities: RecentCitiesRepository by lazy {
        RecentCitiesStore(File(filesDir, "recent_cities.json"), json)
    }

    val locationProvider: LocationProvider by lazy { AndroidLocationProvider(context) }
}
