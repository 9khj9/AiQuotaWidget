package com.example.aiquotawidget

import android.content.Context
import java.time.DayOfWeek

object QuotaRepository {
    private const val PREFS_NAME = "ai_quota_prefs"

    private val DEFAULT_AGENTS = listOf(
        AgentQuota("muse", "뮤즈", 42, DayOfWeek.MONDAY, 9, R.color.accent_muse),
        AgentQuota("gemini", "제미나이", 68, DayOfWeek.TUESDAY, 0, R.color.accent_gemini),
        AgentQuota("antigravity", "안티그래비티", 88, DayOfWeek.THURSDAY, 9, R.color.accent_antigravity),
        AgentQuota("gpt", "GPT", 54, DayOfWeek.SUNDAY, 18, R.color.accent_gpt)
    )

    fun loadAll(context: Context): List<AgentQuota> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DEFAULT_AGENTS.map { agent ->
            val saved = prefs.getInt("usage_${agent.id}", agent.usagePercent).coerceIn(0, 100)
            val resetOverride = prefs.getString("reset_${agent.id}", null)?.takeIf { it.isNotBlank() }
            agent.copy(usagePercent = saved, resetOverride = resetOverride)
        }
    }

    fun saveUsage(
        context: Context,
        agentId: String,
        usagePercent: Int,
        resetOverride: String? = null
    ) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        editor.putInt("usage_$agentId", usagePercent.coerceIn(0, 100))
        if (resetOverride != null) {
            editor.putString("reset_$agentId", resetOverride.trim())
        }
        editor.apply()
    }

    fun resetToSample(context: Context) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        DEFAULT_AGENTS.forEach { agent ->
            editor.putInt("usage_${agent.id}", agent.usagePercent)
            editor.remove("reset_${agent.id}")
        }
        editor.apply()
    }
}
