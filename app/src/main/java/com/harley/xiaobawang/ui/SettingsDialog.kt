package com.harley.xiaobawang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.harley.xiaobawang.data.ControlSettingsRepository
import kotlin.math.roundToInt

/**
 * 主界面的手柄设置对话框。
 *
 * 所有设置都在进游戏之前完成：
 * - 方向键用四按钮还是摇杆
 * - 按键震动开关
 * - 手柄位置（在 16:9 预览里直接拖动）
 *
 * @param dpadMode 当前方向键样式
 * @param vibrate 当前震动开关
 * @param layout 当前布局偏移，键为 dpad / actionPad / metaPad
 * @param onDpadModeChange 切换方向键样式
 * @param onVibrateChange 切换震动开关
 * @param onLayoutChange 拖动某个手柄区域后回调 (键, x 比例, y 比例)
 * @param onResetLayout 恢复默认位置
 * @param onDismiss 关闭对话框
 */
@Composable
fun SettingsDialog(
    dpadMode: String,
    vibrate: Boolean,
    layout: Map<String, Pair<Float, Float>>,
    onDpadModeChange: (String) -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onLayoutChange: (String, Float, Float) -> Unit,
    onResetLayout: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Text(
                    text = "手柄设置",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "设置会保存，下次进游戏直接生效",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                SectionLabel("方向键样式")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeOption(
                        text = "四按钮",
                        selected = dpadMode == ControlSettingsRepository.MODE_BUTTONS,
                        modifier = Modifier.weight(1f),
                        onClick = { onDpadModeChange(ControlSettingsRepository.MODE_BUTTONS) }
                    )
                    ModeOption(
                        text = "摇杆",
                        selected = dpadMode == ControlSettingsRepository.MODE_STICK,
                        modifier = Modifier.weight(1f),
                        onClick = { onDpadModeChange(ControlSettingsRepository.MODE_STICK) }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "按键震动",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "按下 A/B 和方向键时短震动",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = vibrate, onCheckedChange = onVibrateChange)
                }

                Spacer(modifier = Modifier.height(20.dp))

                SectionLabel("手柄位置")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "在下面的预览里拖动方块，位置会自动保存",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                LayoutPreview(
                    dpadMode = dpadMode,
                    layout = layout,
                    onLayoutChange = onLayoutChange
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onResetLayout,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("恢复默认", fontSize = 14.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Text("完成", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/**
 * 小标题。
 *
 * @param text 标题文字
 */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 方向键样式选项。
 *
 * @param text 按钮文字
 * @param selected 是否选中
 * @param modifier 布局修饰符
 * @param onClick 点击回调
 */
@Composable
private fun ModeOption(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 14.sp, color = contentColor)
    }
}

/**
 * 手柄布局预览。
 *
 * 用一个 16:9 的深色区域模拟横屏游戏画面，里面三个方块分别代表
 * 方向键、A/B、Select/Start。拖动方块会按预览尺寸换算成比例偏移。
 *
 * @param dpadMode 当前方向键样式，用于决定左侧显示「方向」还是「摇杆」
 * @param layout 当前布局比例
 * @param onLayoutChange 拖动回调 (键, x 比例, y 比例)
 */
@Composable
private fun LayoutPreview(
    dpadMode: String,
    layout: Map<String, Pair<Float, Float>>,
    onLayoutChange: (String, Float, Float) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B0B10))
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        // 直接用 16:9 算高度，避免在可滚动容器里拿到无限大约束
        val heightPx = widthPx * 9f / 16f

        // 中间画一个 4:3 的深灰框，提示实际游戏画面范围
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .aspectRatio(4f / 3f)
                .background(Color(0xFF15151C))
        )

        Text(
            text = "拖动调整",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        DraggablePad(
            label = if (dpadMode == ControlSettingsRepository.MODE_STICK) "摇杆" else "方向",
            offset = layout["dpad"] ?: (0f to 0f),
            baseX = 0.04f,
            baseY = 0.70f,
            widthPx = widthPx,
            heightPx = heightPx,
            size = 48.dp,
            shape = if (dpadMode == ControlSettingsRepository.MODE_STICK) {
                CircleShape
            } else {
                RoundedCornerShape(10.dp)
            },
            onOffsetChange = { x, y -> onLayoutChange("dpad", x, y) }
        )

        DraggablePad(
            label = "A / B",
            offset = layout["actionPad"] ?: (0f to 0f),
            baseX = 0.76f,
            baseY = 0.70f,
            widthPx = widthPx,
            heightPx = heightPx,
            size = 48.dp,
            shape = CircleShape,
            onOffsetChange = { x, y -> onLayoutChange("actionPad", x, y) }
        )

        DraggablePad(
            label = "SEL/STA",
            offset = layout["metaPad"] ?: (0f to 0f),
            baseX = 0.66f,
            baseY = 0.48f,
            widthPx = widthPx,
            heightPx = heightPx,
            size = 42.dp,
            shape = RoundedCornerShape(21.dp),
            onOffsetChange = { x, y -> onLayoutChange("metaPad", x, y) }
        )
    }
}

/**
 * 可拖动的手柄区域。
 *
 * @param label 方块上的文字
 * @param offset 当前比例偏移
 * @param baseX 默认位置占预览宽度的比例
 * @param baseY 默认位置占预览高度的比例
 * @param widthPx 预览宽度（像素）
 * @param heightPx 预览高度（像素）
 * @param size 方块尺寸
 * @param shape 方块形状
 * @param onOffsetChange 拖动回调 (x 比例, y 比例)
 */
@Composable
private fun DraggablePad(
    label: String,
    offset: Pair<Float, Float>,
    baseX: Float,
    baseY: Float,
    widthPx: Float,
    heightPx: Float,
    size: Dp,
    shape: Shape,
    onOffsetChange: (Float, Float) -> Unit
) {
    // 拖动过程中 offset 会不断更新，用 rememberUpdatedState 保证手势回调读到最新值
    val currentOffset by rememberUpdatedState(offset)

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    ((baseX + currentOffset.first) * widthPx).roundToInt(),
                    ((baseY + currentOffset.second) * heightPx).roundToInt()
                )
            }
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val nextX = (currentOffset.first + dragAmount.x / widthPx)
                        .coerceIn(-0.4f, 0.4f)
                    val nextY = (currentOffset.second + dragAmount.y / heightPx)
                        .coerceIn(-0.4f, 0.4f)
                    onOffsetChange(nextX, nextY)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}
