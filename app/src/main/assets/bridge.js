/* TV / gamepad bridge injected into every page. Does not modify game files. */
(function () {
  if (window.__tvBridge) return;

  var path = (location.pathname || '').replace(/\\/g, '/');
  var isCatalog = /\/games\/?(index\.html)?$/i.test(path) || path.endsWith('/android_asset/games/') || path.endsWith('/android_asset/games/index.html');
  // file:///android_asset/games/index.html or .../games/
  try {
    var href = location.href || '';
    if (href.indexOf('/games/index.html') >= 0 || /\/games\/?$/.test(href)) isCatalog = true;
    if (/\/games\/(countershot|collide|onestep|hook|slip|snakeroyale|refract|crossy)\//.test(href)) isCatalog = false;
  } catch (e) {}

  var gameId = null;
  (function () {
    var m = (location.href || '').match(/\/games\/(countershot|collide|onestep|hook|slip|snakeroyale|refract|crossy)\//);
    if (m) gameId = m[1];
  })();

  function dispatchKey(code, key, down) {
    var type = down ? 'keydown' : 'keyup';
    var ev = new KeyboardEvent(type, {
      key: key,
      code: code,
      keyCode: ({
        ArrowUp: 38, ArrowDown: 40, ArrowLeft: 37, ArrowRight: 39,
        Space: 32, Enter: 13, ShiftLeft: 16, KeyW: 87, KeyA: 65, KeyS: 83, KeyD: 68,
        KeyR: 82, Escape: 27, Digit1: 49, Digit2: 50
      })[code] || 0,
      which: ({
        ArrowUp: 38, ArrowDown: 40, ArrowLeft: 37, ArrowRight: 39,
        Space: 32, Enter: 13, ShiftLeft: 16, KeyW: 87, KeyA: 65, KeyS: 83, KeyD: 68,
        KeyR: 82, Escape: 27, Digit1: 49, Digit2: 50
      })[code] || 0,
      bubbles: true,
      cancelable: true,
      repeat: false
    });
    window.dispatchEvent(ev);
    if (document.activeElement && document.activeElement !== document.body) {
      try { document.activeElement.dispatchEvent(ev); } catch (e) {}
    }
    if (document.documentElement) document.documentElement.dispatchEvent(ev);
  }

  function canvasEl() {
    return document.querySelector('canvas') || document.body;
  }

  function firePointer(type, x, y, buttons) {
    var target = canvasEl();
    var opts = {
      bubbles: true,
      cancelable: true,
      clientX: x,
      clientY: y,
      screenX: x,
      screenY: y,
      button: 0,
      buttons: buttons,
      pointerId: 1,
      pointerType: 'mouse',
      isPrimary: true,
      view: window
    };
    try {
      target.dispatchEvent(new PointerEvent(type, opts));
    } catch (e) {
      var map = { pointerdown: 'mousedown', pointerup: 'mouseup', pointermove: 'mousemove' };
      target.dispatchEvent(new MouseEvent(map[type] || type, opts));
    }
    if (type === 'pointermove' || type === 'mousemove') {
      try { target.dispatchEvent(new MouseEvent('mousemove', opts)); } catch (e2) {}
    }
    if (type === 'pointerdown') {
      try { target.dispatchEvent(new MouseEvent('mousedown', opts)); } catch (e3) {}
    }
    if (type === 'pointerup') {
      try { target.dispatchEvent(new MouseEvent('mouseup', opts)); } catch (e4) {}
    }
  }

  /* ---------- Catalog focus ---------- */
  var cards = [];
  var focusIdx = 0;
  var styleInjected = false;

  function ensureCatalogStyle() {
    if (styleInjected || !isCatalog) return;
    styleInjected = true;
    var s = document.createElement('style');
    s.textContent =
      'a.card{outline:none;}' +
      'a.card.tv-focus,a.card:focus{' +
      'transform:translateY(-4px) scale(1.02);' +
      'border-color:rgba(140,220,255,0.85)!important;' +
      'box-shadow:0 0 0 3px rgba(111,178,224,0.55),0 18px 48px rgba(20,80,140,0.45)!important;' +
      '}' +
      '.tv-hint{position:fixed;left:28px;bottom:18px;color:#6b8aa6;font-size:13px;' +
      'letter-spacing:1px;z-index:9999;pointer-events:none;}';
    document.head.appendChild(s);
    var hint = document.createElement('div');
    hint.className = 'tv-hint';
    hint.textContent = '方向键 / 左摇杆 选游戏 · A / 确认 进入 · B / 返回 退出';
    document.body.appendChild(hint);
  }

  function refreshCards() {
    cards = Array.prototype.slice.call(document.querySelectorAll('a.card'));
    cards.forEach(function (c, i) {
      c.setAttribute('tabindex', '0');
      c.addEventListener('focus', function () { focusIdx = i; syncFocusClass(); });
    });
  }

  function syncFocusClass() {
    cards.forEach(function (c, i) {
      if (i === focusIdx) {
        c.classList.add('tv-focus');
        try { c.focus({ preventScroll: false }); } catch (e) { try { c.focus(); } catch (e2) {} }
        try { c.scrollIntoView({ block: 'nearest', behavior: 'smooth' }); } catch (e3) {}
      } else {
        c.classList.remove('tv-focus');
      }
    });
  }

  function moveFocus(dx, dy) {
    if (!cards.length) refreshCards();
    if (!cards.length) return;
    var cols = estimateCols();
    var next = focusIdx;
    if (dx !== 0) next = focusIdx + dx;
    if (dy !== 0) next = focusIdx + dy * cols;
    if (next < 0) next = 0;
    if (next >= cards.length) next = cards.length - 1;
    focusIdx = next;
    syncFocusClass();
  }

  function estimateCols() {
    if (cards.length < 2) return 1;
    var top = cards[0].offsetTop;
    var n = 1;
    for (var i = 1; i < cards.length; i++) {
      if (Math.abs(cards[i].offsetTop - top) < 8) n++;
      else break;
    }
    return Math.max(1, n);
  }

  function activateCard() {
    if (!cards.length) refreshCards();
    var c = cards[focusIdx];
    if (c) {
      c.click();
      return true;
    }
    return false;
  }

  if (isCatalog) {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', function () {
        ensureCatalogStyle();
        refreshCards();
        focusIdx = 0;
        syncFocusClass();
      });
    } else {
      ensureCatalogStyle();
      refreshCards();
      focusIdx = 0;
      syncFocusClass();
    }
  }

  /* ---------- Virtual cursor for mouse games ---------- */
  var cursor = { x: window.innerWidth / 2, y: window.innerHeight / 2, visible: false, el: null, pressing: false };

  function ensureCursor() {
    if (cursor.el) return;
    var el = document.createElement('div');
    el.id = 'tv-cursor';
    el.style.cssText =
      'position:fixed;width:18px;height:18px;margin:-9px 0 0 -9px;border-radius:50%;' +
      'border:2px solid #9ee8ff;background:rgba(111,178,224,0.35);pointer-events:none;' +
      'z-index:2147483647;display:none;box-shadow:0 0 12px rgba(100,200,255,0.7);';
    document.body.appendChild(el);
    cursor.el = el;
  }

  function showCursor(show) {
    ensureCursor();
    cursor.visible = !!show;
    cursor.el.style.display = show ? 'block' : 'none';
    if (show) {
      cursor.el.style.left = cursor.x + 'px';
      cursor.el.style.top = cursor.y + 'px';
    }
  }

  function moveCursor(dx, dy) {
    ensureCursor();
    showCursor(true);
    cursor.x = Math.max(0, Math.min(window.innerWidth - 1, cursor.x + dx));
    cursor.y = Math.max(0, Math.min(window.innerHeight - 1, cursor.y + dy));
    cursor.el.style.left = cursor.x + 'px';
    cursor.el.style.top = cursor.y + 'px';
    firePointer('pointermove', cursor.x, cursor.y, cursor.pressing ? 1 : 0);
    if (window.__dbg && typeof window.__dbg.setMouse === 'function') {
      // slip/snakeroyale expose logical coords via __dbg — convert approx using client
      try { window.__dbg.setMouse(cursor.x, cursor.y); } catch (e) {}
    }
  }

  function setCursorPress(down) {
    ensureCursor();
    showCursor(true);
    cursor.pressing = !!down;
    firePointer(down ? 'pointerdown' : 'pointerup', cursor.x, cursor.y, down ? 1 : 0);
  }

  /* Held digital keys from stick */
  var held = {};

  function setHeld(code, key, down) {
    if (down) {
      if (!held[code]) {
        held[code] = key;
        dispatchKey(code, key, true);
      }
    } else if (held[code]) {
      dispatchKey(code, held[code], false);
      delete held[code];
    }
  }

  function clearHeld() {
    Object.keys(held).forEach(function (code) {
      dispatchKey(code, held[code], false);
    });
    held = {};
  }

  /* Game-specific pad mapping from Android */
  var modes = {
    catalog: 'catalog',
    arrows: 'arrows',           // onestep, crossy
    wasd_mouse: 'wasd_mouse',   // countershot: left WASD, right mouse
    collide: 'collide',         // P1 WASD+Space, optional P2 via right stick -> arrows+Enter
    hook: 'hook',               // A hold = Space
    slip: 'slip',               // WASD + A dash (Shift), or mouse mode
    snake: 'snake',             // mouse steer + A boost
    refract: 'refract'          // cursor drag + arrows rotate
  };

  var mode = isCatalog ? 'catalog' : (
    gameId === 'countershot' ? 'wasd_mouse' :
    gameId === 'collide' ? 'collide' :
    gameId === 'onestep' ? 'arrows' :
    gameId === 'hook' ? 'hook' :
    gameId === 'slip' ? 'slip' :
    gameId === 'snakeroyale' ? 'snake' :
    gameId === 'refract' ? 'refract' :
    gameId === 'crossy' ? 'arrows' : 'arrows'
  );

  if (!isCatalog) {
    var tip = document.createElement('div');
    tip.style.cssText = 'position:fixed;right:20px;bottom:14px;color:#5f7d99;font-size:12px;z-index:9999;pointer-events:none;opacity:0.85;';
    var tips = {
      wasd_mouse: '左摇杆移动 · 右摇杆瞄准 · A 开始/确认 · B 返回总库',
      collide: '左摇杆 P1 · A 开火 · 右摇杆 P2 · Y 开火P2 · 1/X 双人 · 2 人机 · B 返回',
      arrows: '方向键/左摇杆移动 · A 确认/喘息 · B 返回总库',
      hook: '按住 A 抛钩收绳 · 松开飞出 · B 返回总库',
      slip: '左摇杆移动 · A 冲刺 · 右摇杆也可当鼠标 · B 返回',
      snake: '右/左摇杆转向 · 按住 A 加速 · B 返回总库',
      refract: '右摇杆移光标 · A 按住拖镜子 · 左右键旋转 · B 返回'
    };
    tip.textContent = tips[mode] || 'B 返回总库';
    function addTip() {
      if (document.body) document.body.appendChild(tip);
      else document.addEventListener('DOMContentLoaded', function () { document.body.appendChild(tip); });
      if (mode === 'wasd_mouse' || mode === 'snake' || mode === 'refract' || mode === 'slip') {
        ensureCursor();
        showCursor(true);
      }
    }
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', addTip);
    else addTip();
  }

  window.__tvBridge = {
    isCatalog: function () { return !!isCatalog; },
    gameId: function () { return gameId; },
    mode: function () { return mode; },
    catalogMove: function (dx, dy) { if (isCatalog) moveFocus(dx | 0, dy | 0); },
    catalogOk: function () { return isCatalog ? activateCard() : false; },
    key: function (code, key, down) { dispatchKey(code, key || code, !!down); },
    setHeld: function (code, key, down) { setHeld(code, key || code, !!down); },
    clearHeld: function () { clearHeld(); },
    mouseMove: function (dx, dy) { moveCursor(dx, dy); },
    mousePress: function (down) { setCursorPress(!!down); },
    tap: function () {
      setCursorPress(true);
      setTimeout(function () { setCursorPress(false); }, 40);
    },
    space: function (down) { setHeld('Space', ' ', !!down); },
    shift: function (down) { setHeld('ShiftLeft', 'Shift', !!down); }
  };
})();
