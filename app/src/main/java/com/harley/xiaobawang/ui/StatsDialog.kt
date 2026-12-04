package com.harley.xiaobawang.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 单条统计记录。
 *
 * @property name 游戏名
 * @property millis 累计游玩毫秒数
 */
data class StatsEntry(
    val name: String,
    val millis: Long
)

/**
 * 游玩统计对话框。
 *
 * 每次打开时由调用方重新读取数据，保证展示的是最新统计；
 * 进度条带 600ms 的生长动画，打开时能看到动态变化。
 *
 * @param entries 玩得最多的前若干个游戏，按时长倒序
 * @param totalMillis 全部游戏的总游玩时长
 * @param playedCount 玩过的游戏总数
 * @param onDismiss 关闭回调
 */
@Composable
fun StatsDialog(
    entries: List<StatsEntry>,
    totalMillis: Long,
    playedCount: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = "游玩统计",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 总览两栏
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryBlock(
                        label = "总时长",
                        value = formatDuration(totalMillis),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBlock(
                        label = "玩过游戏",
                        value = "$playedCount 款",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "玩得最多",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (entries.isEmpty()) {
                    Text(
                        text = "还没有游玩记录，先去玩两把吧",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    val maxMillis = entries.maxOf { it.millis }.coerceAtLeast(1L)
                    entries.forEachIndexed { index, entry ->
                        StatBarRow(
                            rank = index + 1,
                            entry = entry,
                            maxMillis = maxMillis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text("关闭", fontSize = 15.sp)
                }
            }
        }
    }
}

/**
 * 顶部总览小块。
 *
 * @param label 标签
 * @param value 数值文本
 * @param modifier 布局修饰符
 */
@Composable
private fun SummaryBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 单条游戏时长行，包含排名、名称、时长和进度条。
 *
 * @param rank 排名，从 1 开始
 * @param entry 统计条目
 * @param maxMillis 列表中的最大时长，用于计算进度条比例
 */
@Composable
private fun StatBarRow(rank: Int, entry: StatsEntry, maxMillis: Long) {
    // 最短也留 2%，避免时长很小的条目完全看不到
    val target = (entry.millis.toFloat() / maxMillis).coerceIn(0.02f, 1f)
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "statBar"
    )

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$rank",
                modifier = Modifier.width(20.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = entry.name,
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatDuration(entry.millis),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * 把毫秒格式化成「X小时Y分」这种易读形式。
 *
 * @param millis 毫秒数
 * @return 格式化后的时长文本
 */
private fun formatDuration(millis: Long): String {
    if (millis <= 0L) return "0 分钟"
    val totalMinutes = millis / 60000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> "${hours}小时${minutes}分"
        minutes > 0 -> "${minutes}分钟"
        else -> "不到1分钟"
    }
}
