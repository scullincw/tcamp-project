package com.scullincw.tcalendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import android.util.Log
import com.scullincw.tcalendar.ui.screens.CalendarHomeScreen
import com.scullincw.tcalendar.ui.screens.EventDetailScreen
import com.scullincw.tcalendar.ui.screens.EventEditScreen

object Routes {
    const val CalendarHome = "calendarHome"
    const val EventDetail = "eventDetail"
    const val EventEdit = "eventEdit"
}

@Composable
fun AppNavHost(
    startEventId: Long? = null,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val startDestination = Routes.CalendarHome

    // 通知启动：先进入 Home，再导航到 Detail，保证 back stack 完整（返回可用）
    LaunchedEffect(startEventId) {
        if (startEventId != null) {
            Log.i("TCAL_DEBUG", "H5 launch_from_notification navigate_to_detail eventId=$startEventId")
            navController.navigate("${Routes.EventDetail}/$startEventId")
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Routes.CalendarHome) {
            CalendarHomeScreen(
                onOpenEvent = { id -> navController.navigate("${Routes.EventDetail}/$id") },
                onCreateEvent = { navController.navigate(Routes.EventEdit) }
            )
        }

        composable(
            route = "${Routes.EventDetail}/{eventId}",
            arguments = listOf(navArgument("eventId") { type = NavType.LongType })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getLong("eventId") ?: 0L
            EventDetailScreen(
                eventId = eventId,
                onBack = {
                    val popped = navController.popBackStack()
                    Log.i("TCAL_DEBUG", "H5 eventDetail_onBack popped=$popped startEventId=$startEventId")
                    if (!popped) {
                        navController.navigate(Routes.CalendarHome) {
                            popUpTo(Routes.CalendarHome) { inclusive = true }
                        }
                        Log.i("TCAL_DEBUG", "H5 eventDetail_onBack fallback_navigate_home startEventId=$startEventId")
                    }
                },
                onEdit = { id -> navController.navigate("${Routes.EventEdit}?eventId=$id") }
            )
        }

        composable(
            route = "${Routes.EventEdit}?eventId={eventId}",
            arguments = listOf(
                navArgument("eventId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getLong("eventId") ?: -1L
            EventEditScreen(
                eventId = eventId.takeIf { it > 0L },
                onDone = { navController.popBackStack() }
            )
        }
    }
}


