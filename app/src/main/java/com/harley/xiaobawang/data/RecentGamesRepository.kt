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

        save(context, current)
    }

    /**
     * 把某个游戏从「最近玩过」里移除。
     *
     * 只影响最近记录，不会删除游戏本身，也不会清掉存档和游玩统计。
     *
     * @param context 应用上下文
     * @param gameId 要移除的游戏 id
     * @return 确实移除了返回 true；原本就不在列表里返回 false
     */
    fun remove(context: Context, gameId: String): Boolean {
        if (gameId.isBlank()) return false
        val current = load(context).toMutableList()
        val removed = current.remove(gameId)
        if (removed) {
            save(context, current)
        }
        return removed
    }

    /**
     * 把 id 列表写回 SharedPreferences。
     *
     * @param context 应用上下文
     * @param ids 要保存的 id 列表
     */
    private fun save(context: Context, ids: List<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IDS, array.toString())
            .apply()
    }
}
