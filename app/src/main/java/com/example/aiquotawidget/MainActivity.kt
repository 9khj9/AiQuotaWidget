package com.example.aiquotawidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var previewRings: Map<String, ImageView>
    private lateinit var previewResets: Map<String, TextView>
    private lateinit var slidersContainer: LinearLayout
    private lateinit var endpointInput: EditText
    private lateinit var authUserInput: EditText
    private lateinit var authSecretInput: EditText
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(RESULT_OK, resultIntent)
        }

        previewRings = mapOf(
            "muse" to findViewById(R.id.preview_ring_muse),
            "gemini" to findViewById(R.id.preview_ring_gemini),
            "antigravity" to findViewById(R.id.preview_ring_antigravity),
            "gpt" to findViewById(R.id.preview_ring_gpt)
        )
        previewResets = mapOf(
            "muse" to findViewById(R.id.preview_reset_muse),
            "gemini" to findViewById(R.id.preview_reset_gemini),
            "antigravity" to findViewById(R.id.preview_reset_antigravity),
            "gpt" to findViewById(R.id.preview_reset_gpt)
        )
        slidersContainer = findViewById(R.id.sliders_container)
        endpointInput = findViewById(R.id.input_endpoint_url)
        authUserInput = findViewById(R.id.input_auth_user)
        authSecretInput = findViewById(R.id.input_auth_secret)
        statusText = findViewById(R.id.status_text)

        endpointInput.setText(QuotaCollector.getEndpointUrl(this))
        authUserInput.setText(QuotaCollector.getAuthUser(this))
        authSecretInput.setText(QuotaCollector.getAuthSecret(this))

        val lastSync = QuotaCollector.getLastSync(this)
        if (lastSync.isNotBlank()) {
            statusText.text = "최근 NAS 수집: $lastSync"
        }

        findViewById<Button>(R.id.btn_fetch_now).setOnClickListener {
            val url = endpointInput.text.toString().trim()
            val user = authUserInput.text.toString().trim()
            val secret = authSecretInput.text.toString()
            QuotaCollector.saveConfig(this, url, user, secret)
            if (url.isBlank()) {
                statusText.text = "NAS URL이 비어 있어 수동/샘플 모드로 동작합니다."
                return@setOnClickListener
            }
            statusText.text = "NAS JSON 파일을 읽는 중..."
            QuotaCollector.fetchAsync(this) { result ->
                runOnUiThread {
                    result.onSuccess { updates ->
                        buildSliders()
                        renderPreview()
                        val stamp = QuotaCollector.getLastSync(this)
                        statusText.text = "${updates.size}개 AI 쿼터를 반영했습니다. ($stamp)"
                    }.onFailure { err ->
                        statusText.text = "수집 실패: ${err.message}"
                    }
                }
            }
        }

        findViewById<Button>(R.id.btn_reset_sample).setOnClickListener {
            QuotaRepository.resetToSample(this)
            buildSliders()
            renderPreview()
            AiQuotaWidgetProvider.updateAll(this)
            statusText.text = getString(R.string.status_saved)
        }

        buildSliders()
        renderPreview()
    }

    private fun buildSliders() {
        slidersContainer.removeAllViews()
        val agents = QuotaRepository.loadAll(this)
        val density = resources.displayMetrics.density
        val spacingPx = (14 * density).toInt()

        agents.forEachIndexed { index, agent ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                if (index > 0) {
                    setPadding(0, spacingPx, 0, 0)
                }
            }

            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val title = TextView(this).apply {
                text = agent.name
                textSize = 14f
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val valueText = TextView(this).apply {
                text = "${agent.usagePercent}% · ${agent.formatResetLabel()}"
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            }

            header.addView(title)
            header.addView(valueText)

            val seekBar = SeekBar(this).apply {
                max = 100
                progress = agent.usagePercent
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        valueText.text = "$progress% · ${agent.formatResetLabel()}"
                        if (fromUser) {
                            QuotaRepository.saveUsage(this@MainActivity, agent.id, progress)
                            renderPreview()
                            AiQuotaWidgetProvider.updateAll(this@MainActivity)
                            statusText.text = getString(R.string.status_saved)
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            }

            row.addView(header)
            row.addView(seekBar)
            slidersContainer.addView(row)
        }
    }

    private fun renderPreview() {
        QuotaRepository.loadAll(this).forEach { agent ->
            previewRings[agent.id]?.setImageBitmap(RingBitmapRenderer.render(this, agent))
            previewResets[agent.id]?.text = agent.formatResetLabel()
        }
    }
}
