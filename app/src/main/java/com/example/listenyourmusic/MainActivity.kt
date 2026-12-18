package com.example.listenyourmusic

import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.load
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.listenyourmusic.data.local.AppDatabase
import com.example.listenyourmusic.data.local.toFavoriteEntity
import com.example.listenyourmusic.data.repository.AggregatorRepository
import com.example.listenyourmusic.databinding.ActivityMainBinding
import com.example.listenyourmusic.domain.MusicSource
import com.example.listenyourmusic.domain.UnifiedTrack
import com.example.listenyourmusic.player.LyricLine
import com.example.listenyourmusic.player.LyricsHelper
import com.example.listenyourmusic.player.MusicPlaybackService
import com.example.listenyourmusic.ui.HomeFragment
import com.example.listenyourmusic.ui.LibraryFragment
import com.example.listenyourmusic.ui.QueueBottomSheetFragment
import com.example.listenyourmusic.ui.SearchFragment
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var playerSheetBehavior: BottomSheetBehavior<View>

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val mediaController: MediaController?
        get() = if (controllerFuture?.isDone == true) {
            runCatching { controllerFuture?.get() }.getOrNull()
        } else null

    private val progressHandler = Handler(Looper.getMainLooper())
    private var isUserDraggingSlider = false

    private val repository = AggregatorRepository()

    // Fragment tab disimpan di memori agar tidak loading ulang saat berpindah tab
    private lateinit var homeFragment: Fragment
    private lateinit var searchFragment: Fragment
    private lateinit var libraryFragment: Fragment
    private lateinit var activeFragment: Fragment

    // Inisialisasi Room Database untuk Favorite
    private val favoriteDao by lazy { AppDatabase.getInstance(this).favoriteDao() }
    private var currentTrack: UnifiedTrack? = null
    private var isCurrentTrackFavorite = false
    private var favoriteObserveJob: Job? = null
    private var resolveJob: Job? = null

    // State Lirik Sinkron
    private var currentLyrics: List<LyricLine> = emptyList()
    private var isLyricsVisible = false
    private var lyricsFetchJob: Job? = null

    private var activePlaylist: List<UnifiedTrack> = listOf(
        UnifiedTrack(
            id = "sp_01",
            title = "Midnight City (Synthwave Mix)",
            artist = "Neon Horizon",
            artworkUrl = "https://images.unsplash.com/photo-1614613535308-eb5fbd3d2c17?w=600&q=80",
            streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            source = MusicSource.SPOTIFY
        )
    )
    private var currentTrackIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupBlurEffects()
        setupPlayerBottomSheet()
        setupClickListeners()
        setupNavigation(savedInstanceState)
    }

    private fun setupNavigation(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            homeFragment = HomeFragment()
            searchFragment = SearchFragment()
            libraryFragment = LibraryFragment()

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, libraryFragment, "library").hide(libraryFragment)
                .add(R.id.fragmentContainer, searchFragment, "search").hide(searchFragment)
                .add(R.id.fragmentContainer, homeFragment, "home")
                .commit()

            activeFragment = homeFragment
            binding.bottomNavigation.selectedItemId = R.id.nav_home
        } else {
            homeFragment = supportFragmentManager.findFragmentByTag("home") ?: HomeFragment()
            searchFragment = supportFragmentManager.findFragmentByTag("search") ?: SearchFragment()
            libraryFragment = supportFragmentManager.findFragmentByTag("library") ?: LibraryFragment()
            activeFragment = listOf(homeFragment, searchFragment, libraryFragment)
                .firstOrNull { !it.isHidden } ?: homeFragment
        }

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            // Tutup halaman detail/pengaturan jika sedang terbuka di backstack
            if (supportFragmentManager.backStackEntryCount > 0) {
                supportFragmentManager.popBackStackImmediate(
                    null,
                    FragmentManager.POP_BACK_STACK_INCLUSIVE
                )
            }

            val target = when (item.itemId) {
                R.id.nav_home -> homeFragment
                R.id.nav_search -> searchFragment
                R.id.nav_library -> libraryFragment
                else -> return@setOnItemSelectedListener false
            }

            if (target != activeFragment) {
                val tx = supportFragmentManager.beginTransaction().hide(activeFragment)
                if (!target.isAdded) tx.add(R.id.fragmentContainer, target) else tx.show(target)
                tx.commit()
                activeFragment = target
            }
            true
        }
    }

    fun playResolvedTrack(track: UnifiedTrack, playlist: List<UnifiedTrack>) {
        activePlaylist = playlist
        currentTrackIndex = playlist.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        updateUIWithTrack(track)

        // Hanya tampilkan Toast jika URL belum ada di cache
        if (!repository.isUrlCached(track.id)) {
            Toast.makeText(this, "Memuat: ${track.title}...", Toast.LENGTH_SHORT).show()
        }

        resolveJob?.cancel()
        resolveJob = lifecycleScope.launch {
            val playableUrl = repository.resolvePlayableUrl(track)
            if (playableUrl.isNotEmpty()) {
                val resolvedTrack = track.copy(streamUrl = playableUrl)
                loadTrack(resolvedTrack, autoPlay = true)

                // Diam-diam siapkan URL lagu berikutnya & sebelumnya agar Next/Prev 0ms
                repository.preResolveNeighbors(activePlaylist, currentTrackIndex)
            } else {
                Toast.makeText(this@MainActivity, "Gagal memuat stream audio lagu ini", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            val sessionToken = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
            controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
            controllerFuture?.addListener({
                if (!isDestroyed && !isFinishing) {
                    setupMediaController()
                }
            }, MoreExecutors.directExecutor())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onStop() {
        super.onStop()
        progressHandler.removeCallbacksAndMessages(null)
        controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
        controllerFuture = null
    }

    private fun setupMediaController() {
        val controller = mediaController ?: return

        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlayPauseIcons(isPlaying)
                if (isPlaying) startProgressUpdater() else progressHandler.removeCallbacksAndMessages(null)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && controller.duration > 0) {
                    val durationSec = (controller.duration / 1000f).coerceAtLeast(1f)
                    val slider = binding.includeNowPlaying.sliderProgress
                    if (slider.value > durationSec) {
                        slider.value = durationSec
                    }
                    slider.valueTo = durationSec
                    binding.includeNowPlaying.tvTotalTime.text = formatTime(controller.duration)
                } else if (playbackState == Player.STATE_ENDED) {
                    val prefs = getSharedPreferences("sonora_prefs", MODE_PRIVATE)
                    val autoPlayNext = prefs.getBoolean("autoplay_enabled", true)
                    if (autoPlayNext && activePlaylist.isNotEmpty()) {
                        currentTrackIndex = (currentTrackIndex + 1) % activePlaylist.size
                        playResolvedTrack(activePlaylist[currentTrackIndex], activePlaylist)
                    }
                }
            }
        })

        if (controller.mediaItemCount == 0 && activePlaylist.isNotEmpty()) {
            loadTrack(activePlaylist[currentTrackIndex], autoPlay = false)
        } else if (activePlaylist.isNotEmpty()) {
            updateUIWithTrack(activePlaylist[currentTrackIndex])
            updatePlayPauseIcons(controller.isPlaying)
        }
    }

    private fun loadTrack(track: UnifiedTrack, autoPlay: Boolean = true) {
        val controller = mediaController ?: return
        if (currentTrack?.id != track.id) {
            updateUIWithTrack(track)
        } else {
            currentTrack = track
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(Uri.parse(track.artworkUrl))
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.streamUrl)
            .setMediaMetadata(metadata)
            .build()

        controller.setMediaItem(mediaItem)
        controller.prepare()
        if (autoPlay) controller.play()
    }

    private fun updateUIWithTrack(track: UnifiedTrack) {
        currentTrack = track
        observeFavoriteStatus(track.id)

        binding.includeMiniPlayer.tvMiniTitle.text = track.title
        binding.includeMiniPlayer.tvMiniArtist.text = "${track.artist} • ${track.source.name}"
        binding.includeNowPlaying.tvFullTitle.text = track.title
        binding.includeNowPlaying.tvFullArtist.text = track.artist
        binding.includeNowPlaying.tvSourceBadge.text = track.source.displayName

        binding.includeMiniPlayer.ivMiniArtwork.load(track.artworkUrl)
        binding.includeNowPlaying.ivFullArtwork.load(track.artworkUrl)

        // Muat Lirik Sinkron otomatis dari LRCLIB
        currentLyrics = emptyList()
        binding.includeNowPlaying.tvSyncedLyrics.text = "Mencari lirik..."
        lyricsFetchJob?.cancel()
        lyricsFetchJob = lifecycleScope.launch {
            val lines = LyricsHelper.fetchSyncedLyrics(track.title, track.artist)
            currentLyrics = lines
            binding.includeNowPlaying.tvSyncedLyrics.text = if (lines.isEmpty()) {
                "Lirik belum tersedia untuk lagu ini."
            } else {
                lines.joinToString("\n") { it.text }
            }
        }

        extractDynamicColor(track.artworkUrl)
    }

    private fun observeFavoriteStatus(trackId: String) {
        favoriteObserveJob?.cancel()
        favoriteObserveJob = lifecycleScope.launch {
            favoriteDao.isFavorite(trackId).collect { isFav ->
                isCurrentTrackFavorite = isFav
                val icon = if (isFav) {
                    android.R.drawable.btn_star_big_on
                } else {
                    android.R.drawable.btn_star_big_off
                }
                binding.includeNowPlaying.btnFullFavorite.setImageResource(icon)
            }
        }
    }

    private fun extractDynamicColor(imageUrl: String) {
        lifecycleScope.launch {
            val loader = ImageLoader(this@MainActivity)
            val request = ImageRequest.Builder(this@MainActivity)
                .data(imageUrl)
                .allowHardware(false)
                .build()

            val result = (loader.execute(request) as? SuccessResult)?.drawable
            val bitmap = result?.toBitmap() ?: return@launch

            Palette.from(bitmap).generate { palette ->
                val dominantColor = palette?.getDarkVibrantColor(Color.parseColor("#392B4B"))
                    ?: palette?.getDarkMutedColor(Color.parseColor("#392B4B"))
                    ?: Color.parseColor("#392B4B")

                val gradient = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(dominantColor, Color.parseColor("#121119"), Color.parseColor("#0F1016"))
                )
                binding.includeNowPlaying.rootNowPlaying.background = gradient
            }
        }
    }

    private fun setupClickListeners() {
        val togglePlay = View.OnClickListener {
            val controller = mediaController ?: return@OnClickListener
            if (controller.isPlaying) controller.pause() else controller.play()
        }

        val playNext = View.OnClickListener {
            if (activePlaylist.isEmpty()) return@OnClickListener
            currentTrackIndex = (currentTrackIndex + 1) % activePlaylist.size
            playResolvedTrack(activePlaylist[currentTrackIndex], activePlaylist)
        }

        val playPrev = View.OnClickListener {
            val controller = mediaController ?: return@OnClickListener
            if (activePlaylist.isEmpty()) return@OnClickListener

            if (controller.currentPosition > 3000L) {
                controller.seekTo(0L)
            } else {
                currentTrackIndex = if (currentTrackIndex - 1 < 0) activePlaylist.size - 1 else currentTrackIndex - 1
                playResolvedTrack(activePlaylist[currentTrackIndex], activePlaylist)
            }
        }

        // 1. Tombol Ciutkan layar penuh ke Mini Player
        binding.includeNowPlaying.btnFullCollapse.setOnClickListener {
            playerSheetBehavior.state = BottomSheetBehavior.STATE_COLLAPSED
        }

        // 2. Tombol Lirik Sinkron (Kiri Bawah)
        binding.includeNowPlaying.btnFullLyrics.setOnClickListener {
            isLyricsVisible = !isLyricsVisible
            binding.includeNowPlaying.cardLyricsContainer.visibility = if (isLyricsVisible) View.VISIBLE else View.GONE
            val tintColor = if (isLyricsVisible) Color.parseColor("#C7B5FF") else Color.parseColor("#A5A5B5")
            binding.includeNowPlaying.btnFullLyrics.setColorFilter(tintColor)
        }

        // 3. Tombol Antrean (Kanan Bawah)
        binding.includeNowPlaying.btnFullQueue.setOnClickListener {
            val queueSheet = QueueBottomSheetFragment.newInstance(currentTrack, activePlaylist)
            queueSheet.show(supportFragmentManager, "QueueBottomSheet")
        }

        // 4. Tombol Shuffle (Acak Lagu)
        binding.includeNowPlaying.btnFullShuffle.setOnClickListener {
            val controller = mediaController ?: return@setOnClickListener
            val newShuffle = !controller.shuffleModeEnabled
            controller.shuffleModeEnabled = newShuffle
            val tintColor = if (newShuffle) Color.parseColor("#C7B5FF") else Color.parseColor("#A5A5B5")
            binding.includeNowPlaying.btnFullShuffle.setColorFilter(tintColor)
            Toast.makeText(this, if (newShuffle) "Mode Acak Aktif" else "Mode Acak Nonaktif", Toast.LENGTH_SHORT).show()
        }

        // 5. Tombol Repeat (Ulangi Lagu)
        binding.includeNowPlaying.btnFullRepeat.setOnClickListener {
            val controller = mediaController ?: return@setOnClickListener
            val nextRepeat = if (controller.repeatMode == Player.REPEAT_MODE_OFF) {
                Player.REPEAT_MODE_ALL
            } else {
                Player.REPEAT_MODE_OFF
            }
            controller.repeatMode = nextRepeat
            val tintColor = if (nextRepeat != Player.REPEAT_MODE_OFF) Color.parseColor("#C7B5FF") else Color.parseColor("#A5A5B5")
            binding.includeNowPlaying.btnFullRepeat.setColorFilter(tintColor)
            Toast.makeText(this, if (nextRepeat != Player.REPEAT_MODE_OFF) "Ulangi Playlist Aktif" else "Ulangi Nonaktif", Toast.LENGTH_SHORT).show()
        }

        // 6. Klik tombol Favorite di layar Full Now Playing
        binding.includeNowPlaying.btnFullFavorite.setOnClickListener {
            val track = currentTrack ?: return@setOnClickListener
            lifecycleScope.launch {
                if (isCurrentTrackFavorite) {
                    favoriteDao.deleteFavoriteById(track.id)
                    Toast.makeText(this@MainActivity, "Dihapus dari Favorit", Toast.LENGTH_SHORT).show()
                } else {
                    favoriteDao.insertFavorite(track.toFavoriteEntity())
                    Toast.makeText(this@MainActivity, "Disimpan ke Favorit ❤️", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.includeMiniPlayer.btnMiniPlayPause.setOnClickListener(togglePlay)
        binding.includeNowPlaying.btnFullPlayPause.setOnClickListener(togglePlay)
        binding.includeMiniPlayer.btnMiniNext.setOnClickListener(playNext)
        binding.includeNowPlaying.btnFullNext.setOnClickListener(playNext)
        binding.includeNowPlaying.btnFullPrev.setOnClickListener(playPrev)

        binding.includeNowPlaying.sliderProgress.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                isUserDraggingSlider = true
                binding.includeNowPlaying.tvCurrentTime.text = formatTime((value * 1000).toLong())
            }
        }

        binding.includeNowPlaying.sliderProgress.addOnSliderTouchListener(object : com.google.android.material.slider.Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: com.google.android.material.slider.Slider) {
                isUserDraggingSlider = true
            }

            override fun onStopTrackingTouch(slider: com.google.android.material.slider.Slider) {
                mediaController?.seekTo((slider.value * 1000).toLong())
                isUserDraggingSlider = false
            }
        })
    }

    private fun updatePlayPauseIcons(isPlaying: Boolean) {
        val iconRes = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        binding.includeMiniPlayer.btnMiniPlayPause.setImageResource(iconRes)
        binding.includeNowPlaying.btnFullPlayPause.setImageResource(iconRes)
    }

    private fun startProgressUpdater() {
        progressHandler.post(object : Runnable {
            override fun run() {
                val controller = mediaController
                if (controller != null && controller.isPlaying && !isUserDraggingSlider) {
                    val currentPos = controller.currentPosition
                    val duration = controller.duration.coerceAtLeast(1L)

                    binding.includeMiniPlayer.progressMiniPlayer.progress = ((currentPos * 100) / duration).toInt()

                    val currentSec = (currentPos / 1000f).coerceIn(
                        binding.includeNowPlaying.sliderProgress.valueFrom,
                        binding.includeNowPlaying.sliderProgress.valueTo
                    )
                    binding.includeNowPlaying.sliderProgress.value = currentSec
                    binding.includeNowPlaying.tvCurrentTime.text = formatTime(currentPos)

                    // Sorot baris lirik aktif mengikuti detik pemutaran
                    if (isLyricsVisible && currentLyrics.isNotEmpty()) {
                        val activeIndex = currentLyrics.indexOfLast { it.timeMs <= currentPos }.coerceAtLeast(0)
                        val styledLyrics = SpannableStringBuilder()
                        currentLyrics.forEachIndexed { idx, line ->
                            val start = styledLyrics.length
                            styledLyrics.append(line.text).append("\n")
                            val color = if (idx == activeIndex) Color.parseColor("#C7B5FF") else Color.parseColor("#80A5A5B5")
                            styledLyrics.setSpan(
                                ForegroundColorSpan(color),
                                start,
                                styledLyrics.length,
                                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                        binding.includeNowPlaying.tvSyncedLyrics.text = styledLyrics
                    }
                }
                progressHandler.postDelayed(this, 500)
            }
        })
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }

    private fun setupBlurEffects() {
        try {
            val radius = 20f
            val decorView = window.decorView
            val rootView = decorView.findViewById<ViewGroup>(android.R.id.content)
            val windowBackground: Drawable? = decorView.background

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                binding.blurBottomNav.setupWith(rootView, RenderEffectBlur())
                    .setFrameClearDrawable(windowBackground)
                    .setBlurRadius(radius)

                binding.includeMiniPlayer.root.setupWith(rootView, RenderEffectBlur())
                    .setFrameClearDrawable(windowBackground)
                    .setBlurRadius(radius)
            } else {
                @Suppress("DEPRECATION")
                binding.blurBottomNav.setupWith(rootView, RenderScriptBlur(this))
                    .setFrameClearDrawable(windowBackground)
                    .setBlurRadius(radius)

                @Suppress("DEPRECATION")
                binding.includeMiniPlayer.root.setupWith(rootView, RenderScriptBlur(this))
                    .setFrameClearDrawable(windowBackground)
                    .setBlurRadius(radius)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupPlayerBottomSheet() {
        playerSheetBehavior = BottomSheetBehavior.from(binding.playerBottomSheet)

        binding.includeMiniPlayer.root.setOnClickListener {
            playerSheetBehavior.state = BottomSheetBehavior.STATE_EXPANDED
        }

        playerSheetBehavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                if (newState == BottomSheetBehavior.STATE_COLLAPSED) {
                    binding.includeNowPlaying.root.visibility = View.GONE
                }
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
                binding.includeMiniPlayer.root.alpha = 1f - (slideOffset * 2f).coerceIn(0f, 1f)
                binding.blurBottomNav.translationY = slideOffset * binding.blurBottomNav.height

                if (slideOffset > 0f) {
                    binding.includeNowPlaying.root.visibility = View.VISIBLE
                    binding.includeNowPlaying.root.alpha = slideOffset
                }
            }
        })
    }
}