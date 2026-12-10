package com.weatherplan.app.ui.plan

import android.content.res.Configuration
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.DownhillSkiing
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Surfing
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.weatherplan.app.R
import com.weatherplan.app.domain.model.Activity
import com.weatherplan.app.domain.model.ActivityRanking
import com.weatherplan.app.domain.model.CityLocation
import com.weatherplan.app.domain.model.ScoreReason
import com.weatherplan.app.domain.ranking.ActivityRanker
import com.weatherplan.app.domain.model.WeatherCondition
import com.weatherplan.app.domain.model.WeatherData
import com.weatherplan.app.ui.theme.WeatherPlanTheme
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeatherPlanScreen(
    state: WeatherPlanUiState,
    onSearch: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    onCitySelected: (CityLocation) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    onDaySelected: (String?) -> Unit = {},
    home: HomeState = HomeState(),
    onNearbyAction: () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current
    // Going back re-runs the last search, so the user lands on the same results list.
    val backToSearch = { onSearch(query) }

    // Cross-fade only when switching between the search and results screens.
    AnimatedContent(
        targetState = state,
        contentKey = { it is WeatherPlanUiState.Rankings },
        transitionSpec = {
            // Results rise in from slightly below; going back, they sink away. Short and eased, not bouncy.
            val forward = targetState is WeatherPlanUiState.Rankings
            val motion = tween<IntOffset>(320, easing = FastOutSlowInEasing)
            (fadeIn(tween(280, delayMillis = 60)) + slideInVertically(motion) { if (forward) it / 12 else -it / 24 }) togetherWith
                (fadeOut(tween(160)) + slideOutVertically(motion) { if (forward) -it / 24 else it / 12 })
        },
        modifier = modifier.fillMaxSize(),
        label = "screen"
    ) { current ->
        if (current is WeatherPlanUiState.Rankings) {
            BackHandler(onBack = backToSearch)
            // Declared later, so it wins while a day is picked: back returns to the week first.
            BackHandler(enabled = current.selectedDay != null) { onDaySelected(null) }
            RankingsContent(
                state = current,
                onBack = backToSearch,
                onDaySelected = onDaySelected,
                onRefresh = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefresh()
                }
            )
        } else {
            SearchContent(
                state = current,
                query = query,
                onQueryChange = {
                    query = it
                    onQueryChanged(it)
                },
                onSearch = { onSearch(query) },
                onCitySelected = onCitySelected,
                onRetry = onRetry,
                home = home,
                onNearbyAction = onNearbyAction
            )
        }
    }
}

// ---------- Search ----------

@Composable
private fun SearchContent(
    state: WeatherPlanUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onCitySelected: (CityLocation) -> Unit,
    onRetry: () -> Unit,
    home: HomeState,
    onNearbyAction: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        TextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(R.string.search_label)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))

        when (state) {
            WeatherPlanUiState.Loading -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary, strokeWidth = 3.dp)
            }
            is WeatherPlanUiState.CityResults -> CityList(state.cities, onCitySelected)
            is WeatherPlanUiState.Error -> ErrorMessage(state.messageRes, onRetry)
            WeatherPlanUiState.Idle -> HomeSuggestions(home, onCitySelected, onNearbyAction)
            is WeatherPlanUiState.Rankings -> Unit   // shown by RankingsContent
        }
    }
}

/**
 * What fills the home screen before a search: the location action, then the user's own
 * places with live scores. Suggested destinations are only the first-launch fallback.
 */
@Composable
private fun HomeSuggestions(home: HomeState, onCitySelected: (CityLocation) -> Unit, onNearbyAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        AppearIn(0) { NearbyRow(home.nearby, onCitySelected, onNearbyAction) }
        if (home.places.isNotEmpty()) {
            SectionTitle(R.string.your_places)
            home.places.forEachIndexed { index, place ->
                key(place.city.id) {
                    AppearIn(index + 1) {
                        Column {
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PlaceRow(place, isBest = index == 0 && place.best != null) { onCitySelected(place.city) }
                        }
                    }
                }
            }
        } else {
            SectionTitle(R.string.ideas_title)
            SuggestedCities.forEachIndexed { index, city ->
                AppearIn(index + 1) {
                Column {
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListRow(
                    icon = Icons.Rounded.LocationCity,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = city.name,
                    subtitle = city.region(),
                    onClick = { onCitySelected(city) }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}

/** The one row layout of the home screen: icon, title, subtitle, optional trailing content. */
@Composable
private fun ListRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp)
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

/** Cross-fades and resizes between the location states, e.g. "Finding your location…" → the weather card. */
@Composable
private fun NearbyRow(nearby: NearbyState, onCitySelected: (CityLocation) -> Unit, onAction: () -> Unit) {
    AnimatedContent(
        targetState = nearby,
        contentKey = { it::class },
        transitionSpec = {
            fadeIn(tween(250, delayMillis = 90)) togetherWith fadeOut(tween(90)) using
                SizeTransform { _, _ -> tween(300, easing = FastOutSlowInEasing) }
        },
        label = "nearby"
    ) { NearbyRowContent(it, onCitySelected, onAction) }
}

/** "Use current location" under the search field; once located, the best activity where the user is. */
@Composable
private fun NearbyRowContent(nearby: NearbyState, onCitySelected: (CityLocation) -> Unit, onAction: () -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary
    when (nearby) {
        is NearbyState.Ready -> NearbyCard(nearby) { onCitySelected(nearby.city) }
        NearbyState.Loading -> ListRow(
            icon = Icons.Rounded.NearMe,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(R.string.near_you_locating),
            titleColor = MaterialTheme.colorScheme.onSurfaceVariant,
            subtitle = null,
            onClick = null
        ) { CircularProgressIndicator(Modifier.size(18.dp), color = accent, strokeWidth = 2.dp) }
        NearbyState.NotRequested -> ListRow(
            icon = Icons.Rounded.NearMe,
            iconTint = accent,
            title = stringResource(R.string.near_you_use),
            titleColor = accent,
            subtitle = null,
            onClick = onAction
        )
        NearbyState.Denied, NearbyState.Unavailable -> ListRow(
            icon = Icons.Rounded.LocationOff,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(if (nearby == NearbyState.Denied) R.string.near_you_denied else R.string.near_you_unavailable),
            titleColor = MaterialTheme.colorScheme.onSurfaceVariant,
            subtitle = null,
            onClick = onAction
        ) {
            Text(
                stringResource(if (nearby == NearbyState.Denied) R.string.near_you_settings else R.string.retry),
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
        }
    }
}

/**
 * The home screen's one card, shown once we know where the user is: today's weather there,
 * and the best activity this week. Same navy style as the best-pick card on the results screen.
 */
@Composable
private fun NearbyCard(ready: NearbyState.Ready, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.tertiary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        Column(Modifier.padding(20.dp)) {
            val muted = LocalContentColor.current.copy(alpha = 0.7f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NearMe, null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.near_you_city, ready.city.name), style = MaterialTheme.typography.labelLarge, color = accent)
            }
            ready.savedAtMillis?.let {
                Text(
                    stringResource(R.string.near_you_saved, DateUtils.getRelativeTimeSpanString(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            ready.today?.let { today ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        today.temperatureMax?.let { stringResource(R.string.value_degrees, it.roundToInt()) }
                            ?: stringResource(R.string.value_missing),
                        style = MaterialTheme.typography.displayMedium
                    )
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(today.condition.icon(), null, tint = accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(today.condition.labelRes()), style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            today.temperatureMin?.let { stringResource(R.string.today_low, it.roundToInt()) }
                                ?: stringResource(R.string.today),
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted
                        )
                    }
                }
            }
            HorizontalDivider(color = LocalContentColor.current.copy(alpha = 0.12f), modifier = Modifier.padding(vertical = 16.dp))
            Text(stringResource(R.string.best_this_week), style = MaterialTheme.typography.labelMedium, color = muted)
            TitleWithScore(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(ready.best.activity.icon(), null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(ready.best.activity.labelRes()), style = MaterialTheme.typography.titleMedium)
                    }
                },
                score = { ScoreText(ready.best.score, accent) }
            )
            Text(rankingSubtitle(ready.best), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
    }
}

/** A recent city with its best activity this week; the top one gets the gold score. */
@Composable
private fun PlaceRow(place: PlaceItem, isBest: Boolean, onClick: () -> Unit) {
    ListRow(
        icon = place.best?.activity?.icon() ?: Icons.Rounded.Place,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        title = place.city.name,
        subtitle = place.best?.let { best ->
            val summary = placeSummary(best)
            // An offline copy says how old it is, so it isn't mistaken for a fresh score.
            place.savedAtMillis?.let { stringResource(R.string.place_saved, summary, DateUtils.getRelativeTimeSpanString(it)) } ?: summary
        } ?: stringResource(if (place.loading) R.string.place_loading else R.string.place_unavailable),
        onClick = onClick
    ) {
        place.best?.let { ScoreText(it.score, if (isBest) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface) }
    }
}

/** "Skiing · Fri 11", or just the activity when it has no good day. */
@Composable
private fun placeSummary(best: ActivityRanking): String {
    val activity = stringResource(best.activity.labelRes())
    return best.bestDate?.let { stringResource(R.string.place_summary, activity, formatDate(it, "EEE d")) } ?: activity
}

@Composable
private fun ScoreText(score: Int, color: Color) {
    val description = stringResource(R.string.score_description, score)
    Text(
        stringResource(R.string.score_out_of, animatedScore(score)),
        style = MaterialTheme.typography.titleMedium,
        color = color,
        modifier = Modifier.semantics { contentDescription = description }
    )
}

@Composable
private fun CityList(cities: List<CityLocation>, onCitySelected: (CityLocation) -> Unit) {
    if (cities.isEmpty()) {
        Text(
            stringResource(R.string.no_cities_found),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 24.dp)
        )
        return
    }
    LazyColumn {
        itemsIndexed(cities, key = { _, city -> city.id }) { index, city ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCitySelected(city) }
                    .padding(vertical = 14.dp)
            ) {
                CountryBadge(city.countryCode)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(city.name, style = MaterialTheme.typography.titleMedium)
                    Text(city.region(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CountryBadge(countryCode: String?) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Text(countryCode.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun ErrorMessage(@StringRes messageRes: Int, onRetry: () -> Unit) {
    Column(Modifier.padding(top = 32.dp)) {
        Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(messageRes), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.retry)) }
    }
}

// ---------- Rankings ----------

@Composable
private fun RankingsContent(
    state: WeatherPlanUiState.Rankings,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDaySelected: (String?) -> Unit
) {
    val selected = state.selectedDay
    val shown = selected?.rankings ?: state.rankings
    val best = shown.firstOrNull()
    val others = shown.drop(1)

    PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.offset(x = 12.dp)) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Header(state) }
            // One weather block: today, or the day tapped in the strip right below it.
            val shownDay = selected?.day ?: state.days.firstOrNull { it.isComplete }
            if (shownDay != null) {
                item {
                    val label = if (shownDay == state.days.first()) stringResource(R.string.today) else shortDate(shownDay.date)
                    Column(Modifier.padding(top = 20.dp)) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DayWeather(shownDay, state.days, Modifier.padding(top = 8.dp))
                    }
                }
                item {
                    WeekStrip(
                        days = state.days,
                        highlightDate = shownDay.date,
                        selectedDate = selected?.day?.date,
                        onDaySelected = onDaySelected
                    )
                }
            }
            if (best != null) {
                item { BestPickCard(best, selected?.day ?: state.days.find { it.date == best.bestDate }, dayMode = selected != null) }
            }
            if (others.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.also_this_week),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 32.dp, bottom = 8.dp)
                    )
                }
                itemsIndexed(others, key = { _, ranking -> ranking.activity }) { index, ranking ->
                    // animateItem: rows slide to their new places when a day re-orders them.
                    Box(Modifier.animateItem()) {
                        AppearIn(index) { ActivityRow(ranking, position = index + 2, showDivider = index > 0, day = selected?.day) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(state: WeatherPlanUiState.Rankings) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(top = 8.dp)) {
        Text(stringResource(R.string.this_week_in), style = MaterialTheme.typography.bodyLarge, color = muted)
        Text(state.city.name, style = MaterialTheme.typography.headlineLarge)
        val region = state.city.region()
        if (region.isNotBlank()) Text(region, style = MaterialTheme.typography.bodyMedium, color = muted)
        if (state.isOffline) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (state.savedAtMillis != null) {
                        // e.g. "3 hours ago", localised by Android
                        stringResource(R.string.offline_notice_saved, DateUtils.getRelativeTimeSpanString(state.savedAtMillis))
                    } else {
                        stringResource(R.string.offline_notice)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun BestPickCard(ranking: ActivityRanking, bestDay: WeatherData?, dayMode: Boolean) {
    val accent = MaterialTheme.colorScheme.tertiary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
    ) {
        Column(Modifier.padding(20.dp)) {
            val muted = LocalContentColor.current.copy(alpha = 0.7f)
            val label = if (dayMode && bestDay != null) stringResource(R.string.best_on_day, shortDate(bestDay.date)) else stringResource(R.string.best_pick)
            Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
            TitleWithScore(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(ranking.activity.icon(), null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(ranking.activity.labelRes()), style = MaterialTheme.typography.headlineSmall)
                    }
                },
                score = {
                    val description = stringResource(R.string.score_description, ranking.score)
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
                        Text(stringResource(R.string.score_out_of, animatedScore(ranking.score)), style = MaterialTheme.typography.titleLarge, color = accent)
                        Text(stringResource(R.string.suitability), style = MaterialTheme.typography.labelSmall, color = muted)
                    }
                }
            )
            if (dayMode && bestDay != null) {
                // The label already names the day, so lead with why.
                Text(daySubtitle(ranking, bestDay), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
            } else {
                Text(rankingSubtitle(ranking), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
                bestDay?.let { reasonsText(ranking.activity, it) }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, labelColor: Color) {
    Column(Modifier.widthIn(min = 72.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
    }
}

/**
 * One day's weather in full. Snow and wave rows only appear for places that get them this week,
 * so the section doesn't change shape as the user taps between days.
 */
@Composable
private fun DayWeather(day: WeatherData, week: List<WeatherData>, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val missing = stringResource(R.string.value_missing)
    fun Double?.degrees() = this?.roundToInt()
    val high = day.temperatureMax.degrees()?.let { stringResource(R.string.value_degrees, it) } ?: missing
    val low = day.temperatureMin.degrees()?.let { stringResource(R.string.value_degrees, it) } ?: missing
    val stats = buildList {
        add(R.string.stat_rain to day.precipitationSum?.let { stringResource(R.string.value_mm, it) })
        add(R.string.stat_wind to day.windSpeedMax?.let { stringResource(R.string.value_kmh, it.roundToInt()) })
        // AQI is only forecast ~5 days out, so later days show "–" rather than a made-up 0.
        add(R.string.stat_air to day.airQualityMax?.let { stringResource(R.string.value_number, it) })
        if (week.any { it.waveHeightMax != null }) {
            add(R.string.stat_waves to day.waveHeightMax?.let { stringResource(R.string.value_metres, it) })
        }
        if (week.any { (it.snowFallSum ?: 0.0) > 0 || (it.snowDepthMax ?: 0.0) > 0 }) {
            add(R.string.stat_snowfall to day.snowFallSum?.let { stringResource(R.string.value_cm_decimal, it) })
            add(R.string.stat_snow to day.snowDepthMax?.let { stringResource(R.string.value_cm, (it * 100).roundToInt()) })
        }
    }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(day.condition.icon(), null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.high_low, high, low), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(day.condition.labelRes()), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 16.dp)
        ) {
            stats.forEach { (label, value) -> Stat(stringResource(label), value ?: missing, muted) }
        }
    }
}

/**
 * An activity title with its score on the right; a long title wraps between words
 * ("Outdoor / sightseeing"). Only with a very large system font, where a single word could
 * no longer fit beside the score, does the score move below the title.
 */
@Composable
private fun TitleWithScore(title: @Composable () -> Unit, score: @Composable () -> Unit) {
    if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) {
        Column { title(); score() }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { title() }
            Spacer(Modifier.width(12.dp))
            score()
        }
    }
}

private const val LARGE_FONT_SCALE = 1.3f

/** "Best day: Fri, Dec 11", or why there isn't one: poor conditions vs missing data. */
@Composable
private fun rankingSubtitle(ranking: ActivityRanking): String = when {
    ranking.bestDate != null -> stringResource(R.string.best_day, shortDate(ranking.bestDate))
    !ranking.hasData -> stringResource(
        when (ranking.activity) {
            Activity.SKIING -> R.string.no_data_skiing
            Activity.SURFING -> R.string.no_data_surfing
            else -> R.string.no_data_sightseeing
        }
    )
    else -> stringResource(R.string.no_good_day)
}

/** For one picked day: why it scores as it does, or why it can't be scored. */
@Composable
private fun daySubtitle(ranking: ActivityRanking, day: WeatherData): String = when {
    !ranking.hasData -> rankingSubtitle(ranking)   // "No wave data", not "bad day"
    ranking.score == 0 -> stringResource(R.string.day_not_suitable)
    else -> reasonsText(ranking.activity, day) ?: stringResource(R.string.day_nothing_stands_out)
}

/** "Snow cover, cold temperatures and low wind." from the scoring rules; null when nothing stands out. */
@Composable
private fun reasonsText(activity: Activity, day: WeatherData): String? {
    val parts = ActivityRanker.reasons(activity, day).map { stringResource(it.labelRes()) }
    val sentence = when (parts.size) {
        0 -> return null
        1 -> stringResource(R.string.reasons_one, parts[0])
        2 -> stringResource(R.string.reasons_two, parts[0], parts[1])
        else -> stringResource(R.string.reasons_three, parts[0], parts[1], parts[2])
    }
    val locale = LocalConfiguration.current.locales[0]   // observable: recomposes on a language change
    return sentence.replaceFirstChar { it.titlecase(locale) }
}

@Composable
private fun WeekStrip(
    days: List<WeatherData>,
    highlightDate: String?,
    selectedDate: String?,
    onDaySelected: (String?) -> Unit
) {
    Column(Modifier.padding(top = 16.dp)) {
    // Fixed height so the row doesn't jump when the button appears.
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(
            if (selectedDate == null) stringResource(R.string.tap_a_day) else stringResource(R.string.ranked_for_day, shortDate(selectedDate)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (selectedDate != null) {
            TextButton(onClick = { onDaySelected(null) }, modifier = Modifier.offset(x = 12.dp)) {
                Text(stringResource(R.string.whole_week))
            }
        }
    }
    // Seven equal columns when they fit; with large system fonts the strip scrolls instead of breaking "Mon" into "Mo/n".
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cellWidth = maxOf((maxWidth - 4.dp * 6) / 7, 44.dp * LocalDensity.current.fontScale)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        days.take(7).forEach { day ->
            val highlighted = day.date == highlightDate
            val shape = RoundedCornerShape(12.dp)
            val textColor = if (highlighted) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onBackground
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(cellWidth)
                    .clip(shape)
                    // selectable: a ripple, plus "selected" read out by TalkBack. Days we can't score aren't tappable.
                    .selectable(
                        selected = day.date == selectedDate,
                        enabled = day.isComplete,
                        role = Role.Tab,
                        onClick = { onDaySelected(day.date) }
                    )
                    .then(
                        if (highlighted) {
                            Modifier
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .border(0.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f), shape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    formatDate(day.date, "EEE"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlighted) textColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    formatDate(day.date, "d"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlighted) textColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    day.condition.icon(),
                    contentDescription = stringResource(day.condition.labelRes()),
                    tint = if (highlighted) MaterialTheme.colorScheme.tertiary else textColor,
                    modifier = Modifier.padding(vertical = 6.dp).size(20.dp)
                )
                Text(
                    day.temperatureMax?.let { stringResource(R.string.value_degrees, it.roundToInt()) } ?: stringResource(R.string.value_missing),
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor
                )
                Text(
                    day.temperatureMin?.let { stringResource(R.string.value_degrees, it.roundToInt()) } ?: stringResource(R.string.value_missing),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlighted) textColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    }
    }
}

@Composable
private fun ActivityRow(ranking: ActivityRanking, position: Int, showDivider: Boolean, day: WeatherData? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val unavailable = ranking.score == 0
    val description = stringResource(R.string.score_description, ranking.score)
    Column {
        if (showDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 14.dp)) {
            Icon(ranking.activity.icon(), null, tint = if (unavailable) muted else MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.ranking_position, position, stringResource(ranking.activity.labelRes())),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (unavailable) muted else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (day != null) daySubtitle(ranking, day) else rankingSubtitle(ranking),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted
                )
            }
            Text(
                stringResource(R.string.score_out_of, animatedScore(ranking.score)),
                style = MaterialTheme.typography.titleMedium,
                color = if (unavailable) muted else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { contentDescription = description }
            )
        }
    }
}

/** Counts a score up from 0 the first time it's shown, then eases between later values. Final value in previews. */
@Composable
private fun animatedScore(target: Int): Int {
    val inPreview = LocalInspectionMode.current
    val value = remember { Animatable(if (inPreview) target.toFloat() else 0f) }
    LaunchedEffect(target) { value.animateTo(target.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
    return value.value.roundToInt()
}

/** Fades and slides a list row in, one after another. Shown immediately in previews. */
@Composable
private fun AppearIn(index: Int, content: @Composable () -> Unit) {
    val inPreview = LocalInspectionMode.current
    val visible = remember { MutableTransitionState(inPreview).apply { targetState = true } }
    val delay = 80 * index
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(350, delayMillis = delay)) + slideInVertically(tween(350, delayMillis = delay)) { it / 4 }
    ) { content() }
}

// ---------- Mapping helpers ----------

private fun CityLocation.region() = listOfNotNull(state, country).joinToString(", ")

/** "2026-12-11" with pattern "EEE" → "Fri", "d" → "11", in the user's language. */
private fun formatDate(isoDate: String, pattern: String): String =
    runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
            ?.let { SimpleDateFormat(pattern, Locale.getDefault()).format(it) }
    }.getOrNull() ?: isoDate

/** "2026-12-11" → "Fri, Dec 11" (US) or "Fri 11 Dec" (UK): Android picks the local order. */
private fun shortDate(isoDate: String): String =
    formatDate(isoDate, DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"))

@StringRes
private fun ScoreReason.labelRes(): Int = when (this) {
    ScoreReason.SNOW_COVER -> R.string.reason_snow_cover
    ScoreReason.FRESH_SNOW -> R.string.reason_fresh_snow
    ScoreReason.COLD -> R.string.reason_cold
    ScoreReason.LOW_WIND -> R.string.reason_low_wind
    ScoreReason.GOOD_WAVES -> R.string.reason_good_waves
    ScoreReason.SURFABLE_WAVES -> R.string.reason_surfable_waves
    ScoreReason.DRY -> R.string.reason_dry
    ScoreReason.WARM -> R.string.reason_warm
    ScoreReason.PLEASANT_TEMPERATURE -> R.string.reason_pleasant_temperature
    ScoreReason.CLEAR_SKIES -> R.string.reason_clear_skies
    ScoreReason.CLEAN_AIR -> R.string.reason_clean_air
    ScoreReason.HEAVY_RAIN -> R.string.reason_heavy_rain
    ScoreReason.RAIN -> R.string.reason_rain
    ScoreReason.STRONG_WIND -> R.string.reason_strong_wind
    ScoreReason.HARSH_TEMPERATURE -> R.string.reason_harsh_temperature
    ScoreReason.POOR_AIR -> R.string.reason_poor_air
}

@StringRes
private fun Activity.labelRes(): Int = when (this) {
    Activity.SKIING -> R.string.activity_skiing
    Activity.SURFING -> R.string.activity_surfing
    Activity.OUTDOOR_SIGHTSEEING -> R.string.activity_outdoor_sightseeing
    Activity.INDOOR_SIGHTSEEING -> R.string.activity_indoor_sightseeing
}

private fun Activity.icon(): ImageVector = when (this) {
    Activity.SKIING -> Icons.Rounded.DownhillSkiing
    Activity.SURFING -> Icons.Rounded.Surfing
    Activity.OUTDOOR_SIGHTSEEING -> Icons.Rounded.PhotoCamera
    Activity.INDOOR_SIGHTSEEING -> Icons.Rounded.Museum
}

@StringRes
private fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.condition_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.condition_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.condition_cloudy
    WeatherCondition.FOG -> R.string.condition_fog
    WeatherCondition.DRIZZLE -> R.string.condition_drizzle
    WeatherCondition.RAIN -> R.string.condition_rain
    WeatherCondition.SNOW -> R.string.condition_snow
    WeatherCondition.THUNDERSTORM -> R.string.condition_thunderstorm
    WeatherCondition.UNKNOWN -> R.string.condition_unknown
}

private fun WeatherCondition.icon(): ImageVector = when (this) {
    WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.Dehaze
    WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    WeatherCondition.UNKNOWN -> Icons.Rounded.QuestionMark
}

// ---------- Previews ----------

@Composable
internal fun PreviewScreen(state: WeatherPlanUiState, home: HomeState = HomeState()) = WeatherPlanTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        WeatherPlanScreen(
            state = state, onSearch = {}, onQueryChanged = {}, onCitySelected = {}, onRetry = {},
            home = home
        )
    }
}

@Preview(widthDp = 380, heightDp = 800)
@Composable
private fun RankingsPreview() = PreviewScreen(PreviewSamples.rankings)

@Preview(widthDp = 380, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RankingsDarkPreview() = PreviewScreen(PreviewSamples.rankings.copy(isOffline = true))

@Preview(widthDp = 380, heightDp = 800)
@Composable
private fun SearchPreview() = PreviewScreen(PreviewSamples.cityResults)

@Preview(widthDp = 380, heightDp = 800)
@Composable
private fun HomePreview() = PreviewScreen(WeatherPlanUiState.Idle, PreviewSamples.home)
