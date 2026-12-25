package com.rollinkxx.lumentv.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rollinkxx.lumentv.LumenTvApp
import com.rollinkxx.lumentv.PlayerActivity
import com.rollinkxx.lumentv.core.AppInfo
import com.rollinkxx.lumentv.core.AppVersion
import com.rollinkxx.lumentv.core.ViewModelFactory
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.CountryInfo
import com.rollinkxx.lumentv.ui.browse.BrowseActions
import com.rollinkxx.lumentv.ui.dialogs.AppDialog
import com.rollinkxx.lumentv.ui.dialogs.AppDialogHost
import com.rollinkxx.lumentv.ui.home.HomeScreen
import com.rollinkxx.lumentv.ui.home.HomeViewModel
import com.rollinkxx.lumentv.ui.list.ChannelListScreen
import com.rollinkxx.lumentv.ui.list.ChannelListViewModel
import com.rollinkxx.lumentv.ui.list.ListSource
import com.rollinkxx.lumentv.ui.search.SearchScreen
import com.rollinkxx.lumentv.ui.search.SearchViewModel
import com.rollinkxx.lumentv.ui.splash.SplashScreen
import kotlinx.coroutines.delay

object Routes {
    const val HOME = "home"
    const val ALL = "all"
    const val FAVORITES = "favorites"
    const val HISTORY = "history"
    const val SEARCH = "search"

    const val ARG_CATEGORY = "categoryId"
    const val ARG_COUNTRY = "countryCode"

    const val CATEGORY = "category/{$ARG_CATEGORY}"
    const val COUNTRY = "country/{$ARG_COUNTRY}"

    fun category(id: String): String = "category/${Uri.encode(id)}"

    fun country(code: String): String = "country/${Uri.encode(code)}"
}

/**
 * Launch gate: shows the splash until the bundled catalog is parsed, with a
 * minimum visible time so the version and connection state are not a flicker.
 */
@Composable
fun LumenRoot(isTv: Boolean) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as LumenTvApp).container
    }
    val version = remember(context) { AppInfo.version(context) }
    var ready by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        online = AppInfo.hasNetwork(context)
        val startedAt = SystemClock.elapsedRealtime()
        runCatching { container.channelRepository.catalog() }
        val elapsed = SystemClock.elapsedRealtime() - startedAt
        delay((MIN_SPLASH_MS - elapsed).coerceAtLeast(0))
        ready = true
    }

    if (!ready) {
        SplashScreen(versionName = version.name, online = online)
    } else {
        LumenNavHost(isTv = isTv, version = version)
    }
}

@Composable
fun LumenNavHost(isTv: Boolean, version: AppVersion = AppVersion("", 0L)) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as LumenTvApp).container
    }
    val openChannel: (com.rollinkxx.lumentv.data.model.Channel) -> Unit = { channel ->
        context.startActivity(PlayerActivity.intent(context, channel))
    }
    val openChannelVariant: (com.rollinkxx.lumentv.data.model.Channel, Int) -> Unit =
        { channel, streamIndex ->
            context.startActivity(PlayerActivity.intent(context, channel, streamIndex))
        }

    var dialog by remember { mutableStateOf<AppDialog?>(null) }
    var categories by remember { mutableStateOf<List<CategoryInfo>>(emptyList()) }
    var countries by remember { mutableStateOf<List<CountryInfo>>(emptyList()) }
    var stats by remember { mutableStateOf(Triple(0, 0, 0)) }
    LaunchedEffect(Unit) {
        runCatching { container.channelRepository.catalog() }.getOrNull()?.let { catalog ->
            categories = catalog.categories
            countries = catalog.countries
            stats = Triple(
                catalog.channels.size,
                catalog.verifiedChannels.size,
                catalog.geoChannels.size,
            )
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val selectedCategoryId = backStackEntry?.arguments?.getString(Routes.ARG_CATEGORY)
    val selectedCountryCode = backStackEntry?.arguments?.getString(Routes.ARG_COUNTRY)
    BackHandler(enabled = route == Routes.HOME) {
        dialog = AppDialog.Exit
    }

    val openCountryPicker = { dialog = AppDialog.Countries }
    val actions = BrowseActions(
        onSearch = { navController.navigate(Routes.SEARCH) },
        onCategories = { dialog = AppDialog.Categories },
        onFavorites = { navController.navigateSingleTop(Routes.FAVORITES) },
        onSettings = { dialog = AppDialog.Settings },
        onInfo = { dialog = AppDialog.About },
        onExit = { dialog = AppDialog.Exit },
    )

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            val viewModel: HomeViewModel = viewModel(
                factory = ViewModelFactory { HomeViewModel(container) },
            )
            HomeScreen(
                viewModel = viewModel,
                isTv = isTv,
                onOpenCategory = { id -> navController.navigate(Routes.category(id)) },
                onOpenCountry = { code -> navController.navigate(Routes.country(code)) },
                onOpenAll = { navController.navigateSingleTop(Routes.ALL) },
                onOpenFavorites = { navController.navigateSingleTop(Routes.FAVORITES) },
                onOpenHistory = { navController.navigateSingleTop(Routes.HISTORY) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenChannel = openChannel,
                onOpenCategoryPicker = actions.onCategories,
                onOpenCountryPicker = openCountryPicker,
                onOpenSettings = actions.onSettings,
                onOpenAbout = actions.onInfo,
                onRequestExit = actions.onExit,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(
            route = Routes.CATEGORY,
            arguments = listOf(navArgument(Routes.ARG_CATEGORY) { type = NavType.StringType }),
        ) { entry ->
            val categoryId = entry.arguments?.getString(Routes.ARG_CATEGORY).orEmpty()
            val viewModel: ChannelListViewModel = viewModel(
                factory = ViewModelFactory {
                    ChannelListViewModel(container, ListSource.Category(categoryId))
                },
            )
            ChannelListScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
                actions = actions,
                onOpenCountryPicker = openCountryPicker,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(
            route = Routes.COUNTRY,
            arguments = listOf(navArgument(Routes.ARG_COUNTRY) { type = NavType.StringType }),
        ) { entry ->
            val countryCode = entry.arguments?.getString(Routes.ARG_COUNTRY).orEmpty()
            val viewModel: ChannelListViewModel = viewModel(
                factory = ViewModelFactory {
                    ChannelListViewModel(container, ListSource.Country(countryCode))
                },
            )
            ChannelListScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
                actions = actions,
                onOpenCountryPicker = openCountryPicker,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(Routes.ALL) {
            val viewModel: ChannelListViewModel = viewModel(
                factory = ViewModelFactory {
                    ChannelListViewModel(container, ListSource.All)
                },
            )
            ChannelListScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
                actions = actions,
                onOpenCountryPicker = openCountryPicker,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(Routes.FAVORITES) {
            val viewModel: ChannelListViewModel = viewModel(
                factory = ViewModelFactory {
                    ChannelListViewModel(container, ListSource.Favorites)
                },
            )
            ChannelListScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
                actions = actions,
                onOpenCountryPicker = openCountryPicker,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(Routes.HISTORY) {
            val viewModel: ChannelListViewModel = viewModel(
                factory = ViewModelFactory {
                    ChannelListViewModel(container, ListSource.History)
                },
            )
            ChannelListScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
                actions = actions,
                onOpenCountryPicker = openCountryPicker,
                onOpenChannelVariant = openChannelVariant,
            )
        }
        composable(Routes.SEARCH) {
            val viewModel: SearchViewModel = viewModel(
                factory = ViewModelFactory { SearchViewModel(container) },
            )
            SearchScreen(
                viewModel = viewModel,
                isTv = isTv,
                onBack = { navController.popBackStack() },
                onOpenChannel = openChannel,
            )
        }
    }

    AppDialogHost(
        dialog = dialog,
        categories = categories,
        countries = countries,
        channelCount = stats.first,
        verifiedCount = stats.second,
        geoCount = stats.third,
        versionName = version.name,
        versionCode = version.code,
        onDismiss = { dialog = null },
        onOpenCategory = { id -> navController.navigate(Routes.category(id)) },
        onOpenCountry = { code ->
            if (code.isBlank()) {
                navController.navigateSingleTop(Routes.ALL)
            } else {
                navController.navigate(Routes.country(code))
            }
        },
        onConfirmExit = { context.findActivity()?.finish() },
        onClearHistory = { container.library.clearHistory() },
        selectedCategoryId = selectedCategoryId,
        selectedCountryCode = selectedCountryCode,
    )
}

private fun androidx.navigation.NavController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
        popUpTo(graph.findStartDestination().id) { saveState = true }
        restoreState = true
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private const val MIN_SPLASH_MS = 2_000L
