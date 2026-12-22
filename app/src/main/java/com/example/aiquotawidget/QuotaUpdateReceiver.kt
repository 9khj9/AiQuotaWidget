package com.example.aiquotawidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Allows Muse or local automation apps (Tasker / MacroDroid / Termux) to push quota updates directly.
 *
 * Example adb test:
 * adb shell am broadcast -a com.example.aiquotawidget.ACTION_UPDATE_QUOTA \
 *   -n com.example.aiquotawidget/.QuotaUpdateReceiver \
 *   --es agent muse --ei percent 72 --es reset_text "월 09:00 · D-3"
 */
class QuotaUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_UPDATE_QUOTA) return

        val rawJson = intent.getStringExtra(EXTRA_JSON)
        if (!rawJson.isNullOrBlank()) {
            runCatching { QuotaCollector.parseJson(rawJson) }.getOrNull()?.forEach { update ->
                QuotaRepository.saveUsage(context, update.id, update.usagePercent, update.resetOverride)
            }
            AiQuotaWidgetProvider.updateAll(context)
            return
        }

        val agentId = intent.getStringExtra(EXTRA_AGENT)?.trim()?.lowercase() ?: return
        if (agentId !in SUPPORTED_AGENTS) return
        if (!intent.hasExtra(EXTRA_PERCENT)) return

        val percent = intent.getIntExtra(EXTRA_PERCENT, 0).coerceIn(0, 100)
        val resetText = intent.getStringExtra(EXTRA_RESET_TEXT)
        QuotaRepository.saveUsage(context, agentId, percent, resetText)
        AiQuotaWidgetProvider.updateAll(context)
    }

    companion object {
        const val ACTION_UPDATE_QUOTA = "com.example.aiquotawidget.ACTION_UPDATE_QUOTA"
        const val EXTRA_AGENT = "agent"
        const val EXTRA_PERCENT = "percent"
        const val EXTRA_RESET_TEXT = "reset_text"
        const val EXTRA_JSON = "json"
        private val SUPPORTED_AGENTS = setOf("muse", "gemini", "antigravity", "gpt")
    }
}
