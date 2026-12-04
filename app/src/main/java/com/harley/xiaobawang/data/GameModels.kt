package com.harley.xiaobawang.data

/**
 * 单个游戏的元数据。
 *
 * @property id 游戏唯一标识。内置游戏形如 g001，导入游戏形如 import_<时间戳>
 * @property name 展示用游戏名
 * @property romPath ROM 路径。内置为 assets 相对路径（roms/g001.nes），导入为绝对路径
 * @property category 分类名，用于列表筛选
 * @property mapper iNES 头里的 mapper 编号，仅内置游戏有值，导入游戏为 -1
 * @property isImported 是否为用户自行导入的 ROM
 */
data class GameItem(
    val id: String,
    val name: String,
    val romPath: String,
    val category: String,
    val mapper: Int,
    val isImported: Boolean
)

/**
 * 分类常量。与 games.json 里的 category 字段保持一致。
 */
object GameCategories {
    const val ALL = "全部"
    const val RECENT = "最近玩过"
    const val ACTION = "动作"
    const val SHOOTING = "射击"
    const val PUZZLE = "益智"
    const val SPORTS = "体育"
    const val FIGHTING = "格斗"
    const val RPG = "角色扮演"
    const val STRATEGY = "策略"
    const val OTHER = "其他"
    const val IMPORTED = "我的导入"

    /** 列表页顶部筛选条的展示顺序 */
    val ordered = listOf(
        ALL, RECENT, ACTION, SHOOTING, PUZZLE, SPORTS, FIGHTING, RPG, STRATEGY, OTHER, IMPORTED
    )
}
