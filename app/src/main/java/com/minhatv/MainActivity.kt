package com.minhatv

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()
        val pm = packageManager

        val apps: List<ResolveInfo> = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(24), dp(32), dp(16))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF3B1166.toInt(), 0xFF1A0836.toInt())
            )
        }
        root.addView(TextView(this).apply {
            text = "MinhaTV"; textSize = 28f; setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, dp(16))
        })

        val grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(130)
            horizontalSpacing = dp(12)
            verticalSpacing = dp(12)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            setDrawSelectorOnTop(true)
            selector = GradientDrawable().apply {
                setColor(0x22FFFFFF); setStroke(dp(3), Color.WHITE); cornerRadius = dp(14).toFloat()
            }
        }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(p: Int) = apps[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, parent: ViewGroup): View {
                val ri = apps[p]
                val c = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                }
                c.addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(ri.loadIcon(pm))
                    layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
                })
                c.addView(TextView(this@MainActivity).apply {
                    text = ri.loadLabel(pm); setTextColor(Color.WHITE); textSize = 13f
                    gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(8), 0, 0)
                })
                return c
            }
        }
        grid.setOnItemClickListener { _, _, p, _ ->
            pm.getLaunchIntentForPackage(apps[p].activityInfo.packageName)?.let { startActivity(it) }
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)
    }
}
