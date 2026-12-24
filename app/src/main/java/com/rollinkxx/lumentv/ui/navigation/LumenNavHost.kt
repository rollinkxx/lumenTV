package com.rollinkxx.lumentv.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rollinkxx.lumentv.LumenTvApp
import com.rollinkxx.lumentv.PlayerActivity
import com.rollinkxx.lumentv.core.ViewModelFactory
import com.rollinkxx.lumentv.ui.home.HomeScreen
import com.rollinkxx.lumentv.ui.home.HomeViewModel
import com.rollinkxx.lumentv.ui.list.ChannelListScreen
import com.rollinkxx.lumentv.ui.list.ChannelListViewModel
import com.rollinkxx.lumentv.ui.list.ListSource
import com.rollinkxx.lumentv.ui.search.SearchScreen
import com.rollinkxx.lumentv.ui.search.SearchViewModel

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

@Composable
fun LumenNavHost(isTv: Boolean) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as LumenTvApp).container
    }
    val openChannel: (com.rollinkxx.lumentv.data.model.Channel) -> Unit = { channel ->
        context.startActivity(PlayerActivity.intent(context, channel))
    }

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
                onOpenAll = { navController.navigate(Routes.ALL) },
                onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenChannel = openChannel,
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
}
