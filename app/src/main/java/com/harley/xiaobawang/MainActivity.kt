package com.harley.xiaobawang

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.harley.xiaobawang.data.ControlSettingsRepository
import com.harley.xiaobawang.data.GameItem
import com.harley.xiaobawang.data.GameRepository
import com.harley.xiaobawang.data.PlayTimeRepository
import com.harley.xiaobawang.data.RecentGamesRepository
import com.harley.xiaobawang.ui.GameListScreen
import com.harley.xiaobawang.ui.SettingsDialog
import com.harley.xiaobawang.ui.StatsDialog
import com.harley.xiaobawang.ui.StatsEntry
import com.harley.xiaobawang.ui.theme.XiaoBaWangTheme
import kotlinx.coroutines.launch

/**
 * 应用入口：展示游戏列表，处理 ROM 导入。
 */
class MainActivity : ComponentActivity() {

    /** 当前展示的游戏列表，变化时 Compose 自动重组 */
    private var games by mutableStateOf<List<GameItem>>(emptyList())

    /** 最近玩过的游戏 id，按时间倒序 */
    private var recentIds by mutableStateOf<List<String>>(emptyList())

    /** 是否展示游玩统计对话框 */
    private var showStats by mutableStateOf(false)

    /** 统计对话框里的前 N 名数据 */
    private var statsEntries by mutableStateOf<List<StatsEntry>>(emptyList())

    /** 全部游戏的总游玩时长 */
    private var statsTotal by mutableStateOf(0L)

    /** 玩过的游戏总数 */
    private var statsPlayedCount by mutableStateOf(0)

    /** 是否展示手柄设置对话框 */
    private var showSettings by mutableStateOf(false)

    /** 设置对话框里的方向键样式 */
    private var settingsDpadMode by mutableStateOf(ControlSettingsRepository.MODE_BUTTONS)

    /** 设置对话框里的震动开关 */
    private var settingsVibrate by mutableStateOf(true)

    /** 设置对话框里的手柄位置 */
    private var settingsLayout by mutableStateOf<Map<String, Pair<Float, Float>>>(emptyMap())

    /** 等待确认从「最近玩过」中移除的游戏，null 表示没有待确认项 */
    private var pendingRecentRemove by mutableStateOf<GameItem?>(null)

    /**
     * 系统文件选择器回调。
     * 用户选中 .nes 文件后复制到应用私有目录，并刷新列表。
     */
    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val imported = GameRepository.importRom(this@MainActivity, uri)
            if (imported != null) {
                games = GameRepository.loadAll(this@MainActivity)
                Toast.makeText(
                    this@MainActivity,
                    "已导入：${imported.name}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "导入失败：不是有效的 NES ROM，或使用了不支持的 Mapper",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 首次进入先读一遍游戏清单和最近记录
        lifecycleScope.launch {
            games = GameRepository.loadAll(this@MainActivity)
            recentIds = RecentGamesRepository.load(this@MainActivity)
        }

        setContent {
            XiaoBaWangTheme {
                GameListScreen(
                    games = games,
                    recentIds = recentIds,
                    onGameClick = { game ->
                        // 先记录再启动，返回列表时「最近玩过」已经更新
                        RecentGamesRepository.record(this@MainActivity, game.id)
                        recentIds = RecentGamesRepository.load(this@MainActivity)
                        GameActivity.start(this, game)
                    },
                    onImportClick = {
                        // 不限制 MIME，部分文件管理器对 .nes 的类型识别不够准
                        importLauncher.launch(arrayOf("*/*"))
                    },
                    onStatsClick = {
                        // 每次打开都重新读一遍，保证统计是最新的
                        val all = PlayTimeRepository.getAll(this@MainActivity)
                        val top = PlayTimeRepository.getTop(this@MainActivity, 7)
                        statsEntries = top.mapNotNull { (id, millis) ->
                            games.firstOrNull { it.id == id }?.let { StatsEntry(it.name, millis) }
                        }
                        statsTotal = all.values.sum()
                        statsPlayedCount = all.size
                        showStats = true
                    },
                    onSettingsClick = {
                        // 每次打开都从仓库读一遍，保证和游戏页里改过的值一致
                        settingsDpadMode = ControlSettingsRepository.getDpadMode(this@MainActivity)
                        settingsVibrate = ControlSettingsRepository.isVibrateEnabled(this@MainActivity)
                        settingsLayout = ControlSettingsRepository.getLayout(this@MainActivity)
                        showSettings = true
                    },
                    onRecentRemove = { game ->
                        // 先弹确认框，避免长按误触直接删掉记录
                        pendingRecentRemove = game
                    }
                )

                if (showStats) {
                    StatsDialog(
                        entries = statsEntries,
                        totalMillis = statsTotal,
                        playedCount = statsPlayedCount,
                        onDismiss = { showStats = false }
                    )
                }

                pendingRecentRemove?.let { game ->
                    AlertDialog(
                        onDismissRequest = { pendingRecentRemove = null },
                        title = { Text("从最近玩过中移除") },
                        text = {
                            Text("确定把《${game.name}》从「最近玩过」里移除吗？游戏本身和存档都不会删除。")
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    RecentGamesRepository.remove(this@MainActivity, game.id)
                                    recentIds = RecentGamesRepository.load(this@MainActivity)
                                    pendingRecentRemove = null
                                }
                            ) {
                                Text("移除")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingRecentRemove = null }) {
                                Text("取消")
                            }
                        }
                    )
                }

                if (showSettings) {
                    SettingsDialog(
                        dpadMode = settingsDpadMode,
                        vibrate = settingsVibrate,
                        layout = settingsLayout,
                        onDpadModeChange = { mode ->
                            settingsDpadMode = mode
                            ControlSettingsRepository.setDpadMode(this@MainActivity, mode)
                        },
                        onVibrateChange = { enabled ->
                            settingsVibrate = enabled
                            ControlSettingsRepository.setVibrateEnabled(this@MainActivity, enabled)
                        },
                        onLayoutChange = { key, x, y ->
                            val updated = settingsLayout.toMutableMap()
                            updated[key] = x to y
                            settingsLayout = updated
                            ControlSettingsRepository.setLayout(this@MainActivity, updated)
                        },
                        onResetLayout = {
                            settingsLayout = emptyMap()
                            ControlSettingsRepository.setLayout(this@MainActivity, emptyMap())
                        },
                        onDismiss = { showSettings = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从游戏页返回时刷新一次，保证导入结果和最近记录及时反映
        lifecycleScope.launch {
            games = GameRepository.loadAll(this@MainActivity)
            recentIds = RecentGamesRepository.load(this@MainActivity)
        }
    }
}
