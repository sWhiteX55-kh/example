package io.github.libxposed.example

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    companion object {
        const val PREFS_NAME = "square_oneui_prefs"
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0D12"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 80, 48, 60)
        }

        val title = TextView(this).apply {
            text = "ANIMATION ENGINE"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        val sub = TextView(this).apply {
            text = "Выбери пресет и нажми кнопку перезапуска внизу:"
            setTextColor(Color.parseColor("#8A94A6"))
            textSize = 14f
            setPadding(0, 8, 0, 40)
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
            layoutParams = LinearLayout.LayoutParams(-1, 145).apply {
                topMargin = 32
            }
            setOnClickListener {
                try {
                    Runtime.getRuntime().exec(arrayOf("su", "-c", "am force-stop com.sec.android.app.launcher"))
                    Toast.makeText(this@MainActivity, "Лаунчер перезапущен!", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    Toast.makeText(this@MainActivity, "Выдай Root в KernelSU или закрой лаунчер вручную", Toast.LENGTH_LONG).show()
                }
            }
        }
        root.addView(killBtn)

        scroll.addView(root)
        setContentView(scroll)
        renderCards()
    }

    @SuppressLint("WorldReadableFiles")
    @Suppress("DEPRECATION")
    private fun getPrefs() = try {
        getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
    } catch (t: Throwable) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun renderCards() {
        listContainer.removeAllViews()
        val current = try { getPrefs().getInt(KEY_PRESET, 0) } catch (t: Throwable) { 0 }

        for (i in presets.indices) {
            val selected = (i == current)

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(36, 30, 36, 30)
                background = GradientDrawable().apply {
                    setColor(if (selected) Color.parseColor("#162233") else Color.parseColor("#13161E"))
                    setStroke(if (selected) 4 else 2, if (selected) Color.parseColor("#00E5FF") else Color.parseColor("#252A38"))
                    cornerRadius = 0f
                }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = 22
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
                setPadding(0, 8, 0, 0)
            }
            card.addView(desc)

            card.setOnClickListener {
                try {
                    getPrefs().edit().putInt(KEY_PRESET, i).commit()
                    renderCards()
                    Toast.makeText(this, "Выбрано: ${presets[i][0]}", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    Toast.makeText(this, "Ошибка: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }

            listContainer.addView(card)
        }
    }
}
