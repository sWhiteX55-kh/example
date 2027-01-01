package io.github.libxposed.example

import android.app.Activity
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

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0D12"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(20))
        }

        val title = TextView(this).apply {
            text = "SQUARE ONEUI"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        val sub = TextView(this).apply {
            text = "Режим: полный квадрат (0px). Углы всех анимаций открытия приложений принудительно обнулены."
            setTextColor(Color.parseColor("#8A94A6"))
            textSize = 14f
            setPadding(0, dp(8), 0, dp(24))
        }
        root.addView(sub)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#162233"))
                setStroke(dp(2), Color.parseColor("#00E5FF"))
                cornerRadius = 0f
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        }

        val name = TextView(this).apply {
            text = "Активный режим: строгий квадрат 90°"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }
        card.addView(name)

        val desc = TextView(this).apply {
            text = "Радиус поверхности: 0px. Анимация: 360мс без зума обоев и домашнего экрана."
            setTextColor(Color.parseColor("#9AA4B8"))
            textSize = 13f
            setPadding(0, dp(4), 0, 0)
        }
        card.addView(desc)

        root.addView(card)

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
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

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
                        Toast.makeText(this, "su ошибка ($code): $err", Toast.LENGTH_LONG).show()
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
