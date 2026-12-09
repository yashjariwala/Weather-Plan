package com.weatherplan.app.ui.plan

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.ui.theme.WeatherPlanTheme

@Composable
fun WeatherPlanScreen(
    state: WeatherPlanUiState,
    onSearch: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    onCitySelected: (CityLocation) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }

    Column(modifier = modifier.padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                onQueryChanged(it)
            },
            label = { Text(stringResource(R.string.search_label)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        query = ""
                        onQueryChanged("")
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_clear),
                            contentDescription = stringResource(R.string.search_clear)
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        when (state) {
            WeatherPlanUiState.Idle -> Text(stringResource(R.string.search_hint))
            WeatherPlanUiState.Loading -> CircularProgressIndicator()
            is WeatherPlanUiState.CityResults -> CityList(state.cities, onCitySelected)
            is WeatherPlanUiState.Error -> Column {
                Text(stringResource(state.messageRes))
                Spacer(Modifier.height(8.dp))
                Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            is WeatherPlanUiState.Rankings -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh
            ) {
                RankingList(state.city, state.rankings, state.isOffline, state.savedAtMillis)
            }
        }
    }
}

@Composable
private fun RankingList(
    city: CityLocation,
    rankings: List<ActivityRanking>,
    isOffline: Boolean,
    savedAtMillis: Long?
) {
    Column {
        Text(stringResource(R.string.rankings_title, city.name), style = MaterialTheme.typography.titleMedium)
        if (isOffline) {
            Text(
                if (savedAtMillis != null) {
                    // e.g. "3 hours ago", localised by Android
                    stringResource(R.string.offline_notice_saved, DateUtils.getRelativeTimeSpanString(savedAtMillis))
                } else {
                    stringResource(R.string.offline_notice)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        LazyColumn {
            itemsIndexed(rankings, key = { _, ranking -> ranking.activity }) { index, ranking ->
                ListItem(
                    headlineContent = {
                        Text(stringResource(R.string.ranking_position, index + 1, stringResource(ranking.activity.labelRes())))
                    },
                    supportingContent = {
                        Column {
                            Text(
                                ranking.bestDate?.let { stringResource(R.string.best_day, it) }
                                    ?: stringResource(R.string.no_good_day)
                            )
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ranking.score / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    trailingContent = { Text(stringResource(R.string.score_out_of_100, ranking.score)) }
                )
            }
        }
    }
}

@StringRes
private fun Activity.labelRes(): Int = when (this) {
    Activity.SKIING -> R.string.activity_skiing
    Activity.SURFING -> R.string.activity_surfing
    Activity.OUTDOOR_SIGHTSEEING -> R.string.activity_outdoor_sightseeing
    Activity.INDOOR_SIGHTSEEING -> R.string.activity_indoor_sightseeing
}

@Composable
private fun CityList(
    cities: List<CityLocation>,
    onCitySelected: (CityLocation) -> Unit
){
   if (cities.isEmpty()){
       Text(stringResource(R.string.no_cities_found))
       return
   }
    LazyColumn {
        items(cities, key = { it.id }) { city ->
            ListItem(
                headlineContent = { Text(city.name) },
                supportingContent = { Text(listOfNotNull(city.state, city.country).joinToString(", ")) },
                modifier = Modifier.clickable { onCitySelected(city) }
            )
        }
    }
}






@Preview(showBackground = true)
@Composable
private fun IdlePreview() {
    WeatherPlanTheme {
        WeatherPlanScreen(state = WeatherPlanUiState.Idle, onSearch = {} , onCitySelected = {},onQueryChanged = {}, onRetry = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun LoadingPreview() {
    WeatherPlanTheme {
        WeatherPlanScreen(state = WeatherPlanUiState.Loading, onSearch = {}, onCitySelected = {},onQueryChanged = {},onRetry = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ErrorPreview() {
    WeatherPlanTheme {
        WeatherPlanScreen(
            state = WeatherPlanUiState.Error(R.string.error_no_connection),
            onSearch = {},
            onQueryChanged = {},
            onCitySelected = {},
            onRetry = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CityResultsPreview() {
    WeatherPlanTheme {
        WeatherPlanScreen(
            state = WeatherPlanUiState.CityResults(
                listOf(
                    CityLocation(id = 1, name = "London", state = "England", country = "United Kingdom", latitude = 51.5, longitude = -0.1),
                    CityLocation(id = 2, name = "London", state = "Ontario", country = "Canada", latitude = 42.9, longitude = -81.2)
                )
            ),
            onSearch = {},
            onQueryChanged = {},
            onCitySelected = {},
            onRetry = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RankingsPreview() {
    WeatherPlanTheme {
        WeatherPlanScreen(
            state = WeatherPlanUiState.Rankings(
                city = CityLocation(id = 1, name = "Zermatt", latitude = 46.0, longitude = 7.7),
                rankings = listOf(
                    ActivityRanking(Activity.SKIING, 92, "2026-12-11"),
                    ActivityRanking(Activity.INDOOR_SIGHTSEEING, 70, "2026-12-12"),
                    ActivityRanking(Activity.OUTDOOR_SIGHTSEEING, 30, "2026-12-14"),
                    ActivityRanking(Activity.SURFING, 5, null)
                )
            ),
            onSearch = {},
            onQueryChanged = {},
            onCitySelected = {},
            onRetry = {}
        )
    }
}
