package com.weatherplan.app.domain.model

data class CityLocation(
    val id : Long,
    val name: String,
    val state: String ?= null,
    val country: String ?= null,
    val countryCode: String ?= null,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double ?= null,
    ) {}