package com.noobsmgaming.vuetube

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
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
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale

data class Track(val id: Long, val title: String, val artist: String, val album: String, val uri: Uri)

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 9, 12)
    private val surface = Color.rgb(22, 24, 30)
    private val surface2 = Color.rgb(31, 34, 42)
    private val white = Color.rgb(246, 247, 250)
    private val muted = Color.rgb(150, 156, 170)
    private lateinit var root: LinearLayout
    private var tracks: List<Track> = emptyList()
    private var currentTab = "Home"
    private var libraryTab = "Songs"
    private var currentTrack: Track? = null
    private var webView: WebView? = null
    private val prefs by lazy { getSharedPreferences("vuetube_library", MODE_PRIVATE) }
    private val favorites = mutableSetOf<Long>()
    private val playlists = mutableMapOf<String, MutableSet<Long>>()
    private var shuffle = false
    private var repeat = "Off"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        setContentView(root)
        loadSavedLibrary()
        if (hasAudioPermission()) { loadTracks(); showScreen("Home") } else requestAudioPermission()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    private fun hasAudioPermission() = if (Build.VERSION.SDK_INT >= 33)
        checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun requestAudioPermission() {
        val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        requestPermissions(arrayOf(p), 41)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadTracks(); showScreen("Home")
            } else showScreen("Home")
        }
    }

    private fun loadSavedLibrary() {
        favorites.clear()
        try {
            val a = JSONArray(prefs.getString("favorites", "[]"))
            for (i in 0 until a.length()) favorites.add(a.getLong(i))
            val p = JSONArray(prefs.getString("playlists", "[]"))
            for (i in 0 until p.length()) {
                val item = p.getJSONObject(i)
                val ids = mutableSetOf<Long>()
                val values = item.getJSONArray("ids")
                for (j in 0 until values.length()) ids.add(values.getLong(j))
                playlists[item.getString("name")] = ids
            }
        } catch (_: Exception) { }
    }

    private fun saveLibrary() {
        val fav = JSONArray()
        favorites.forEach { fav.put(it) }
        val pls = JSONArray()
        playlists.forEach { (name, ids) ->
            val row = org.json.JSONObject()
            row.put("name", name)
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            row.put("ids", arr)
            pls.put(row)
        }
        prefs.edit().putString("favorites", fav.toString()).putString("playlists", pls.toString()).apply()
    }

    private fun loadTracks() {
        if (!hasAudioPermission()) return
        val result = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM)
        try {
            contentResolver.query(collection, cols, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
                val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val album = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                while (c.moveToNext()) {
                    val songId = c.getLong(id)
                    result.add(Track(songId, c.getString(title) ?: "Unknown title",
                        c.getString(artist) ?: "Unknown artist", c.getString(album) ?: "Unknown album",
                        Uri.withAppendedPath(collection, songId.toString())))
                }
            }
        } catch (_: Exception) { }
        tracks = result
    }

    private fun showScreen(tab: String) {
        currentTab = tab
        webView?.let { (it.parent as? android.view.ViewGroup)?.removeView(it); it.destroy() }
        webView = null
        root.removeAllViews()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(18), dp(12))
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("VueTube", 27f, white, true))
        brand.addView(label("MUSIC • VIDEO • YOUR LIBRARY", 9f, muted, false))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("⌕", 30f, white, true).apply {
            gravity = Gravity.CENTER; setOnClickListener { showSearch() }
        }, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(header)
        when (tab) {
            "Videos" -> showVideos()
            "Music" -> showLibrary(false)
            "Library" -> showLibrary(true)
            "Player" -> showPlayer()
            else -> showHome()
        }
        val mini = currentTrack
        if (mini != null && tab != "Player" && tab != "Videos") addMiniPlayer()
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        root.addView(bottomNav(tab))
    }

    private fun showHome() {
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(18)) }
        scroll.addView(content)
        content.addView(label("GOOD MUSIC.\nGOOD VIDEOS.", 30f, white, true))
        content.addView(label("Your personal entertainment space", 13f, muted, false))
        content.addView(space(18))
        content.addView(sectionTitle("YOUR LIBRARY", "SEE ALL") { showScreen("Library") })
        content.addView(featureCard("♫", "Your music", "${tracks.size} songs available on this device", "OPEN LIBRARY") { showScreen("Music") })
        content.addView(space(10))
        content.addView(featureCard("▶", "Discover videos", "Search and watch videos on YouTube", "EXPLORE") { showScreen("Videos") })
        content.addView(space(18))
        content.addView(sectionTitle("QUICK ACCESS", ""))
        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        quick.addView(quickTile("♥", "Favorites") { showFavorites() }, LinearLayout.LayoutParams(0, dp(94), 1f))
        quick.addView(spaceWidth(10))
        quick.addView(quickTile("▤", "Playlists") { showPlaylists() }, LinearLayout.LayoutParams(0, dp(94), 1f))
        quick.addView(spaceWidth(10))
        quick.addView(quickTile("◷", "Recently played") { showScreen("Music") }, LinearLayout.LayoutParams(0, dp(94), 1f))
        content.addView(quick)
        content.addView(space(20))
        content.addView(sectionTitle("MADE FOR YOU", ""))
        content.addView(label("Pick a song from your library and start listening.", 13f, muted, false))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun showLibrary(isLibrary: Boolean) {
        if (tracks.isEmpty()) loadTracks()
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(4), dp(16), dp(16)) }
        scroll.addView(content)
        content.addView(label(if (isLibrary) "Your Library" else "Explore Music", 25f, white, true))
        content.addView(label("${tracks.size} tracks on this device", 12f, muted, false))
        content.addView(space(14))
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Songs", "Artists", "Albums", "Playlists").forEach { name ->
            tabs.addView(chip(name, libraryTab == name) {
                libraryTab = name
                showScreen(if (isLibrary) "Library" else "Music")
            }, LinearLayout.LayoutParams(0, dp(38), 1f))
        }
        content.addView(tabs)
        content.addView(space(12))
        when (libraryTab) {
            "Artists" -> {
                tracks.map { it.artist }.distinct().sorted().forEach { artist ->
                    content.addView(listRow("♫", artist, "${tracks.count { it.artist == artist }} songs") {
                        showTrackList("Artist: $artist", tracks.filter { it.artist == artist })
                    })
                }
            }
            "Albums" -> {
                tracks.map { it.album }.distinct().sorted().forEach { album ->
                    val set = tracks.filter { it.album == album }
                    content.addView(listRow("▣", album, "${set.firstOrNull()?.artist ?: "Unknown"} • ${set.size} songs") {
                        showTrackList(album, set)
                    })
                }
            }
            "Playlists" -> {
                content.addView(actionButton("+  Create playlist") { createPlaylist() })
                playlists.keys.toList().forEach { name ->
                    content.addView(listRow("♫", name, "${playlists[name]?.size ?: 0} songs") {
                        showPlaylistTracks(name)
                    })
                }
            }
            else -> {
                val search = searchBox("Search songs, artists, albums")
                content.addView(search)
                val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                content.addView(rows)
                fun render(q: String) {
                    rows.removeAllViews()
                    val list = tracks.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
                    if (list.isEmpty()) rows.addView(emptyState(if (tracks.isEmpty()) "No local music found" else "No results"))
                    list.forEach { song -> rows.addView(songRow(song)) }
                }
                search.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s?.toString().orEmpty()) }
                    override fun afterTextChanged(s: Editable?) {}
                })
                render("")
            }
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun showTrackList(title: String, list: List<Track>) {
        root.removeAllViews()
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(12)) }
        head.addView(label("‹  BACK", 13f, muted, true).apply { setOnClickListener { showScreen("Music") } })
        head.addView(label(title, 24f, white, true))
        head.addView(label("${list.size} songs", 12f, muted, false))
        root.addView(head)
        val scroll = ScrollView(this)
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(12), dp(16)) }
        list.forEach { rows.addView(songRow(it)) }
        scroll.addView(rows)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bottomNav("Music"))
    }

    private fun showFavorites() {
        val list = tracks.filter { favorites.contains(it.id) }
        showTrackList("Your Favorites", list)
    }

    private fun showPlaylists() {
        libraryTab = "Playlists"
        showScreen("Library")
    }

    private fun showPlaylistTracks(name: String) {
        val ids = playlists[name] ?: mutableSetOf()
        val list = tracks.filter { ids.contains(it.id) }
        showTrackList(name, list)
    }

    private fun createPlaylist() {
        val input = EditText(this).apply { hint = "Playlist name"; setTextColor(white); setHintTextColor(muted) }
        AlertDialog.Builder(this).setTitle("New playlist").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty() && !playlists.containsKey(name)) {
                    playlists[name] = mutableSetOf(); saveLibrary(); showScreen("Library")
                }
            }.show()
    }

    private fun songRow(song: Track): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(9), dp(6), dp(9)) }
        row.addView(label("♫", 22f, white, true).apply { gravity = Gravity.CENTER; setBackgroundColor(surface2) },
            LinearLayout.LayoutParams(dp(46), dp(46)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(6), 0) }
        info.addView(label(song.title, 14f, white, true).apply { maxLines = 1 })
        info.addView(label(song.artist + " • " + song.album, 11f, muted, false).apply { maxLines = 1 })
        row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label(if (favorites.contains(song.id)) "♥" else "♡", 21f, if (favorites.contains(song.id)) Color.rgb(255,95,125) else muted, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                if (!favorites.add(song.id)) favorites.remove(song.id)
                saveLibrary()
                showScreen(currentTab)
            }
        })
        row.addView(label("⋮", 22f, muted, true).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { showSongMenu(song) }
        })
        row.setOnClickListener { play(song) }
        return row
    }

    private fun showSongMenu(song: Track) {
        val options = mutableListOf("Play now", if (favorites.contains(song.id)) "Remove from favorites" else "Add to favorites")
        options.addAll(playlists.keys.map { "Add to $it" })
        AlertDialog.Builder(this).setTitle(song.title).setItems(options.toTypedArray()) { _, which ->
            when (which) {
                0 -> play(song)
                1 -> { if (!favorites.add(song.id)) favorites.remove(song.id); saveLibrary(); showScreen(currentTab) }
                else -> {
                    val name = playlists.keys.elementAtOrNull(which - 2)
                    if (name != null) { playlists[name]?.add(song.id); saveLibrary(); Toast.makeText(this, "Added to $name", Toast.LENGTH_SHORT).show() }
                }
            }
        }.setNegativeButton("Cancel", null).show()
    }

    private fun play(song: Track) {
        currentTrack = song
        val intent = Intent(this, MusicPlaybackService::class.java).apply {
            action = MusicPlaybackService.ACTION_PLAY; data = song.uri
            putExtra(MusicPlaybackService.EXTRA_TITLE, song.title)
            putExtra(MusicPlaybackService.EXTRA_ARTIST, song.artist)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        showScreen("Player")
    }

    private fun showPlayer() {
        val song = currentTrack
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(12), dp(24), dp(20))
        }
        panel.addView(label("NOW PLAYING", 11f, muted, true))
        panel.addView(space(24))
        panel.addView(TextView(this).apply {
            text = "♫"; textSize = 86f; gravity = Gravity.CENTER; setTextColor(white)
            setBackgroundColor(surface2)
        }, LinearLayout.LayoutParams(dp(260), dp(260)))
        panel.addView(space(26))
        panel.addView(label(song?.title ?: "Choose a song", 22f, white, true).apply { gravity = Gravity.CENTER; maxLines = 2 })
        panel.addView(label(song?.artist ?: "Your music library", 14f, muted, false).apply { gravity = Gravity.CENTER })
        panel.addView(space(20))
        val progress = SeekBar(this)
        progress.progress = 0
        panel.addView(progress, LinearLayout.LayoutParams(-1, dp(32)))
        val times = LinearLayout(this).apply { gravity = Gravity.CENTER; addView(label("LOCAL AUDIO", 10f, muted, false)) }
        panel.addView(times)
        panel.addView(space(22))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        controls.addView(playerControl(if (shuffle) "⤨" else "⇄", 24f) { shuffle = !shuffle; showScreen("Player") })
        controls.addView(playerControl("⏮", 28f) { playAdjacent(-1) })
        controls.addView(playerControl("Ⅱ", 34f) {
            val i = Intent(this@MainActivity, MusicPlaybackService::class.java).setAction(MusicPlaybackService.ACTION_TOGGLE)
            startService(i)
            Toast.makeText(this@MainActivity, "Playback control sent", Toast.LENGTH_SHORT).show()
        })
        controls.addView(playerControl("⏭", 28f) { playAdjacent(1) })
        controls.addView(playerControl(if (repeat == "Off") "↻" else if (repeat == "One") "↻¹" else "↻∞", 24f) {
            repeat = when (repeat) { "Off" -> "All"; "All" -> "One"; else -> "Off" }
            showScreen("Player")
        })
        panel.addView(controls)
        panel.addView(space(22))
        panel.addView(actionButton("♫   OPEN QUEUE / ALL SONGS") { showScreen("Music") })
        panel.addView(space(8))
        panel.addView(actionButton("♥   FAVORITES") {
            song?.let { if (!favorites.add(it.id)) favorites.remove(it.id); saveLibrary(); showScreen("Player") }
        })
        root.addView(panel, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun playAdjacent(direction: Int) {
        val song = currentTrack ?: return
        if (tracks.isEmpty()) return
        val index = tracks.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        val next = if (shuffle) tracks.random() else tracks[(index + direction + tracks.size) % tracks.size]
        play(next)
    }

    private fun addMiniPlayer() {
        val song = currentTrack ?: return
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(14), dp(8)); setBackgroundColor(surface2)
            setOnClickListener { showScreen("Player") }
        }
        bar.addView(label("♫", 22f, white, true))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        info.addView(label(song.title, 13f, white, true).apply { maxLines = 1 })
        info.addView(label(song.artist, 10f, muted, false))
        bar.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(label("▶", 20f, white, true))
        root.addView(bar)
    }

    private fun showVideos() {
        val search = searchBox("Search YouTube videos")
        search.imeOptions = EditorInfo.IME_ACTION_SEARCH
        root.addView(search)
        val w = WebView(this).apply {
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true
            webViewClient = WebViewClient(); webChromeClient = WebChromeClient()
            loadUrl("https://m.youtube.com/")
        }
        webView = w
        root.addView(w, LinearLayout.LayoutParams(-1, 0, 1f))
        search.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                w.loadUrl("https://m.youtube.com/results?search_query=" + URLEncoder.encode(search.text.toString(), "UTF-8")); true
            } else false
        }
    }

    private fun showSearch() {
        val input = EditText(this).apply { hint = "Search your music"; setTextColor(white); setHintTextColor(muted) }
        AlertDialog.Builder(this).setTitle("Search VueTube").setView(input)
            .setNegativeButton("Close", null).setPositiveButton("Search") { _, _ ->
                libraryTab = "Songs"; showScreen("Music")
                Toast.makeText(this, "Use the search box in Music", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun bottomNav(selected: String): View {
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(5), dp(7), dp(5), dp(8)); setBackgroundColor(Color.rgb(15,16,20)) }
        listOf("Home" to "⌂", "Videos" to "▶", "Music" to "♫", "Library" to "▤").forEach { (name, glyph) ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setOnClickListener { showScreen(name) }
            }
            item.addView(label(glyph, 19f, if (selected == name) white else muted, true).apply { gravity = Gravity.CENTER })
            item.addView(label(name, 10f, if (selected == name) white else muted, selected == name).apply { gravity = Gravity.CENTER })
            nav.addView(item, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        return nav
    }

    private fun featureCard(icon: String, title: String, subtitle: String, action: String, click: () -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(17), dp(18), dp(17)); setBackgroundColor(surface); setOnClickListener { click() } }
        box.addView(label(icon, 25f, white, true))
        box.addView(space(8))
        box.addView(label(title, 18f, white, true))
        box.addView(label(subtitle, 12f, muted, false))
        box.addView(space(12))
        box.addView(label(action + "   →", 10f, Color.rgb(190, 195, 210), true))
        return box
    }

    private fun quickTile(icon: String, title: String, click: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(8), dp(6), dp(8))
        setBackgroundColor(surface); setOnClickListener { click() }
        addView(label(icon, 23f, white, true).apply { gravity = Gravity.CENTER })
        addView(label(title, 10f, muted, false).apply { gravity = Gravity.CENTER })
    }

    private fun listRow(icon: String, title: String, subtitle: String, click: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(12), dp(8), dp(12))
        addView(label(icon, 22f, white, true).apply { gravity = Gravity.CENTER; setBackgroundColor(surface2) }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val info = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        info.addView(label(title, 14f, white, true))
        info.addView(label(subtitle, 11f, muted, false))
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        addView(label("›", 23f, muted, false))
        setOnClickListener { click() }
    }

    private fun sectionTitle(title: String, action: String, click: () -> Unit = {}) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(label(title, 11f, muted, true), LinearLayout.LayoutParams(0, dp(36), 1f))
        if (action.isNotEmpty()) addView(label(action + "  ›", 10f, white, true).apply { setOnClickListener { click() } })
    }

    private fun chip(text: String, active: Boolean, click: () -> Unit) = TextView(this).apply {
        this.text = text; gravity = Gravity.CENTER; textSize = 11f
        setTextColor(if (active) white else muted); setBackgroundColor(if (active) surface2 else bg)
        setOnClickListener { click() }
    }

    private fun searchBox(hintText: String) = EditText(this).apply {
        hint = hintText; setHintTextColor(muted); setTextColor(white); textSize = 13f
        setSingleLine(true); setPadding(dp(14), 0, dp(14), 0); setBackgroundColor(surface)
        layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { setMargins(dp(2), dp(8), dp(2), dp(10)) }
    }

    private fun actionButton(text: String, click: () -> Unit) = TextView(this).apply {
        this.text = text; gravity = Gravity.CENTER; textSize = 12f; setTextColor(white)
        setPadding(dp(14), dp(14), dp(14), dp(14)); setBackgroundColor(surface2)
        setOnClickListener { click() }
    }

    private fun playerControl(text: String, size: Float, click: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = size; gravity = Gravity.CENTER; setTextColor(white)
        setPadding(dp(7), dp(10), dp(7), dp(10)); setOnClickListener { click() }
    }

    private fun emptyState(text: String) = label(text, 13f, muted, false).apply { setPadding(dp(12), dp(24), dp(12), dp(24)) }
    private fun label(text: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun spaceWidth(w: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(w), 1) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        val w = webView
        if (w != null && w.canGoBack()) w.goBack() else showScreen("Home")
    }
}
