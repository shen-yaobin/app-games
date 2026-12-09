# Gamepad / TV remote mapping

Injected at runtime via `assets/bridge.js` + `MainActivity` key/axis handling, through the bundled Cefrium (Chromium) `evaluateJavaScript` API. The shell loads `https://binbot.cn/play/games/` and does not modify game HTML.

## Catalog (`https://binbot.cn/play/games/`)

- D-pad / left stick: move focus between cards (visible `tv-focus` ring)
- A / OK / Enter / Center: open selected game
- B / Back: exit app

## Load failure

- A / OK / Enter / Center: retry the failed URL (http://binbot.cn is upgraded to https)
- B / Back: exit if the catalog itself failed; otherwise return to the catalog

## Per game

### 回礼 · countershot — playable
- Left stick / D-pad → WASD move
- Right stick → virtual mouse aim
- A → Space (start / resume) + click
- B → catalog

### 对撞 · collide — playable (one pad for two players is awkward)
- Left stick → P1 WASD; A → Space (P1 fire / restart)
- Right stick → P2 arrows; hold Y → Enter (P2 fire)
- X → Digit1 (duo); Y tap also sends Digit2 (solo vs AI)
- B → catalog

### 一格 · onestep — playable
- Left stick / D-pad → arrows (also WASD codes for stick)
- A → Space (breathe) / Enter (menus)
- B → catalog

### 钩 · hook — playable
- Hold A → Space down (cast/reel); release A → Space up (fling)
- B → catalog

### 暗渡 · slip — playable
- Left stick → WASD; A → Shift dash (+ click for menus)
- Right stick → optional mouse aim/move
- B → catalog

### 贪吃蛇大战 · snakeroyale — playable
- Left or right stick → virtual cursor (steer toward cursor)
- Hold A → Space boost
- B → catalog

### 折光 · refract — playable but slower than mouse
- Stick → virtual cursor; hold A → drag mirror under cursor
- D-pad left/right → rotate selected/hovered mirror
- A tap / Enter → start / next level menus
- B → catalog

### 横穿 · crossy — playable
- D-pad / left stick → arrows (up/A also forward)
- A → Space/Enter forward on menus and play
- B → catalog
