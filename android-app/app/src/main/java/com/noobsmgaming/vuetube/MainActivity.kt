package com.noobsmgaming.vuetube

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.URLEncoder

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var searchInput: EditText
    private lateinit var videosButton: Button
    private lateinit var musicButton: Button
    private lateinit var libraryButton: Button
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val bg = Color.rgb(9, 9, 11)
    private val surface = Color.rgb(27, 27, 32)
    private val muted = Color.rgb(170, 170, 180)
    private val youtubeHome = "https://m.youtube.com/"
    private val musicHome = "https://music.youtube.com/"
    private val libraryHome = "https://vuetube-api.onrender.com/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
        }
        val header = TextView(this).apply {
            text = "▶  VueTube"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            letterSpacing = -0.02f
        }
        val subtitle = TextView(this).apply {
            text = "WATCH • LISTEN • DISCOVER"
            textSize = 9f
            setTextColor(muted)
            letterSpacing = 0.13f
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(header)
            addView(subtitle)
        }
        headerRow.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val live = TextView(this).apply {
            text = "● LIVE"
            textSize = 10f
            setTextColor(Color.rgb(255, 85, 85))
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setBackgroundColor(surface)
        }
        headerRow.addView(live)
        root.addView(headerRow)

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(5), dp(14), dp(12))
        }
        searchInput = EditText(this).apply {
            hint = "Search videos, channels and music"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(15), 0, dp(12), 0)
            setBackgroundColor(surface)
        }
        val searchButton = makeButton("Search").apply {
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
        }
        searchRow.addView(searchInput, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        searchRow.addView(searchButton, LinearLayout.LayoutParams(dp(86), dp(48)))
        root.addView(searchRow)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), 0, dp(14), dp(10))
        }
        videosButton = makeButton("Home")
        musicButton = makeButton("Music")
        libraryButton = makeButton("Library")
        nav.addView(videosButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
        nav.addView(musicButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
        nav.addView(libraryButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        root.addView(nav)

        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(10), 0, dp(10), dp(10))
        }
        val categories = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        categories.addView(makeCategory("Trending", "https://m.youtube.com/feed/trending"))
        categories.addView(makeCategory("Shorts", "https://m.youtube.com/shorts"))
        categories.addView(makeCategory("Gaming", "https://m.youtube.com/results?search_query=gaming"))
        categories.addView(makeCategory("Music", musicHome))
        categories.addView(makeCategory("Podcasts", "https://m.youtube.com/results?search_query=podcasts"))
        categories.addView(makeCategory("Live", "https://m.youtube.com/results?search_query=live"))
        categoryScroll.addView(categories)
        root.addView(categoryScroll)

        webView = WebView(this).apply {
            setBackgroundColor(bg)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    customView = view
                    customViewCallback = callback
                    root.visibility = View.GONE
                    addContentView(view, ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    ))
                    window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                }

                override fun onHideCustomView() {
                    (customView?.parent as? ViewGroup)?.removeView(customView)
                    customView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    root.visibility = View.VISIBLE
                    window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                }
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        videosButton.setOnClickListener { openSection(youtubeHome, 0) }
        musicButton.setOnClickListener { openSection(musicHome, 1) }
        libraryButton.setOnClickListener { openSection(libraryHome, 2) }
        searchButton.setOnClickListener { searchYouTube() }
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchYouTube()
                true
            } else false
        }
        openSection(youtubeHome, 0)
    }

    private fun makeCategory(label: String, url: String): Button {
        return makeButton(label).apply {
            textSize = 12f
            setPadding(dp(14), 0, dp(14), 0)
            setBackgroundColor(surface)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)
            ).apply { marginEnd = dp(7) }
            layoutParams = params
            setOnClickListener { webView.loadUrl(url) }
        }
    }

    private fun searchYouTube() {
        val query = searchInput.text?.toString()?.trim().orEmpty()
        if (query.isEmpty()) {
            Toast.makeText(this, "Type something to search", Toast.LENGTH_SHORT).show()
            return
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        openSection("https://m.youtube.com/results?search_query=$encoded", 0)
    }

    private fun makeButton(label: String) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        setBackgroundColor(surface)
        minWidth = 0
        minimumWidth = 0
        stateListAnimator = null
    }

    private fun openSection(url: String, selected: Int) {
        videosButton.alpha = if (selected == 0) 1f else 0.58f
        musicButton.alpha = if (selected == 1) 1f else 0.58f
        libraryButton.alpha = if (selected == 2) 1f else 0.58f
        webView.loadUrl(url)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onBackPressed() {
        if (customView != null) {
            webView.evaluateJavascript("document.exitFullscreen && document.exitFullscreen()", null)
            customViewCallback?.onCustomViewHidden()
            customView = null
            customViewCallback = null
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            return
        }
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
