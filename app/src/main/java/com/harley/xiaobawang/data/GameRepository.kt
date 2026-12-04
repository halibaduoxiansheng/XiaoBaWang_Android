package com.harley.xiaobawang.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * 游戏仓库：负责读取内置游戏清单、管理用户导入的 ROM。
 *
 * 内置游戏来自 assets/games.json，ROM 位于 assets/roms/。
 * 导入游戏统一复制到 filesDir/imported/ 下，避免受 SAF 临时授权影响。
 */
object GameRepository {

    /** 导入 ROM 的存放目录名 */
    private const val IMPORT_DIR = "imported"

    /** JSNES 实际支持的 mapper 集合，导入时用于提前拦截 */
    private val SUPPORTED_MAPPERS = setOf(0, 1, 2, 3, 4, 5, 7, 11, 34, 66)

    /**
     * 读取全部游戏：内置 + 用户导入。
     *
     * @param context 任意 Context，内部使用 applicationContext
     * @return 内置游戏在前、导入游戏在后的完整列表
     */
    suspend fun loadAll(context: Context): List<GameItem> = withContext(Dispatchers.IO) {
        loadBundled(context.applicationContext) + loadImported(context.applicationContext)
    }

    /**
     * 解析 assets/games.json，得到内置游戏列表。
     *
     * @param context 应用上下文
     * @return 内置游戏列表；文件缺失或解析失败时返回空列表
     */
    private fun loadBundled(context: Context): List<GameItem> {
        return try {
            val text = context.assets.open("games.json").bufferedReader().use { it.readText() }
            val array = JSONArray(text)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        GameItem(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            romPath = obj.getString("file"),
                            category = obj.optString("category", GameCategories.ACTION),
                            mapper = obj.optInt("mapper", -1),
                            isImported = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameRepository", "Failed to load bundled games", e)
            emptyList()
        }
    }

    /**
     * 扫描私有目录，读取用户导入的 ROM。
     *
     * @param context 应用上下文
     * @return 导入游戏列表，按文件名排序
     */
    private fun loadImported(context: Context): List<GameItem> {
        val dir = File(context.filesDir, IMPORT_DIR)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".nes", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.map { file ->
                GameItem(
                    id = "import_" + file.name.hashCode().toUInt().toString(16),
                    name = file.nameWithoutExtension,
                    romPath = file.absolutePath,
                    category = GameCategories.IMPORTED,
                    mapper = -1,
                    isImported = true
                )
            }
            ?: emptyList()
    }

    /**
     * 导入一个外部 ROM 文件。
     *
     * 处理流程：
     * 1. 读取文件头，校验是否为合法的 iNES 文件
     * 2. 解析 mapper，提前拦截模拟器不支持的卡带
     * 3. 复制到 filesDir/imported/，文件名做安全清理
     *
     * @param context 应用上下文
     * @param uri SAF 返回的文件 Uri
     * @return 导入成功返回游戏条目，失败返回 null
     */
    suspend fun importRom(context: Context, uri: Uri): GameItem? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        return@withContext try {
            val header = ByteArray(16)
            val read = appContext.contentResolver.openInputStream(uri)?.use { input ->
                input.read(header)
            } ?: 0

            if (read < 16 || header[0] != 'N'.code.toByte() || header[1] != 'E'.code.toByte() ||
                header[2] != 'S'.code.toByte() || header[3] != 0x1A.toByte()
            ) {
                android.util.Log.w("GameRepository", "Import rejected: not a valid iNES file")
                return@withContext null
            }

            // 与 JSNES 的解析逻辑保持一致
            var mapper = ((header[6].toInt() and 0xFF) shr 4) or (header[7].toInt() and 0xF0)
            val tailAllZero = (8..15).all { header[it].toInt() == 0 }
            if (!tailAllZero) {
                mapper = mapper and 0xF
            }
            if (mapper !in SUPPORTED_MAPPERS) {
                android.util.Log.w("GameRepository", "Import rejected: unsupported mapper $mapper")
                return@withContext null
            }

            // 从 ContentResolver 拿原始文件名，拿不到就用时间戳兜底
            val displayName = queryDisplayName(appContext, uri) ?: "rom_${System.currentTimeMillis()}"
            val safeName = sanitizeFileName(displayName)
            val dir = File(appContext.filesDir, IMPORT_DIR).apply { mkdirs() }
            val dest = File(dir, safeName)

            appContext.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null

            GameItem(
                id = "import_" + dest.name.hashCode().toUInt().toString(16),
                name = dest.nameWithoutExtension,
                romPath = dest.absolutePath,
                category = GameCategories.IMPORTED,
                mapper = mapper,
                isImported = true
            )
        } catch (e: Exception) {
            android.util.Log.e("GameRepository", "Failed to import ROM", e)
            null
        }
    }

    /**
     * 查询 SAF Uri 对应的文件名。
     *
     * @param context 应用上下文
     * @param uri 文件 Uri
     * @return 原始文件名，查询失败返回 null
     */
    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 清理文件名，去掉路径分隔符等非法字符。
     *
     * @param raw 原始文件名
     * @return 可安全写入文件系统的名字，保证以 .nes 结尾
     */
    private fun sanitizeFileName(raw: String): String {
        val base = raw.substringBeforeLast('.').ifBlank { "rom" }
        val cleaned = base.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
        return "$cleaned.nes"
    }
}
