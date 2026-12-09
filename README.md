# games.apk

小米电视 / Android TV 上的「游戏总库」客户端。打开即从 [https://binbot.cn/play/games/](https://binbot.cn/play/games/) 加载 [shen-yaobin/games](https://github.com/shen-yaobin/games) 的线上版本，可用手柄或电视遥控器选择并游玩。APK 不打包游戏页面；服务器更新后，电视按普通 HTTP 缓存头重新取页面，不必重装。

## 功能

- 启动加载 `https://binbot.cn/play/games/`（`http://binbot.cn` 会改写成 https，不放开全局明文流量）
- 缓存策略为 `LOAD_DEFAULT`，遵守响应里的 `Cache-Control` / `ETag`，不做离线整包缓存
- 断网或主框架加载失败时显示全屏提示，确认键 / A 重试；目录失败时返回键退出，游戏页失败时返回键回目录
- Leanback + 普通 LAUNCHER，可在小米电视桌面显示
- 横屏沉浸全屏
- 总库：方向键 / 左摇杆切换卡片焦点，A / 确认进入
- 游戏内：按各游戏输入做手柄桥接（不改游戏源文件，页面加载完成后注入 `assets/bridge.js`）
- B / 返回：从游戏回到总库；总库再按则退出

## 手柄映射（摘要）

| 游戏 | 可玩性 | 映射 |
|------|--------|------|
| 回礼 countershot | 可玩 | 左摇杆 WASD 移动；右摇杆瞄准；A 开始 |
| 对撞 collide | 可玩（双人需一支手柄兼顾；真·双人体验一般） | 左摇杆 P1 + A 开火；右摇杆 P2；按住 Y=P2 开火；X 开双人；Y 点一下也可进人机（Digit2） |
| 一格 onestep | 可玩 | 方向键/左摇杆移动；A 喘息/确认 |
| 钩 hook | 可玩 | 按住 A 抛钩收绳，松开飞出 |
| 暗渡 slip | 可玩 | 左摇杆移动；A 冲刺；右摇杆可当鼠标 |
| 贪吃蛇大战 snakeroyale | 可玩 | 摇杆转向（虚拟光标）；按住 A 加速 |
| 折光 refract | 可玩（偏慢） | 摇杆移光标；按住 A 拖镜子；方向键微调角度 |
| 横穿 crossy | 可玩 | 方向键/左摇杆；A 向前 |

## 构建

需要 JDK 17+ 与 Android SDK（`local.properties` 里 `sdk.dir=`）。

```bash
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

## 更新游戏

改服务器上的 [games](https://github.com/shen-yaobin/games) 发布即可。站点对 HTML 下发 `Cache-Control: no-cache`，电视下次打开会向服务器确认，不用重新打包。

## 包名

`cn.binbot.gamesapk`
