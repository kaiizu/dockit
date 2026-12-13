package com.dockit.app.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dockit.app.DocKitApp
import com.dockit.app.ui.incoming.IncomingScreen
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.dockit.app.ui.files.FilesScreen
import com.dockit.app.ui.home.HomeScreen
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.LocalReducedMotion
import com.dockit.app.ui.tools.CompressScreen
import com.dockit.app.ui.scan.ScanScreen
import com.dockit.app.ui.tools.MergeScreen
import com.dockit.app.ui.tools.PhotoScreen
import com.dockit.app.ui.tools.SplitScreen
import com.dockit.app.ui.tools.WordScreen

@Composable
fun DocKitNavHost() {
    val navController = rememberNavController()
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val incoming = remember {
        (context.applicationContext as DocKitApp).container.incoming
    }
    val incomingFiles by incoming.files.collectAsStateWithLifecycle()

    LaunchedEffect(navController, incoming) {
        incoming.openRequests.collect {
            navController.navigate(Routes.Incoming) { launchSingleTop = true }
        }
    }

    val enter: EnterTransition = if (reducedMotion) {
        fadeIn(tween(140))
    } else {
        fadeIn(tween(200, easing = EaseOut)) +
            slideInHorizontally(
                animationSpec = tween(200, easing = EaseOut),
                initialOffsetX = { it / 16 },
            )
    }
    val exit: ExitTransition = if (reducedMotion) {
        fadeOut(tween(120))
    } else {
        fadeOut(tween(200, easing = EaseOut)) +
            slideOutHorizontally(
                animationSpec = tween(200, easing = EaseOut),
                targetOffsetX = { -it / 32 },
            )
    }
    val popEnter: EnterTransition = if (reducedMotion) {
        fadeIn(tween(140))
    } else {
        fadeIn(tween(200, easing = EaseOut)) +
            slideInHorizontally(
                animationSpec = tween(200, easing = EaseOut),
                initialOffsetX = { -it / 16 },
            )
    }
    val popExit: ExitTransition = if (reducedMotion) {
        fadeOut(tween(120))
    } else {
        fadeOut(tween(200, easing = EaseOut)) +
            slideOutHorizontally(
                animationSpec = tween(200, easing = EaseOut),
                targetOffsetX = { it / 16 },
            )
    }

    NavHost(
        navController = navController,
        startDestination = Routes.Home,
        modifier = Modifier,
        enterTransition = { enter },
        exitTransition = { exit },
        popEnterTransition = { popEnter },
        popExitTransition = { popExit },
    ) {
        composable(Routes.Home) {
            HomeScreen(
                onNavigate = { route ->
                    navController.navigate(route) { launchSingleTop = true }
                },
                receivedCount = incomingFiles.size,
                onOpenReceived = {
                    navController.navigate(Routes.Incoming) { launchSingleTop = true }
                },
            )
        }
        composable(Routes.Incoming) {
            IncomingScreen(
                onBack = { navController.popBackStack() },
                onNavigate = { route ->
                    navController.navigate(route) { launchSingleTop = true }
                },
            )
        }
        composable(Routes.Recents) {
            FilesScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Merge) {
            MergeScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Split) {
            SplitScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Photo) {
            PhotoScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Word) {
            WordScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Compress) {
            CompressScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Scan) {
            ScanScreen(onBack = { navController.popBackStack() })
        }
    }
}
