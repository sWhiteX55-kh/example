package io.github.libxposed.example

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.libxposed.service.XposedService

class MainActivity : Activity(), App.ServiceStateListener {

    companion object {
        const val PREFS_GROUP = "square_oneui_prefs"
        const val KEY_PRESET = "preset"
    }

    private val presets = arrayOf(
        arrayOf("1. Строгий квадрат (90°)", "Абсолютно острые углы 90°, рубленая геометрия без мыла и зума"),
        arrayOf("2. Кибер-пружина (0px) • Custom", "Взрывной старт, упругий мини-отскок и жесткая фиксация (420мс)"),
        arrayOf("3. ColorOS Style (24px)", "Шелковая водная физика OPPO с длинной плавной доводкой (720мс)"),
        arrayOf("4. HyperOS 1.0 Style (16px)", "Быстрый подхват Xiaomi, глубокий зум обоев и упругий возврат"),
        arrayOf("5. Левитация (6px) • Custom", "Кинематографичное парение над рабочим столом с фаской Windows 11")
    )

    private lateinit var listContainer: LinearLayout
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        App.addServiceStateListener(this, notifyImmediately = true)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0D12"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(20))
        }

        val title = TextView(this).apply {
            text = "ANIMATION ENGINE"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        statusView = TextView(this).apply {
            text = "Сервис: проверка..."
            setTextColor(Color.parseColor("#8A94A6"))
            textSize = 12f
            setPadding(0, dp(4), 0, dp(8))
        }
        root.addView(statusView)

        val sub = TextView(this).apply {
            text = "Выбери пресет и нажми кнопку перезапуска внизу:"
            setTextColor(Color.parseColor("#8A94A6"))
            textSize = 14f
            setPadding(0, dp(8), 0, dp(16))
        }
        root.addView(sub)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(listContainer)

        val killBtn = Button(this).apply {
            text = "ПЕРЕЗАПУСТИТЬ ЛАУНЧЕР (ROOT)"
            setTextColor(Color.BLACK)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5FF"))
                cornerRadius = 0f
            }
            layoutParams = LinearLayout.LayoutParams(-1, dp(56)).apply {
                topMargin = dp(16)
            }
            setOnClickListener { forceStopLauncher() }
        }
        root.addView(killBtn)

        scroll.addView(root)
        setContentView(scroll)

        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        renderCards()
    }

    override fun onDestroy() {
        App.removeServiceStateListener(this)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        renderCards()
    }

    override fun onServiceStateChanged(service: XposedService?) {
        runOnUiThread {
            statusView.text = if (service != null) {
                "Сервис: привязан ✅"
            } else {
                "Сервис: НЕ привязан ❌ (проверь LSPosed)"
            }
            renderCards()
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun getRemotePrefs(): SharedPreferences? =
        App.mService?.getRemotePreferences(PREFS_GROUP)

    private fun renderCards() {
        listContainer.removeAllViews()
        val current = try {
            getRemotePrefs()?.getInt(KEY_PRESET, 0) ?: 0
        } catch (t: Throwable) {
            0
        }

        for (i in presets.indices) {
            val selected = (i == current)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    setColor(if (selected) Color.parseColor("#162233") else Color.parseColor("#13161E"))
                    setStroke(
                        if (selected) dp(2) else dp(1),
                        if (selected) Color.parseColor("#00E5FF") else Color.parseColor("#252A38")
                    )
                    cornerRadius = 0f
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(8)
                }
            }

            val name = TextView(this).apply {
                text = presets[i][0] + if (selected) "  [АКТИВЕН]" else ""
                setTextColor(if (selected) Color.parseColor("#00E5FF") else Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
            }
            card.addView(name)

            val desc = TextView(this).apply {
                text = presets[i][1]
                setTextColor(Color.parseColor("#9AA4B8"))
                textSize = 13f
                setPadding(0, dp(4), 0, 0)
            }
            card.addView(desc)

            card.setOnClickListener {
                val prefs = getRemotePrefs()
                if (prefs == null) {
                    Toast.makeText(
                        this,
                        "Xposed service не привязан. Проверь LSPosed.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                try {
                    prefs.edit().putInt(KEY_PRESET, i).commit()
                    renderCards()
                    Toast.makeText(this, "Выбрано: ${presets[i][0]}", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    Toast.makeText(this, "Ошибка: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }

            listContainer.addView(card)
        }
    }

    private fun forceStopLauncher() {
        Thread {
            try {
                val p = Runtime.getRuntime().exec(arrayOf(
                    "su", "-c", "/system/bin/am force-stop com.sec.android.app.launcher"
                ))
                val code = p.waitFor()
                val err = p.errorStream.bufferedReader().readText()
                runOnUiThread {
                    if (code == 0) {
                        Toast.makeText(this, "Лаунчер перезапущен", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "su ошибка (code=$code): $err", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (t: Throwable) {
                runOnUiThread {
                    Toast.makeText(this, "Нет root: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }
}
