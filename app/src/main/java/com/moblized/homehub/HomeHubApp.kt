package com.moblized.homehub

import android.app.Application
import com.moblized.homehub.supplements.PlannerStore
import com.moblized.homehub.supplements.Reminders

class HomeHubApp : Application() {
    val planner: PlannerStore by lazy {
        PlannerStore(this).also { store -> store.onChange = { Reminders.stateChanged(this, store.state.value) } }
    }
}
