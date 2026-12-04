package com.harley.xiaobawang.data

import android.content.Context
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * 即时存档仓库。
 *
 * 每个游戏对应一个 gzip 压缩的 JSON 文件，存放在 filesDir/saves/ 下。
 * 用 gzip 是因为 PPU 的 tile 状态展开后体积不小，压缩后通常能小一个数量级。
 */
object SaveStateRepository {

    /** 存档目录名 */
    private const val DIR_NAME = "saves"

    /**
     * 取某个游戏的存档文件句柄。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     * @return 存档文件对象，目录不存在时会自动创建
     */
    private fun fileFor(context: Context, gameId: String): File {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        // 游戏 id 只含字母数字下划线，这里再做一次兜底替换，防止路径穿越
        val safeId = gameId.replace(Regex("[^A-Za-z0-9_]"), "_")
        return File(dir, "$safeId.json.gz")
    }

    /**
     * 写入存档。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     * @param json 模拟器状态 JSON
     * @return 写入成功返回 true
     */
    fun save(context: Context, gameId: String, json: String): Boolean {
        if (gameId.isBlank() || json.isBlank()) return false
        return try {
            GZIPOutputStream(fileFor(context, gameId).outputStream()).use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("SaveStateRepository", "Failed to save state", e)
            false
        }
    }

    /**
     * 读取存档。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     * @return 状态 JSON；没有存档或读取失败时返回 null
     */
    fun load(context: Context, gameId: String): String? {
        val file = fileFor(context, gameId)
        if (!file.isFile) return null
        return try {
            GZIPInputStream(file.inputStream()).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            android.util.Log.e("SaveStateRepository", "Failed to load state", e)
            null
        }
    }

    /**
     * 删除某个游戏的存档。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     */
    fun clear(context: Context, gameId: String) {
        fileFor(context, gameId).delete()
    }

    /**
     * 判断某个游戏是否有存档。
     *
     * @param context 应用上下文
     * @param gameId 游戏 id
     * @return 存在返回 true
     */
    fun has(context: Context, gameId: String): Boolean = fileFor(context, gameId).isFile
}
