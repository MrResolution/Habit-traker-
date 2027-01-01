package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.example.data.AppDatabase
import com.example.data.HabitRepository
import com.example.receiver.HabitTimerReceiver

/**
 * Called when the user taps a habit row in either widget.
 * Toggles completion for the tapped habit and refreshes ALL widget instances.
 */
class ToggleHabitAction : ActionCallback {

    companion object {
        val HabitIdKey = ActionParameters.Key<Int>("habit_id")
        val DateKey = ActionParameters.Key<String>("date")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val habitId = parameters[HabitIdKey] ?: return
        // Widgets only show today's habits. The date baked into the widget may be stale
        // (rendered before midnight), so always toggle the real current day.
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

        val db = AppDatabase.getDatabase(context)
        val repository = HabitRepository(db.habitDao(), db)
        repository.toggleHabitCompletion(habitId, date, context)
        HabitTimerReceiver.cancel(context, habitId) // either way, its timer has stopped

        // updateAll() refreshes every placed instance of each widget type
        HabitProgressWidget().updateAll(context)
        QuickCheckInWidget().updateAll(context)
    }
}

