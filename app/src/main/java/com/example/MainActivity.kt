package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppBuildInfoRepository
import com.example.reminders.OPEN_PLAN
import com.example.reminders.ReminderScheduler
import com.example.ui.OPEN_OPORA
import com.example.ui.VelarisNavDestination
import com.example.ui.TechCheckScreen
import com.example.ui.TechCheckViewModel
import com.example.ui.theme.VelarisTheme

class MainActivity : ComponentActivity() {
    private val oporaRequests = mutableIntStateOf(0)
    private val planRequests = mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_OPORA) oporaRequests.intValue += 1
        if (intent.action == OPEN_PLAN) planRequests.intValue += 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.rescheduleAll(applicationContext)
        if (savedInstanceState == null && intent.action == OPEN_OPORA) oporaRequests.intValue += 1
        if (savedInstanceState == null && intent.action == OPEN_PLAN) planRequests.intValue += 1
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )

        val repository = AppBuildInfoRepository(applicationContext)

        setContent {
            val viewModel: TechCheckViewModel = viewModel(
                factory = TechCheckViewModel.Factory(applicationContext, repository)
            )
            LaunchedEffect(oporaRequests.intValue) {
                if (oporaRequests.intValue > 0) viewModel.navigateTo(VelarisNavDestination.OPORA)
            }
            LaunchedEffect(planRequests.intValue) {
                if (planRequests.intValue > 0) viewModel.navigateTo(VelarisNavDestination.PLAN)
            }
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            VelarisTheme(themeId = settings.themeId) {
                TechCheckScreen(viewModel = viewModel)
            }
        }
    }
}
