package com.harley.xiaobawang.data

import android.content.Context

/**
 * 游玩时长统计。
 *
 * 以「游戏 id -> 累计毫秒数」的形式存在 SharedPreferences 里，
 * 每次打开统计页时实时读取，保证看到的是最新数据。
 */
object PlayTimeRepository {

    /** SharedPreferences 文件名 */
    private const val PREFS_NAME = "play_time"

    /**
     * 累加某个游戏的游玩时长。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     * @param millis 本次游玩毫秒数，小于等于 0 时直接忽略
     */
    fun add(context: Context, gameId: String, millis: Long) {
        if (gameId.isBlank() || millis <= 0) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getLong(gameId, 0L)
        prefs.edit().putLong(gameId, current + millis).apply()
    }

    /**
     * 读取全部游戏的累计时长。
     *
     * @param context 应用上下文
     * @return 游戏 id 到毫秒数的映射
     */
    fun getAll(context: Context): Map<String, Long> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.all.mapNotNull { (key, value) ->
            (value as? Long)?.takeIf { it > 0 }?.let { key to it }
        }.toMap()
    }

    /**
     * 取游玩时长最长的前若干个游戏。
     *
     * @param context 应用上下文
     * @param limit 最多返回多少条
     * @return 按时长倒序排列的 (游戏 id, 毫秒数) 列表
     */
    fun getTop(context: Context, limit: Int): List<Pair<String, Long>> {
        return getAll(context)
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
    }

    /**
     * 全部游戏的总游玩时长。
     *
     * @param context 应用上下文
     * @return 总毫秒数
     */
    fun total(context: Context): Long = getAll(context).values.sum()
}
