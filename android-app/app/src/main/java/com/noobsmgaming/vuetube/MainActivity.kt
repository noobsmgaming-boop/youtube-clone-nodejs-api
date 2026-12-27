package com.noobsmgaming.vuetube

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var videosButton: Button
    private lateinit var musicButton: Button

    // Existing VueTube web experience is served by the Node.js API deployment.
    private val videosUrl = "https://vuetube-api.onrender.com/"
    private val musicUrl = "https://music.youtube.com/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 10, 12)
        window.navigationBarColor = Color.rgb(10, 10, 12)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 10, 12))
        }
        val header = TextView(this).apply {
            text = "VueTube"
            textSize = 23f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(22, 18, 22, 14)
        }
        root.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 4, 12, 10)
        }
        videosButton = makeNavButton("Videos")
        musicButton = makeNavButton("Music")
        nav.addView(videosButton, LinearLayout.LayoutParams(0, 48, 1f).apply { marginEnd = 8 })
        nav.addView(musicButton, LinearLayout.LayoutParams(0, 48, 1f))
        root.addView(nav)

        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(10, 10, 12))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        videosButton.setOnClickListener { openSection(videosUrl, true) }
        musicButton.setOnClickListener { openSection(musicUrl, false) }
        openSection(videosUrl, true)
    }

    private fun makeNavButton(label: String) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(38, 38, 42))
    }

    private fun openSection(url: String, videosSelected: Boolean) {
        videosButton.alpha = if (videosSelected) 1f else 0.62f
        musicButton.alpha = if (videosSelected) 0.62f else 1f
        webView.loadUrl(url)
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
