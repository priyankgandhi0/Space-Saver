package com.app.spacesaver.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.RelativeSizeSpan
import android.text.SpannableString
import android.text.Spanned
import android.text.style.CharacterStyle
import android.text.style.MetricAffectingSpan
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.app.spacesaver.MainActivity
import com.app.spacesaver.R
import com.app.spacesaver.navigation.Routes
import com.app.spacesaver.ui.components.formatSize
import com.app.spacesaver.ui.theme.DarkColorScheme
import com.app.spacesaver.ui.theme.DarkExtraColors
import com.app.spacesaver.ui.theme.LightColorScheme
import com.app.spacesaver.ui.theme.LightExtraColors
import kotlin.math.ceil
import kotlin.math.roundToInt

private class Palette(
    val surface: Int,
    val ink: Int,
    val onInk: Int,
    val muted: Int,
    val chip: Int,
    val accent: Int,
    val track: Int,
    val other: Int,
    val background: Int,
    val outline: Int,
)

private val light = Palette(
    LightColorScheme.surface.toArgb(), LightColorScheme.primary.toArgb(), LightColorScheme.onPrimary.toArgb(),
    LightColorScheme.onSurfaceVariant.toArgb(), LightColorScheme.surfaceVariant.toArgb(),
    LightExtraColors.accent.toArgb(), LightExtraColors.track.toArgb(), LightExtraColors.chartOther.toArgb(),
    LightColorScheme.background.toArgb(), LightColorScheme.outline.toArgb(),
)

private val dark = Palette(
    DarkColorScheme.surface.toArgb(), DarkColorScheme.primary.toArgb(), DarkColorScheme.onPrimary.toArgb(),
    DarkColorScheme.onSurfaceVariant.toArgb(), DarkColorScheme.surfaceVariant.toArgb(),
    DarkExtraColors.accent.toArgb(), DarkExtraColors.track.toArgb(), DarkExtraColors.chartOther.toArgb(),
    DarkColorScheme.background.toArgb(), DarkColorScheme.outline.toArgb(),
)

/**
 * Builds the [RemoteViews] of every widget, for the home screen and for the previews in the app.
 *
 * Every colour is set here from the app's own palette. [forcedDark] is the theme picked in the app; null follows
 * the phone, which Android 12+ switches by itself and older versions pick up at the next redraw.
 * [clickable] is off for previews.
 */
class WidgetRenderer(
    private val context: Context,
    private val data: WidgetData,
    private val forcedDark: Boolean?,
    private val clickable: Boolean = true,
) {
    private val systemDark =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val now = if (forcedDark ?: systemDark) dark else light

    private fun RemoteViews.paint(id: Int, method: String, pick: (Palette) -> Int) {
        if (forcedDark == null && Build.VERSION.SDK_INT >= 31) setColorInt(id, method, pick(light), pick(dark))
        else setInt(id, method, pick(now))
    }

    private fun RemoteViews.fill(id: Int, pick: (Palette) -> Int) = paint(id, "setColorFilter", pick)

    private fun size(bytes: Long) = formatSize(context, bytes)

    /** [widthDp] is how wide the widget is on screen; the dashboard wraps its legend to it. */
    fun render(kind: WidgetKind, widthDp: Int = kind.widthDp): RemoteViews {
        val views = RemoteViews(context.packageName, kind.layout)
        // A widget looks like a piece of the app: its background, with the thin card outline.
        views.fill(R.id.bg) { it.background }
        views.fill(R.id.border) { it.outline }
        when (kind) {
            WidgetKind.Storage -> views.storage(widthDp)
            WidgetKind.Junk -> views.junk()
            WidgetKind.Cache -> views.cache()
            WidgetKind.Ram -> views.ram(widthDp)
            WidgetKind.Quick -> views.quick()
            WidgetKind.Dashboard -> views.dashboard(widthDp)
        }
        return views
    }

    /**
     * Puts [value] into an image view. RemoteViews cannot use the app's bundled font in a TextView, so the text is
     * drawn here in white and tinted like any other shape. Parts that are translucent stay translucent.
     */
    private fun RemoteViews.type(
        id: Int,
        value: CharSequence,
        sp: Float,
        font: Int,
        spacingSp: Float = 0f,
        pick: (Palette) -> Int = { it.ink },
    ) {
        val metrics = context.resources.displayMetrics
        val scale = context.resources.configuration.fontScale.coerceAtMost(MAX_FONT_SCALE)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = sp * scale * metrics.density
            typeface = ResourcesCompat.getFont(context, font)
            letterSpacing = spacingSp / sp
        }
        val width = ceil(Layout.getDesiredWidth(value, paint)).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width).setIncludePad(false).build()
        val bitmap = Bitmap.createBitmap(width, layout.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.density = metrics.densityDpi
        layout.draw(Canvas(bitmap))
        setImageViewBitmap(id, bitmap)
        setContentDescription(id, value.toString())
        fill(id, pick)
    }

    /** The small spaced capitals above a figure, as on Home. */
    private fun RemoteViews.kicker(id: Int, value: String, sp: Float = 11f) =
        type(id, value.uppercase(), sp, R.font.google_sans_flex_semibold, spacingSp = 1.6f) { it.muted }

    /** The app's large, very light number with a smaller, quieter unit: "12 GB", "63%". */
    private fun RemoteViews.hero(id: Int, value: String) {
        val number = value.takeWhile { it.isDigit() || it == '.' || it == ',' }.length
        val styled = SpannableString(value)
        if (number in 1 until value.length) {
            styled.setSpan(RelativeSizeSpan(0.4f), number, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            styled.setSpan(Faded(), number, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        // Only the number is heavier; the unit stays light.
        ResourcesCompat.getFont(context, R.font.google_sans_flex_medium)?.let {
            styled.setSpan(Face(it), 0, if (number > 0) number else value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        type(id, styled, 46f, R.font.google_sans_flex_extralight, spacingSp = -2f)
    }

    private class Face(private val typeface: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(paint: TextPaint) {
            paint.typeface = typeface
        }

        override fun updateMeasureState(paint: TextPaint) {
            paint.typeface = typeface
        }
    }

    private class Faded : CharacterStyle() {
        override fun updateDrawState(paint: TextPaint) {
            paint.alpha = 160
        }
    }

    private fun RemoteViews.caption(id: Int, value: String) =
        type(id, value, 12f, R.font.google_sans_flex_regular) { it.muted }

    private fun categories(): List<Triple<Int, Long, Int>> {
        val c = data.categories
        // The same categories, order and colours as the bar on Home.
        return listOfNotNull(
            c.apps?.let { Triple(R.string.category_apps, it, LightExtraColors.chartApps.toArgb()) },
            c.videos?.let { Triple(R.string.category_videos, it, LightExtraColors.chartVideos.toArgb()) },
            c.photos?.let { Triple(R.string.category_photos, it, LightExtraColors.chartPhotos.toArgb()) },
            c.audio?.let { Triple(R.string.category_audio, it, LightExtraColors.chartAudio.toArgb()) },
            c.documents?.let { Triple(R.string.category_documents, it, LightExtraColors.chartDocuments.toArgb()) },
        ).filter { it.second > 0 }
    }

    private fun otherBytes() =
        (data.storage.usedBytes - categories().sumOf { it.second }).coerceAtLeast(0L)

    private fun RemoteViews.storageBar(widthDp: Int) =
        bar(widthDp, categories().map { it.second to it.third }, otherBytes(), data.storage.freeBytes) { it.other }

    private fun RemoteViews.storage(widthDp: Int) {
        val s = data.storage
        kicker(R.id.title, context.getString(R.string.home_storage_used))
        hero(R.id.value, size(s.usedBytes))
        caption(R.id.caption, context.getString(R.string.widget_free, size(s.freeBytes)))
        storageBar(widthDp)
        open(android.R.id.background, Routes.STORAGE)
    }

    private fun RemoteViews.ram(widthDp: Int) {
        val used = if (data.ramTotal <= 0) 0f else data.ramUsed.toFloat() / data.ramTotal
        kicker(R.id.title, context.getString(R.string.widget_ram_name))
        hero(R.id.value, "${(used * 100).roundToInt()}%")
        setViewVisibility(R.id.caption, View.GONE)
        bar(widthDp, emptyList(), data.ramUsed, data.ramTotal - data.ramUsed) { it.accent }
        open(android.R.id.background, Routes.HOME)
    }

    private fun RemoteViews.junk() {
        val junk = data.junk
        kicker(R.id.title, context.getString(R.string.widget_quick_junk), sp = 9f)
        hero(R.id.value, junk?.let { size(it.bytes) } ?: "—")
        // The caption is only there to explain the dash before the first scan.
        if (junk == null) caption(R.id.caption, context.getString(R.string.widget_not_checked))
        setViewVisibility(R.id.caption, if (junk == null) View.VISIBLE else View.GONE)
        button(R.id.action_bg, R.id.action_label, R.string.widget_review, filled = true)
        open(R.id.action, Routes.JUNK)
        open(android.R.id.background, Routes.JUNK)
    }

    /** The app's pill button: solid for the main action, quiet for the other. */
    private fun RemoteViews.button(background: Int, label: Int, text: Int, filled: Boolean) {
        fill(background) { if (filled) it.ink else it.chip }
        val value = context.getString(text) + if (filled) "  →" else ""
        type(label, value, 14f, R.font.google_sans_flex_semibold) { if (filled) it.onInk else it.ink }
    }

    /** The app's icon chip: an accent outline icon on a soft rounded square. */
    private fun RemoteViews.iconChip(chip: Int, icon: Int) {
        fill(chip) { it.chip }
        fill(icon) { it.accent }
    }

    private fun RemoteViews.cache() {
        iconChip(R.id.chip, R.id.icon)
        type(R.id.title, context.getString(R.string.widget_cache_button), 15f, R.font.google_sans_flex_medium)
        caption(R.id.caption, context.getString(R.string.widget_all_apps))
        clearCache(android.R.id.background)
    }

    private fun RemoteViews.quick() {
        listOf(
            Quad(R.id.junk, R.id.junk_chip, R.id.junk_icon, R.id.junk_label) to (R.string.widget_quick_junk to Routes.JUNK),
            Quad(R.id.large, R.id.large_chip, R.id.large_icon, R.id.large_label) to (R.string.widget_quick_large to Routes.LARGE_FILES),
            Quad(R.id.dup, R.id.dup_chip, R.id.dup_icon, R.id.dup_label) to (R.string.widget_quick_dup to Routes.DUPLICATES),
            Quad(R.id.browse, R.id.browse_chip, R.id.browse_icon, R.id.browse_label) to (R.string.widget_quick_browse to Routes.STORAGE),
        ).forEach { (ids, what) ->
            iconChip(ids.chip, ids.icon)
            type(ids.label, context.getString(what.first), 11f, R.font.google_sans_flex_medium)
            open(ids.root, what.second)
        }
    }

    private class Quad(val root: Int, val chip: Int, val icon: Int, val label: Int)

    private fun RemoteViews.dashboard(widthDp: Int) {
        val s = data.storage
        kicker(R.id.title, context.getString(R.string.home_storage_used))
        hero(R.id.value, size(s.usedBytes))
        caption(R.id.caption, context.getString(R.string.home_card_total_free, size(s.totalBytes), size(s.freeBytes)))
        storageBar(widthDp)

        val measured = categories()
        val otherLabel = if (measured.isEmpty()) R.string.category_used else R.string.category_other
        val entries = measured.map { LegendEntry("${context.getString(it.first)} ${size(it.second)}", it.third) } +
            LegendEntry("${context.getString(otherLabel)} ${size(otherBytes())}", color = null)
        legend(entries, widthDp - CARD_PADDING_DP * 2)

        fill(R.id.divider) { it.outline }
        val junk = data.junk
        type(
            R.id.junk_line,
            junk?.let { context.getString(R.string.widget_junk_found, size(it.bytes)) }
                ?: context.getString(R.string.widget_junk_unknown),
            14f,
            R.font.google_sans_flex_medium,
        )
        button(R.id.action_bg, R.id.action_label, R.string.widget_review_junk, filled = true)
        button(R.id.action2_bg, R.id.action2_label, R.string.widget_cache_button, filled = false)
        open(R.id.action, Routes.JUNK)
        clearCache(R.id.action2)
        open(android.R.id.background, Routes.STORAGE)
    }

    /** [color] is null for "other", whose dot follows the theme. */
    private class LegendEntry(val text: String, val color: Int?)

    /**
     * The legend of Home: entries sit side by side and move to the next line when they do not fit. RemoteViews has no
     * wrapping layout, so it is drawn, in three layers like the bar, for each part to take its own colour.
     */
    private fun RemoteViews.legend(entries: List<LegendEntry>, maxWidthDp: Int) {
        val metrics = context.resources.displayMetrics
        val dp = metrics.density
        val scale = context.resources.configuration.fontScale.coerceAtMost(MAX_FONT_SCALE)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 11f * scale * dp
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_regular)
        }
        val dot = 8f * dp
        val dotGap = 5f * dp
        val itemGap = 10f * dp
        val line = 21f * scale * dp
        val maxWidth = (maxWidthDp * dp).toInt().coerceAtLeast(1)

        var x = 0f
        var row = 0
        val places = entries.map { entry ->
            val width = dot + dotGap + paint.measureText(entry.text)
            if (x > 0f && x + width > maxWidth) {
                x = 0f
                row++
            }
            val left = x
            x += width + itemGap
            left to row
        }

        val height = ceil(line * (row + 1)).toInt()
        val layers = List(3) {
            Bitmap.createBitmap(maxWidth, height, Bitmap.Config.ARGB_8888).apply { density = metrics.densityDpi }
        }
        val (dots, other, text) = layers.map { Canvas(it) }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        entries.zip(places).forEach { (entry, place) ->
            val (left, atRow) = place
            val middle = line * atRow + line / 2
            dotPaint.color = entry.color ?: android.graphics.Color.WHITE
            (if (entry.color == null) other else dots).drawCircle(left + dot / 2, middle, dot / 2, dotPaint)
            text.drawText(entry.text, left + dot + dotGap, middle - (paint.ascent() + paint.descent()) / 2, paint)
        }
        setImageViewBitmap(R.id.legend_dots, layers[0])
        setImageViewBitmap(R.id.legend_other, layers[1])
        fill(R.id.legend_other) { it.other }
        setImageViewBitmap(R.id.legend_text, layers[2])
        fill(R.id.legend_text) { it.muted }
        setContentDescription(R.id.legend_text, entries.joinToString { it.text })
    }

    /** Three layers, so "other" and free space can follow the theme while the category colours stay fixed. */
    private fun RemoteViews.bar(widthDp: Int, segments: List<Pair<Long, Int>>, other: Long, free: Long, otherColor: (Palette) -> Int) {
        // Drawn at the size it is shown, so stretching cannot flatten the ends. Height, corners and gaps as on Home.
        val dp = context.resources.displayMetrics.density
        val width = ((widthDp - CARD_PADDING_DP * 2) * dp).toInt().coerceAtLeast(1)
        val height = (5 * dp).roundToInt()
        val gap = 3 * dp
        val colors = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val rest = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val empty = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val parts = segments.map { Triple(it.first, Canvas(colors), it.second) } +
            Triple(other, Canvas(rest), android.graphics.Color.WHITE) +
            Triple(free, Canvas(empty), android.graphics.Color.WHITE)
        val shown = parts.filter { it.first > 0 }
        val total = shown.sumOf { it.first }.coerceAtLeast(1L)
        val usable = width - gap * (shown.size - 1).coerceAtLeast(0)
        val widths = shown.map { (usable * it.first / total).coerceAtLeast(dp) }.toMutableList()
        // Tiny parts are widened to stay visible; take that back from the largest so the last end is not cut off.
        widths.indices.maxByOrNull { widths[it] }?.let { widths[it] -= widths.sum() - usable }
        var x = 0f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        shown.forEachIndexed { index, (_, canvas, color) ->
            val w = widths[index]
            paint.color = color
            canvas.drawRoundRect(x, 0f, x + w, height.toFloat(), 3 * dp, 3 * dp, paint)
            x += w + gap
        }
        setImageViewBitmap(R.id.bar_colors, colors)
        setImageViewBitmap(R.id.bar_other, rest)
        fill(R.id.bar_other, otherColor)
        setImageViewBitmap(R.id.bar_free, empty)
        fill(R.id.bar_free) { it.track }
    }

    private fun RemoteViews.open(id: Int, route: String) {
        if (!clickable) return
        val intent = Intent(context, MainActivity::class.java)
            .setAction("widget.open.$route")
            .putExtra(MainActivity.EXTRA_ROUTE, route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        setOnClickPendingIntent(id, PendingIntent.getActivity(context, route.hashCode(), intent, FLAGS))
    }

    private fun RemoteViews.clearCache(id: Int) {
        if (!clickable) return
        val intent = Intent(context, ClearCacheActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        setOnClickPendingIntent(id, PendingIntent.getActivity(context, 0, intent, FLAGS))
    }

    private companion object {
        const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        const val MAX_FONT_SCALE = 1.3f
        /** The dashboard's own side padding, as in widget_dashboard.xml. */
        const val CARD_PADDING_DP = 16
    }
}
