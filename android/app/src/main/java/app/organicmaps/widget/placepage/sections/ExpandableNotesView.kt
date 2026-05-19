package app.organicmaps.widget.placepage.sections

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.text.util.Linkify
import android.util.AttributeSet
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewStub
import android.view.ViewTreeObserver
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import app.organicmaps.R
import app.organicmaps.sdk.util.StringUtils
import app.organicmaps.util.UiUtils
import app.organicmaps.util.Utils
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToInt

class ExpandableNotesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {
    private val tvNotes: TextView
    private val fadeOverlay: View
    private val moreRegion: TextView

    private val compactHtmlPx: Int = resources.getDimensionPixelSize(R.dimen.notes_html_compact_height)

    private var wvNotes: WebView? = null
    private var isHtml = false
    private var isExpanded = false
    private var canExpand = false

    private var lastRenderedNotes: String? = null
    private var pendingPlainMeasurement: ViewTreeObserver.OnPreDrawListener? = null

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.place_page_notes_widget, this)
        tvNotes = findViewById(R.id.tv__notes)
        fadeOverlay = findViewById(R.id.notes_fade_overlay)
        moreRegion = findViewById(R.id.notes_more_region)

        tvNotes.maxLines = COLLAPSED_LINES
        moreRegion.setOnClickListener { onMoreClicked() }
        applyFadeGradient()
    }

    fun setNotes(notes: String?) {
        if (notes == lastRenderedNotes) return

        when {
            notes.isNullOrEmpty() -> clearInternal()
            StringUtils.nativeIsHtml(notes) -> setHtmlInternal(notes)
            else -> setPlainTextInternal(notes)
        }

        lastRenderedNotes = notes
    }

    fun setNotesLongClickListener(listener: OnLongClickListener?) {
        tvNotes.setOnLongClickListener(listener)
    }

    /** Frees the WebView's native resources; call from the fragment's onDestroyView. */
    fun releaseWebView() {
        wvNotes?.destroy()
        wvNotes = null
        cancelPendingPlainMeasurement()
        lastRenderedNotes = null
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyFadeGradient()
    }

    private fun setPlainTextInternal(notes: String) {
        cancelPendingPlainMeasurement()
        hideWebView()
        isVisible = true
        isHtml = false
        isExpanded = false
        canExpand = false

        setMoreOverlayVisible(false)

        tvNotes.apply {
            maxLines = Int.MAX_VALUE
            ellipsize = null
            text = notes
            Linkify.addLinks(this, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)
        }
        UiUtils.show(tvNotes)

        // Measure the full line count once, then clamp to COLLAPSED_LINES before first paint.
        val listener = ViewTreeObserver.OnPreDrawListener {
            cancelPendingPlainMeasurement()
            canExpand = tvNotes.lineCount > COLLAPSED_LINES
            tvNotes.maxLines = COLLAPSED_LINES
            if (canExpand) setMoreOverlayVisible(true)
            false
        }
        pendingPlainMeasurement = listener
        tvNotes.viewTreeObserver.addOnPreDrawListener(listener)
    }

    private fun setHtmlInternal(html: String) {
        cancelPendingPlainMeasurement()
        UiUtils.hide(tvNotes)
        isVisible = true
        isHtml = true
        isExpanded = false
        canExpand = true

        val webView = ensureWebView()
        setWebViewHeight(compactHtmlPx)
        UiUtils.show(webView)
        setMoreOverlayVisible(true)

        val themedHtml = wrapWithThemeStyles(html)
        val b64encoded = Base64.encodeToString(themedHtml.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        webView.loadData(b64encoded, Utils.TEXT_HTML, "base64")
    }

    private fun clearInternal() {
        cancelPendingPlainMeasurement()
        UiUtils.hide(tvNotes)
        hideWebView()
        setMoreOverlayVisible(false)
        isVisible = false
        isHtml = false
        isExpanded = false
        canExpand = false
    }

    // JS is required so we can read document.documentElement.scrollHeight via evaluateJavascript()
    // after onPageFinished. The CSP <meta> injected in wrapWithThemeStyles blocks every <script>,
    // javascript: URL and on*-handler that the OSM description could contain, so user-supplied HTML
    // can't execute code; evaluateJavascript() from native bypasses CSP, so measurement still works.
    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureWebView(): WebView {
        wvNotes?.let { return it }
        findViewById<ViewStub>(R.id.wv__notes_stub).inflate()
        return findViewById<WebView>(R.id.wv__notes).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.bg_cards))
            settings.javaScriptEnabled = true
            settings.defaultTextEncodingName = "UTF-8"
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) = measureContentHeight(view, url)
            }
            wvNotes = this
        }
    }

    private fun measureContentHeight(webView: WebView, url: String?) {
        if (url == "about:blank") return
        if (!isHtml || isExpanded) return
        webView.evaluateJavascript("document.documentElement.scrollHeight") { result ->
            if (!isHtml || isExpanded) return@evaluateJavascript
            val cssPx = result.toIntOrNull() ?: return@evaluateJavascript
            val contentPx = (cssPx * resources.displayMetrics.density).roundToInt()
            if (contentPx in 1..compactHtmlPx) {
                canExpand = false
                setWebViewHeight(LayoutParams.WRAP_CONTENT)
                setMoreOverlayVisible(false)
            }
        }
    }

    private fun hideWebView() {
        val wv = wvNotes ?: return
        UiUtils.hide(wv)
        // Release the previously rendered DOM so it doesn't hold ~1-2 MB until the widget is destroyed.
        wv.loadUrl("about:blank")
    }

    private fun onMoreClicked() {
        if (!canExpand || isExpanded) return
        isExpanded = true
        if (isHtml) setWebViewHeight(LayoutParams.WRAP_CONTENT) else tvNotes.maxLines = Int.MAX_VALUE
        setMoreOverlayVisible(false)
    }

    private fun setWebViewHeight(px: Int) {
        val wv = wvNotes ?: return
        if (wv.layoutParams.height == px) return
        wv.layoutParams = wv.layoutParams.apply { height = px }
    }

    private fun setMoreOverlayVisible(visible: Boolean) {
        moreRegion.isVisible = visible
        fadeOverlay.isVisible = visible
    }

    private fun cancelPendingPlainMeasurement() {
        pendingPlainMeasurement?.let { tvNotes.viewTreeObserver.removeOnPreDrawListener(it) }
        pendingPlainMeasurement = null
    }

    private fun applyFadeGradient() {
        val bg = ContextCompat.getColor(context, R.color.bg_cards)
        fadeOverlay.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(bg and 0x00FFFFFF, bg),
        )
    }

    private fun wrapWithThemeStyles(userHtml: String): String = with(tvNotes) {
        val bgCss = toCssColor(ContextCompat.getColor(context, R.color.bg_cards))
        val textCss = toCssColor(currentTextColor)
        val fontSizeDp = (textSize / resources.displayMetrics.density).toInt()
        """<!DOCTYPE html><html><head>""" +
            """<meta http-equiv="Content-Security-Policy" content="script-src 'none'; object-src 'none'">""" +
            """<meta name="viewport" content="width=device-width, initial-scale=1">""" +
            """<meta name="color-scheme" content="light dark">""" +
            """<style>body{background:$bgCss;color:$textCss;font-size:${fontSizeDp}px;margin:0}</style>""" +
            """</head><body>$userHtml</body></html>"""
    }

    companion object {
        private const val COLLAPSED_LINES = 3

        private fun toCssColor(@ColorInt color: Int): String {
            val a = (color ushr 24) and 0xFF
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            return String.format(Locale.ROOT, "rgba(%d,%d,%d,%.3f)", r, g, b, a / 255f)
        }
    }
}
