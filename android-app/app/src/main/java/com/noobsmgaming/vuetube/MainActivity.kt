package com.noobsmgaming.vuetube

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import java.net.URLEncoder

data class Track(val title: String, val artist: String, val uri: Uri)

class MainActivity : Activity() {
    private val bg = Color.rgb(10,10,12)
    private val panel = Color.rgb(28,28,32)
    private val white = Color.WHITE
    private val muted = Color.rgb(160,160,170)
    private lateinit var root: LinearLayout
    private var tracks: List<Track> = emptyList()
    private var webView: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        setContentView(root)
        if (hasPermission()) { loadTracks(); showScreen("Home") } else requestPermission()
    }

    private fun hasPermission() = if (Build.VERSION.SDK_INT >= 33)
        checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun requestPermission() {
        val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        requestPermissions(arrayOf(p), 41)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) { loadTracks(); showScreen("Home") }
    }

    private fun loadTracks() {
        if (!hasPermission()) return
        val list = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST)
        try {
            contentResolver.query(collection, cols, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
                val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                while (c.moveToNext()) {
                    val songId = c.getLong(id)
                    list.add(Track(c.getString(title) ?: "Unknown title", c.getString(artist) ?: "Unknown artist", Uri.withAppendedPath(collection, songId.toString())))
                }
            }
        } catch (_: Exception) {}
        tracks = list
    }

    private fun showScreen(tab: String) {
        webView?.let { (it.parent as? android.view.ViewGroup)?.removeView(it); it.destroy() }
        webView = null
        root.removeAllViews()
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),dp(18),dp(20),dp(8)) }
        head.addView(TextView(this).apply { text = "VueTube"; textSize = 28f; setTextColor(white); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        head.addView(TextView(this).apply { text = "YOUR MUSIC. YOUR VIDEOS."; textSize = 10f; letterSpacing = .18f; setTextColor(muted) })
        root.addView(head)
        when (tab) {
            "Videos" -> showVideos()
            "Music", "Library" -> showMusic(tab)
            else -> showHome()
        }
        root.addView(View(this), LinearLayout.LayoutParams(1,0,1f))
        val nav = LinearLayout(this).apply { setPadding(dp(8),dp(7),dp(8),dp(9)); setBackgroundColor(Color.rgb(18,18,20)) }
        listOf("Home","Videos","Music","Library").forEach { name ->
            nav.addView(TextView(this).apply {
                text = (if (name == tab) "●  " else "") + name
                gravity = Gravity.CENTER; textSize = 12f
                setTextColor(if (name == tab) white else muted)
                setOnClickListener { showScreen(name) }
            }, LinearLayout.LayoutParams(0,dp(46),1f))
        }
        root.addView(nav)
    }

    private fun showHome() {
        root.addView(TextView(this).apply {
            text = "Listen without limits.\nDiscover something new."
            textSize = 25f; setTextColor(white); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(20),dp(22),dp(20),dp(18))
        })
        root.addView(homeCard("♫   YOUR MUSIC LIBRARY\n\n${tracks.size} songs on this device\nTap to explore your collection  →") { showScreen("Music") })
        root.addView(homeCard("▶   EXPLORE VIDEOS\n\nSearch and watch videos in VueTube  →") { showScreen("Videos") })
    }

    private fun homeCard(textValue: String, click: () -> Unit) = TextView(this).apply {
        text = textValue; textSize = 16f; setTextColor(white); setPadding(dp(20),dp(22),dp(20),dp(22))
        setBackgroundColor(panel); setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(-1,-2).apply { setMargins(dp(16),dp(7),dp(16),dp(7)) }
    }

    private fun showMusic(tab: String) {
        if (tracks.isEmpty()) loadTracks()
        root.addView(TextView(this).apply { text = if (tab == "Library") "Your Library" else "All Songs"; textSize = 22f; setTextColor(white); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(18),dp(12),dp(18),dp(12)) })
        val search = EditText(this).apply { hint = "Search songs or artists"; setHintTextColor(muted); setTextColor(white); setSingleLine(true); setPadding(dp(14),0,dp(14),0); setBackgroundColor(panel) }
        root.addView(search,LinearLayout.LayoutParams(-1,dp(48)).apply { setMargins(dp(16),0,dp(16),dp(10)) })
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(rows) },LinearLayout.LayoutParams(-1,0,1f))
        fun render(q: String = "") {
            rows.removeAllViews()
            val result = tracks.filter { it.title.contains(q,true) || it.artist.contains(q,true) }
            if (result.isEmpty()) rows.addView(TextView(this).apply { text = if (tracks.isEmpty()) "No music found. Add audio files to your phone." else "No matching songs"; setTextColor(muted); setPadding(dp(20),dp(24),dp(20),dp(20)) })
            result.forEach { song ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16),dp(9),dp(16),dp(9)) }
                row.addView(TextView(this).apply { text = "♫"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(white); setBackgroundColor(panel) },LinearLayout.LayoutParams(dp(48),dp(48)))
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,0,0) }
                info.addView(TextView(this).apply { text = song.title; textSize = 14f; setTextColor(white); maxLines = 1 })
                info.addView(TextView(this).apply { text = song.artist; textSize = 12f; setTextColor(muted); maxLines = 1 })
                row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
                row.addView(TextView(this).apply { text = "▶"; textSize = 18f; setTextColor(white) })
                row.setOnClickListener { play(song) }
                rows.addView(row)
                rows.addView(View(this).apply { setBackgroundColor(Color.rgb(42,42,46)) },LinearLayout.LayoutParams(-1,dp(1)))
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        render()
    }

    private fun play(song: Track) {
        val i = Intent(this,MusicPlaybackService::class.java).apply {
            action = MusicPlaybackService.ACTION_PLAY; data = song.uri
            putExtra(MusicPlaybackService.EXTRA_TITLE,song.title); putExtra(MusicPlaybackService.EXTRA_ARTIST,song.artist)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        Toast.makeText(this,"Playing: ${song.title}",Toast.LENGTH_SHORT).show()
    }

    private fun showVideos() {
        val search = EditText(this).apply { hint = "Search YouTube videos"; setHintTextColor(muted); setTextColor(white); setSingleLine(true); imeOptions = EditorInfo.IME_ACTION_SEARCH; setPadding(dp(14),0,dp(14),0); setBackgroundColor(panel) }
        root.addView(search,LinearLayout.LayoutParams(-1,dp(48)).apply { setMargins(dp(14),dp(4),dp(14),dp(10)) })
        val w = WebView(this).apply { settings.javaScriptEnabled = true; settings.domStorageEnabled = true; webViewClient = WebViewClient(); webChromeClient = WebChromeClient(); loadUrl("https://m.youtube.com/") }
        webView = w
        root.addView(w,LinearLayout.LayoutParams(-1,0,1f))
        search.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) { w.loadUrl("https://m.youtube.com/results?search_query=" + URLEncoder.encode(search.text.toString(),"UTF-8")); true } else false
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    @Deprecated("Deprecated in Android")
    override fun onBackPressed() { val w = webView; if (w != null && w.canGoBack()) w.goBack() else showScreen("Home") }
}
