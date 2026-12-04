package com.harley.xiaobawang.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harley.xiaobawang.data.GameCategories
import com.harley.xiaobawang.data.GameItem
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 游戏列表页。
 *
 * 视觉结构：
 * - 顶部渐变标题区（深红过渡到背景色）
 * - 搜索框 + 「最近玩过」横向条 + 分类筛选
 * - 三列游戏网格，卡片带分类色渐变封面与按压缩放反馈
 * - 右侧可拖动的快速滚动条
 *
 * @param games 全部游戏（内置 + 导入）
 * @param recentIds 最近玩过的游戏 id，按时间倒序
 * @param onGameClick 点击某个游戏时的回调
 * @param onImportClick 点击导入按钮时的回调
 * @param onStatsClick 点击统计按钮时的回调
 * @param onSettingsClick 点击手柄设置按钮时的回调
 * @param onRecentRemove 长按「最近玩过」里的卡片时，请求移除该游戏
 */
@Composable
fun GameListScreen(
    games: List<GameItem>,
    recentIds: List<String>,
    onGameClick: (GameItem) -> Unit,
    onImportClick: () -> Unit,
    onStatsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onRecentRemove: (GameItem) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(GameCategories.ALL) }
    val gridState = rememberLazyGridState()

    // 搜索 + 分类过滤。
    // 「最近玩过」按 recentIds 的顺序展开，其余分类走常规过滤。
    val filtered = remember(games, query, category, recentIds) {
        val keyword = query.trim()
        when (category) {
            GameCategories.RECENT -> recentIds.mapNotNull { id ->
                games.firstOrNull { game ->
                    game.id == id && (keyword.isBlank() || game.name.contains(keyword, ignoreCase = true))
                }
            }
            else -> games.filter { game ->
                val matchCategory = when (category) {
                    GameCategories.ALL -> true
                    GameCategories.IMPORTED -> game.isImported
                    else -> !game.isImported && game.category == category
                }
                val matchQuery = keyword.isBlank() || game.name.contains(keyword, ignoreCase = true)
                matchCategory && matchQuery
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 顶部氛围光：一层很淡的红色渐变，避免整页死黑
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF3A1518),
                            Color(0xFF1A1013),
                            Color(0xFF0E0E12)
                        )
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Header(
                gameCount = games.size,
                onImportClick = onImportClick,
                onStatsClick = onStatsClick,
                onSettingsClick = onSettingsClick
            )

            SearchField(query = query, onQueryChange = { query = it })

            Spacer(modifier = Modifier.height(12.dp))

            CategoryRow(selected = category, onSelect = { category = it })

            // 最近玩过分类给出长按提示，其他分类不显示
            if (category == GameCategories.RECENT) {
                Text(
                    text = "长按卡片可从「最近玩过」中移除",
                    modifier = Modifier.padding(start = 18.dp, top = 8.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyState(
                    hasAnyGame = games.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 16.dp, end = 26.dp, top = 4.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { game ->
                            GameCard(
                                game = game,
                                onClick = { onGameClick(game) },
                                // 只有「最近玩过」分类支持长按移除
                                onLongClick = if (category == GameCategories.RECENT) {
                                    { onRecentRemove(game) }
                                } else {
                                    null
                                }
                            )
                        }
                    }

                    // 右侧快速滚动条
                    ScrollIndicator(
                        state = gridState,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(16.dp)
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * 顶部标题栏。
 *
 * @param gameCount 游戏总数
 * @param onImportClick 导入按钮回调
 * @param onStatsClick 游玩统计按钮回调
 * @param onSettingsClick 手柄设置按钮回调
 */
@Composable
private fun Header(
    gameCount: Int,
    onImportClick: () -> Unit,
    onStatsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, top = 22.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧红色竖条，作为品牌色点缀
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "小霸王游戏厅",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$gameCount 款经典 · 完全离线",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 手柄设置：深色圆底
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onSettingsClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "手柄设置",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))

        // 统计按钮：深色圆底
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onStatsClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.BarChart,
                contentDescription = "游玩统计",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))

        // 导入按钮：圆形红底
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onImportClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "导入 ROM",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * 搜索输入框。
 *
 * @param query 当前关键词
 * @param onQueryChange 关键词变化回调
 */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        placeholder = {
            Text("搜索游戏名", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    )
}

/**
 * 分类筛选条。
 *
 * @param selected 当前选中的分类
 * @param onSelect 切换分类回调
 */
@Composable
private fun CategoryRow(selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(GameCategories.ordered) { item ->
            val isSelected = selected == item
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(item) },
                label = {
                    Text(
                        text = item,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

/**
 * 单个游戏卡片。
 *
 * 按下时整体缩小到 0.94 倍，给出明确的触感反馈。
 *
 * @param game 游戏数据
 * @param onClick 点击回调
 * @param onLongClick 长按回调；为 null 时不响应长按
 */
@Composable
private fun GameCard(
    game: GameItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val accent = categoryColor(game.category, game.isImported)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        label = "gameCardScale"
    )

    Column(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // 封面区：没有真实封面图，用分类色渐变 + 首字代替
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.42f),
                            accent.copy(alpha = 0.10f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = game.name.take(1),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = accent.copy(alpha = 0.92f)
            )
        }

        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = game.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (game.isImported) GameCategories.IMPORTED else game.category,
                fontSize = 10.sp,
                color = accent.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

/**
 * 右侧快速滚动条。
 *
 * 滑块高度按可见比例计算，支持按住拖动跳转。
 *
 * @param state 网格滚动状态
 * @param modifier 外部布局修饰符
 */
@Composable
private fun ScrollIndicator(state: LazyGridState, modifier: Modifier = Modifier) {
    val total = state.layoutInfo.totalItemsCount
    val visible = state.layoutInfo.visibleItemsInfo.size
    if (total == 0 || visible >= total) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val trackHeightPx = with(density) { maxHeight.toPx() }
        if (trackHeightPx <= 0f) return@BoxWithConstraints

        val thumbRatio = (visible.toFloat() / total).coerceIn(0.06f, 1f)
        val thumbHeightPx = trackHeightPx * thumbRatio
        val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val maxFirstIndex = (total - visible).coerceAtLeast(1)
        val progress = (state.firstVisibleItemIndex.toFloat() / maxFirstIndex).coerceIn(0f, 1f)
        val offsetPx = maxOffsetPx * progress

        Box(
            modifier = Modifier
                .offset { IntOffset(0, offsetPx.roundToInt()) }
                .width(4.dp)
                .height(with(density) { thumbHeightPx.toDp() })
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.30f))
                .pointerInput(total, visible) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        // 基于当前真实位置累加，避免使用闭包里的旧 progress
                        val current = state.firstVisibleItemIndex.toFloat() / maxFirstIndex
                        val next = (current + dragAmount.y / maxOffsetPx).coerceIn(0f, 1f)
                        val target = (next * maxFirstIndex).roundToInt()
                        scope.launch { state.scrollToItem(target) }
                    }
                }
        )
    }
}

/**
 * 空状态。
 *
 * @param hasAnyGame 是否已经有任何游戏，用于区分「没导入」和「搜不到」
 * @param modifier 外部传入的布局修饰符，通常用于在 Column 中占满剩余高度
 */
@Composable
private fun EmptyState(hasAnyGame: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasAnyGame) "没有找到匹配的游戏" else "还没有游戏，点右上角导入 .nes 文件",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 按分类取一个主题色，让列表不至于一片灰。
 *
 * @param category 分类名
 * @param imported 是否为导入游戏
 * @return 该分类对应的强调色
 */
private fun categoryColor(category: String, imported: Boolean): Color {
    if (imported) return Color(0xFFB08968)
    return when (category) {
        GameCategories.SHOOTING -> Color(0xFFFFA726)
        GameCategories.PUZZLE -> Color(0xFF66BB6A)
        GameCategories.SPORTS -> Color(0xFF42A5F5)
        GameCategories.FIGHTING -> Color(0xFFAB47BC)
        GameCategories.RPG -> Color(0xFF26A69A)
        GameCategories.STRATEGY -> Color(0xFF7E57C2)
        GameCategories.OTHER -> Color(0xFF78909C)
        else -> Color(0xFFEF5350)
    }
}
