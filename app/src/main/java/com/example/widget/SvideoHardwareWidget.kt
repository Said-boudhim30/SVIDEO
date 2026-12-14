package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

class SvideoHardwareWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        SvideoWidgetUpdater.updateHardwareWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
    }
}
