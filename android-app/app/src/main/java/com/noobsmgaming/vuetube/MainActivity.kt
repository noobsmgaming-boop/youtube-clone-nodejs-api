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

    private val youtubeHome = "https://m.youtube.com/"
    private val musicHome = "https://music.youtube.com/"
    private val libraryHome = "https://vuetube-api.onrender.com/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 10, 12)
        window.navigationBarColor = Color.rgb(10, 10, 12)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 10, 12))
        }

        val header = TextView(this).apply {
            text = "▶  VueTube"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(header)

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(10))
        }
        searchInput = EditText(this).apply {
            hint = "Search YouTube videos"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 15f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(16), 0, dp(12), 0)
            setBackgroundColor(Color.rgb(34, 34, 40))
        }
        val searchButton = makeButton("Search")
        searchRow.addView(searchInput, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) })
        searchRow.addView(searchButton, LinearLayout.LayoutParams(dp(88), dp(46)))
        root.addView(searchRow)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), 0, dp(12), dp(10))
        }
        videosButton = makeButton("YouTube")
        musicButton = makeButton("Music")
        libraryButton = makeButton("My Library")
        nav.addView(videosButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(6) })
        nav.addView(musicButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(6) })
        nav.addView(libraryButton, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(nav)

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(10, 10, 12))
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
        setBackgroundColor(Color.rgb(42, 42, 48))
        minWidth = 0
        minimumWidth = 0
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
