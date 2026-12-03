package com.minhatv

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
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
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Spannable
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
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

    private enum class AppCategory { STREAMING, MUSIC, GAMES, PHONE }

    private class ThemeOption(
        val pt: String,
        val en: String,
        val c1: Int,
        val c2: Int,
        val accent: Int,
        val dynamic: Boolean = false
    )

    private val themes = listOf(
        ThemeOption("Ambiente", "Ambient", 0xFF1A2234.toInt(), 0xFF070A12.toInt(), 0xFF38BDF8.toInt(), dynamic = true),
        ThemeOption("Cinema OLED", "OLED Cinema", 0xFF141418.toInt(), 0xFF000000.toInt(), 0xFFE50914.toInt()),
        ThemeOption("Roxo Neon", "Neon Purple", 0xFF35105E.toInt(), 0xFF100421.toInt(), 0xFFC58CFF.toInt()),
        ThemeOption("Azul Meia-Noite", "Midnight Blue", 0xFF0B356E.toInt(), 0xFF041024.toInt(), 0xFF6CB6FF.toInt()),
        ThemeOption("Esmeralda", "Emerald", 0xFF0D4F33.toInt(), 0xFF04170F.toInt(), 0xFF6FE3A5.toInt()),
        ThemeOption("Pôr do Sol", "Sunset", 0xFF731E30.toInt(), 0xFF1B081E.toInt(), 0xFFFFB067.toInt())
    )

    private lateinit var prefs: SharedPreferences
    private var rootScroll: ScrollView? = null
    private var firstFocusableCard: View? = null
    private var currentBgTop = 0xFF1A2234.toInt()
    private var currentBgBottom = 0xFF070A12.toInt()
    private var bgAnimator: ValueAnimator? = null
    private var needsRefresh = false
    private var showingPhoneApps = false

    private val colorCache = mutableMapOf<String, Int>()
    private val bannerCache = mutableMapOf<String, Drawable?>()
    private val categoryCache = mutableMapOf<String, AppCategory>()
    private var leanbackPackages: Set<String> = emptySet()

    private val apps: List<ResolveInfo> by lazy {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

        val leanbackList = packageManager.queryIntentActivities(leanbackIntent, 0)
        leanbackPackages = leanbackList.map { it.activityInfo.packageName }.toSet()

        val combined = (leanbackList + packageManager.queryIntentActivities(mainIntent, 0))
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
        if (needsRefresh) {
            needsRefresh = false
            build()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (showingPhoneApps) {
            showingPhoneApps = false
            build()
            return
        }
        if ((rootScroll?.scrollY ?: 0) > 0) {
            rootScroll?.smoothScrollTo(0, 0)
            firstFocusableCard?.requestFocus()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun classifyApp(ri: ResolveInfo): AppCategory {
        val pk = ri.activityInfo.packageName.lowercase()
        categoryCache[pk]?.let { return it }

        val appInfo = ri.activityInfo.applicationInfo

        val musicKeywords = listOf(
            "youtube.music", "spotify", "deezer", "tidal", "soundcloud",
            "pandora", "tunein", "radio", "audible", "podcast",
            "poweramp", "musicolet", "aimp", "apple.android.music", "amazon.mp3"
        )
        val gameKeywords = listOf(
            "game", "retroarch", "ppsspp", "dolphin", "aethersx2", "nethersx2",
            "duckstation", "citra", "yuzu", "sudachi", "mupen", "lemuroid",
            "xbox", "gamepass", "steam", "geforcenow", "luna", "epicgames",
            "minecraft", "roblox", "brawl", "clash", "freefire", "pubg",
            "activision", "gameloft", "supercell", "play.games"
        )
        val streamingKeywords = listOf(
            "netflix", "primevideo", "amazon.avod", "disney", "youtube",
            "hbo", "max", "wbd", "globo", "paramount", "starplus",
            "apple.atve", "stremio", "kodi", "plex", "vlc", "mxtech",
            "iptv", "tivimate", "pluto", "crunchyroll", "twitch", "sky",
            "claro", "directv", "magis", "smarttube", "nova", "mpv",
            "emby", "jellyfin", "tv", "video", "cinema", "cine", "player", "tubi"
        )

        val result = when {
            musicKeywords.any { pk.contains(it) } -> AppCategory.MUSIC
            gameKeywords.any { pk.contains(it) } -> AppCategory.GAMES
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_AUDIO -> AppCategory.MUSIC
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_VIDEO -> AppCategory.STREAMING
            @Suppress("DEPRECATION")
            ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) -> AppCategory.GAMES
            streamingKeywords.any { pk.contains(it) } -> AppCategory.STREAMING
            leanbackPackages.contains(ri.activityInfo.packageName) -> AppCategory.STREAMING
            else -> AppCategory.PHONE
        }

        categoryCache[pk] = result
        return result
    }

    private fun launch(ri: ResolveInfo) {
        val pk = ri.activityInfo.packageName
        val old = getSavedList("recent").filter { it != pk }
        saveList("recent", (listOf(pk) + old).take(10))
        needsRefresh = true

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

    private fun hideApp(pk: String) {
        val hidden = getSavedList("hidden").toMutableList()
        if (!hidden.contains(pk)) hidden.add(pk)
        saveList("hidden", hidden)
        build()
    }

    private fun showHiddenAppsDialog(en: Boolean) {
        val hiddenPks = getSavedList("hidden")
        val hiddenInfos = hiddenPks.mapNotNull { pk ->
            apps.firstOrNull { it.activityInfo.packageName == pk }
        }
        if (hiddenInfos.isEmpty()) return

        val labels = hiddenInfos.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (en) "Restore hidden app" else "Restaurar app oculto")
            .setItems(labels) { _, which ->
                val targetPk = hiddenInfos[which].activityInfo.packageName
                saveList("hidden", hiddenPks.filter { it != targetPk })
                build()
            }
            .setNeutralButton(if (en) "Restore all" else "Restaurar todos") { _, _ ->
                saveList("hidden", emptyList())
                build()
            }
            .show()
    }

    private fun openAppSettings(pk: String) {
        needsRefresh = true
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
            if (isFav) (if (en) "Remove from TV Favorites" else "Remover dos Favoritos da TV")
            else (if (en) "Pin to TV Home (Favorites)" else "Fixar na Tela Inicial (Favoritos)"),
            if (en) "Hide App" else "Ocultar App",
            if (en) "App Info & Uninstall" else "Detalhes do App / Desinstalar"
        )

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> toggleFavorite(pk)
                    1 -> hideApp(pk)
                    2 -> openAppSettings(pk)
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
            val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, 24, 24)
            drawable.draw(canvas)

            var bestColor = fallback
            var bestScore = -1f
            val hsv = FloatArray(3)

            for (x in 0 until 24) {
                for (y in 0 until 24) {
                    val px = bmp.getPixel(x, y)
                    if (Color.alpha(px) < 180) continue
                    Color.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val brightness = hsv[2]
                    if (brightness < 0.16f || (sat < 0.15f && brightness > 0.88f)) continue
                    val score = sat * 2.4f + brightness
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

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun animateBackgroundTo(targetTop: Int, targetBottom: Int) {
        bgAnimator?.cancel()
        val startTop = currentBgTop
        val startBottom = currentBgBottom
        bgAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340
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

        val hiddenSet = getSavedList("hidden").toSet()
        val visibleApps = apps.filter { it.activityInfo.packageName !in hiddenSet }

        val streamingApps = visibleApps.filter { classifyApp(it) == AppCategory.STREAMING }
        val musicApps = visibleApps.filter { classifyApp(it) == AppCategory.MUSIC }
        val gameApps = visibleApps.filter { classifyApp(it) == AppCategory.GAMES }
        val phoneApps = visibleApps.filter { classifyApp(it) == AppCategory.PHONE }

        currentBgTop = theme.c1
        currentBgBottom = theme.c2
        firstFocusableCard = null
        var viewToRestoreFocus: View? = null
        var activeCardView: View? = null
        var resetActiveCard: (() -> Unit)? = null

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

        fun topPill(tag: String, label: String, highlighted: Boolean = false, onClick: () -> Unit): TextView {
            val baseBg = if (highlighted) withAlpha(theme.accent, 0x33) else 0x1AFFFFFF
            val baseBorder = if (highlighted) theme.accent else 0x26FFFFFF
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
                    addState(
                        intArrayOf(android.R.attr.state_hovered),
                        roundBox(0x33FFFFFF, theme.accent, dp(2), 24)
                    )
                    addState(intArrayOf(), roundBox(baseBg, baseBorder, dp(1), 24))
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

        // --- CARD CINEMA 16:9 (NOME APARECE APENAS NO CARD SELECIONADO) ---
        fun tvCard(
            ri: ResolveInfo,
            horizontalScrollParent: HorizontalScrollView? = null,
            alwaysShowTitle: Boolean = false
        ): View {
            val pk = ri.activityInfo.packageName
            val banner = getAppBanner(ri)
            val appColor = getDominantColor(ri, theme.accent)
            val isFav = getSavedList("favorites").contains(pk)

            val card = FrameLayout(this).apply {
                isFocusable = true
                isClickable = true
                clipChildren = true
                applyRoundedClip(this, 16)

                if (banner != null) {
                    background = roundBox(0xFF141418.toInt(), 0, 0, 16)
                } else {
                    val baseGrad = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(darkenColor(appColor, 0.56f), darkenColor(appColor, 0.16f))
                    ).apply { cornerRadius = dp(16).toFloat() }

                    val glowGrad = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        gradientType = GradientDrawable.RADIAL_GRADIENT
                        gradientRadius = dp(115).toFloat()
                        setColors(intArrayOf(withAlpha(appColor, 0x55), 0x00000000))
                        cornerRadius = dp(16).toFloat()
                    }
                    background = LayerDrawable(arrayOf(baseGrad, glowGrad))
                }
            }

            if (banner != null) {
                card.addView(ImageView(this).apply {
                    setImageDrawable(banner)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(-1, -1))
            } else {
                card.addView(ImageView(this).apply {
                    setImageDrawable(ri.loadIcon(pm))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(dp(62), dp(62), Gravity.CENTER))
            }

            if (isFav) {
                card.addView(TextView(this).apply {
                    text = "★"
                    textSize = 11f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    background = roundBox(0x73000000, 0x44FFFFFF, dp(1), 10)
                }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(8)
                    rightMargin = dp(8)
                })
            }

            // Vinheta com título que surge suavemente apenas ao focar (estilo Apple TV)
            val titleOverlay = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(18), dp(12), dp(9))
                alpha = if (alwaysShowTitle) 1f else 0f
                background = GradientDrawable(
                    GradientDrawable.Orientation.BOTTOM_TOP,
                    intArrayOf(0xE6000000.toInt(), 0x80000000.toInt(), 0x00000000)
                )
            }
            titleOverlay.addView(TextView(this).apply {
                text = ri.loadLabel(pm)
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, -2))
            card.addView(titleOverlay, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

            // Borda luminosa de foco
            val focusBorder = View(this).apply {
                background = roundBox(0x00000000, Color.WHITE, dp(3), 16)
                alpha = 0f
            }
            card.addView(focusBorder, FrameLayout.LayoutParams(-1, -1))

            fun deactivateVisuals() {
                card.animate().scaleX(1.0f).scaleY(1.0f)
                    .setDuration(160).setInterpolator(DecelerateInterpolator()).start()
                card.elevation = dp(2).toFloat()
                focusBorder.animate().alpha(0f).setDuration(150).start()
                if (!alwaysShowTitle) {
                    titleOverlay.animate().alpha(0f).setDuration(140).start()
                }
            }

            fun activateVisuals(fromDpad: Boolean) {
                if (activeCardView != null && activeCardView !== card) {
                    resetActiveCard?.invoke()
                }
                activeCardView = card
                resetActiveCard = { deactivateVisuals() }

                card.animate().scaleX(1.08f).scaleY(1.08f)
                    .setDuration(160).setInterpolator(DecelerateInterpolator()).start()
                card.elevation = dp(16).toFloat()
                focusBorder.animate().alpha(1f).setDuration(150).start()
                titleOverlay.animate().alpha(1f).setDuration(150).start()

                if (theme.dynamic) {
                    animateBackgroundTo(darkenColor(appColor, 0.34f), darkenColor(appColor, 0.08f))
                }

                if (fromDpad) {
                    horizontalScrollParent?.let { hsv ->
                        val scrollX = (card.left - (hsv.width - card.width) / 2).coerceAtLeast(0)
                        hsv.smoothScrollTo(scrollX, 0)
                    }
                }
            }

            card.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) activateVisuals(fromDpad = true)
                else if (activeCardView === card) deactivateVisuals()
            }

            card.setOnHoverListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_HOVER_ENTER -> activateVisuals(fromDpad = false)
                    MotionEvent.ACTION_HOVER_EXIT -> if (activeCardView === card) deactivateVisuals()
                }
                false
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                card.setOnGenericMotionListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                        event.actionButton == MotionEvent.BUTTON_SECONDARY
                    ) {
                        showAppOptionsDialog(ri, en)
                        true
                    } else {
                        false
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
                setPadding(dp(6), dp(22), dp(6), dp(8))
            }
            row.addView(TextView(this).apply {
                text = title
                textSize = 18f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                letterSpacing = 0.01f
            })
            if (count != null) {
                row.addView(TextView(this).apply {
                    text = "  •  $count"
                    textSize = 13f
                    setTextColor(0x77FFFFFF.toInt())
                })
            }
            return row
        }

        fun carouselRow(list: List<ResolveInfo>, cardWidthDp: Int = 224, cardHeightDp: Int = 126): View {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                clipChildren = false
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(8), dp(10), dp(32), dp(16))
                clipToPadding = false
                clipChildren = false
            }
            list.forEach { ri ->
                inner.addView(
                    tvCard(ri, hsv),
                    LinearLayout.LayoutParams(dp(cardWidthDp), dp(cardHeightDp)).apply {
                        rightMargin = dp(18)
                    }
                )
            }
            hsv.addView(inner)
            return hsv
        }

        fun appGrid(list: List<ResolveInfo>, columns: Int = 5): View {
            val gridContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(8), dp(10), dp(8), dp(20))
            }
            list.chunked(columns).forEach { rowItems ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                    clipToPadding = false
                    setPadding(0, 0, 0, dp(18))
                }
                for (i in 0 until columns) {
                    if (i < rowItems.size) {
                        row.addView(
                            tvCard(rowItems[i], alwaysShowTitle = true),
                            LinearLayout.LayoutParams(0, dp(116), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(18) else 0
                            }
                        )
                    } else {
                        row.addView(
                            View(this),
                            LinearLayout.LayoutParams(0, dp(116), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(18) else 0
                            }
                        )
                    }
                }
                gridContainer.addView(row)
            }
            return gridContainer
        }

        // --- LAYOUT LIMPO DE SMART TV (SEM PAINEL HERO POLUÍDO) ---
        val rootContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(48), dp(28), dp(48), dp(40))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), dp(14))
        }

        val logo = SpannableString("MinhaTV").apply {
            setSpan(ForegroundColorSpan(theme.accent), 5, 7, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val logoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        logoRow.addView(TextView(this).apply {
            text = logo
            textSize = 28f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = -0.02f
        })
        if (showingPhoneApps) {
            logoRow.addView(TextView(this).apply {
                text = if (en) "  /  Phone Apps" else "  /  Apps do Celular"
                textSize = 16f
                setTextColor(0x99FFFFFF.toInt())
                setTypeface(typeface, Typeface.BOLD)
            })
        }
        topBar.addView(logoRow, LinearLayout.LayoutParams(0, -2, 1f))

        if (hiddenSet.isNotEmpty()) {
            topBar.addView(
                topPill(
                    "btn_hidden",
                    (if (en) "Hidden: " else "Ocultos: ") + hiddenSet.size
                ) {
                    showHiddenAppsDialog(en)
                },
                LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(12) }
            )
        }

        if (phoneApps.isNotEmpty() || showingPhoneApps) {
            val phoneBtnLabel = if (showingPhoneApps) {
                if (en) "← Back to TV" else "← Voltar para TV"
            } else {
                (if (en) "Phone Apps (" else "Apps do Celular (") + "${phoneApps.size})"
            }
            topBar.addView(
                topPill("btn_phone_apps", phoneBtnLabel, highlighted = showingPhoneApps) {
                    showingPhoneApps = !showingPhoneApps
                    build()
                },
                LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(12) }
            )
        }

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
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(22) }
        )

        topBar.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 25f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })

        rootContent.addView(topBar)

        if (showingPhoneApps) {
            // MODO GAVETA SECUNDÁRIA: Apps utilitários do celular
            rootContent.addView(
                sectionHeader(
                    if (en) "Phone & Utility Apps  •  Hold OK to pin on TV"
                    else "Apps do Celular  •  Segure OK para fixar na TV",
                    phoneApps.size
                )
            )
            rootContent.addView(appGrid(phoneApps, columns = 5))
        } else {
            // MODO SMART TV: Apenas vitrines de entretenimento
            val favApps = getSavedList("favorites").mapNotNull { pk ->
                visibleApps.firstOrNull { it.activityInfo.packageName == pk }
            }
            if (favApps.isNotEmpty()) {
                rootContent.addView(sectionHeader(if (en) "Favorites" else "Favoritos", favApps.size))
                rootContent.addView(carouselRow(favApps, cardWidthDp = 248, cardHeightDp = 140))
            }

            val recentApps = getSavedList("recent").mapNotNull { pk ->
                visibleApps.firstOrNull { it.activityInfo.packageName == pk }
            }
            if (recentApps.isNotEmpty()) {
                rootContent.addView(sectionHeader(if (en) "Continue / Recent" else "Continuar / Recentes"))
                rootContent.addView(carouselRow(recentApps, cardWidthDp = 220, cardHeightDp = 124))
            }

            if (streamingApps.isNotEmpty()) {
                rootContent.addView(sectionHeader(if (en) "Streaming & TV" else "Streaming & TV", streamingApps.size))
                rootContent.addView(carouselRow(streamingApps, cardWidthDp = 236, cardHeightDp = 132))
            }

            if (musicApps.isNotEmpty()) {
                rootContent.addView(sectionHeader(if (en) "Music & Audio" else "Música & Áudio", musicApps.size))
                rootContent.addView(carouselRow(musicApps, cardWidthDp = 216, cardHeightDp = 122))
            }

            if (gameApps.isNotEmpty()) {
                rootContent.addView(sectionHeader(if (en) "Games" else "Jogos", gameApps.size))
                rootContent.addView(carouselRow(gameApps, cardWidthDp = 224, cardHeightDp = 126))
            }

            // Fallback caso o aparelho ainda não tenha nenhum app de mídia instalado
            if (favApps.isEmpty() && streamingApps.isEmpty() && musicApps.isEmpty() && gameApps.isEmpty()) {
                rootContent.addView(sectionHeader(if (en) "All Applications" else "Todos os Aplicativos", visibleApps.size))
                rootContent.addView(appGrid(visibleApps, columns = 5))
            }

            val initialFocusApp = favApps.firstOrNull()
                ?: recentApps.firstOrNull()
                ?: streamingApps.firstOrNull()
                ?: musicApps.firstOrNull()
                ?: gameApps.firstOrNull()
                ?: visibleApps.firstOrNull()

            if (initialFocusApp != null && theme.dynamic) {
                val c = getDominantColor(initialFocusApp, theme.accent)
                currentBgTop = darkenColor(c, 0.34f)
                currentBgBottom = darkenColor(c, 0.08f)
            }
        }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(currentBgTop, currentBgBottom)
            )
            addView(rootContent)
        }

        rootScroll = scroll
        setContentView(scroll)
        (viewToRestoreFocus ?: firstFocusableCard)?.requestFocus()
    }
}
