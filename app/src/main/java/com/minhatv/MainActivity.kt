package com.minhatv

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private class Th(val pt: String, val en: String, val c1: Int, val c2: Int, val accent: Int)

    private val themes = listOf(
        Th("Roxo", "Purple", 0xFF3B1166.toInt(), 0xFF1A0836.toInt(), 0xFFC58CFF.toInt()),
        Th("Azul", "Blue", 0xFF0B3A7A.toInt(), 0xFF061A3A.toInt(), 0xFF6CB6FF.toInt()),
        Th("Verde", "Green", 0xFF0F5A3A.toInt(), 0xFF062418.toInt(), 0xFF6FE3A5.toInt()),
        Th("Pôr do sol", "Sunset", 0xFF8A2A3A.toInt(), 0xFF2B0F2E.toInt(), 0xFFFFB067.toInt()),
        Th("Escuro", "Dark", 0xFF1C1C1E.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
    )

    private lateinit var prefs: SharedPreferences

    private val apps: List<ResolveInfo> by lazy {
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("cfg", MODE_PRIVATE)
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun launch(ri: ResolveInfo) {
        val pk = ri.activityInfo.packageName
        val old = (prefs.getString("recent", "") ?: "").split(",").filter { it.isNotEmpty() && it != pk }
        prefs.edit().putString("recent", (listOf(pk) + old).take(10).joinToString(",")).apply()
        packageManager.getLaunchIntentForPackage(pk)?.let { startActivity(it) }
    }

    private fun build() {
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()
        val pm = packageManager
        val idx = prefs.getInt("theme", 0).coerceIn(0, themes.size - 1)
        val t = themes[idx]
        val en = prefs.getString("lang", "pt") == "en"
        var firstTile: View? = null

        fun box(fill: Int, stroke: Int, w: Int, r: Int = 14) = GradientDrawable().apply {
            setColor(fill); setStroke(w, stroke); cornerRadius = dp(r).toFloat()
        }

        fun pill(label: String, onClick: () -> Unit) = TextView(this).apply {
            text = label; textSize = 14f; setTextColor(Color.WHITE)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isFocusable = true; isClickable = true
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), box(0x33FFFFFF, t.accent, dp(3)))
                addState(intArrayOf(), box(0x22FFFFFF, 0x00000000, 0))
            }
            setOnClickListener { onClick() }
        }

        // Painel grande (destaque)
        val heroIcon = ImageView(this)
        val heroName = TextView(this).apply {
            textSize = 30f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val heroHint = TextView(this).apply {
            textSize = 14f; setTextColor(t.accent)
            text = if (en) "Press OK to open" else "Pressione OK para abrir"
        }
        fun show(ri: ResolveInfo) {
            heroIcon.setImageDrawable(ri.loadIcon(pm))
            heroName.text = ri.loadLabel(pm)
        }

        fun tile(ri: ResolveInfo): View {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(12), dp(8), dp(12))
                isFocusable = true; isClickable = true
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), box(0x44FFFFFF, t.accent, dp(3)))
                    addState(intArrayOf(), box(0x22FFFFFF, 0x00000000, 0))
                }
                setOnFocusChangeListener { v, has ->
                    val s = if (has) 1.1f else 1f
                    v.animate().scaleX(s).scaleY(s).setDuration(120).start()
                    if (has) show(ri)
                }
                setOnClickListener { launch(ri) }
            }
            c.addView(ImageView(this).apply {
                setImageDrawable(ri.loadIcon(pm))
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            })
            c.addView(TextView(this).apply {
                text = ri.loadLabel(pm); setTextColor(Color.WHITE); textSize = 12f
                gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(8), 0, 0)
            })
            return c
        }

        fun row(list: List<ResolveInfo>): View {
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(8), dp(12), dp(8), dp(12))
                clipToPadding = false; clipChildren = false
            }
            list.forEach {
                inner.addView(tile(it), LinearLayout.LayoutParams(dp(130), dp(120)).apply { rightMargin = dp(14) })
            }
            if (firstTile == null && inner.childCount > 0) firstTile = inner.getChildAt(0)
            return HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false; clipChildren = false
                addView(inner)
            }
        }

        fun label(s: String) = TextView(this).apply {
            text = s; textSize = 16f; setTextColor(t.accent); setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(4), dp(18), 0, 0)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(24), dp(32), dp(24))
        }

        // Barra do topo
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val title = SpannableString("MinhaTV").apply {
            setSpan(ForegroundColorSpan(t.accent), 5, 7, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        bar.addView(TextView(this).apply {
            text = title; textSize = 28f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(TextClock(this).apply {
            format24Hour = "HH:mm"; format12Hour = "HH:mm"
            textSize = 22f; setTextColor(Color.WHITE); setPadding(dp(12), 0, dp(8), 0)
        })
        bar.addView(
            pill((if (en) "Theme: " else "Tema: ") + (if (en) t.en else t.pt)) {
                prefs.edit().putInt("theme", (idx + 1) % themes.size).apply(); build()
            }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(12) }
        )
        bar.addView(
            pill(if (en) "Language: English" else "Idioma: Português") {
                prefs.edit().putString("lang", if (en) "pt" else "en").apply(); build()
            }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(12) }
        )
        content.addView(bar)

        // Painel de destaque
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(20))
            background = box(0x22FFFFFF, 0x00000000, 0, 20)
        }
        hero.addView(heroIcon, LinearLayout.LayoutParams(dp(96), dp(96)))
        val heroText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heroText.addView(heroName)
        heroText.addView(heroHint)
        hero.addView(heroText, LinearLayout.LayoutParams(-1, -2).apply { leftMargin = dp(20) })
        content.addView(hero, LinearLayout.LayoutParams(-1, -2))
        if (apps.isNotEmpty()) show(apps[0])

        // Recentes
        val recentPk = (prefs.getString("recent", "") ?: "").split(",").filter { it.isNotEmpty() }
        val recent = recentPk.mapNotNull { pk -> apps.firstOrNull { it.activityInfo.packageName == pk } }
        if (recent.isNotEmpty()) {
            content.addView(label(if (en) "Recent" else "Recentes"))
            content.addView(row(recent), LinearLayout.LayoutParams(-1, -2))
        }

        // Todos os apps
        content.addView(label(if (en) "All apps" else "Todos os apps"))
        content.addView(row(apps), LinearLayout.LayoutParams(-1, -2))

        val scroll = ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(t.c1, t.c2))
            addView(content)
        }
        setContentView(scroll)
        firstTile?.requestFocus()
    }
}
