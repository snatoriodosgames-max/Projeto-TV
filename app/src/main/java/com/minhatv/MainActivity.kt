package com.minhatv

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.Instrumentation
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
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
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView

class MainActivity : Activity() {

    private enum class AppCategory { STREAMING, MUSIC, GAMES, PHONE }
    private enum class HomeTab { FOR_YOU, STREAMING, MEDIA_GAMES, ALL_APPS }

    private class ThemeOption(
        val pt: String,
        val en: String,
        val baseDark: Int,
        val heroFallback: Int,
        val accent: Int,
        val dynamic: Boolean = false
    )

    private val themes = listOf(
        ThemeOption("Ambiente", "Ambient", 0xFF0A0D14.toInt(), 0xFF1B2840.toInt(), 0xFF38BDF8.toInt(), dynamic = true),
        ThemeOption("Tizen Azul", "Tizen Blue", 0xFF090D16.toInt(), 0xFF102A4C.toInt(), 0xFF60A5FA.toInt()),
        ThemeOption("Cinema OLED", "OLED Cinema", 0xFF050507.toInt(), 0xFF1F1216.toInt(), 0xFFE50914.toInt()),
        ThemeOption("Roxo Studio", "Studio Purple", 0xFF0B0714.toInt(), 0xFF2B124C.toInt(), 0xFFC084FC.toInt()),
        ThemeOption("Esmeralda", "Emerald", 0xFF06110D.toInt(), 0xFF0D3B28.toInt(), 0xFF34D399.toInt())
    )

    private class NavIconDrawable(
        private val iconType: Int,
        private val strokeColor: Int
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.34f
            paint.strokeWidth = maxOf(2f, minOf(w, h) * 0.085f)
            paint.style = Paint.Style.STROKE

            when (iconType) {
                0 -> { // Search
                    val gr = r * 0.72f
                    canvas.drawCircle(cx - r * 0.15f, cy - r * 0.15f, gr, paint)
                    canvas.drawLine(
                        cx + gr * 0.45f,
                        cy + gr * 0.45f,
                        cx + r * 0.95f,
                        cy + r * 0.95f,
                        paint
                    )
                }
                1 -> { // Home
                    val p = Path().apply {
                        moveTo(cx - r, cy - r * 0.1f)
                        lineTo(cx, cy - r * 0.95f)
                        lineTo(cx + r, cy - r * 0.1f)
                        moveTo(cx - r * 0.68f, cy - r * 0.25f)
                        lineTo(cx - r * 0.68f, cy + r * 0.85f)
                        lineTo(cx + r * 0.68f, cy + r * 0.85f)
                        lineTo(cx + r * 0.68f, cy - r * 0.25f)
                    }
                    canvas.drawPath(p, paint)
                }
                2 -> { // Streaming / Play TV
                    val rect = RectF(cx - r, cy - r * 0.72f, cx + r, cy + r * 0.72f)
                    canvas.drawRoundRect(rect, r * 0.28f, r * 0.28f, paint)
                    val play = Path().apply {
                        moveTo(cx - r * 0.22f, cy - r * 0.32f)
                        lineTo(cx + r * 0.34f, cy)
                        lineTo(cx - r * 0.22f, cy + r * 0.32f)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    canvas.drawPath(play, paint)
                }
                3 -> { // Music & Games (4-dot hub)
                    val off = r * 0.48f
                    val dr = r * 0.28f
                    canvas.drawCircle(cx - off, cy - off, dr, paint)
                    canvas.drawCircle(cx + off, cy - off, dr, paint)
                    canvas.drawCircle(cx - off, cy + off, dr, paint)
                    canvas.drawCircle(cx + off, cy + off, dr, paint)
                }
                4 -> { // All / Phone Apps Grid
                    val s = r * 0.46f
                    val g = r * 0.18f
                    canvas.drawRoundRect(RectF(cx - s - g, cy - s - g, cx - g, cy - g), 4f, 4f, paint)
                    canvas.drawRoundRect(RectF(cx + g, cy - s - g, cx + s + g, cy - g), 4f, 4f, paint)
                    canvas.drawRoundRect(RectF(cx - s - g, cy + g, cx - g, cy + s + g), 4f, 4f, paint)
                    canvas.drawRoundRect(RectF(cx + g, cy + g, cx + s + g, cy + s + g), 4f, 4f, paint)
                }
                5 -> { // Theme / Contrast
                    canvas.drawCircle(cx, cy, r * 0.85f, paint)
                    paint.style = Paint.Style.FILL
                    val arc = RectF(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f)
                    canvas.drawArc(arc, -90f, 180f, true, paint)
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private lateinit var prefs: SharedPreferences
    private var rootScroll: ScrollView? = null
    private var firstFocusableCard: View? = null
    private var heroBgLayer: FrameLayout? = null
    private var currentHeroColor = 0xFF1B2840.toInt()
    private var heroAnimator: ValueAnimator? = null
    private var needsRefresh = false
    private var currentTab = HomeTab.FOR_YOU
    private var searchQuery = ""
    private var highlightedApp: ResolveInfo? = null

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

    private var remote: RemoteServer? = null
    private var remotePin = ""

    private fun startRemote() {
        if (remote != null) return
        val pin = prefs.getString("remote_pin", null)
            ?: RemoteServer.newPin().also { prefs.edit().putString("remote_pin", it).apply() }
        remotePin = pin
        remote = RemoteServer(
            RemoteServer.PORT,
            pin,
            { key -> handleRemoteKey(key) },
            { text -> handleRemoteText(text) }
        ).also { it.start() }
    }

    private fun handleRemoteKey(k: String) {
        val code = when (k) {
            "UP" -> KeyEvent.KEYCODE_DPAD_UP
            "DOWN" -> KeyEvent.KEYCODE_DPAD_DOWN
            "LEFT" -> KeyEvent.KEYCODE_DPAD_LEFT
            "RIGHT" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "OK" -> KeyEvent.KEYCODE_DPAD_CENTER
            else -> -1
        }
        if (code != -1) {
            try { Instrumentation().sendKeyDownUpSync(code) } catch (_: Exception) {}
            return
        }
        runOnUiThread {
            when (k) {
                "BACK" -> onBackPressed()
                "HOME" -> {
                    searchQuery = ""
                    currentTab = HomeTab.FOR_YOU
                    build()
                }
            }
        }
    }

    private fun handleRemoteText(t: String) {
        runOnUiThread {
            searchQuery = t.trim()
            currentTab = if (searchQuery.isEmpty()) HomeTab.FOR_YOU else HomeTab.ALL_APPS
            build()
        }
    }

    override fun onDestroy() {
        remote?.stop()
        remote = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        startRemote()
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
        if (searchQuery.isNotEmpty()) {
            searchQuery = ""
            build()
            return
        }
        if (currentTab != HomeTab.FOR_YOU) {
            currentTab = HomeTab.FOR_YOU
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

        val excludedFromMedia = listOf(
            "musically", "tiktok", "kwai", "instagram", "facebook", "whatsapp",
            "telegram", "snapchat", "twitter", "threads", "pinterest", "reddit",
            "capcut", "inshot", "kinemaster", "canva", "lightroom", "snapseed",
            "picsart", "gallery", "galeria", "camera", "photos", "photoshop",
            "recorder", "gravador", "files", "documents", "chrome", "browser",
            "settings", "vending", "gms", "contacts", "dialer", "messaging"
        )

        val musicKeywords = listOf(
            "youtube.music", "spotify", "deezer", "tidal", "soundcloud",
            "pandora", "tunein", "radio", "audible", "podcast",
            "poweramp", "musicolet", "aimp", "apple.android.music", "amazon.mp3"
        )

        val gameKeywords = listOf(
            "retroarch", "ppsspp", "dolphin", "aethersx2", "nethersx2",
            "duckstation", "citra", "yuzu", "sudachi", "mupen", "lemuroid",
            "xbox", "gamepass", "steam", "geforcenow", "luna", "epicgames",
            "minecraft", "roblox", "brawl", "clash", "freefire", "pubg",
            "activision", "gameloft", "supercell", "play.games", "valvesoftware.android.steam"
        )

        val streamingKeywords = listOf(
            "netflix", "primevideo", "amazon.avod", "disney", "youtube",
            "hbo", "max", "wbd", "globo", "paramount", "starplus",
            "apple.atve", "stremio", "kodi", "plex", "vlc", "mxtech",
            "iptv", "tivimate", "pluto", "crunchyroll", "twitch", "sky",
            "claro", "directv", "magis", "smarttube", "nova", "mpv",
            "emby", "jellyfin", "tubi", "viki", "mubi", "telecine", "premiere"
        )

        val isExcluded = excludedFromMedia.any { pk.contains(it) }

        val result = when {
            gameKeywords.any { pk.contains(it) } -> AppCategory.GAMES
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            @Suppress("DEPRECATION")
            ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) -> AppCategory.GAMES
            musicKeywords.any { pk.contains(it) } -> AppCategory.MUSIC
            isExcluded -> AppCategory.PHONE
            streamingKeywords.any { pk.contains(it) } -> AppCategory.STREAMING
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_AUDIO -> AppCategory.MUSIC
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_VIDEO -> AppCategory.STREAMING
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

    private fun showSearchDialog(en: Boolean) {
        val input = EditText(this).apply {
            hint = if (en) "Type app name..." else "Digite o nome do app..."
            setText(searchQuery)
            setTextColor(Color.WHITE)
            setHintTextColor(0x88FFFFFF.toInt())
            setSingleLine(true)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (en) "Search Apps" else "Buscar Aplicativos")
            .setView(input)
            .setPositiveButton(if (en) "Search" else "Buscar") { _, _ ->
                searchQuery = input.text.toString().trim()
                build()
            }
            .setNegativeButton(if (en) "Clear" else "Limpar") { _, _ ->
                searchQuery = ""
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
            if (isFav) (if (en) "Remove from Favorites" else "Remover dos Favoritos")
            else (if (en) "Pin to Favorites" else "Fixar nos Favoritos"),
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
                    if (brightness < 0.16f || (sat < 0.14f && brightness > 0.86f)) continue
                    val score = sat * 2.5f + brightness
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

    private fun isBrightColor(color: Int): Boolean {
        val lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
        return lum > 0.62
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun makeHeroBackdrop(accentColor: Int, baseDark: Int): Drawable {
        val safeColor = if (isBrightColor(accentColor)) darkenColor(accentColor, 0.42f) else accentColor
        val topLeft = darkenColor(safeColor, 0.55f)
        val topRight = darkenColor(safeColor, 0.28f)

        val baseGrad = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(topLeft, topRight, baseDark)
        )
        val rightGlow = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = 520f
            setGradientCenter(0.82f, 0.35f)
            setColors(intArrayOf(withAlpha(safeColor, 0x66), 0x00000000))
        }
        val bottomFade = GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            intArrayOf(baseDark, withAlpha(baseDark, 0xCC), 0x00000000)
        )
        return LayerDrawable(arrayOf(baseGrad, rightGlow, bottomFade))
    }

    private fun animateHeroBackdrop(targetColor: Int, baseDark: Int) {
        heroAnimator?.cancel()
        val startColor = currentHeroColor
        heroAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = DecelerateInterpolator()
            val evaluator = ArgbEvaluator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                currentHeroColor = evaluator.evaluate(f, startColor, targetColor) as Int
                heroBgLayer?.background = makeHeroBackdrop(currentHeroColor, baseDark)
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
        val filteredBySearch = if (searchQuery.isEmpty()) {
            visibleApps
        } else {
            visibleApps.filter {
                it.loadLabel(pm).toString().contains(searchQuery, ignoreCase = true)
            }
        }

        val streamingApps = filteredBySearch.filter { classifyApp(it) == AppCategory.STREAMING }
        val musicApps = filteredBySearch.filter { classifyApp(it) == AppCategory.MUSIC }
        val gameApps = filteredBySearch.filter { classifyApp(it) == AppCategory.GAMES }
        val mediaAndGames = filteredBySearch.filter {
            val c = classifyApp(it)
            c == AppCategory.MUSIC || c == AppCategory.GAMES
        }
        val favApps = getSavedList("favorites").mapNotNull { pk ->
            filteredBySearch.firstOrNull { it.activityInfo.packageName == pk }
        }
        val recentApps = getSavedList("recent").mapNotNull { pk ->
            filteredBySearch.firstOrNull { it.activityInfo.packageName == pk }
        }

        currentHeroColor = theme.heroFallback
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

        // --- BARRA LATERAL ESQUERDA (ESTILO SAMSUNG TIZEN OS) ---
        fun sideNavItem(tag: String, iconType: Int, active: Boolean, onClick: () -> Unit): View {
            val btn = FrameLayout(this).apply {
                this.tag = tag
                isFocusable = true
                isClickable = true
                background = StateListDrawable().apply {
                    addState(
                        intArrayOf(android.R.attr.state_focused),
                        roundBox(0x38FFFFFF, Color.WHITE, dp(2), 14)
                    )
                    addState(
                        intArrayOf(android.R.attr.state_hovered),
                        roundBox(0x28FFFFFF, 0x66FFFFFF, dp(1), 14)
                    )
                    addState(
                        intArrayOf(),
                        roundBox(if (active) 0x22FFFFFF else 0x00000000, 0, 0, 14)
                    )
                }
                setOnFocusChangeListener { v, hasFocus ->
                    v.animate().scaleX(if (hasFocus) 1.12f else 1f)
                        .scaleY(if (hasFocus) 1.12f else 1f)
                        .setDuration(130).start()
                }
                setOnClickListener { onClick() }
            }

            if (active) {
                btn.addView(View(this).apply {
                    background = roundBox(theme.accent, 0, 0, 4)
                }, FrameLayout.LayoutParams(dp(3), dp(18), Gravity.START or Gravity.CENTER_VERTICAL))
            }

            btn.addView(ImageView(this).apply {
                setImageDrawable(NavIconDrawable(iconType, if (active) Color.WHITE else 0xAAFFFFFF.toInt()))
            }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))

            if (focusTag == tag) viewToRestoreFocus = btn
            return btn
        }

        val leftRail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(22), dp(8), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xFF06080D.toInt(), 0xE6090C13.toInt())
            )
        }

        // Indicador superior da TV
        val tvBadge = TextView(this).apply {
            text = "TV"
            textSize = 11f
            setTextColor(Color.BLACK)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = roundBox(theme.accent, 0, 0, 16)
        }
        leftRail.addView(tvBadge, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
            bottomMargin = dp(20)
        })

        leftRail.addView(
            sideNavItem("nav_search", 0, searchQuery.isNotEmpty()) {
                showSearchDialog(en)
            },
            LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(10) }
        )
        leftRail.addView(
            sideNavItem("nav_home", 1, currentTab == HomeTab.FOR_YOU && searchQuery.isEmpty()) {
                searchQuery = ""
                currentTab = HomeTab.FOR_YOU
                build("nav_home")
            },
            LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(10) }
        )
        leftRail.addView(
            sideNavItem("nav_stream", 2, currentTab == HomeTab.STREAMING) {
                currentTab = HomeTab.STREAMING
                build("nav_stream")
            },
            LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(10) }
        )
        leftRail.addView(
            sideNavItem("nav_media", 3, currentTab == HomeTab.MEDIA_GAMES) {
                currentTab = HomeTab.MEDIA_GAMES
                build("nav_media")
            },
            LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(10) }
        )
        leftRail.addView(
            sideNavItem("nav_all", 4, currentTab == HomeTab.ALL_APPS) {
                currentTab = HomeTab.ALL_APPS
                build("nav_all")
            },
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        leftRail.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        leftRail.addView(
            sideNavItem("nav_theme", 5, false) {
                prefs.edit().putInt("theme", (themeIdx + 1) % themes.size).apply()
                build("nav_theme")
            },
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        // --- HERO BANNER GIGANTE NO TOPO (ESTILO SMART TV) ---
        val heroCategory = TextView(this).apply {
            textSize = 11.5f
            setTextColor(theme.accent)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.1f
        }
        val heroTitle = TextView(this).apply {
            textSize = 32f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val heroSub = TextView(this).apply {
            textSize = 13.5f
            setTextColor(0xCCFFFFFF.toInt())
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val heroWatchBtn = TextView(this).apply {
            tag = "hero_launch"
            text = if (en) "Launch Now" else "Abrir Agora"
            textSize = 13.5f
            setTextColor(Color.BLACK)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(22), dp(10), dp(22), dp(10))
            isFocusable = true
            isClickable = true
            background = StateListDrawable().apply {
                addState(
                    intArrayOf(android.R.attr.state_focused),
                    roundBox(Color.WHITE, theme.accent, dp(3), 22)
                )
                addState(intArrayOf(), roundBox(0xE6FFFFFF.toInt(), 0, 0, 22))
            }
            setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.07f else 1f)
                    .scaleY(if (hasFocus) 1.07f else 1f)
                    .setDuration(140).start()
            }
            setOnClickListener {
                highlightedApp?.let { launch(it) }
            }
        }
        if (focusTag == "hero_launch") viewToRestoreFocus = heroWatchBtn

        val heroArtwork = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        fun updateHero(ri: ResolveInfo) {
            highlightedApp = ri
            val pk = ri.activityInfo.packageName
            val isFav = getSavedList("favorites").contains(pk)
            val cat = classifyApp(ri)
            val appColor = getDominantColor(ri, theme.heroFallback)

            heroTitle.text = ri.loadLabel(pm)
            heroCategory.text = when {
                isFav -> if (en) "★ FAVORITE" else "★ FAVORITO"
                cat == AppCategory.STREAMING -> "STREAMING & TV"
                cat == AppCategory.MUSIC -> if (en) "MUSIC & AUDIO" else "MÚSICA & ÁUDIO"
                cat == AppCategory.GAMES -> if (en) "GAMES" else "JOGOS"
                else -> if (en) "APPLICATION" else "APLICATIVO"
            }
            heroSub.text = if (en) {
                "Press OK to launch  •  Hold OK for options"
            } else {
                "Pressione OK para abrir  •  Segure OK para opções"
            }

            val banner = getAppBanner(ri)
            if (banner != null) {
                heroArtwork.setImageDrawable(banner)
                heroArtwork.scaleType = ImageView.ScaleType.CENTER_CROP
            } else {
                heroArtwork.setImageDrawable(ri.loadIcon(pm))
                heroArtwork.scaleType = ImageView.ScaleType.FIT_CENTER
            }

            if (theme.dynamic) {
                animateHeroBackdrop(appColor, theme.baseDark)
            }
        }

        // --- ABAS EM PÍLULA (FOR YOU / STREAMING / MEDIA & GAMES / ALL) ---
        fun tabPill(tag: String, label: String, targetTab: HomeTab): TextView {
            val selected = currentTab == targetTab
            val tv = TextView(this).apply {
                this.tag = tag
                text = label
                textSize = 13.5f
                setTextColor(if (selected) Color.BLACK else Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(20), dp(9), dp(20), dp(9))
                isFocusable = true
                isClickable = true
                background = StateListDrawable().apply {
                    addState(
                        intArrayOf(android.R.attr.state_focused),
                        roundBox(
                            if (selected) Color.WHITE else 0x44FFFFFF,
                            theme.accent,
                            dp(2),
                            22
                        )
                    )
                    addState(
                        intArrayOf(),
                        roundBox(if (selected) Color.WHITE else 0x26FFFFFF, 0, 0, 22)
                    )
                }
                setOnFocusChangeListener { v, hasFocus ->
                    v.animate().scaleX(if (hasFocus) 1.07f else 1f)
                        .scaleY(if (hasFocus) 1.07f else 1f)
                        .setDuration(130).start()
                }
                setOnClickListener {
                    currentTab = targetTab
                    build(tag)
                }
            }
            if (focusTag == tag) viewToRestoreFocus = tv
            return tv
        }

        // --- CARD TIPO 1: GRANDE WIDESCREEN 16:9 (RECENTES & DESTAQUES) ---
        fun showcaseCard(ri: ResolveInfo, hsv: HorizontalScrollView? = null): View {
            val pk = ri.activityInfo.packageName
            val banner = getAppBanner(ri)
            val appColor = getDominantColor(ri, theme.heroFallback)
            val bright = isBrightColor(appColor)
            val isFav = getSavedList("favorites").contains(pk)

            val card = FrameLayout(this).apply {
                isFocusable = true
                isClickable = true
                clipChildren = true
                applyRoundedClip(this, 14)

                if (banner != null) {
                    background = roundBox(0xFF141821.toInt(), 0, 0, 14)
                } else {
                    val cStart = if (bright) darkenColor(appColor, 0.36f) else darkenColor(appColor, 0.62f)
                    val cEnd = darkenColor(appColor, 0.16f)
                    val baseGrad = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(cStart, cEnd)
                    ).apply { cornerRadius = dp(14).toFloat() }

                    val glowAlpha = if (bright) 0x22 else 0x48
                    val glowGrad = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        gradientType = GradientDrawable.RADIAL_GRADIENT
                        gradientRadius = dp(110).toFloat()
                        setColors(intArrayOf(withAlpha(appColor, glowAlpha), 0x00000000))
                        cornerRadius = dp(14).toFloat()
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
                }, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER).apply {
                    bottomMargin = dp(8)
                })
            }

            if (isFav) {
                card.addView(TextView(this).apply {
                    text = "★"
                    textSize = 10.5f
                    setTextColor(Color.WHITE)
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    background = roundBox(0x88000000.toInt(), 0, 0, 8)
                }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(7)
                    rightMargin = dp(7)
                })
            }

            val bottomScrim = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(14), dp(10), dp(7))
                background = GradientDrawable(
                    GradientDrawable.Orientation.BOTTOM_TOP,
                    intArrayOf(0xD9000000.toInt(), 0x00000000)
                )
            }
            bottomScrim.addView(TextView(this).apply {
                text = ri.loadLabel(pm)
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, -2))
            card.addView(bottomScrim, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

            val focusBorder = View(this).apply {
                background = roundBox(0x00000000, Color.WHITE, dp(3), 14)
                alpha = 0f
            }
            card.addView(focusBorder, FrameLayout.LayoutParams(-1, -1))

            fun deactivate() {
                card.animate().scaleX(1f).scaleY(1f)
                    .setDuration(150).setInterpolator(DecelerateInterpolator()).start()
                card.elevation = dp(2).toFloat()
                focusBorder.animate().alpha(0f).setDuration(140).start()
            }

            fun activate(fromDpad: Boolean) {
                if (activeCardView != null && activeCardView !== card) {
                    resetActiveCard?.invoke()
                }
                activeCardView = card
                resetActiveCard = { deactivate() }

                card.animate().scaleX(1.07f).scaleY(1.07f)
                    .setDuration(150).setInterpolator(DecelerateInterpolator()).start()
                card.elevation = dp(14).toFloat()
                focusBorder.animate().alpha(1f).setDuration(140).start()
                updateHero(ri)

                if (fromDpad) {
                    hsv?.let {
                        val scrollX = (card.left - (it.width - card.width) / 2).coerceAtLeast(0)
                        it.smoothScrollTo(scrollX, 0)
                    }
                }
            }

            card.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) activate(true) else if (activeCardView === card) deactivate()
            }
            card.setOnHoverListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_HOVER_ENTER -> activate(false)
                    MotionEvent.ACTION_HOVER_EXIT -> if (activeCardView === card) deactivate()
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
                    } else false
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

        // --- CARD TIPO 2: QUADRADO COMPACTO COLORIDO (FAIXA CENTRAL ESTILO SAMSUNG TV) ---
        fun brandSquareTile(ri: ResolveInfo, hsv: HorizontalScrollView? = null): View {
            val appColor = getDominantColor(ri, theme.heroFallback)
            val bright = isBrightColor(appColor)

            val wrapper = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isFocusable = true
                isClickable = true
                clipChildren = false
                clipToPadding = false
            }

            val box = FrameLayout(this).apply {
                clipChildren = true
                applyRoundedClip(this, 16)
                val topCol = if (bright) darkenColor(appColor, 0.48f) else appColor
                val botCol = if (bright) darkenColor(appColor, 0.25f) else darkenColor(appColor, 0.58f)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(topCol, botCol)
                ).apply { cornerRadius = dp(16).toFloat() }
            }

            box.addView(ImageView(this).apply {
                setImageDrawable(ri.loadIcon(pm))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER))

            val focusBorder = View(this).apply {
                background = roundBox(0x00000000, Color.WHITE, dp(3), 16)
                alpha = 0f
            }
            box.addView(focusBorder, FrameLayout.LayoutParams(-1, -1))

            wrapper.addView(box, LinearLayout.LayoutParams(dp(84), dp(84)))

            val labelTv = TextView(this).apply {
                text = ri.loadLabel(pm)
                textSize = 11.5f
                setTextColor(0xCCFFFFFF.toInt())
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(6), dp(2), 0)
            }
            wrapper.addView(labelTv, LinearLayout.LayoutParams(dp(88), -2))

            fun deactivate() {
                wrapper.animate().scaleX(1f).scaleY(1f)
                    .setDuration(140).setInterpolator(DecelerateInterpolator()).start()
                box.elevation = dp(2).toFloat()
                focusBorder.animate().alpha(0f).setDuration(130).start()
                labelTv.setTextColor(0xCCFFFFFF.toInt())
            }

            fun activate(fromDpad: Boolean) {
                if (activeCardView != null && activeCardView !== wrapper) {
                    resetActiveCard?.invoke()
                }
                activeCardView = wrapper
                resetActiveCard = { deactivate() }

                wrapper.animate().scaleX(1.10f).scaleY(1.10f)
                    .setDuration(140).setInterpolator(DecelerateInterpolator()).start()
                box.elevation = dp(14).toFloat()
                focusBorder.animate().alpha(1f).setDuration(130).start()
                labelTv.setTextColor(Color.WHITE)
                updateHero(ri)

                if (fromDpad) {
                    hsv?.let {
                        val scrollX = (wrapper.left - (it.width - wrapper.width) / 2).coerceAtLeast(0)
                        it.smoothScrollTo(scrollX, 0)
                    }
                }
            }

            wrapper.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) activate(true) else if (activeCardView === wrapper) deactivate()
            }
            wrapper.setOnHoverListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_HOVER_ENTER -> activate(false)
                    MotionEvent.ACTION_HOVER_EXIT -> if (activeCardView === wrapper) deactivate()
                }
                false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                wrapper.setOnGenericMotionListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                        event.actionButton == MotionEvent.BUTTON_SECONDARY
                    ) {
                        showAppOptionsDialog(ri, en)
                        true
                    } else false
                }
            }
            wrapper.setOnClickListener { launch(ri) }
            wrapper.setOnLongClickListener {
                showAppOptionsDialog(ri, en)
                true
            }

            if (firstFocusableCard == null) firstFocusableCard = wrapper
            return wrapper
        }

        fun sectionHeader(title: String, count: Int? = null): View {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(14), dp(4), dp(6))
            }
            row.addView(TextView(this).apply {
                text = title
                textSize = 15.5f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
            })
            if (count != null) {
                row.addView(TextView(this).apply {
                    text = "  •  $count"
                    textSize = 12.5f
                    setTextColor(0x77FFFFFF.toInt())
                })
            }
            return row
        }

        fun showcaseRow(list: List<ResolveInfo>): View {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                clipChildren = false
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(6), dp(8), dp(28), dp(12))
                clipToPadding = false
                clipChildren = false
            }
            list.forEach { ri ->
                inner.addView(
                    showcaseCard(ri, hsv),
                    LinearLayout.LayoutParams(dp(208), dp(117)).apply { rightMargin = dp(14) }
                )
            }
            hsv.addView(inner)
            return hsv
        }

        fun brandSquareRow(list: List<ResolveInfo>): View {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                clipChildren = false
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(6), dp(10), dp(28), dp(12))
                clipToPadding = false
                clipChildren = false
            }
            list.forEach { ri ->
                inner.addView(
                    brandSquareTile(ri, hsv),
                    LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(14) }
                )
            }
            hsv.addView(inner)
            return hsv
        }

        fun appGrid(list: List<ResolveInfo>, columns: Int = 5): View {
            val grid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = false
                setPadding(dp(6), dp(8), dp(6), dp(20))
            }
            list.chunked(columns).forEach { rowItems ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                    clipToPadding = false
                    setPadding(0, 0, 0, dp(14))
                }
                for (i in 0 until columns) {
                    if (i < rowItems.size) {
                        row.addView(
                            showcaseCard(rowItems[i]),
                            LinearLayout.LayoutParams(0, dp(108), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(14) else 0
                            }
                        )
                    } else {
                        row.addView(
                            View(this),
                            LinearLayout.LayoutParams(0, dp(108), 1f).apply {
                                rightMargin = if (i < columns - 1) dp(14) else 0
                            }
                        )
                    }
                }
                grid.addView(row)
            }
            return grid
        }

        // --- MONTAGEM DO HERO SUPERIOR ---
        val heroContainer = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        heroBgLayer = heroContainer

        val heroInner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(20), dp(32), dp(14))
        }

        // Barra superior (Logo + Status/Ocultos + Idioma + Relógio)
        val topStatus = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = SpannableString("MinhaTV").apply {
            setSpan(ForegroundColorSpan(theme.accent), 5, 7, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        topStatus.addView(TextView(this).apply {
            text = logo
            textSize = 22f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = -0.02f
        }, LinearLayout.LayoutParams(0, -2, 1f))

        if (searchQuery.isNotEmpty()) {
            val clearSearchBtn = TextView(this).apply {
                text = (if (en) "Filter: \"$searchQuery\" ✕" else "Filtro: \"$searchQuery\" ✕")
                textSize = 12f
                setTextColor(Color.WHITE)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                isFocusable = true
                isClickable = true
                background = roundBox(0x33FFFFFF, theme.accent, dp(1), 16)
                setOnClickListener {
                    searchQuery = ""
                    build()
                }
            }
            topStatus.addView(clearSearchBtn, LinearLayout.LayoutParams(-2, -2).apply {
                rightMargin = dp(10)
            })
        }

        if (hiddenSet.isNotEmpty()) {
            val hiddenBtn = TextView(this).apply {
                text = (if (en) "Hidden: " else "Ocultos: ") + hiddenSet.size
                textSize = 12f
                setTextColor(0xCCFFFFFF.toInt())
                setPadding(dp(12), dp(6), dp(12), dp(6))
                isFocusable = true
                isClickable = true
                background = roundBox(0x22FFFFFF, 0x33FFFFFF, dp(1), 16)
                setOnClickListener { showHiddenAppsDialog(en) }
            }
            topStatus.addView(hiddenBtn, LinearLayout.LayoutParams(-2, -2).apply {
                rightMargin = dp(10)
            })
        }

        RemoteServer.localIp()?.let { ip ->
            topStatus.addView(TextView(this).apply {
                text = "Controle: http://$ip:${RemoteServer.PORT}/?pin=$remotePin"
                textSize = 11f
                setTextColor(0x99FFFFFF.toInt())
            }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(14) })
        }

        val langBtn = TextView(this).apply {
            tag = "btn_lang"
            text = if (en) "EN" else "PT"
            textSize = 12f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isFocusable = true
            isClickable = true
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), roundBox(0x44FFFFFF, theme.accent, dp(2), 16))
                addState(intArrayOf(), roundBox(0x22FFFFFF, 0x33FFFFFF, dp(1), 16))
            }
            setOnClickListener {
                prefs.edit().putString("lang", if (en) "pt" else "en").apply()
                build("btn_lang")
            }
        }
        if (focusTag == "btn_lang") viewToRestoreFocus = langBtn
        topStatus.addView(langBtn, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(16) })

        topStatus.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 21f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })
        heroInner.addView(topStatus)

        // Palco central do Hero (Informações à esquerda + Arte à direita)
        val heroStage = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(14))
        }
        val heroTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        heroTextCol.addView(heroCategory)
        heroTextCol.addView(heroTitle, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(2)
            bottomMargin = dp(4)
        })
        heroTextCol.addView(heroSub, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(12)
        })
        heroTextCol.addView(heroWatchBtn, LinearLayout.LayoutParams(-2, -2))
        heroStage.addView(heroTextCol, LinearLayout.LayoutParams(0, -2, 1f))

        val artCard = FrameLayout(this).apply {
            clipChildren = true
            applyRoundedClip(this, 18)
            background = roundBox(0x18FFFFFF, 0x26FFFFFF, dp(1), 18)
        }
        artCard.addView(heroArtwork, FrameLayout.LayoutParams(dp(92), dp(92), Gravity.CENTER))
        heroStage.addView(artCard, LinearLayout.LayoutParams(dp(190), dp(112)).apply {
            leftMargin = dp(20)
        })
        heroInner.addView(heroStage)

        // Abas em pílula centralizadas (estilo Samsung Tizen)
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
        }
        tabBar.addView(
            tabPill("tab_foryou", if (en) "For You" else "Para Você", HomeTab.FOR_YOU),
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(10) }
        )
        tabBar.addView(
            tabPill("tab_stream", "Streaming", HomeTab.STREAMING),
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(10) }
        )
        tabBar.addView(
            tabPill("tab_media", if (en) "Music & Games" else "Música & Jogos", HomeTab.MEDIA_GAMES),
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(10) }
        )
        tabBar.addView(
            tabPill("tab_all", (if (en) "All Apps (" else "Todos (") + "${filteredBySearch.size})", HomeTab.ALL_APPS),
            LinearLayout.LayoutParams(-2, -2)
        )
        heroInner.addView(tabBar)
        heroContainer.addView(heroInner)

        // --- CONTEÚDO DAS FILEIRAS ABAIXO DO HERO ---
        val shelvesCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(24), dp(4), dp(24), dp(36))
        }

        when (currentTab) {
            HomeTab.FOR_YOU -> {
                val topRowApps = (favApps + recentApps + streamingApps)
                    .distinctBy { it.activityInfo.packageName }
                    .take(12)

                if (topRowApps.isNotEmpty()) {
                    shelvesCol.addView(
                        sectionHeader(
                            if (recentApps.isNotEmpty() || favApps.isNotEmpty()) {
                                if (en) "Recent & Recommended" else "Recentes & Recomendados"
                            } else {
                                if (en) "Featured Streaming" else "Destaques de Streaming"
                            }
                        )
                    )
                    shelvesCol.addView(showcaseRow(topRowApps))
                }

                // Faixa central de ícones quadrados coloridos (assinatura visual do layout)
                val quickBarApps = (streamingApps + musicApps + gameApps + favApps)
                    .distinctBy { it.activityInfo.packageName }
                if (quickBarApps.isNotEmpty()) {
                    shelvesCol.addView(brandSquareRow(quickBarApps))
                }

                // Terceira fileira aparecendo no rodapé
                if (mediaAndGames.isNotEmpty()) {
                    shelvesCol.addView(
                        sectionHeader(if (en) "Music & Gaming" else "Música & Jogos", mediaAndGames.size)
                    )
                    shelvesCol.addView(showcaseRow(mediaAndGames))
                } else if (visibleApps.isNotEmpty() && topRowApps.isEmpty()) {
                    shelvesCol.addView(sectionHeader(if (en) "Applications" else "Aplicativos", filteredBySearch.size))
                    shelvesCol.addView(appGrid(filteredBySearch, columns = 5))
                }
            }

            HomeTab.STREAMING -> {
                if (streamingApps.isNotEmpty()) {
                    shelvesCol.addView(sectionHeader("Streaming & TV", streamingApps.size))
                    shelvesCol.addView(showcaseRow(streamingApps))
                    shelvesCol.addView(brandSquareRow(streamingApps))
                } else {
                    shelvesCol.addView(sectionHeader(if (en) "No streaming apps found" else "Nenhum app de streaming encontrado"))
                }
            }

            HomeTab.MEDIA_GAMES -> {
                if (musicApps.isNotEmpty()) {
                    shelvesCol.addView(sectionHeader(if (en) "Music & Audio" else "Música & Áudio", musicApps.size))
                    shelvesCol.addView(showcaseRow(musicApps))
                }
                if (gameApps.isNotEmpty()) {
                    shelvesCol.addView(sectionHeader(if (en) "Games" else "Jogos", gameApps.size))
                    shelvesCol.addView(showcaseRow(gameApps))
                }
                if (musicApps.isEmpty() && gameApps.isEmpty()) {
                    shelvesCol.addView(sectionHeader(if (en) "No music or games found" else "Nenhum app de música ou jogo encontrado"))
                }
            }

            HomeTab.ALL_APPS -> {
                shelvesCol.addView(
                    sectionHeader(
                        if (en) "All Installed Apps  •  Hold OK to pin"
                        else "Todos os Apps  •  Segure OK para fixar",
                        filteredBySearch.size
                    )
                )
                shelvesCol.addView(appGrid(filteredBySearch, columns = 5))
            }
        }

        val initialApp = favApps.firstOrNull()
            ?: recentApps.firstOrNull()
            ?: streamingApps.firstOrNull()
            ?: mediaAndGames.firstOrNull()
            ?: filteredBySearch.firstOrNull()

        if (initialApp != null) {
            updateHero(initialApp)
            if (theme.dynamic) {
                currentHeroColor = getDominantColor(initialApp, theme.heroFallback)
            }
        }
        heroContainer.background = makeHeroBackdrop(currentHeroColor, theme.baseDark)

        val mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            addView(heroContainer, LinearLayout.LayoutParams(-1, -2))
            addView(shelvesCol, LinearLayout.LayoutParams(-1, -2))
        }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(theme.baseDark)
            addView(mainColumn)
        }
        rootScroll = scroll

        val rootShell = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(theme.baseDark)
            addView(leftRail, LinearLayout.LayoutParams(dp(56), -1))
            addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
        }

        setContentView(rootShell)
        (viewToRestoreFocus ?: firstFocusableCard)?.requestFocus()
    }
}
