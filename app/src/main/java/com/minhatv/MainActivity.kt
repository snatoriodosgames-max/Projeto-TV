package com.minhatv

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Spannable
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView

class MainActivity : Activity() {

    private class ThemeOption(
        val pt: String,
        val en: String,
        val c1: Int,
        val c2: Int,
        val accent: Int,
        val dynamic: Boolean = false
    )

    private val themes = listOf(
        ThemeOption("Ambiente", "Ambient", 0xFF1E293B.toInt(), 0xFF090D16.toInt(), 0xFF38BDF8.toInt(), dynamic = true),
        ThemeOption("Roxo", "Purple", 0xFF3B1166.toInt(), 0xFF140629.toInt(), 0xFFC58CFF.toInt()),
        ThemeOption("Azul", "Blue", 0xFF0B3A7A.toInt(), 0xFF051329.toInt(), 0xFF6CB6FF.toInt()),
        ThemeOption("Esmeralda", "Emerald", 0xFF0F5A3A.toInt(), 0xFF051C12.toInt(), 0xFF6FE3A5.toInt()),
        ThemeOption("Pôr do sol", "Sunset", 0xFF7A2233.toInt(), 0xFF1F0A22.toInt(), 0xFFFFB067.toInt()),
        ThemeOption("OLED Preto", "OLED Black", 0xFF141416.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
    )

    private lateinit var prefs: SharedPreferences
    private var rootScroll: ScrollView? = null
    private var firstFocusableCard: View? = null
    private var currentBgTop = 0xFF1E293B.toInt()
    private var currentBgBottom = 0xFF090D16.toInt()
    private var bgAnimator: ValueAnimator? = null
    private val colorCache = mutableMapOf<String, Int>()
    private val bannerCache = mutableMapOf<String, Drawable?>()

    private val apps: List<ResolveInfo> by lazy {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

        val combined = (packageManager.queryIntentActivities(leanbackIntent, 0) +
                packageManager.queryIntentActivities(mainIntent, 0))
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }

        combined.sortedBy { it.loadLabel(packageManager).toString().lowercase() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        build()
    }

    override fun onResume() {
        super.onResume()
        // Atualiza recentes se voltou de outro app, mantendo fluidez
        if (rootScroll == null) build()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Em uma TV, Voltar retorna ao topo e foca o primeiro app em vez de fechar o launcher
        rootScroll?.smoothScrollTo(0, 0)
        firstFocusableCard?.requestFocus()
    }

    private fun launch(ri: ResolveInfo) {
        val pk = ri.activityInfo.packageName
        val old = getSavedList("recent").filter { it != pk }
        saveList("recent", (listOf(pk) + old).take(8))

        val intent = packageManager.getLeanbackLaunchIntentForPackage(pk)
            ?: packageManager.getLaunchIntentForPackage(pk)
        intent?.let { startActivity(it) }
    }

    private fun getSavedList(key: String): List<String> =
        (prefs.getString(key, "") ?: "").split(",").filter { it.isNotEmpty() }

    private fun saveList(key: String, list: List<String>) {
        prefs.edit().putString(key, list.joinToString(",")).apply()
    }

    private fun toggleFavorite(pk: String) {
        val favs = getSavedList("favorites").toMutableList()
        if (favs.contains(pk)) favs.remove(pk) else favs.add(0, pk)
        saveList("favorites", favs)
        build()
    }

    private fun openAppSettings(pk: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", pk, null)
        }
        startActivity(intent)
    }

    private fun showAppOptionsDialog(ri: ResolveInfo, en: Boolean) {
        val pk = ri.activityInfo.packageName
        val label = ri.loadLabel(packageManager).toString()
        val isFav = getSavedList("favorites").contains(pk)

        val options = arrayOf(
            if (isFav) (if (en) "Remove from Favorites" else "Remover dos Favoritos")
            else (if (en) "Pin to Favorites" else "Fixar nos Favoritos"),
            if (en) "App Info & Uninstall" else "Detalhes do App / Desinstalar"
        )

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> toggleFavorite(pk)
                    1 -> openAppSettings(pk)
                }
            }
            .show()
    }

    private fun getAppBanner(ri: ResolveInfo): Drawable? {
        val pk = ri.activityInfo.packageName
        if (bannerCache.containsKey(pk)) return bannerCache[pk]
        val banner = try {
            ri.activityInfo.loadBanner(packageManager)
                ?: ri.activityInfo.applicationInfo.loadBanner(packageManager)
        } catch (_: Exception) {
            null
        }
        bannerCache[pk] = banner
        return banner
    }

    private fun getDominantColor(ri: ResolveInfo, fallback: Int): Int {
        val pk = ri.activityInfo.packageName
        colorCache[pk]?.let { return it }

        val drawable = ri.loadIcon(packageManager)
        val extracted = try {
            val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, 16, 16)
            drawable.draw(canvas)

            var bestColor = fallback
            var bestScore = -1f
            val hsv = FloatArray(3)

            for (x in 0 until 16) {
                for (y in 0 until 16) {
                    val px = bmp.getPixel(x, y)
                    if (Color.alpha(px) < 180) continue
                    Color.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val brightness = hsv[2]
                    if (brightness < 0.18f || (sat < 0.15f && brightness > 0.85f)) continue
                    val score = sat * 2.2f + brightness
                    if (score > bestScore) {
                        bestScore = score
                        bestColor = px
                    }
                }
            }
            bmp.recycle()
            bestColor
        } catch (_: Exception) {
            fallback
        }

        colorCache[pk] = extracted
        return extracted
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun animateBackgroundTo(targetTop: Int, targetBottom: Int) {
        bgAnimator?.cancel()
        val startTop = currentBgTop
        val startBottom = currentBgBottom
        bgAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = DecelerateInterpolator()
            val evaluator = ArgbEvaluator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                currentBgTop = evaluator.evaluate(f, startTop, targetTop) as Int
                currentBgBottom = evaluator.evaluate(f, startBottom, targetBottom) as Int
                rootScroll?.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(currentBgTop, currentBgBottom)
                )
            }
            start()
        }
    }

    private fun build(focusTag: String? = null) {
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()
        val pm = packageManager

        val themeIdx = prefs.getInt("theme", 0).coerceIn(0, themes.size - 1)
        val theme = themes[themeIdx]
        val en = prefs.getString("lang", "pt") == "en"

        currentBgTop = theme.c1
        currentBgBottom = theme.c2
        firstFocusableCard = null
        var viewToRestoreFocus: View? = null

        fun roundBox(fill: Int, stroke: Int = 0, strokeW: Int = 0, radiusDp: Int = 16) =
            GradientDrawable().apply {
                setColor(fill)
                if (strokeW > 0) setStroke(strokeW, stroke)
                cornerRadius = dp(radiusDp).toFloat()
            }

        fun applyRoundedClip(view: View, radiusDp: Int = 16) {
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, dp(radiusDp).toFloat())
                }
            }
            view.clipToOutline = true
        }

        fun topPill(tag: String, label: String, onClick: () -> Unit): TextView {
            val tv = TextView(this).apply {
                this.tag = tag
                text = label
                textSize = 13f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(18), dp(10), dp(18), dp(10))
                isFocusable = true
                isClickable = true
                background = StateListDrawable().apply {
                    addState(
                        intArrayOf(android.R.attr.state_focused),
                        roundBox(0x44FFFFFF, theme.accent, dp(2), 24)
                    )
                    addState(intArrayOf(), roundBox(0x1FFFFFFF, 0x22FFFFFF, dp(1), 24))
                }
                setOnFocusChangeListener { v, hasFocus ->
                    v.animate().scaleX(if (hasFocus) 1.06f else 1f)
                        .scaleY(if (hasFocus) 1.06f else 1f)
                        .setDuration(140).start()
                }
                setOnClickListener { onClick() }
            }
            if (focusTag == tag) viewToRestoreFocus = tv
            return tv
        }

        // --- HERO SPOTLIGHT (Destaque superior estilo Smart TV) ---
        val heroIcon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val heroBadge = TextView(this).apply {
            textSize = 11f
            setTextColor(theme.accent)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val heroTitle = TextView(this).apply {
            textSize = 28f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val heroControlsHint = TextView(this).apply {
            textSize = 13f
            setTextColor(0xB3FFFFFF.toInt())
            text = if (en) "OK: Launch   •   Hold OK: Pin / Options"
            else "OK: Abrir   •   Segurar OK: Favoritar / Opções"
        }

        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(28), dp(22), dp(28), dp(22))
            background = roundBox(0x24000000, 0x26FFFFFF, dp(1), 22)
        }
        heroCard.addView(heroIcon, LinearLayout.LayoutParams(dp(84), dp(84)))

        val heroTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, 0, 0)
        }
        heroTextCol.addView(heroBadge)
        heroTextCol.addView(heroTitle, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(2)
            bottomMargin = dp(6)
        })
        heroTextCol.addView(heroControlsHint)
        heroCard.addView(heroTextCol, LinearLayout.LayoutParams(0, -2, 1f))

        fun updateHero(ri: ResolveInfo) {
            val pk = ri.activityInfo.packageName
            val isFav = getSavedList("favorites").contains(pk)
            val appColor = getDominantColor(ri, theme.accent)

            heroIcon.setImageDrawable(ri.loadIcon(pm))
            heroTitle.text = ri.loadLabel(pm)
            heroBadge.text = when {
                isFav -> if (en) "★ FAVORITE APP" else "★ APLICATIVO FAVORITO"
                getAppBanner(ri) != null -> "ANDROID TV"
                else -> if (en) "INSTALLED APP" else "APLICATIVO INSTALADO"
            }

            if (theme.dynamic) {
                animateBackgroundTo(darkenColor(appColor, 0.36f), darkenColor(appColor, 0.10f))
            }
        }

        // --- CARD WIDESCREEN 16:9 ESTILO TV ---
        fun tvCard(ri: ResolveInfo, horizontalScrollParent: HorizontalScrollView? = null): View {
            val pk = ri.activityInfo.packageName
            val banner = getAppBanner(ri)
            val appColor = getDominantColor(ri, theme.c1)

            val card = FrameLayout(this).apply {
                isFocusable = true
                isClickable = true
                clipChildren = true
                applyRoundedClip(this, 16)

                // Fundo base do card (degradê da cor do app se não tiver banner oficial)
                background = if (banner != null) {
                    roundBox(0xFF141418.toInt(), 0, 0, 16)
                } else {
                    GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(darkenColor(appColor, 0.65f), darkenColor(appColor, 0.25f))
                    ).apply { cornerRadius = dp(16).toFloat() }
                }
            }

            if (banner != null) {
                // Banner Widescreen nativo de Android TV
                card.addView(ImageView(this).apply {
                    setImageDrawable(banner)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(-1, -1))
            } else {
                // Ícone centralizado para apps sem banner widescreen
                card.addView(ImageView(this).apply {
                    setImageDrawable(ri.loadIcon(pm))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER).apply {
                    bottomMargin = dp(10)
                })
            }

            // Vinheta inferior + título legível no rodapé do card
            val titleScrim = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(14), dp(12), dp(8))
                background = GradientDrawable(
                    GradientDrawable.Orientation.BOTTOM_TOP,
                    intArrayOf(0xD9000000.toInt(), 0x00000000)
                )
            }
            titleScrim.addView(TextView(this).apply {
                text = ri.loadLabel(pm)
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, -2, 1f))

            if (getSavedList("favorites").contains(pk)) {
                titleScrim.addView(TextView(this).apply {
                    text = "★"
                    setTextColor(theme.accent)
                    textSize = 12f
                    setPadding(dp(6), 0, 0, 0)
                })
            }
            card.addView(titleScrim, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

            // Borda brilhante de foco (overlay)
            val focusBorder = View(this).apply {
                background = roundBox(0x00000000, Color.WHITE, dp(3), 16)
                alpha = 0f
            }
            card.addView(focusBorder, FrameLayout.LayoutParams(-1, -1))

            card.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.08f else 1.0f
                v.animate()
                    .scaleX(scale)
                    .scaleY(scale)
                    .setDuration(150)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
                v.elevation = if (hasFocus) dp(14).toFloat() else dp(2).toFloat()
                focusBorder.animate().alpha(if (hasFocus) 1f else 0f).setDuration(150).start()

                if (hasFocus) {
                    updateHero(ri)
                    // Centraliza suavemente o card na fileira horizontal
                    horizontalScrollParent?.let { hsv ->
                        val scrollX = (v.left - (hsv.width - v.width) / 2).coerceAtLeast(0)
                        hsv.smoothScrollTo(scrollX, 0)
                    }
                }
            }

            card.setOnClickListener { launch(ri) }
            card.setOnLongClickListener {
                showAppOptionsDialog(ri, en)
                true
            }

            if (firstFocusableCard == null) firstFocusableCard = card
            return card
        }

        fun sectionHeader(title: String, count: Int? = null): View {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(22), dp(4), dp(10))
            }
            row.addView(TextView(this).apply {
                text = title
                textSize = 17f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
            })
            if (count != null) {
                row.addView(TextView(this).apply {
                    text = "  •  $count"
                    textSize = 13f
                    setTextColor(0x88FFFFFF.toInt())
                })
            }
            return row
        }

        // Fileira horizontal (Carrossel estilo TV)
        fun carouselRow(list: List<ResolveInfo>): View {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                clipChildren = false
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(6), dp(10), dp(24), dp(14))
                clipToPadding = false
                clipChildren = false
            }
            list.forEach { ri ->
                inner.addView(
                    tvCard(ri, hsv),
                    LinearLayout.LayoutParams(dp(206), dp(116)).apply { rightMargin = dp(16) }
                )
            }
            hsv.addView(inner)
            return hsv
        }

        // Grade de 5 colunas para todos os aplicativos
        fun appGrid(list: List<ResolveInfo>, columns: Int = 5): View {
            val gridContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(6), dp(8), dp(6), dp(16))
            }
            list.chunked(columns).forEach { rowItems ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                    clipToPadding = false
                    setPadding(0, 0, 0, dp(16))
                }
                for (i in 0 until columns) {
                    if (i < rowItems.size) {
                        row.addView(
                            tvCard(rowItems[i]),
                            LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(16) else 0
                            }
                        )
                    } else {
                        // Espaço vazio para manter proporção da última linha
                        row.addView(
                            View(this),
                            LinearLayout.LayoutParams(0, dp(112), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(16) else 0
                            }
                        )
                    }
                }
                gridContainer.addView(row)
            }
            return gridContainer
        }

        // --- MONTAGEM DA TELA (COM MARGENS SEGURAS DE TV / OVERSCAN) ---
        val rootContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(48), dp(28), dp(48), dp(36))
        }

        // Barra superior minimalista
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(18))
        }

        val logo = SpannableString("MinhaTV").apply {
            setSpan(ForegroundColorSpan(theme.accent), 5, 7, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        topBar.addView(TextView(this).apply {
            text = logo
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = -0.02f
        }, LinearLayout.LayoutParams(0, -2, 1f))

        topBar.addView(
            topPill("btn_theme", (if (en) "Theme: " else "Tema: ") + (if (en) theme.en else theme.pt)) {
                prefs.edit().putInt("theme", (themeIdx + 1) % themes.size).apply()
                build("btn_theme")
            },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(12) }
        )

        topBar.addView(
            topPill("btn_lang", if (en) "EN" else "PT") {
                prefs.edit().putString("lang", if (en) "pt" else "en").apply()
                build("btn_lang")
            },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(20) }
        )

        topBar.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 24f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })

        rootContent.addView(topBar)
        rootContent.addView(heroCard, LinearLayout.LayoutParams(-1, -2))

        // 1. Favoritos (se houver)
        val favApps = getSavedList("favorites").mapNotNull { pk ->
            apps.firstOrNull { it.activityInfo.packageName == pk }
        }
        if (favApps.isNotEmpty()) {
            rootContent.addView(sectionHeader(if (en) "Favorites" else "Favoritos", favApps.size))
            rootContent.addView(carouselRow(favApps))
        }

        // 2. Recentes (se houver)
        val recentApps = getSavedList("recent").mapNotNull { pk ->
            apps.firstOrNull { it.activityInfo.packageName == pk }
        }
        if (recentApps.isNotEmpty()) {
            rootContent.addView(sectionHeader(if (en) "Continue / Recent" else "Continuar / Recentes"))
            rootContent.addView(carouselRow(recentApps))
        }

        // 3. Grade completa de apps
        rootContent.addView(sectionHeader(if (en) "All Applications" else "Todos os Aplicativos", apps.size))
        rootContent.addView(appGrid(apps, columns = 5))

        if (apps.isNotEmpty()) {
            updateHero(favApps.firstOrNull() ?: recentApps.firstOrNull() ?: apps[0])
        }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(theme.c1, theme.c2)
            )
            addView(rootContent)
        }

        rootScroll = scroll
        setContentView(scroll)
        (viewToRestoreFocus ?: firstFocusableCard)?.requestFocus()
    }
}
