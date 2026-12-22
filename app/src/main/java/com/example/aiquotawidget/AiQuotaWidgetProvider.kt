package com.example.aiquotawidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast

class AiQuotaWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_NOW) {
            refreshFromSource(context, showToast = true)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
        if (QuotaCollector.getEndpointUrl(context).isNotBlank()) {
            refreshFromSource(context, showToast = false)
        }
    }

    private fun refreshFromSource(context: Context, showToast: Boolean) {
        val mainHandler = Handler(Looper.getMainLooper())
        if (QuotaCollector.getEndpointUrl(context).isBlank()) {
            if (showToast) {
                mainHandler.post {
                    Toast.makeText(
                        context,
                        "위젯을 길게 눌러 설정에서 NAS URL을 입력하세요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            return
        }

        val pendingResult = goAsync()
        if (showToast) {
            mainHandler.post {
                Toast.makeText(context, "AI 사용량을 새로고침 중...", Toast.LENGTH_SHORT).show()
            }
        }
        QuotaCollector.fetchAsync(context) { result ->
            if (showToast) {
                mainHandler.post {
                    result.onSuccess {
                        val stamp = QuotaCollector.getLastSync(context)
                        Toast.makeText(context, "갱신 완료 ($stamp)", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, "수집 실패: ${err.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            pendingResult.finish()
        }
    }

    companion object {
        const val ACTION_REFRESH_NOW = "com.example.aiquotawidget.ACTION_REFRESH_NOW"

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

            // Simple tap refreshes quota directly without opening the settings screen.
            val refreshIntent = Intent(context, AiQuotaWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_NOW
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, refreshPendingIntent)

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
