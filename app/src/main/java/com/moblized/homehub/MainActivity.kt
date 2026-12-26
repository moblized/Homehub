package com.moblized.homehub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.moblized.homehub.supplements.Reminders
import com.moblized.homehub.ui.HomeHubUi

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val planner = (application as HomeHubApp).planner
        setContent { HomeHubUi(planner) }
    }

    override fun onStart() {
        super.onStart()
        // Sets the alarm again if Android dropped it, such as after a force stop.
        Reminders.check(this, (application as HomeHubApp).planner.state.value)
    }
}
