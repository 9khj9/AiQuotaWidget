package com.example.aiquotawidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class AiQuotaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
        if (QuotaCollector.getEndpointUrl(context).isNotBlank()) {
            val pendingResult = goAsync()
            QuotaCollector.fetchAsync(context) {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, AiQuotaWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_ai_quota)
            val agents = QuotaRepository.loadAll(context).associateBy { it.id }

            bindAgent(context, views, agents["muse"], R.id.ring_muse, R.id.name_muse, R.id.reset_muse)
            bindAgent(context, views, agents["gemini"], R.id.ring_gemini, R.id.name_gemini, R.id.reset_gemini)
            bindAgent(
                context,
                views,
                agents["antigravity"],
                R.id.ring_antigravity,
                R.id.name_antigravity,
                R.id.reset_antigravity
            )
            bindAgent(context, views, agents["gpt"], R.id.ring_gpt, R.id.name_gpt, R.id.reset_gpt)

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun bindAgent(
            context: Context,
            views: RemoteViews,
            agent: AgentQuota?,
            ringId: Int,
            nameId: Int,
            resetId: Int
        ) {
            if (agent == null) return
            views.setImageViewBitmap(ringId, RingBitmapRenderer.render(context, agent))
            views.setTextViewText(nameId, agent.name)
            views.setTextViewText(resetId, agent.formatResetLabel())
        }
    }
}
