package com.gymdays.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.gymdays.app.ui.nav.GymDaysNavHost
import com.gymdays.app.ui.onboarding.OnboardingViewModel
import com.gymdays.app.ui.theme.GymDaysTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val onboarding: OnboardingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GymDaysTheme { GymDaysNavHost(onboarding) } }
    }
}
