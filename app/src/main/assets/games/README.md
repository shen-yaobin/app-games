# 游戏总库 · GAMES

我做的所有小游戏都放在这里，一游戏一个目录，目录里是**完整的单文件 HTML**（`index.html`），双击就能玩，不需要构建、不需要联网、不依赖任何外部资源。

打开 `index.html` 是总目录页；直接进子目录也行。

| 目录 | 游戏 | 一句话 | 操作 |
| --- | --- | --- | --- |
| [`countershot/`](countershot/) | 回礼 · COUNTERSHOT | 移动时时间流动，停下的瞬间世界几近凝固 | WASD + 鼠标 |
| [`collide/`](collide/) | 对撞 · COLLIDE | 同一副键盘上的双人对战弹球，移动方向就是枪口 | 双人同键盘 |
| [`onestep/`](onestep/) | 一格 · ONE STEP | 没有攻击键的回合制爬塔：走一格，全场走一格 | 方向键 |
| [`hook/`](hook/) | 钩 · HOOK | 只有一根绳和一个键的摆荡攀爬，底下黑潮一直在涨 | 按住 / 松开 |
| [`slip/`](slip/) | 暗渡 · SLIP | 守卫的光锥会被柱子挡住，影子就是路 | 鼠标 + 冲刺 |
| [`snakeroyale/`](snakeroyale/) | 贪吃蛇大战 · SNAKE ROYALE | 身体就是武器，八条电脑蛇抢食互杀 | 鼠标 + 加速 |
| [`refract/`](refract/) | 折光 · REFRACT | 转镜子把光折进接收器，分光镜能把一束劈成两束 | 拖动镜子 |
| [`crossy/`](crossy/) | 横穿 · CROSSWALK | 小鸡无限过马路：躲车流、踩木头过河，走多远算多远 | 轻点 / 方向键 / 滑动 |

每个目录里的 `README.md` 写了那款游戏的机制、参数表和调参位置。

## 管理台

`admin.html` 是这套库的管理页面：读远端目录、按 README 自动列出每个游戏、检查 `index.html` / `README.md` 是否齐全、显示在线试玩链接（来自 `links.json`），也能填表直接登记新游戏。双击 `admin.html` 或在线上打开都行。

在线版：https://4mpr0g6yb6ayk.doubao.link/app/app_17knbvjsp4e

## 约定

- 新游戏一律进本库，独立目录，目录名用英文短名。
- 目录内固定 `index.html` + `README.md`，只允许单文件、零外部依赖。
- 不启用 GitHub Pages（按本人偏好），在线试玩走另外发布的链接。
