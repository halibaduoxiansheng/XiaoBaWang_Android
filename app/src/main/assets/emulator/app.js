/* ============================================================
   小霸王游戏厅 - 游戏页逻辑
   职责：
     1. 解析 URL 里的 rom 参数
     2. 用 JSNES 加载并运行 ROM
     3. 把画面绘制到 canvas、把音频送到 AudioContext
     4. 处理虚拟手柄的触屏事件
     5. 与 Android 原生层通过 AndroidBridge 通信
   ============================================================ */
(function () {
    'use strict';

    // ---------- DOM ----------
    var canvas = document.getElementById('screen');
    var ctx = canvas.getContext('2d');
    var loading = document.getElementById('loading');
    var loadingText = document.getElementById('loadingText');
    var loadingRing = loading.querySelector('.ring');
    var toolbar = document.getElementById('toolbar');
    var dpad = document.getElementById('dpad');
    var btnA = document.getElementById('btnA');
    var btnB = document.getElementById('btnB');
    var btnSelect = document.getElementById('btnSelect');
    var btnStart = document.getElementById('btnStart');
    var btnPause = document.getElementById('btnPause');
    var btnRestart = document.getElementById('btnRestart');
    var btnSound = document.getElementById('btnSound');
    var btnExit = document.getElementById('btnExit');
    var btnSave = document.getElementById('btnSave');
    var btnSettings = document.getElementById('btnSettings');
    var settingsPanel = document.getElementById('settingsPanel');
    var vibrateToggle = document.getElementById('vibrateToggle');
    var btnEditLayout = document.getElementById('btnEditLayout');
    var btnResetLayout = document.getElementById('btnResetLayout');
    var btnClearSave = document.getElementById('btnClearSave');
    var btnCloseSettings = document.getElementById('btnCloseSettings');
    var editHint = document.getElementById('editHint');
    var toastEl = document.getElementById('toast');
    var actionPad = document.getElementById('actionPad');
    var metaPad = document.getElementById('metaPad');

    // ---------- 状态 ----------
    var nes = null;
    var audioCtx = null;
    var audioEnabled = true;
    var running = false;
    var toolbarTimer = null;
    var toastTimer = null;

    /** 是否开启按键震动，默认开启，可通过设置面板关闭 */
    var vibrateEnabled = localStorage.getItem('xbw_vibrate') !== '0';

    /** 是否处于「调整按钮位置」模式 */
    var editing = false;

    /** 手柄布局偏移，key 为元素 id，value 为 {x, y} 像素偏移 */
    var layout = loadLayout();

    // ============================================================
    // 通用辅助
    // ============================================================

    /**
     * 从 localStorage 读取手柄布局偏移。
     *
     * @returns {Object} 形如 { dpad: {x, y}, actionPad: {x, y} } 的对象
     */
    function loadLayout() {
        try {
            return JSON.parse(localStorage.getItem('xbw_layout') || '{}');
        } catch (e) {
            return {};
        }
    }

    /**
     * 把当前手柄布局写回 localStorage。
     */
    function saveLayout() {
        try {
            localStorage.setItem('xbw_layout', JSON.stringify(layout));
        } catch (e) {
            // 存储不可用时忽略，布局仅本次生效
        }
    }

    /**
     * 把布局偏移应用到三个手柄区域。
     */
    function applyLayout() {
        ['dpad', 'actionPad', 'metaPad'].forEach(function (id) {
            var el = document.getElementById(id);
            if (!el) return;
            var offset = layout[id] || { x: 0, y: 0 };
            el.style.transform = 'translate(' + offset.x + 'px,' + offset.y + 'px)';
        });
    }

    /**
     * 触发一次短震动。由原生层的 Vibrator 执行，网页侧只负责发起请求。
     */
    function vibrate() {
        if (!vibrateEnabled) return;
        if (window.AndroidBridge && window.AndroidBridge.vibrate) {
            try {
                window.AndroidBridge.vibrate(12);
            } catch (e) {
                // 震动失败不影响游戏
            }
        }
    }

    /**
     * 显示一条短暂的居中提示。
     *
     * @param {string} message 提示文字
     */
    function toast(message) {
        if (!toastEl) return;
        toastEl.textContent = message;
        toastEl.classList.remove('hidden');
        if (toastTimer) clearTimeout(toastTimer);
        toastTimer = setTimeout(function () {
            toastEl.classList.add('hidden');
        }, 1600);
    }

    // ============================================================
    // 即时存档
    // ============================================================

    /**
     * 保存当前模拟器状态。
     *
     * 只序列化 CPU / Mapper / PPU 三部分，不包含 ROM 本身，
     * 读档时依赖当前已经加载的 ROM，因此体积可控。
     *
     * @param {boolean} silent 为 true 时不弹出提示（用于自动存档）
     * @returns {boolean} 保存成功返回 true
     */
    function saveGameState(silent) {
        if (!nes || !nes.mmap) return false;
        if (!window.AndroidBridge || !window.AndroidBridge.saveState) return false;
        try {
            var state = JSON.stringify({
                cpu: nes.cpu.toJSON(),
                mmap: nes.mmap.toJSON(),
                ppu: nes.ppu.toJSON()
            });
            var ok = window.AndroidBridge.saveState(state);
            if (ok && !silent) toast('已保存');
            return ok;
        } catch (e) {
            if (!silent) toast('保存失败');
            return false;
        }
    }

    /**
     * 读取并恢复上次的模拟器状态。
     *
     * @returns {boolean} 读档成功返回 true
     */
    function loadGameState() {
        if (!nes || !nes.mmap) return false;
        if (!window.AndroidBridge || !window.AndroidBridge.loadState) return false;
        try {
            var json = window.AndroidBridge.loadState();
            if (!json) return false;
            var state = JSON.parse(json);
            nes.cpu.fromJSON(state.cpu);
            nes.mmap.fromJSON(state.mmap);
            nes.ppu.fromJSON(state.ppu);
            return true;
        } catch (e) {
            return false;
        }
    }

    // ============================================================
    // 音频
    // WebView 要求首次用户手势后才能播放声音，所以每次触摸都尝试唤醒
    // ============================================================
    function ensureAudio() {
        try {
            if (!audioCtx) {
                var Ctx = window.AudioContext || window.webkitAudioContext;
                if (!Ctx) return;
                audioCtx = new Ctx();
            }
            if (audioCtx.state === 'suspended') {
                audioCtx.resume();
            }
        } catch (e) {
            // 音频不可用时静默降级，不影响游戏画面
            audioCtx = null;
        }
    }

    // ============================================================
    // JSNES 的 UI 适配层
    // JSNES 只要求实现 updateStatus / writeFrame / writeAudio / enable
    // ============================================================
    function GameUI(nesInstance) {
        this.nes = nesInstance;
        this.imageData = ctx.createImageData(256, 240);
        // 把 alpha 通道全部设为不透明，否则画面会透明
        for (var i = 3; i < this.imageData.data.length; i += 4) {
            this.imageData.data[i] = 0xFF;
        }
    }

    GameUI.prototype.updateStatus = function (text) {
        if (loadingText) {
            loadingText.textContent = text;
        }
        // 引擎因异常 ROM 主动中止时给出可见提示，避免用户误以为界面卡死
        if (text === 'Emulation stalled') {
            showStallNotice();
        }
    };

    GameUI.prototype.writeFrame = function (buffer, prevBuffer) {
        var data = this.imageData.data;
        for (var i = 0; i < 256 * 240; i++) {
            var pixel = buffer[i];
            if (pixel !== prevBuffer[i]) {
                var j = i * 4;
                data[j] = pixel & 0xFF;
                data[j + 1] = (pixel >> 8) & 0xFF;
                data[j + 2] = (pixel >> 16) & 0xFF;
                prevBuffer[i] = pixel;
            }
        }
        ctx.putImageData(this.imageData, 0, 0);
    };

    GameUI.prototype.writeAudio = function (samples) {
        if (!audioEnabled || !audioCtx) return;
        var frames = samples.length >> 1;
        if (frames <= 0) return;
        try {
            var buffer = audioCtx.createBuffer(2, frames, audioCtx.sampleRate);
            var left = buffer.getChannelData(0);
            var right = buffer.getChannelData(1);
            for (var i = 0, j = 0; i < samples.length; i += 2, j++) {
                left[j] = samples[i] / 32767;
                right[j] = samples[i + 1] / 32767;
            }
            var source = audioCtx.createBufferSource();
            source.buffer = buffer;
            source.connect(audioCtx.destination);
            source.start();
        } catch (e) {
            // 音频缓冲创建失败时忽略当前帧，不影响画面
        }
    };

    GameUI.prototype.enable = function () {};

    // ============================================================
    // ROM 加载
    // JSNES 需要「每个字节对应一个字符」的二进制字符串，
    // 所以先把 ArrayBuffer 转成 latin1 字符串，分块避免栈溢出
    // ============================================================
    function fetchRomAsBinaryString(url) {
        return fetch(url, { cache: 'no-store' }).then(function (response) {
            if (!response.ok) {
                throw new Error('HTTP ' + response.status);
            }
            return response.arrayBuffer();
        }).then(function (buffer) {
            var bytes = new Uint8Array(buffer);
            var chunkSize = 0x8000;
            var parts = [];
            for (var i = 0; i < bytes.length; i += chunkSize) {
                var end = Math.min(i + chunkSize, bytes.length);
                parts.push(String.fromCharCode.apply(null, bytes.subarray(i, end)));
            }
            return parts.join('');
        });
    }

    // ============================================================
    // 启动游戏
    // ============================================================
    var stallNoticeShown = false;

    /**
     * 显示「ROM 兼容性中止」提示。
     * 由 GameUI.updateStatus 在收到 Emulation stalled 时调用。
     */
    function showStallNotice() {
        if (stallNoticeShown) return;
        stallNoticeShown = true;
        loadingRing.style.display = 'none';
        loadingText.textContent = '这个 ROM 兼容性有问题，游戏已停止。请按返回换一个游戏。';
        loading.classList.remove('done');
    }

    function loadGame(romUrl) {
        loading.classList.remove('done');
        loadingRing.style.display = '';
        loadingText.textContent = '正在加载游戏…';

        fetchRomAsBinaryString(romUrl).then(function (data) {
            nes = new JSNES({
                ui: GameUI,
                emulateSound: true,
                sampleRate: 44100,
                preferredFrameRate: 60
            });

            var valid = nes.loadRom(data);
            if (!valid) {
                throw new Error('ROM 无效，或者使用了模拟器不支持的 Mapper');
            }

            // 有存档就先恢复再启动，避免启动瞬间的帧覆盖掉恢复的状态
            var restored = false;
            if (window.AndroidBridge && window.AndroidBridge.hasSave && window.AndroidBridge.hasSave()) {
                restored = loadGameState();
            }

            nes.start();
            running = true;

            loading.classList.add('done');
            scheduleToolbarHide();

            if (restored) {
                toast('已恢复上次进度');
            }
        }).catch(function (error) {
            loadingRing.style.display = 'none';
            loadingText.textContent = '加载失败：' + (error && error.message ? error.message : '未知错误');
        });
    }

    // ============================================================
    // 虚拟手柄
    //
    // 移动端以 touch 事件为主，pointer 事件仅作桌面浏览器兜底。
    // 原因：Android WebView 在元素缺少 touch-action:none 时，
    // 可能把手势判定期间的 pointerup 吞掉，导致按键状态永久停在「按下」，
    // 之后所有输入都会被 pressed 标志挡住。这里双通道 + 超时兜底一起上。
    // ============================================================
    var dpadTouchId = null;
    var dpadRect = null;
    var dpadState = { up: false, down: false, left: false, right: false };

    /** 按键码，与 JSNES keyboard.js 的 setKey 分支一一对应 */
    var KEY = { UP: 87, DOWN: 83, LEFT: 65, RIGHT: 68, A: 75, B: 74, SELECT: 17, START: 13 };

    /** 单次按住的最长时间，超过后强制释放，防止事件丢失导致卡键 */
    var HOLD_TIMEOUT_MS = 4000;

    /**
     * 通知模拟器按下某个键。
     *
     * @param {number} code 键盘码，对应 JSNES 的键位映射
     */
    function keyDown(code) {
        if (!nes) return;
        nes.keyboard.keyDown({ keyCode: code, preventDefault: function () {} });
    }

    /**
     * 通知模拟器松开某个键。
     *
     * @param {number} code 键盘码，对应 JSNES 的键位映射
     */
    function keyUp(code) {
        if (!nes) return;
        nes.keyboard.keyUp({ keyCode: code, preventDefault: function () {} });
    }

    /**
     * 设置方向键状态，内部对比新旧状态，只发送发生变化的按键。
     *
     * @param {{up:boolean,down:boolean,left:boolean,right:boolean}} next 目标方向状态
     */
    function setDirection(next) {
        var map = [
            ['up', KEY.UP],
            ['down', KEY.DOWN],
            ['left', KEY.LEFT],
            ['right', KEY.RIGHT]
        ];
        for (var i = 0; i < map.length; i++) {
            var name = map[i][0];
            var code = map[i][1];
            if (next[name] && !dpadState[name]) {
                keyDown(code);
            } else if (!next[name] && dpadState[name]) {
                keyUp(code);
            }
        }
        dpadState = next;
        highlightDpad(next);
    }

    /**
     * 根据方向状态刷新方向键的高亮。
     *
     * @param {{up:boolean,down:boolean,left:boolean,right:boolean}} state 当前方向状态
     */
    function highlightDpad(state) {
        var nodes = dpad.querySelectorAll('.key');
        for (var i = 0; i < nodes.length; i++) {
            var node = nodes[i];
            var dir = node.getAttribute('data-dir');
            if (dir && state[dir]) {
                node.classList.add('active');
            } else {
                node.classList.remove('active');
            }
        }
    }

    /**
     * 根据触摸坐标计算八方向状态。
     * 以方向键区域中心为原点，超过死区才算该方向，支持单指搓斜向。
     *
     * @param {number} clientX 触摸点相对视口的 X
     * @param {number} clientY 触摸点相对视口的 Y
     */
    function updateDpadFromPoint(clientX, clientY) {
        if (!dpadRect) return;
        var cx = dpadRect.left + dpadRect.width / 2;
        var cy = dpadRect.top + dpadRect.height / 2;
        var dx = clientX - cx;
        var dy = clientY - cy;
        var dead = Math.max(10, dpadRect.width * 0.10);

        setDirection({
            up: dy < -dead,
            down: dy > dead,
            left: dx < -dead,
            right: dx > dead
        });
    }

    /**
     * 松开方向键，把所有方向恢复为未按下。
     */
    function releaseDpad() {
        dpadTouchId = null;
        setDirection({ up: false, down: false, left: false, right: false });
    }

    // ---------- 方向键：触摸通道 ----------
    dpad.addEventListener('touchstart', function (event) {
        if (editing) return;
        event.preventDefault();
        ensureAudio();
        dpadRect = dpad.getBoundingClientRect();
        var touch = event.changedTouches[0];
        dpadTouchId = touch.identifier;
        updateDpadFromPoint(touch.clientX, touch.clientY);
    }, { passive: false });

    dpad.addEventListener('touchmove', function (event) {
        event.preventDefault();
        for (var i = 0; i < event.changedTouches.length; i++) {
            var touch = event.changedTouches[i];
            if (touch.identifier === dpadTouchId) {
                updateDpadFromPoint(touch.clientX, touch.clientY);
            }
        }
    }, { passive: false });

    dpad.addEventListener('touchend', function (event) {
        for (var i = 0; i < event.changedTouches.length; i++) {
            if (event.changedTouches[i].identifier === dpadTouchId) {
                releaseDpad();
                return;
            }
        }
    });

    dpad.addEventListener('touchcancel', releaseDpad);

    // ---------- 方向键：鼠标/触控笔通道 ----------
    dpad.addEventListener('pointerdown', function (event) {
        if (editing) return;
        if (event.pointerType === 'touch') return;
        event.preventDefault();
        ensureAudio();
        dpadRect = dpad.getBoundingClientRect();
        updateDpadFromPoint(event.clientX, event.clientY);
    });

    dpad.addEventListener('pointermove', function (event) {
        if (event.pointerType === 'touch') return;
        if (event.buttons === 0) return;
        updateDpadFromPoint(event.clientX, event.clientY);
    });

    dpad.addEventListener('pointerup', function (event) {
        if (event.pointerType === 'touch') return;
        releaseDpad();
    });

    dpad.addEventListener('pointercancel', releaseDpad);

    // ---------- 单个按钮 ----------
    /**
     * 给按钮绑定「按住生效、松开释放」的行为。
     *
     * 同时监听 touch 与 pointer 两套事件，用 pressed 标志去重；
     * 另外设置超时兜底，即使系统吞掉了 touchend/pointerup，
     * 也会在 HOLD_TIMEOUT_MS 后自动释放，不会把后续输入全卡死。
     *
     * @param {HTMLElement} element 目标按钮元素
     * @param {number} keyCode 对应的键盘码
     */
    function bindHoldButton(element, keyCode) {
        var pressed = false;
        var releaseTimer = null;

        function press() {
            // 调整布局时只响应拖动，不触发游戏按键
            if (editing) return;
            if (pressed) return;
            pressed = true;
            element.classList.add('active');
            keyDown(keyCode);
            vibrate();
            if (releaseTimer) clearTimeout(releaseTimer);
            releaseTimer = setTimeout(release, HOLD_TIMEOUT_MS);
        }

        function release() {
            if (releaseTimer) {
                clearTimeout(releaseTimer);
                releaseTimer = null;
            }
            if (!pressed) return;
            pressed = false;
            element.classList.remove('active');
            keyUp(keyCode);
        }

        element.addEventListener('touchstart', function (event) {
            event.preventDefault();
            ensureAudio();
            press();
        }, { passive: false });

        element.addEventListener('touchend', function (event) {
            event.preventDefault();
            release();
        }, { passive: false });

        element.addEventListener('touchcancel', function () {
            release();
        });

        element.addEventListener('pointerdown', function (event) {
            if (event.pointerType === 'touch') return;
            event.preventDefault();
            ensureAudio();
            press();
        });

        element.addEventListener('pointerup', function (event) {
            if (event.pointerType === 'touch') return;
            release();
        });

        element.addEventListener('pointercancel', function () {
            release();
        });
    }

    bindHoldButton(btnA, KEY.A);
    bindHoldButton(btnB, KEY.B);
    bindHoldButton(btnSelect, KEY.SELECT);
    bindHoldButton(btnStart, KEY.START);

    // ============================================================
    // 设置面板与布局调整
    // ============================================================

    /**
     * 进入「调整按钮位置」模式。
     * 此模式下按键不触发游戏输入，只响应拖动。
     */
    function enterEditMode() {
        editing = true;
        dpad.classList.add('editing');
        actionPad.classList.add('editing');
        metaPad.classList.add('editing');
        editHint.classList.remove('hidden');
        toolbar.classList.add('hidden');
        toast('拖动按钮调整位置');
    }

    /**
     * 退出「调整按钮位置」模式，并把布局写回本地存储。
     */
    function exitEditMode() {
        if (!editing) return;
        editing = false;
        dpad.classList.remove('editing');
        actionPad.classList.remove('editing');
        metaPad.classList.remove('editing');
        editHint.classList.add('hidden');
        saveLayout();
    }

    /**
     * 给一个手柄区域绑定拖动能力，仅在编辑模式下生效。
     *
     * @param {HTMLElement} pad 手柄区域元素
     * @param {string} key layout 中的键名
     */
    function bindDrag(pad, key) {
        var startX = 0;
        var startY = 0;
        var baseX = 0;
        var baseY = 0;
        var dragging = false;

        pad.addEventListener('touchstart', function (event) {
            if (!editing) return;
            event.preventDefault();
            event.stopPropagation();
            var touch = event.changedTouches[0];
            startX = touch.clientX;
            startY = touch.clientY;
            var offset = layout[key] || { x: 0, y: 0 };
            baseX = offset.x;
            baseY = offset.y;
            dragging = true;
        }, { passive: false });

        pad.addEventListener('touchmove', function (event) {
            if (!editing || !dragging) return;
            event.preventDefault();
            event.stopPropagation();
            var touch = event.changedTouches[0];
            layout[key] = {
                x: Math.round(baseX + (touch.clientX - startX)),
                y: Math.round(baseY + (touch.clientY - startY))
            };
            applyLayout();
        }, { passive: false });

        pad.addEventListener('touchend', function (event) {
            if (!editing) return;
            event.preventDefault();
            event.stopPropagation();
            dragging = false;
            saveLayout();
        }, { passive: false });
    }

    bindDrag(dpad, 'dpad');
    bindDrag(actionPad, 'actionPad');
    bindDrag(metaPad, 'metaPad');

    // 页面加载时恢复上次保存的布局
    applyLayout();

    btnSettings.addEventListener('click', function () {
        settingsPanel.classList.remove('hidden');
        toolbar.classList.add('hidden');
        vibrateToggle.checked = vibrateEnabled;
    });

    btnCloseSettings.addEventListener('click', function () {
        settingsPanel.classList.add('hidden');
        exitEditMode();
        showToolbar();
    });

    vibrateToggle.addEventListener('change', function () {
        vibrateEnabled = vibrateToggle.checked;
        localStorage.setItem('xbw_vibrate', vibrateEnabled ? '1' : '0');
        if (vibrateEnabled) vibrate();
    });

    btnEditLayout.addEventListener('click', function () {
        settingsPanel.classList.add('hidden');
        enterEditMode();
    });

    btnResetLayout.addEventListener('click', function () {
        layout = {};
        saveLayout();
        applyLayout();
        toast('已恢复默认位置');
    });

    btnClearSave.addEventListener('click', function () {
        if (window.AndroidBridge && window.AndroidBridge.clearSave) {
            window.AndroidBridge.clearSave();
            toast('存档已清除');
        }
    });

    btnSave.addEventListener('click', function () {
        saveGameState(false);
        showToolbar();
    });

    // 每 20 秒静默存一次，意外退出最多丢 20 秒进度
    setInterval(function () {
        if (nes && nes.isRunning && !editing) {
            saveGameState(true);
        }
    }, 20000);

    // ============================================================
    // 顶部工具条
    // ============================================================
    function showToolbar() {
        toolbar.classList.remove('hidden');
        scheduleToolbarHide();
    }

    function scheduleToolbarHide() {
        if (toolbarTimer) {
            clearTimeout(toolbarTimer);
        }
        toolbarTimer = setTimeout(function () {
            toolbar.classList.add('hidden');
        }, 4000);
    }

    // 双击画面重新唤出工具条
    var lastTapTime = 0;
    canvas.addEventListener('pointerdown', function (event) {
        ensureAudio();
        var now = Date.now();
        if (now - lastTapTime < 320) {
            showToolbar();
        }
        lastTapTime = now;
    });

    btnPause.addEventListener('click', function () {
        if (!nes) return;
        if (nes.isRunning) {
            nes.stop();
            btnPause.textContent = '继续';
        } else {
            nes.start();
            btnPause.textContent = '暂停';
        }
        showToolbar();
    });

    btnRestart.addEventListener('click', function () {
        if (!nes) return;
        nes.reloadRom();
        nes.start();
        btnPause.textContent = '暂停';
        showToolbar();
    });

    btnSound.addEventListener('click', function () {
        audioEnabled = !audioEnabled;
        btnSound.textContent = audioEnabled ? '声音开' : '声音关';
        if (audioEnabled) {
            ensureAudio();
        }
        showToolbar();
    });

    btnExit.addEventListener('click', function () {
        // 退出前先静默存一次，保证下次进来能接着玩
        saveGameState(true);
        if (window.AndroidBridge && window.AndroidBridge.onExit) {
            window.AndroidBridge.onExit();
        }
    });

    // ============================================================
    // 页面生命周期
    // ============================================================
    document.addEventListener('visibilitychange', function () {
        if (!nes) return;
        if (document.hidden) {
            if (nes.isRunning) {
                // 切后台前先存档，避免被系统回收后进度丢失
                saveGameState(true);
                nes.stop();
                btnPause.textContent = '继续';
            }
        }
    });

    // 屏蔽系统长按菜单和双击缩放
    document.addEventListener('contextmenu', function (event) {
        event.preventDefault();
    });

    document.addEventListener('gesturestart', function (event) {
        event.preventDefault();
    });

    // ============================================================
    // 入口
    // ============================================================
    (function boot() {
        var params = new URLSearchParams(window.location.search);
        var romUrl = params.get('rom');
        if (!romUrl) {
            loadingRing.style.display = 'none';
            loadingText.textContent = '缺少游戏参数';
            return;
        }
        // 相对路径统一转成绝对路径，避免 WebView 基址差异
        if (romUrl.indexOf('http') !== 0 && romUrl.charAt(0) !== '/') {
            romUrl = '../' + romUrl;
        }
        loadGame(romUrl);
    })();

    // 暴露给原生层：需要主动暂停时调用
    window.XiaoBaWang = {
        pause: function () {
            if (nes && nes.isRunning) {
                nes.stop();
                btnPause.textContent = '继续';
            }
        },
        resume: function () {
            if (nes && !nes.isRunning) {
                nes.start();
                btnPause.textContent = '暂停';
            }
        },
        /**
         * 调试用：返回模拟器当前状态。
         * 通过 chrome://inspect 或 adb 的 CDP 接口调用，方便排查输入问题。
         *
         * @returns {{hasNes:boolean, running:boolean, state1:number[]|null}}
         */
        getState: function () {
            return {
                hasNes: !!nes,
                running: nes ? nes.isRunning : false,
                state1: nes ? Array.prototype.slice.call(nes.keyboard.state1) : null
            };
        }
    };
})();
