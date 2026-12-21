package com.example.emojibadge

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

class MainActivity : AppCompatActivity() {

    private lateinit var emojiInput: EditText
    private lateinit var positionSpinner: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 16)
        }

        val title = TextView(this).apply {
            text = "Эмодзи-бейджи для иконок"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, 24)
        }

        emojiInput = EditText(this).apply {
            hint = "Вставь эмодзи (например 🔥, 😈, ⭐)"
            setText("🔥")
            textSize = 22f
            gravity = Gravity.CENTER
        }

        val positions = arrayOf("Справа внизу", "Справа вверху", "Слева внизу", "По центру (большой)")
        positionSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, positions)
        }

        val listView = ListView(this)

        rootLayout.addView(title)
        rootLayout.addView(emojiInput)
        rootLayout.addView(positionSpinner)
        rootLayout.addView(
            listView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(rootLayout)

        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val apps: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }.sortedBy { it.loadLabel(pm).toString().lowercase() }

        val appNames = apps.map { it.loadLabel(pm).toString() }
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, appNames)
        listView.adapter = adapter

        listView.setOnItemClickListener { _, _, position, _ ->
            val appInfo = apps[position]
            val packageName = appInfo.activityInfo.packageName
            val appName = appInfo.loadLabel(pm).toString()
            val iconDrawable = appInfo.loadIcon(pm)
            val emoji = emojiInput.text.toString().trim().ifEmpty { "⭐" }
            val corner = positionSpinner.selectedItemPosition

            val mergedBitmap = mergeIconWithEmoji(iconDrawable, emoji, corner)
            createPinnedShortcut(packageName, appName, mergedBitmap)
        }
    }

    private fun mergeIconWithEmoji(drawable: Drawable, emoji: String, mode: Int): Bitmap {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = if (mode == 3) size * 0.65f else size * 0.42f
        }

        val textBounds = Rect()
        paint.getTextBounds(emoji, 0, emoji.length, textBounds)

        val x: Float
        val y: Float
        val margin = size * 0.24f

        when (mode) {
            0 -> {
                x = size - margin
                y = size - margin + (textBounds.height() / 2f)
            }
            1 -> {
                x = size - margin
                y = margin + (textBounds.height() / 2f)
            }
            2 -> {
                x = margin
                y = size - margin + (textBounds.height() / 2f)
            }
            else -> {
                x = size / 2f
                y = (size / 2f) + (textBounds.height() / 2f)
            }
        }

        if (mode != 3) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                alpha = 230
            }
            canvas.drawCircle(x, y - (textBounds.height() / 2f) + 6f, size * 0.22f, bgPaint)
        }

        canvas.drawText(emoji, x, y, paint)
        return bitmap
    }

    private fun createPinnedShortcut(packageName: String, label: String, iconBitmap: Bitmap) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            Toast.makeText(this, "Лаунчер не поддерживает закрепление ярлыков", Toast.LENGTH_LONG).show()
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.action = Intent.ACTION_VIEW

        val shortcut = ShortcutInfoCompat.Builder(this, "emoji_${packageName}_${System.currentTimeMillis()}")
            .setShortLabel(label)
            .setIcon(IconCompat.createWithBitmap(iconBitmap))
            .setIntent(launchIntent)
            .build()

        ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
        Toast.makeText(this, "Добавлено: $label", Toast.LENGTH_SHORT).show()
    }
}
