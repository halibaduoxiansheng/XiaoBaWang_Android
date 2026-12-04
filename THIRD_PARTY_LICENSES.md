# 第三方组件许可证

本项目使用了以下第三方组件，它们分别适用各自的许可证。本项目的自定义
非商用授权（见 [LICENSE](LICENSE)）不覆盖这些组件，也不改变其原有许可。

## 1. JSNES（NES 模拟核心）

- 来源：Ben Firshman，*JSNES, based on Jamie Sanders' vNES*
- 许可：**GNU General Public License v3 或更新版本（GPL-3.0-or-later）**
- 使用位置：`app/src/main/assets/emulator/js/source/*.js`

本项目对该源码做了若干 bug 修复与兼容性改动（NameTable 初始化、MMC3 IRQ
寄存器、存档反序列化、死循环保护等），修改后的文件仍按 GPLv3 提供。

完整许可证文本见 [LICENSE-GPLv3.txt](LICENSE-GPLv3.txt)，
亦可在线获取：https://www.gnu.org/licenses/gpl-3.0.txt

原始版权与许可声明摘录：

```
JSNES, based on Jamie Sanders' vNES
Copyright (C) 2010 Ben Firshman

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <http://www.gnu.org/licenses/>.
```

## 2. AndroidX / Jetpack Compose / Material 3

- 来源：Google LLC
- 许可：Apache License 2.0
- 使用位置：Android 原生界面与 WebView 相关依赖

Apache License 2.0 全文：https://www.apache.org/licenses/LICENSE-2.0.txt

## 3. 游戏 ROM

本项目 `app/src/main/assets/roms/` 目录下的 FC/NES 游戏镜像并非第三方
"开源组件"，其权利归各游戏原权利人所有。本项目不对其作任何授权，
详见 [LICENSE](LICENSE) 第三条及 [README.md](README.md) 的版权声明。
