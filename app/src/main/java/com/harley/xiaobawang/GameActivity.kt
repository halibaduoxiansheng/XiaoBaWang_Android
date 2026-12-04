package com.harley.xiaobawang

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import com.harley.xiaobawang.data.ControlSettingsRepository
import com.harley.xiaobawang.data.GameItem
import com.harley.xiaobawang.data.PlayTimeRepository
import com.harley.xiaobawang.data.SaveStateRepository
import java.io.File

/**
 * 游戏运行页：全屏横屏，用 WebView 承载 JSNES 模拟器。
 *
 * 关键点：
 * - 用 WebViewAssetLoader 把 assets 映射到 https://appassets.androidplatform.net，
 *   这样网页里的 fetch 请求不会被 file:// 协议拦截。
 * - 用户导入的 ROM 放在私有目录，通过自定义 PathHandler 暴露成 /imported/ 路径。
 * - 返回键直接结束当前 Activity，回到列表页。
 */
class GameActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_ID = "extra_game_id"
        private const val EXTRA_NAME = "extra_game_name"
        private const val EXTRA_PATH = "extra_game_path"
        private const val EXTRA_IMPORTED = "extra_game_imported"

        /** 虚拟域名，由 WebViewAssetLoader 提供 */
        private const val ASSET_HOST = "appassets.androidplatform.net"

        /**
         * 启动游戏页。
         *
         * @param context 调用方上下文
         * @param game 要运行的游戏
         */
        fun start(context: Context, game: GameItem) {
            val intent = Intent(context, GameActivity::class.java).apply {
                putExtra(EXTRA_ID, game.id)
                putExtra(EXTRA_NAME, game.name)
                putExtra(EXTRA_PATH, game.romPath)
                putExtra(EXTRA_IMPORTED, game.isImported)
            }
            context.startActivity(intent)
        }
    }

    private lateinit var webView: WebView

    /** 当前游戏 id，用于存档文件命名 */
    private val gameId: String by lazy {
        intent.getStringExtra(EXTRA_ID).orEmpty()
    }

    /** 本次进入游戏的起始时间戳，用于统计游玩时长 */
    private var playStartTime = 0L

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 沉浸式全屏：隐藏状态栏和导航栏，用户上滑可临时唤出
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // 游戏过程中保持屏幕常亮
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 音量键直接控制媒体音量
        volumeControlStream = AudioManager.STREAM_MUSIC

        webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            // 让 WebView 自己持有焦点，触摸事件才能完整进入网页层
            isFocusable = true
            isFocusableInTouchMode = true
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                // 允许音频在无手势时播放，实际仍由网页里的 ensureAudio 兜底
                mediaPlaybackRequiresUserGesture = false
                // 禁止直接访问文件和 ContentProvider，所有资源走 AssetLoader
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                useWideViewPort = true
                loadWithViewportMode()
                // 关闭全部缩放手势，避免 WebView 的手势识别器抢走虚拟手柄的触摸
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
            }
            // 显式声明不消费触摸事件，全部交给网页处理
            setOnTouchListener { _, _ -> false }
        }
        setContentView(webView)

        // Debug 包开启 WebView 远程调试，可用 chrome://inspect 排查页面问题
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }

        // assets 映射 + 导入目录映射
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .addPathHandler("/imported/", ImportedRomPathHandler(this))
            .build()

        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }
        }

        // 网页里的「返回」按钮通过这个接口回到列表页
        webView.addJavascriptInterface(Bridge(), "AndroidBridge")

        webView.loadUrl(buildGameUrl())
    }

    /**
     * 构造游戏页 URL。
     *
     * 内置 ROM 用相对路径 roms/xxx.nes；
     * 导入 ROM 用绝对路径 /imported/xxx.nes。
     *
     * @return 可直接交给 WebView 的完整 URL
     */
    private fun buildGameUrl(): String {
        val romPath = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val imported = intent.getBooleanExtra(EXTRA_IMPORTED, false)
        val romParam = if (imported) {
            "/imported/" + File(romPath).name
        } else {
            romPath
        }
        return "https://$ASSET_HOST/assets/emulator/index.html?rom=${android.net.Uri.encode(romParam)}"
    }

    /**
     * 把 WebView 设置成宽视口模式，避免页面被当成桌面站点缩放。
     */
    private fun WebSettings.loadWithViewportMode() {
        loadWithOverviewMode = true
        builtInZoomControls = false
        displayZoomControls = false
    }

    /**
     * 暴露给网页的桥接对象。
     */
    private inner class Bridge {
        /**
         * 网页点击「返回」时调用。
         */
        @JavascriptInterface
        fun onExit() {
            runOnUiThread { finish() }
        }

        /**
         * 保存即时存档。
         *
         * @param json 模拟器状态 JSON
         * @return 写入成功返回 true
         */
        @JavascriptInterface
        fun saveState(json: String): Boolean {
            return SaveStateRepository.save(this@GameActivity, gameId, json)
        }

        /**
         * 读取即时存档。
         *
         * @return 状态 JSON；没有存档时返回 null
         */
        @JavascriptInterface
        fun loadState(): String? {
            return SaveStateRepository.load(this@GameActivity, gameId)
        }

        /**
         * 查询当前游戏是否有存档。
         *
         * @return 存在返回 true
         */
        @JavascriptInterface
        fun hasSave(): Boolean {
            return SaveStateRepository.has(this@GameActivity, gameId)
        }

        /**
         * 删除当前游戏的存档。
         */
        @JavascriptInterface
        fun clearSave() {
            SaveStateRepository.clear(this@GameActivity, gameId)
        }

        /**
         * 读取主界面配置的手柄设置。
         *
         * @return 设置 JSON，包含 dpadMode / vibrate / layout
         */
        @JavascriptInterface
        fun getControlSettings(): String {
            return ControlSettingsRepository.toJson(this@GameActivity)
        }

        /**
         * 保存游戏页里修改的手柄设置，回主界面后仍然生效。
         *
         * @param json 网页层序列化的设置 JSON
         */
        @JavascriptInterface
        fun saveControlSettings(json: String) {
            ControlSettingsRepository.updateFromJson(this@GameActivity, json)
        }

        /**
         * 触发一次短震动。
         *
         * @param ms 震动时长，毫秒；内部会限制在 5~60ms，避免过度震动
         */
        @JavascriptInterface
        fun vibrate(ms: Int) {
            try {
                val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val manager = getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE)
                        as android.os.VibratorManager
                    manager.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
                }
                if (vibrator.hasVibrator()) {
                    val duration = ms.coerceIn(5, 60).toLong()
                    vibrator.vibrate(
                        android.os.VibrationEffect.createOneShot(
                            duration,
                            android.os.VibrationEffect.DEFAULT_AMPLITUDE
                        )
                    )
                }
            } catch (e: Exception) {
                // 震动失败不影响游戏，仅记录日志
                android.util.Log.w("GameActivity", "Vibrate failed", e)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // 先结算时长，再暂停 WebView，避免计时被截断
        recordPlayTime()
        webView.onPause()
        webView.pauseTimers()
    }

    override fun onResume() {
        super.onResume()
        // 每次回到前台重新开始计时
        playStartTime = System.currentTimeMillis()
        webView.resumeTimers()
        webView.onResume()
    }

    /**
     * 结算本次游玩时长并累加到统计。
     *
     * 少于 3 秒的停留不计入，避免误点进游戏又立刻退出污染统计数据。
     */
    private fun recordPlayTime() {
        if (playStartTime <= 0L) return
        val elapsed = System.currentTimeMillis() - playStartTime
        playStartTime = 0L
        if (elapsed >= 3000L) {
            PlayTimeRepository.add(this, gameId, elapsed)
        }
    }

    override fun onDestroy() {
        webView.loadUrl("about:blank")
        webView.destroy()
        super.onDestroy()
    }
}

/**
 * 自定义 PathHandler：把 filesDir/imported/ 下的文件暴露给 WebView。
 *
 * @param context 应用上下文，只使用 filesDir
 */
private class ImportedRomPathHandler(private val context: Context) : WebViewAssetLoader.PathHandler {

    /**
     * 处理 /imported/ 下的请求。
     *
     * @param path 相对于 /imported/ 的路径，例如 xxx.nes
     * @return 文件响应；文件不存在时返回 null，交给 WebView 走默认逻辑
     */
    override fun handle(path: String): WebResourceResponse? {
        val file = File(context.filesDir, "imported/$path")
        if (!file.isFile) return null
        return WebResourceResponse(
            "application/octet-stream",
            null,
            file.inputStream()
        )
    }
}
