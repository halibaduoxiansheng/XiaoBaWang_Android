package com.harley.xiaobawang.data

import android.content.Context
import org.json.JSONObject

/**
 * 手柄相关设置的统一存储。
 *
 * 主界面和游戏页共用这份配置，避免「必须进游戏才能改设置」。
 * 布局偏移使用相对屏幕宽高的比例保存（0.05 表示 5%），
 * 这样不同分辨率、横竖屏之间都能保持一致的位置。
 */
object ControlSettingsRepository {

    /** 方向键样式：传统四按钮 */
    const val MODE_BUTTONS = "buttons"

    /** 方向键样式：单摇杆 */
    const val MODE_STICK = "stick"

    private const val PREFS_NAME = "control_settings"
    private const val KEY_DPAD_MODE = "dpad_mode"
    private const val KEY_VIBRATE = "vibrate"
    private const val KEY_LAYOUT = "layout"

    /**
     * 读取当前方向键样式。
     *
     * @param context 应用上下文
     * @return [MODE_BUTTONS] 或 [MODE_STICK]
     */
    fun getDpadMode(context: Context): String {
        val mode = prefs(context).getString(KEY_DPAD_MODE, MODE_BUTTONS)
        return if (mode == MODE_STICK) MODE_STICK else MODE_BUTTONS
    }

    /**
     * 保存方向键样式。
     *
     * @param context 应用上下文
     * @param mode 目标样式，非 stick 一律按 buttons 处理
     */
    fun setDpadMode(context: Context, mode: String) {
        val safe = if (mode == MODE_STICK) MODE_STICK else MODE_BUTTONS
        prefs(context).edit().putString(KEY_DPAD_MODE, safe).apply()
    }

    /**
     * 是否开启按键震动，默认开启。
     *
     * @param context 应用上下文
     */
    fun isVibrateEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_VIBRATE, true)
    }

    /**
     * 保存按键震动开关。
     *
     * @param context 应用上下文
     * @param enabled 是否开启
     */
    fun setVibrateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATE, enabled).apply()
    }

    /**
     * 读取手柄布局偏移。
     *
     * @param context 应用上下文
     * @return 键为 dpad / actionPad / metaPad，值为 (x 比例, y 比例)
     */
    fun getLayout(context: Context): Map<String, Pair<Float, Float>> {
        val raw = prefs(context).getString(KEY_LAYOUT, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, Pair<Float, Float>>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = json.optJSONObject(key) ?: continue
                result[key] = item.optDouble("x", 0.0).toFloat() to
                    item.optDouble("y", 0.0).toFloat()
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /**
     * 保存手柄布局偏移。
     *
     * @param context 应用上下文
     * @param layout 键为 dpad / actionPad / metaPad，值为 (x 比例, y 比例)
     */
    fun setLayout(context: Context, layout: Map<String, Pair<Float, Float>>) {
        val json = JSONObject()
        layout.forEach { (key, value) ->
            json.put(
                key,
                JSONObject()
                    .put("x", value.first.toDouble())
                    .put("y", value.second.toDouble())
            )
        }
        prefs(context).edit().putString(KEY_LAYOUT, json.toString()).apply()
    }

    /**
     * 把全部手柄设置序列化成 JSON，供网页层读取。
     *
     * @param context 应用上下文
     * @return 形如 {"dpadMode":"stick","vibrate":true,"layout":{...}} 的字符串
     */
    fun toJson(context: Context): String {
        val json = JSONObject()
        json.put("dpadMode", getDpadMode(context))
        json.put("vibrate", isVibrateEnabled(context))

        val layoutJson = JSONObject()
        getLayout(context).forEach { (key, value) ->
            layoutJson.put(
                key,
                JSONObject()
                    .put("x", value.first.toDouble())
                    .put("y", value.second.toDouble())
            )
        }
        json.put("layout", layoutJson)
        return json.toString()
    }

    /**
     * 用网页层传来的 JSON 更新设置，只更新其中出现的字段。
     *
     * @param context 应用上下文
     * @param raw 网页层序列化的设置 JSON
     * @return 解析并保存成功返回 true
     */
    fun updateFromJson(context: Context, raw: String): Boolean {
        return try {
            val json = JSONObject(raw)
            val editor = prefs(context).edit()

            if (json.has("dpadMode")) {
                val mode = json.optString("dpadMode", MODE_BUTTONS)
                editor.putString(KEY_DPAD_MODE, if (mode == MODE_STICK) MODE_STICK else MODE_BUTTONS)
            }
            if (json.has("vibrate")) {
                editor.putBoolean(KEY_VIBRATE, json.optBoolean("vibrate", true))
            }
            if (json.has("layout")) {
                val layoutJson = json.optJSONObject("layout")
                if (layoutJson != null) {
                    editor.putString(KEY_LAYOUT, layoutJson.toString())
                }
            }

            editor.apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 获取设置用的 SharedPreferences。
     *
     * @param context 应用上下文
     */
    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
