package com.example.scheduledsms.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.scheduledsms.ui.navigation.AppNavigation
import com.example.scheduledsms.ui.theme.ScheduledSMSTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScheduledSMSTheme {
                AppNavigation()
            }
        }
    }
}
