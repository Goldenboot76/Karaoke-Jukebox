package com.example.karaokejukebox

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.KeyEvent
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale
import org.json.JSONObject

private data class Song(val code: String, val title: String, val category: String, val uri: Uri)

class MainActivity : Activity() {
    private val songs = mutableListOf<Song>()
    private val queue = mutableListOf<Song>()
    private var player: ExoPlayer? = null
    private lateinit var root: LinearLayout
    private lateinit var search: EditText
    private lateinit var codeInput: EditText
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var categoryBar: LinearLayout
    private var selectedCategory = "ALL"
    private val codeMap by lazy { try { JSONObject(prefs.getString("song_codes", "{}") ?: "{}") } catch (_: Exception) { JSONObject() } }
    private val prefs by lazy { getSharedPreferences("jukebox", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        buildUi()
        val saved = prefs.getString("tree", null)
        if (saved != null) {
            try {
                val uri = Uri.parse(saved)
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                scan(uri)
            } catch (_: Exception) { status.text = "Reconnect your USB and choose its karaoke folder." }
        }
    }

    private fun buildUi() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 14, 22, 14); setBackgroundColor(0xFF101418.toInt()) }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        header.addView(TextView(this).apply { text = "KARAOKE JUKEBOX"; textSize = 25f; setTextColor(0xFFFFFFFF.toInt()); setTypeface(null, 1) }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("SELECT USB FOLDER") { chooseFolder() })
        header.addView(button("RESCAN") { prefs.getString("tree", null)?.let { scan(Uri.parse(it)) } ?: chooseFolder() })
        root.addView(header)
        status = TextView(this).apply { text = "Select the main folder on your USB drive to build your song library."; textSize = 14f; setTextColor(0xFFB8C3CC.toInt()); setPadding(0, 10, 0, 10) }
        root.addView(status)
        val controls = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

search = EditText(this).apply {
    hint = "Search title or artist..."
    setSingleLine(true)
    textSize = 17f
    setTextColor(-1)
    setHintTextColor(0xFF87939D.toInt())
    setBackgroundColor(0xFF202830.toInt())
    setPadding(12, 4, 12, 4)
}

controls.addView(search, LinearLayout.LayoutParams(0, 54, 1f))

codeInput = EditText(this).apply {
    hint = "SONG CODE"
    setSingleLine(true)
    inputType = android.text.InputType.TYPE_CLASS_NUMBER
    textSize = 17f
    setTextColor(-1)
    setHintTextColor(0xFF87939D.toInt())
    setBackgroundColor(0xFF202830.toInt())
    setPadding(12, 4, 12, 4)
}

controls.addView(codeInput, LinearLayout.LayoutParams(150, 54).apply {
    leftMargin = 8
})
        controls.addView(button("PLAY CODE") { playCode() })
        controls.addView(button("⌫") { val t = codeInput.text.toString(); if (t.isNotEmpty()) codeInput.setText(t.dropLast(1)) })
        controls.addView(button("CLEAR") { codeInput.setText("") })
        root.addView(controls)
        val keypad = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 5, 0, 5) }
        val padGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val padRows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("CLR", "0", "⌫"))
        padRows.forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            row.forEach { key ->
                val label = key
                line.addView(button(label) {
                    when (key) {
                        "CLR" -> codeInput.setText("")
                        "⌫" -> { val t = codeInput.text.toString(); if (t.isNotEmpty()) codeInput.setText(t.dropLast(1)) }
                        else -> if (codeInput.text.length < 5) codeInput.append(key)
                    }
                }, LinearLayout.LayoutParams(76, 46).apply { setMargins(3, 2, 3, 2) })
            }
            padGrid.addView(line)
        }
        keypad.addView(TextView(this).apply { text = "ENTER SONG CODE"; textSize = 15f; setTextColor(0xFF20C997.toInt()); setTypeface(null, 1) }, LinearLayout.LayoutParams(0, -2, 1f))
        keypad.addView(padGrid)
        root.addView(keypad)
        search.addTextChangedListener(SimpleWatcher { renderSongs() })
        categoryBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 8) }
        root.addView(categoryBar)
        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        body.addView(scroll, LinearLayout.LayoutParams(0, -1, 1.1f))
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 0, 0, 0) }
        playerView = PlayerView(this).apply { useController = true; setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING); setBackgroundColor(0xFF000000.toInt()) }
        right.addView(playerView, LinearLayout.LayoutParams(-1, 0, 1f))
        val queueTitle = TextView(this).apply { text = "UP NEXT  ·  tap a queued song to play"; setTextColor(0xFF20C997.toInt()); textSize = 14f; setPadding(0, 8, 0, 4) }
        right.addView(queueTitle)
        val qScroll = ScrollView(this)
        val qList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "queue" }
        qScroll.addView(qList); right.addView(qScroll, LinearLayout.LayoutParams(-1, 105))
        body.addView(right, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(body)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bottom.addView(button("ADD TO QUEUE") { selectedSong()?.let { queue.add(it); renderQueue() } })
        bottom.addView(button("PLAY NEXT") { playNext() })
        bottom.addView(button("CLEAR QUEUE") { queue.clear(); renderQueue() })
        root.addView(bottom)
        setContentView(root)
        renderCategories(); renderSongs()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 15f; minHeight = 44; minWidth = 48; setTextColor(-1); setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF26343D.toInt()));
        setOnClickListener { action() }; isFocusable = true
    }

    private fun chooseFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        startActivityForResult(i, 71)
    }

    @Deprecated("Legacy activity result for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            val flags = data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            contentResolver.takePersistableUriPermission(uri, flags)
            prefs.edit().putString("tree", uri.toString()).apply()
            scan(uri)
        }
    }

    private fun scan(treeUri: Uri) {
        status.text = "Scanning USB folders…"
        songs.clear()
        val rootFolder = DocumentFile.fromTreeUri(this, treeUri)
        if (rootFolder == null) { status.text = "Unable to read this folder. Please select it again."; return }
        val found = mutableListOf<Triple<String, String, Uri>>()
        fun walk(folder: DocumentFile, category: String) {
            folder.listFiles().forEach { f ->
                if (f.isDirectory) walk(f, if (category == "") f.name ?: "OTHER" else category)
                else if (f.isFile && (f.name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT) in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "mpeg", "mpg"))) {
                    val cat = if (category.isBlank()) "UNCATEGORIZED" else category
                    val title = (f.name ?: "Unknown").substringBeforeLast('.')
                    found.add(Triple(cat, title, f.uri))
                }
            }
        }
        walk(rootFolder, "")
        found.sortWith(compareBy<Triple<String,String,Uri>> { it.first.lowercase() }.thenBy { it.second.lowercase() })
        var nextCode = (1..99999).firstOrNull { code -> !codeMap.has(code.toString().padStart(5, '0')) } ?: 1
        found.forEach { item ->
            val key = item.third.toString()
            var code = codeMap.optString(key, "")
            if (code.isBlank()) {
                while (codeMap.toString().contains("\"${nextCode.toString().padStart(5, '0')}\"")) nextCode++
                code = nextCode.toString().padStart(5, '0')
                codeMap.put(key, code)
                nextCode++
            }
            songs.add(Song(code, item.second, item.first, item.third))
        }
        prefs.edit().putString("song_codes", codeMap.toString()).apply()
        songs.sortBy { it.code }
        status.text = "${songs.size} videos indexed · ${songs.map { it.category }.distinct().size} categories · permanent song codes saved"
        renderCategories(); renderSongs()
    }

    private fun renderCategories() {
        categoryBar.removeAllViews()
        val cats = listOf("ALL") + songs.map { it.category }.distinct().sorted()
        cats.forEach { cat ->
            val b = button(cat) { selectedCategory = cat; renderCategories(); renderSongs() }
            if (cat == selectedCategory) b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF087F68.toInt()))
            categoryBar.addView(b)
        }
    }

    private fun renderSongs() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val term = search.text?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""
        val shown = songs.filter { (selectedCategory == "ALL" || it.category == selectedCategory) && (term.isEmpty() || it.title.lowercase().contains(term) || it.code.contains(term) || it.category.lowercase().contains(term)) }
        shown.take(1500).forEach { song ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(8, 3, 4, 3); setBackgroundColor(0xFF192128.toInt()) }
            val label = TextView(this).apply { text = "${song.code}   ${song.title}\n${song.category}"; textSize = 15f; setTextColor(-1); setPadding(8, 5, 8, 5) }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("PLAY") { play(song) })
            row.addView(button("+") { queue.add(song); renderQueue() })
            row.setOnClickListener { play(song) }
            list.addView(row)
            val gap = View(this); gap.layoutParams = LinearLayout.LayoutParams(1, 3); list.addView(gap)
        }
        if (shown.isEmpty()) list.addView(TextView(this).apply { text = if (songs.isEmpty()) "No songs yet. Connect your USB drive and select its top-level karaoke folder." else "No matching songs."; setTextColor(0xFFB8C3CC.toInt()); textSize = 16f; setPadding(12, 20, 12, 20) })
    }

    private fun selectedSong(): Song? {
        val term = search.text?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""
        return songs.firstOrNull { it.code == term.padStart(5, '0') } ?: songs.firstOrNull { it.title.lowercase().contains(term) }
    }

    private fun playCode() {
        val code = codeInput.text.toString().trim().padStart(5, '0')
        val song = songs.firstOrNull { it.code == code }
        if (song == null) Toast.makeText(this, "Song code not found", Toast.LENGTH_SHORT).show() else play(song)
    }

    private fun play(song: Song) {
        try {
            if (player == null) {
                player = ExoPlayer.Builder(this).build().also { p -> playerView.player = p; p.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_ENDED) playNext() }
                }) }
            }
            player?.setMediaItem(MediaItem.fromUri(song.uri)); player?.prepare(); player?.play()
            status.text = "NOW PLAYING  ·  ${song.code}  ·  ${song.title}"
        } catch (e: Exception) { Toast.makeText(this, "Cannot play this video format on this device.", Toast.LENGTH_LONG).show() }
    }

    private fun playNext() {
        if (queue.isEmpty()) return
        val next = queue.removeAt(0); renderQueue(); play(next)
    }

    private fun renderQueue() {
        val q = root.findViewWithTag<LinearLayout>("queue") ?: return
        q.removeAllViews()
        queue.forEachIndexed { index, song ->
            q.addView(TextView(this).apply { text = "${index + 1}. ${song.title}"; textSize = 14f; setTextColor(-1); setPadding(6, 5, 6, 5); setOnClickListener { queue.removeAt(index); renderQueue(); play(song) } })
        }
        if (queue.isEmpty()) q.addView(TextView(this).apply { text = "Queue is empty"; setTextColor(0xFF87939D.toInt()); setPadding(6, 5, 6, 5) })
    }

    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
}

private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
   override fun afterTextChanged(s: android.text.Editable?) {}
}
}
