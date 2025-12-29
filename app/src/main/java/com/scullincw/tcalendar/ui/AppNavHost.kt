package com.scullincw.tcalendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scullincw.tcalendar.ui.screens.CalendarHomeScreen
import com.scullincw.tcalendar.ui.screens.EventDetailScreen
import com.scullincw.tcalendar.ui.screens.EventEditScreen
import com.scullincw.tcalendar.ui.screens.SettingsScreen
import java.time.LocalDate

object Routes {
    const val CalendarHome = "calendarHome"
    const val EventDetail = "eventDetail"
    const val EventEdit = "eventEdit"
    const val Settings = "settings"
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
                onCreateEvent = { date: LocalDate ->
                    val dateStr = date.toString()
                    navController.navigate("${Routes.EventEdit}?date=$dateStr")
                },
                onOpenSettings = { navController.navigate(Routes.Settings) }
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
                    if (!popped) {
                        navController.navigate(Routes.CalendarHome) {
                            popUpTo(Routes.CalendarHome) { inclusive = true }
                        }
                    }
                },
                onEdit = { id -> navController.navigate("${Routes.EventEdit}?eventId=$id") }
            )
        }

        composable(
            route = "${Routes.EventEdit}?eventId={eventId}&date={date}",
            arguments = listOf(
                navArgument("eventId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("date") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getLong("eventId") ?: -1L
            val dateStr = backStackEntry.arguments?.getString("date").orEmpty()
            val initialDate = dateStr.takeIf { it.isNotBlank() }?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            }
            EventEditScreen(
                eventId = eventId.takeIf { it > 0L },
                initialDate = initialDate,
                onDone = { navController.popBackStack() }
            )
        }

        composable(Routes.Settings) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}


