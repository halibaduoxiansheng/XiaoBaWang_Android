package com.harley.xiaobawang.data

import android.content.Context
import org.json.JSONArray

/**
 * 最近玩过的游戏记录。
 *
 * 只保存游戏 id，按最近一次启动时间倒序排列。
 * 不设数量上限：玩过多少就记多少，列表页的「最近玩过」分类会全部展示。
 */
object RecentGamesRepository {

    /** SharedPreferences 文件名 */
    private const val PREFS_NAME = "recent_games"

    /** 存 id 数组的键名 */
    private const val KEY_IDS = "ids"

    /**
     * 读取最近玩过的游戏 id 列表。
     *
     * @param context 应用上下文
     * @return 按时间倒序的 id 列表，没有记录时返回空列表
     */
    fun load(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_IDS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    add(array.getString(i))
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("RecentGamesRepository", "Failed to read recent games", e)
            emptyList()
        }
    }

    /**
     * 记录一次游戏启动，把该游戏移到列表最前面。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     */
    fun record(context: Context, gameId: String) {
        if (gameId.isBlank()) return
        val current = load(context).toMutableList()
        current.remove(gameId)
        current.add(0, gameId)

        val array = JSONArray()
        current.forEach { array.put(it) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IDS, array.toString())
            .apply()
    }
}
