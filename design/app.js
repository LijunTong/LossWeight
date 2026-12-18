/* 减肥 · 高保真交互原型（HTML/CSS/JS，仅用于体验验证，不是正式 App 实现） */
(function () {
  'use strict';

  // ---------------------------------------------------------------- 基础工具
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const pad2 = (n) => String(n).padStart(2, '0');
  const dateStr = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
  const parseDate = (s) => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d); };
  const addDays = (s, n) => { const d = parseDate(s); d.setDate(d.getDate() + n); return dateStr(d); };
  const diffDays = (a, b) => Math.round((parseDate(a) - parseDate(b)) / 86400000);
  const TODAY = dateStr(new Date());
  const WEEK_FULL = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'];
  const WEEK_SHORT = ['日', '一', '二', '三', '四', '五', '六'];
  const round1 = (x) => Math.round((x + Number.EPSILON) * 10) / 10;
  const roundTo10 = (x) => Math.round(x / 10) * 10;
  const clamp = (x, lo, hi) => Math.max(lo, Math.min(hi, x));
  const fmt1 = (x) => (Math.abs(x - Math.round(x)) < 0.05 ? String(Math.round(x)) : x.toFixed(1));
  const esc = (s) => String(s).replace(/[&<>"']/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));
  const uid = (prefix) => prefix + '_' + Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-3);
  const monthDay = (s) => { const d = parseDate(s); return `${d.getMonth() + 1}月${d.getDate()}日`; };
  const weekdayFull = (s) => WEEK_FULL[parseDate(s).getDay()];
  const shortDate = (s) => { const d = parseDate(s); return `${d.getMonth() + 1}/${d.getDate()}`; };
  const MEAL_LABEL = { breakfast: '早餐', lunch: '午餐', dinner: '晚餐', snack: '加餐' };
  const MEALS = ['breakfast', 'lunch', 'dinner', 'snack'];
  const DEFAULT_MEAL = (() => { const h = new Date().getHours(); return h >= 5 && h < 10 ? 'breakfast' : h >= 10 && h < 15 ? 'lunch' : h >= 15 && h < 21 ? 'dinner' : 'snack'; })();

  // ---------------------------------------------------------------- 线性图标
  const ICON_PATHS = {
    'leaf': '<path d="M5 19c0-8 5-13 14-14 0 9-4 15-11 15H5Z"/><path d="M5 19c3-5 6.5-8 11-10"/>',
    'sprout': '<path d="M12 21v-8"/><path d="M12 13c0-3-2-5-6-5 0 4 2 6 6 5.5Z"/><path d="M12 11c0-3 2-5 6-5 0 4-2 6-6 5.5Z"/>',
    'home': '<path d="M3.5 10.8 12 3.8l8.5 7"/><path d="M5.5 9.5V20h13V9.5"/><path d="M9.8 20v-5.5h4.4V20"/>',
    'book': '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v15H6.5A2.5 2.5 0 0 0 4 20.5v-15Z"/><path d="M4 20.5A2.5 2.5 0 0 1 6.5 18H20v3H6.5A2.5 2.5 0 0 1 4 20.5Z"/><path d="M8.5 7.5h7"/>',
    'plus': '<path d="M12 5v14M5 12h14"/>',
    'minus': '<path d="M5 12h14"/>',
    'chart': '<path d="M4 19V5"/><path d="M4 19h16"/><path d="m7 15 4-4 3 2 4-6"/>',
    'user': '<circle cx="12" cy="8" r="3.5"/><path d="M4.5 20c.8-3.8 3.6-5.8 7.5-5.8s6.7 2 7.5 5.8"/>',
    'back': '<path d="M15 5l-7 7 7 7"/>',
    'arrow-right': '<path d="M5 12h14"/><path d="m13 6 6 6-6 6"/>',
    'chevron-right': '<path d="m9 5 7 7-7 7"/>',
    'search': '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.7-3.7"/>',
    'close': '<path d="m6 6 12 12M18 6 6 18"/>',
    'check': '<path d="m4.5 12.5 5 5L20 6.5"/>',
    'bell': '<path d="M6 17h12l-1.5-2.2V10a4.5 4.5 0 0 0-9 0v4.8L6 17Z"/><path d="M10 20a2.2 2.2 0 0 0 4 0"/>',
    'clock': '<circle cx="12" cy="12" r="8.5"/><path d="M12 7v5l3 2"/>',
    'flame': '<path d="M12 21c4 0 7-2.8 7-6.5 0-2.5-1.3-4.4-3-5.8-.4 1.8-1.3 2.7-2.3 3.1.2-3.3-1.5-6-4.2-8.3.1 3.2-1.5 4.8-3.2 7.2-.7 1.1-1.3 2.4-1.3 4C5 18.1 8 21 12 21Z"/>',
    'bowl': '<path d="M3.5 11h17c-.4 5-3.8 8-8.5 8s-8.1-3-8.5-8Z"/><path d="M8 7.5c0-1.5 1-2.2 1-3.5M12 7.5c0-1.5 1-2.2 1-3.5M16 7.5c0-1.5 1-2.2 1-3.5"/>',
    'scale': '<rect x="3.5" y="4" width="17" height="16" rx="4"/><path d="M8 9.5a5 5 0 0 1 8 0"/><path d="M12 10.5v3.2"/><circle cx="12" cy="14.5" r="1.4" fill="currentColor" stroke="none"/>',
    'activity': '<path d="M3 12.5h4l2.2-6.5 4.2 13 2.3-6.5H21"/>',
    'drop': '<path d="M12 3.5c3.2 4 6 7 6 10.3a6 6 0 0 1-12 0c0-3.3 2.8-6.3 6-10.3Z"/>',
    'steps': '<path d="M9.2 13.8c-2 1.2-4 2.7-4 5 0 1.6.9 2.7 2.4 2.7 1.5 0 2.5-.9 2.5-2.4 0-2-.9-3.4-.9-5.3ZM15.2 8.8c2 1.2 4 2.7 4 5 0 1.6-.9 2.7-2.4 2.7-1.5 0-2.5-.9-2.5-2.4 0-2 .9-3.4.9-5.3Z"/><path d="M7.6 12.6c-1.3-3.4-1.2-6.2.2-8.1 1-1.4 2.4-1.6 3.2-.7.9 1 .6 3-.1 4.8-.6 1.5-1.4 2.5-1.4 4M16.4 8.8c1.3 2.5 1.6 4.8.8 7.2M18 7.2c.7-2.5.5-4.4-.6-5.6-1-1-2.4-.8-3.1.2-.8 1.1-.4 2.9.3 4.3.6 1.2 1.2 1.9 1.2 3.2"/>',
    'shield': '<path d="M12 3.2 4.8 6v5.6c0 4.2 2.8 7.4 7.2 9.2 4.4-1.8 7.2-5 7.2-9.2V6L12 3.2Z"/><path d="m8.8 12 2.2 2.2 4.2-4.4"/>',
    'lock': '<rect x="5" y="10" width="14" height="10.5" rx="3"/><path d="M8.5 10V7.5a3.5 3.5 0 0 1 7 0V10"/><circle cx="12" cy="15" r="1.2" fill="currentColor" stroke="none"/>',
    'star': '<path d="m12 3.5 2.6 5.3 5.9.8-4.3 4.1 1 5.8-5.2-2.8-5.2 2.8 1-5.8-4.3-4.1 5.9-.8L12 3.5Z"/>',
    'heart': '<path d="M12 20.3S4 15.5 4 9.4A4.2 4.2 0 0 1 12 7a4.2 4.2 0 0 1 8 2.4c0 6.1-8 10.9-8 10.9Z"/>',
    'trash': '<path d="M4.5 7h15M9 7V4.8h6V7M6.8 7l.8 12.2h8.8L17.2 7M10 10.5v5.5M14 10.5v5.5"/>',
    'download': '<path d="M12 4v11"/><path d="m7.5 10.5 4.5 4.5 4.5-4.5"/><path d="M5 19.5h14"/>',
    'upload': '<path d="M12 15V4"/><path d="m7.5 8.5 4.5-4.5 4.5 4.5"/><path d="M5 19.5h14"/>',
    'edit': '<path d="M4 20h4L19.2 8.8a2.1 2.1 0 0 0-3-3L5 17v3Z"/><path d="m14.5 7.5 3 3"/>',
    'refresh': '<path d="M20 11a8 8 0 0 0-14-4.5L4 8.5"/><path d="M4 4v4.5h4.5"/><path d="M4 13a8 8 0 0 0 14 4.5l2-2"/><path d="M20 20v-4.5h-4.5"/>',
    'info': '<circle cx="12" cy="12" r="9"/><path d="M12 11v6"/><circle cx="12" cy="7.5" r="1" fill="currentColor" stroke="none"/>',
    'sun': '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M18.7 5.3l-1.4 1.4M6.7 17.3l-1.4 1.4"/>',
    'sparkles': '<path d="m12 3 1.6 4.4L18 9l-4.4 1.6L12 15l-1.6-4.4L6 9l4.4-1.6L12 3Z"/><path d="m19 15 .8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8L19 15Z"/>',
    'trend-down': '<path d="m4 7 6 6 3.5-3.5L20 16"/><path d="M20 10v6h-6"/>',
    'trend-up': '<path d="m4 17 6-6 3.5 3.5L20 8"/><path d="M20 14V8h-6"/>',
    'utensils': '<path d="M7 3v7a2.5 2.5 0 0 0 5 0V3M9.5 3v18M17 3c-1.7 1.8-2.2 4.6-1.2 6.5H17V21"/>',
    'more': '<circle cx="5" cy="12" r="1.5" fill="currentColor" stroke="none"/><circle cx="12" cy="12" r="1.5" fill="currentColor" stroke="none"/><circle cx="19" cy="12" r="1.5" fill="currentColor" stroke="none"/>',
    'play': '<path d="M8 5.5v13l10.5-6.5L8 5.5Z"/>'
  };
  function icon(name, cls = '') {
    return `<svg class="${cls}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICON_PATHS[name] || ''}</svg>`;
  }
  function brandMarkMarkup() {
    return `<svg class="brand-mark" viewBox="0 0 32 32" fill="none" aria-hidden="true"><circle cx="16" cy="16" r="15" fill="#1F5D4B"/><path d="M9 20.5c0-5.2 3.5-8.7 11-9.3-.2 6-2.8 10-8.2 10H9Z" fill="#D8E8AB"/><path d="M9.5 20.2c2.5-3.4 5.2-5.6 9-7.2" stroke="#1F5D4B" stroke-width="1.6" stroke-linecap="round"/></svg>`;
  }
  function statusbar() {
    const now = new Date();
    return `<div class="statusbar" aria-hidden="true">
      <span class="sb-time">${pad2(now.getHours())}:${pad2(now.getMinutes())}</span>
      <span class="sb-icons">
        <svg viewBox="0 0 18 12" fill="currentColor"><rect x="0" y="8" width="3" height="4" rx="1"/><rect x="5" y="6" width="3" height="6" rx="1"/><rect x="10" y="3.5" width="3" height="8.5" rx="1"/><rect x="15" y="1" width="3" height="11" rx="1"/></svg>
        <svg viewBox="0 0 17 12" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><path d="M1.5 4.5c4-3.7 10-3.7 14 0M4 7.2c2.6-2.3 6.4-2.3 9 0M6.8 9.8c1-.8 2.4-.8 3.4 0"/><circle cx="8.5" cy="11" r="0.8" fill="currentColor" stroke="none"/></svg>
        <svg viewBox="0 0 27 13" fill="none"><rect x="0.7" y="0.7" width="22.5" height="11.6" rx="3.3" stroke="currentColor" stroke-width="1.2"/><rect x="2.6" y="2.6" width="16.5" height="7.8" rx="1.7" fill="currentColor"/><path d="M25 4.5v4c1.1-.3 1.5-1 1.5-2s-.4-1.7-1.5-2Z" fill="currentColor"/></svg>
      </span>
    </div>`;
  }
  function bottomNav(active) {
    const item = (id, label, href, ic) => `<a class="nav-item ${active === id ? 'active' : ''}" href="${href}" ${active === id ? 'aria-current="page"' : ''}>${icon(ic)}<span>${label}</span><i class="nav-dot"></i></a>`;
    return `<nav class="bottom-nav" aria-label="主导航">
      ${item('today', '今日', 'today.html', 'home')}
      ${item('diary', '饮食', 'diary.html', 'book')}
      <div class="nav-add"><a class="fab" href="search.html" aria-label="添加饮食">${icon('plus')}</a></div>
      ${item('trend', '趋势', 'weight.html', 'chart')}
      ${item('me', '我的', 'settings.html', 'user')}
    </nav>`;
  }
  function topbar(opts) {
    const { kicker = '', title = '', sub = false, back = null, right = '' } = opts;
    return `<header class="topbar ${sub ? 'sub' : ''}">
      ${back !== null ? `<button class="icon-btn ghost" data-action="go" data-page="${back}" aria-label="返回">${icon('back')}</button>` : ''}
      <div class="tb-copy"><div class="tb-kicker">${kicker}</div><h1>${title}</h1></div>
      ${right}
    </header>`;
  }

  // ---------------------------------------------------------------- 食物库（原型示例，待正式营养数据替换）
  const CATEGORIES = { all: '全部', grain: '主食', protein: '蛋白', vegetable: '蔬菜', fruit: '水果', dairy: '乳品', drink: '饮品', dish: '菜肴', snack: '零食' };
  const FOODS = [
    { id: 'oats', name: '燕麦片', alias: '燕麦 麦片 oats', cat: 'grain', tile: '谷', kcal: 377, p: 13.2, f: 6.7, c: 60.0, portions: [{ label: '1 份', grams: 40 }], defaultGrams: 40 },
    { id: 'rice_cooked', name: '糙米饭', alias: '糙米 杂粮饭', cat: 'grain', tile: '谷', kcal: 111, p: 2.6, f: 0.9, c: 23.0, portions: [{ label: '半碗', grams: 100 }, { label: '1 小碗', grams: 150 }, { label: '1 大碗', grams: 200 }], defaultGrams: 150 },
    { id: 'rice_white', name: '白米饭', alias: '白米 大米饭', cat: 'grain', tile: '谷', kcal: 116, p: 2.6, f: 0.3, c: 25.9, portions: [{ label: '半碗', grams: 100 }, { label: '1 小碗', grams: 150 }, { label: '1 大碗', grams: 200 }], defaultGrams: 150 },
    { id: 'sweet_potato', name: '蒸红薯', alias: '红薯 地瓜 番薯', cat: 'grain', tile: '薯', kcal: 86, p: 1.6, f: 0.1, c: 20.1, portions: [{ label: '1 小个', grams: 150 }, { label: '1 大个', grams: 250 }], defaultGrams: 150 },
    { id: 'corn', name: '甜玉米', alias: '玉米 玉米棒', cat: 'grain', tile: '谷', kcal: 112, p: 4.0, f: 1.2, c: 22.8, portions: [{ label: '半根', grams: 100 }, { label: '1 根', grams: 200 }], defaultGrams: 200 },
    { id: 'wholewheat_bread', name: '全麦面包', alias: '全麦吐司 面包', cat: 'grain', tile: '谷', kcal: 246, p: 9.0, f: 3.0, c: 45.0, portions: [{ label: '1 片', grams: 40 }, { label: '2 片', grams: 80 }], defaultGrams: 40 },
    { id: 'chicken_breast', name: '香煎鸡胸肉', alias: '鸡胸 鸡胸肉 鸡肉', cat: 'protein', tile: '鸡', kcal: 165, p: 31.0, f: 3.6, c: 0, portions: [{ label: '半块', grams: 60 }, { label: '1 块', grams: 120 }], defaultGrams: 120 },
    { id: 'egg', name: '水煮蛋', alias: '鸡蛋 蛋 煮蛋', cat: 'protein', tile: '蛋', kcal: 144, p: 13.3, f: 8.8, c: 2.8, portions: [{ label: '1 个', grams: 50 }, { label: '2 个', grams: 100 }], defaultGrams: 50 },
    { id: 'shrimp', name: '白灼虾仁', alias: '虾 虾仁 大虾', cat: 'protein', tile: '虾', kcal: 99, p: 20.8, f: 1.0, c: 0, portions: [{ label: '1 小份', grams: 80 }, { label: '1 份', grams: 120 }], defaultGrams: 100 },
    { id: 'salmon', name: '三文鱼', alias: '鲑鱼 煎三文鱼', cat: 'protein', tile: '鱼', kcal: 208, p: 20.0, f: 13.0, c: 0, portions: [{ label: '1 小块', grams: 100 }, { label: '1 块', grams: 150 }], defaultGrams: 100 },
    { id: 'tofu', name: '北豆腐', alias: '豆腐 老豆腐', cat: 'protein', tile: '豆', kcal: 116, p: 12.2, f: 7.2, c: 2.0, portions: [{ label: '1 小块', grams: 100 }, { label: '半盒', grams: 150 }], defaultGrams: 100 },
    { id: 'beef', name: '瘦牛肉', alias: '牛肉 牛腱', cat: 'protein', tile: '牛', kcal: 143, p: 22.0, f: 5.8, c: 0, portions: [{ label: '1 小份', grams: 80 }, { label: '1 份', grams: 120 }], defaultGrams: 100 },
    { id: 'milk', name: '纯牛奶', alias: '牛奶 鲜奶', cat: 'dairy', tile: '奶', kcal: 61, p: 3.2, f: 3.4, c: 4.8, portions: [{ label: '1 杯', grams: 200 }, { label: '1 盒', grams: 250 }], defaultGrams: 250 },
    { id: 'yogurt', name: '无糖酸奶', alias: '酸奶 原味酸奶', cat: 'dairy', tile: '酪', kcal: 63, p: 3.8, f: 3.2, c: 4.8, portions: [{ label: '1 小杯', grams: 120 }, { label: '1 杯', grams: 200 }], defaultGrams: 120 },
    { id: 'broccoli', name: '清炒西兰花', alias: '西兰花 西蓝花', cat: 'vegetable', tile: '蔬', kcal: 45, p: 3.0, f: 1.8, c: 4.2, portions: [{ label: '1 小份', grams: 100 }, { label: '1 份', grams: 150 }], defaultGrams: 150 },
    { id: 'spinach', name: '蒜蓉菠菜', alias: '菠菜 青菜', cat: 'vegetable', tile: '菜', kcal: 55, p: 2.6, f: 2.5, c: 5.5, portions: [{ label: '1 份', grams: 150 }], defaultGrams: 150 },
    { id: 'tomato', name: '番茄', alias: '西红柿', cat: 'vegetable', tile: '茄', kcal: 18, p: 0.9, f: 0.2, c: 3.9, portions: [{ label: '1 个', grams: 150 }], defaultGrams: 150 },
    { id: 'cucumber', name: '黄瓜', alias: '青瓜', cat: 'vegetable', tile: '瓜', kcal: 16, p: 0.8, f: 0.2, c: 2.9, portions: [{ label: '半根', grams: 100 }, { label: '1 根', grams: 200 }], defaultGrams: 100 },
    { id: 'mushroom', name: '口蘑', alias: '蘑菇 鲜蘑', cat: 'vegetable', tile: '菌', kcal: 22, p: 3.1, f: 0.3, c: 2.0, portions: [{ label: '1 份', grams: 100 }], defaultGrams: 100 },
    { id: 'carrot', name: '胡萝卜', alias: '红萝卜', cat: 'vegetable', tile: '萝', kcal: 39, p: 1.0, f: 0.2, c: 8.8, portions: [{ label: '1 根', grams: 100 }], defaultGrams: 100 },
    { id: 'apple', name: '苹果', alias: '红富士 苹果', cat: 'fruit', tile: '果', kcal: 53, p: 0.4, f: 0.2, c: 13.7, portions: [{ label: '半个', grams: 90 }, { label: '1 个', grams: 180 }], defaultGrams: 180 },
    { id: 'kiwi', name: '猕猴桃', alias: '奇异果', cat: 'fruit', tile: '果', kcal: 61, p: 1.1, f: 0.5, c: 14.5, portions: [{ label: '1 个', grams: 80 }, { label: '2 个', grams: 160 }], defaultGrams: 80 },
    { id: 'banana', name: '香蕉', alias: '蕉', cat: 'fruit', tile: '果', kcal: 93, p: 1.4, f: 0.2, c: 22.0, portions: [{ label: '半根', grams: 60 }, { label: '1 根', grams: 120 }], defaultGrams: 120 },
    { id: 'blueberry', name: '蓝莓', alias: '莓果', cat: 'fruit', tile: '莓', kcal: 57, p: 0.7, f: 0.3, c: 14.5, portions: [{ label: '1 小盒', grams: 100 }], defaultGrams: 100 },
    { id: 'orange', name: '橙子', alias: '脐橙 甜橙', cat: 'fruit', tile: '橙', kcal: 48, p: 0.8, f: 0.2, c: 11.1, portions: [{ label: '1 个', grams: 180 }], defaultGrams: 180 },
    { id: 'avocado', name: '牛油果', alias: '鳄梨', cat: 'fruit', tile: '果', kcal: 171, p: 2.0, f: 15.0, c: 8.0, portions: [{ label: '半个', grams: 70 }, { label: '1 个', grams: 140 }], defaultGrams: 70 },
    { id: 'soy_milk', name: '无糖豆浆', alias: '豆浆 豆奶', cat: 'drink', tile: '浆', kcal: 33, p: 3.0, f: 1.6, c: 1.5, portions: [{ label: '1 杯', grams: 300 }], defaultGrams: 300 },
    { id: 'latte', name: '拿铁咖啡', alias: '咖啡 拿铁', cat: 'drink', tile: '咖', kcal: 42, p: 2.3, f: 2.1, c: 3.4, portions: [{ label: '1 杯', grams: 350 }], defaultGrams: 350 },
    { id: 'nuts', name: '每日坚果', alias: '坚果 混合坚果', cat: 'snack', tile: '仁', kcal: 607, p: 20.0, f: 53.0, c: 20.0, portions: [{ label: '1 小包', grams: 25 }], defaultGrams: 25 },
    { id: 'dark_chocolate', name: '黑巧克力', alias: '巧克力 黑巧', cat: 'snack', tile: '巧', kcal: 598, p: 7.8, f: 42.6, c: 45.9, portions: [{ label: '1 小块', grams: 10 }], defaultGrams: 10 },
    { id: 'salad', name: '鸡胸蔬菜沙拉', alias: '沙拉 轻食', cat: 'dish', tile: '沙', kcal: 92, p: 10.2, f: 3.6, c: 5.3, portions: [{ label: '1 份', grams: 280 }], defaultGrams: 280 },
    { id: 'tomato_egg', name: '番茄炒蛋', alias: '西红柿炒鸡蛋', cat: 'dish', tile: '菜', kcal: 110, p: 6.5, f: 7.2, c: 4.5, portions: [{ label: '1 小份', grams: 150 }, { label: '1 份', grams: 200 }], defaultGrams: 200 },
    { id: 'dumpling', name: '猪肉白菜水饺', alias: '饺子 水饺', cat: 'dish', tile: '饺', kcal: 218, p: 11.0, f: 11.0, c: 19.0, portions: [{ label: '半份 5 个', grams: 100 }, { label: '1 份 10 个', grams: 200 }], defaultGrams: 200 },
    { id: 'noodles', name: '番茄鸡蛋面', alias: '面条 汤面', cat: 'dish', tile: '面', kcal: 108, p: 5.2, f: 3.0, c: 15.5, portions: [{ label: '1 小碗', grams: 250 }, { label: '1 碗', grams: 350 }], defaultGrams: 350 },
    { id: 'milk_tea', name: '少糖奶茶', alias: '奶茶 珍珠奶茶', cat: 'drink', tile: '茶', kcal: 72, p: 1.2, f: 2.0, c: 12.5, portions: [{ label: '中杯', grams: 450 }], defaultGrams: 450 },
    { id: 'rice_ball', name: '饭团', alias: '三角饭团 紫菜包饭', cat: 'dish', tile: '团', kcal: 158, p: 4.2, f: 2.0, c: 30.0, portions: [{ label: '1 个', grams: 120 }], defaultGrams: 120 },
    { id: 'edamame', name: '盐水毛豆', alias: '毛豆', cat: 'vegetable', tile: '豆', kcal: 121, p: 11.9, f: 5.2, c: 8.9, portions: [{ label: '1 小碟', grams: 100 }], defaultGrams: 100 }
  ];
  const FOOD_MAP = Object.fromEntries(FOODS.map((f) => [f.id, f]));
  const FAVORITES = ['oats', 'milk', 'egg', 'chicken_breast', 'rice_cooked', 'broccoli', 'apple'];

  const EXERCISES = [
    { id: 'walk', name: '饭后快走', met: 4.3, tile: '走' },
    { id: 'jog', name: '慢跑', met: 7.0, tile: '跑' },
    { id: 'cycle', name: '骑行', met: 6.8, tile: '骑' },
    { id: 'rope', name: '跳绳', met: 11.0, tile: '绳' },
    { id: 'strength', name: '力量训练', met: 5.0, tile: '力' },
    { id: 'yoga', name: '瑜伽', met: 2.5, tile: '瑜' },
    { id: 'swim', name: '游泳', met: 6.0, tile: '泳' }
  ];
  const EXERCISE_MAP = Object.fromEntries(EXERCISES.map((x) => [x.id, x]));
  const REMINDERS = {
    breakfast: { label: '早餐提醒', sub: '给清晨留一点从容', icon: 'sun' },
    lunch: { label: '午餐提醒', sub: '别忘了好好吃午饭', icon: 'bowl' },
    dinner: { label: '晚餐提醒', sub: '早点收尾，不拖到深夜', icon: 'utensils' },
    weight: { label: '称重提醒', sub: '起床后，轻轻称一称', icon: 'scale' },
    weekly: { label: '周回顾提醒', sub: '看一眼这一周的节奏', icon: 'book' }
  };
  const DEFAULT_PROFILE = { sex: 'female', age: 30, height: 165, weight: 62, goal: 59, activity: 'light' };
  const ACTIVITIES = [
    { id: 'sedentary', name: '久坐少动', sub: '办公室为主 · ×1.2', factor: 1.2 },
    { id: 'light', name: '轻度活动', sub: '每周 1–3 次轻运动 · ×1.375', factor: 1.375 },
    { id: 'moderate', name: '中度活动', sub: '每周 3–5 次运动 · ×1.55', factor: 1.55 },
    { id: 'high', name: '高度活跃', sub: '每周 6–7 次运动 · ×1.725', factor: 1.725 }
  ];
  const SCREEN_QUESTIONS = [
    { key: 'age', text: '你未满 18 岁，或已满 65 岁吗？', hit: '年龄未满 18 岁或已满 65 岁' },
    { key: 'pregnant', text: '你正处于孕期、哺乳期或备孕期吗？', hit: '孕期、哺乳期或备孕期' },
    { key: 'eating', text: '有进食障碍病史，或最近对吃饭、体重感到很困扰吗？', hit: '进食障碍病史或近期进食困扰' },
    { key: 'disease', text: '有需要专业饮食管理的疾病吗？', short: '需要专业饮食管理的疾病（如未控制糖尿病、肾病、肝病等）', hit: '需要专业饮食管理的疾病' },
    { key: 'meds', text: '正在服用明显影响食欲或体重的药物吗？', hit: '正在服用影响食欲或体重的药物' }
  ];

  // ---------------------------------------------------------------- 规则引擎（原型与正式实现保持同一组公式）
  function computePlan(profile) {
    const age = Number(profile.age), height = Number(profile.height), weight = Number(profile.weight), goal = Number(profile.goal);
    if (![age, height, weight, goal].every(Number.isFinite)) return { ok: false, message: '请先把身高、体重等信息填写完整。' };
    if (age < 18 || age >= 65) return { ok: false, message: '「减肥」目前只为 18–64 岁的成年人提供减脂计划。' };
    if (height < 120 || height > 230) return { ok: false, message: '身高看起来不太对，请填写 120–230 厘米之间的数值。' };
    if (weight < 35 || weight > 250) return { ok: false, message: '体重看起来不太对，请填写 35–250 公斤之间的数值。' };
    if (goal > 250 || goal < 30) return { ok: false, message: '目标体重看起来不太对，请填写 30–250 公斤之间的数值。' };
    if (goal >= weight) return { ok: false, message: '目标体重需要低于当前体重，「减肥」目前只支持减脂计划。' };
    const male = profile.sex === 'male';
    const factor = ({ sedentary: 1.2, light: 1.375, moderate: 1.55, high: 1.725 })[profile.activity] || 1.375;
    const bmr = 10 * weight + 6.25 * height - 5 * age + (male ? 5 : -161);
    const tdee = bmr * factor;
    const floor = male ? 1500 : 1200;
    const d0 = tdee * 0.15;
    const d = Math.min(Math.max(d0, 300), 500);
    const target = Math.max(floor, roundTo10(tdee - d));
    const deficit = tdee - target;
    if (deficit < 150) return { ok: false, message: '你的日常能量需求较低，安全缺口不足 150 千卡，暂不适合生成减脂计划。建议咨询营养专业人士。' };
    const minGoal = Math.max(18.5 * Math.pow(height / 100, 2), weight * 0.9, weight - 6);
    if (goal < minGoal - 0.0001) return { ok: false, message: `按 12 周的安全速度，目标体重不宜低于 ${minGoal.toFixed(1)} 公斤。` };
    const protein = Math.round(1.4 * goal);
    const fat = Math.round(target * 0.25 / 9);
    const carbs = Math.round((target - protein * 4 - fat * 9) / 4);
    if (carbs < 0) return { ok: false, message: '当前目标下宏量营养素无法合理分配，请咨询营养专业人士。' };
    return {
      ok: true, kcal: target, protein, fat, carbs, goal: Number(goal.toFixed(1)),
      bmr: round1(bmr), tdee: round1(tdee), deficit: Math.round(deficit),
      predictedWeeklyKg: round2(deficit * 7 / 7700), formulaVersion: 'energy-v1', sexAssumed: profile.sex !== 'male' && profile.sex !== 'female'
    };
  }
  const round2 = (x) => Math.round((x + Number.EPSILON) * 100) / 100;
  function macrosFor(kcal, goalWeight) {
    const protein = Math.round(1.4 * goalWeight);
    const fat = Math.round(kcal * 0.25 / 9);
    const carbs = Math.round((kcal - protein * 4 - fat * 9) / 4);
    return { kcal, protein, fat, carbs };
  }
  function calcEntry(food, grams) {
    return {
      kcal: Math.round(food.kcal * grams / 100),
      p: round1(food.p * grams / 100),
      f: round1(food.f * grams / 100),
      c: round1(food.c * grams / 100)
    };
  }
  function targetsOn(s, day) {
    const plan = s.plan;
    if (!plan) return null;
    if (plan.effectiveDay && day < plan.effectiveDay && plan.previous) return plan.previous;
    return { kcal: plan.kcal, protein: plan.protein, fat: plan.fat, carbs: plan.carbs };
  }

  // ---------------------------------------------------------------- 状态与种子
  const STORE_KEY = 'loseweight_proto_v1';
  let memoryFallback = null;
  function loadRaw() {
    try { const raw = localStorage.getItem(STORE_KEY); return raw ? JSON.parse(raw) : null; } catch (e) { return memoryFallback; }
  }
  function saveState() {
    try { localStorage.setItem(STORE_KEY, JSON.stringify(state)); } catch (e) { memoryFallback = JSON.parse(JSON.stringify(state)); }
  }
  function blankState() {
    return {
      v: 1, onboarded: false, consent: false, manualOnly: false,
      screening: { answers: { age: false, pregnant: false, eating: false, disease: false, meds: false }, blocked: false, completed: false },
      profile: { ...DEFAULT_PROFILE }, plan: null, logs: [], weights: [], exercises: [],
      steps: {}, water: {}, favorites: [...FAVORITES], customFoods: [],
      reminders: {
        breakfast: { on: true, time: '07:30' }, lunch: { on: false, time: '12:15' },
        dinner: { on: true, time: '18:30' }, weight: { on: true, time: '07:15' }, weekly: { on: true, time: '20:00' }
      },
      review: { plateauWatch: false, declined: false, accepted: false }
    };
  }
  function seedLog(day, meal, foodId, grams, logs) {
    const food = FOOD_MAP[foodId]; const n = calcEntry(food, grams);
    logs.push({ id: uid('e'), day, meal, foodId, name: food.name, grams, portionLabel: '', ...n, at: Date.now() - logs.length * 1000 });
  }
  function seedState() {
    const s = blankState();
    s.onboarded = true; s.consent = true;
    s.screening.completed = true;
    const plan = computePlan(DEFAULT_PROFILE);
    s.plan = { ...plan, id: uid('plan'), startDay: addDays(TODAY, -13), effectiveDay: TODAY, previous: null };
    // 今日的三餐示例
    seedLog(TODAY, 'breakfast', 'oats', 40, s.logs);
    seedLog(TODAY, 'breakfast', 'milk', 250, s.logs);
    seedLog(TODAY, 'breakfast', 'egg', 50, s.logs);
    seedLog(TODAY, 'breakfast', 'kiwi', 80, s.logs);
    seedLog(TODAY, 'lunch', 'rice_cooked', 150, s.logs);
    seedLog(TODAY, 'lunch', 'chicken_breast', 120, s.logs);
    seedLog(TODAY, 'lunch', 'broccoli', 150, s.logs);
    // 过去 13 天的记录（仅用于周回顾/趋势演示）
    for (let i = 1; i <= 13; i++) {
      const day = addDays(TODAY, -i);
      seedLog(day, 'breakfast', 'oats', 40, s.logs);
      seedLog(day, 'breakfast', 'milk', 250, s.logs);
      seedLog(day, 'breakfast', 'egg', 50, s.logs);
      seedLog(day, 'lunch', 'rice_cooked', 150, s.logs);
      seedLog(day, 'lunch', 'chicken_breast', 120, s.logs);
      seedLog(day, 'lunch', 'broccoli', 150, s.logs);
      seedLog(day, 'snack', 'apple', 180, s.logs);
      seedLog(day, 'snack', 'yogurt', 120, s.logs);
    }
    // 称重记录：前 6 周缓慢下降，近两周放缓（用于平台期演示）
    const weightsSpec = [
      [-40, 63.0], [-37, 62.8], [-34, 62.5], [-31, 62.2], [-28, 62.0], [-25, 61.7],
      [-22, 61.6], [-19, 61.9], [-17, 61.4], [-15, 61.8],
      [-13, 61.85], [-11, 61.72], [-9, 61.88], [-8, 61.75],
      [-5, 61.65], [-3, 61.78], [-1, 61.66], [0, 61.7]
    ];
    s.weights = weightsSpec.map(([off, kg], idx) => ({ id: uid('w'), day: addDays(TODAY, off), kg, at: Date.now() - idx * 200000 }));
    const walk = EXERCISE_MAP.walk;
    s.exercises = [
      { id: uid('x'), day: TODAY, type: 'walk', name: walk.name, minutes: 30, met: walk.met, kcal: Math.round(walk.met * 3.5 * 61.7 / 200 * 30), isStrength: false },
      { id: uid('x'), day: addDays(TODAY, -2), type: 'yoga', name: '瑜伽', minutes: 25, met: 2.5, kcal: Math.round(2.5 * 3.5 * 61.7 / 200 * 25), isStrength: false }
    ];
    s.steps = { [TODAY]: 6420, [addDays(TODAY, -1)]: 5180, [addDays(TODAY, -2)]: 8230 };
    s.water = { [TODAY]: 1000 };
    s.review = { plateauWatch: true, declined: false, accepted: false };
    return s;
  }
  const stored = loadRaw();
  const isWelcome = document.body.dataset.screen === 'welcome';
  let state = stored && stored.v === 1 ? Object.assign(blankState(), stored) : (isWelcome ? blankState() : seedState());
  if (!stored) saveState();
  const ui = {
    screen: document.body.dataset.screen, day: TODAY, trendDays: 30, searchQuery: '', searchCat: 'all',
    searchMeal: DEFAULT_MEAL, portion: null, exerciseForm: null, reminderKey: null, from: 'diary', addDay: TODAY,
    pendingImport: null, dialogConfirm: null, profileDraft: null
  };
  const params = new URLSearchParams(location.search);
  if (params.get('day')) ui.day = params.get('day');
  if (params.get('meal') && MEAL_LABEL[params.get('meal')]) { ui.searchMeal = params.get('meal'); }
  if (params.get('from')) ui.from = params.get('from');
  ui.addDay = params.get('day') || TODAY;

  function logsOn(day) { return state.logs.filter((l) => l.day === day); }
  function dayTotals(day) {
    const entries = logsOn(day);
    return entries.reduce((a, l) => { a.kcal += l.kcal; a.p = round1(a.p + l.p); a.f = round1(a.f + l.f); a.c = round1(a.c + l.c); return a; }, { kcal: 0, p: 0, f: 0, c: 0 });
  }
  function mainMealsCount(entries) { return ['breakfast', 'lunch', 'dinner'].filter((m) => entries.some((e) => e.meal === m)).length; }
  function isEffectiveDay(day) {
    const entries = logsOn(day); const t = targetsOn(state, day);
    if (!t || mainMealsCount(entries) < 2) return false;
    return entries.reduce((n, l) => n + l.kcal, 0) >= t.kcal * 0.6;
  }
  function sortedWeights() { return state.weights.slice().sort((a, b) => a.day.localeCompare(b.day)); }
  function latestWeight() { const w = sortedWeights(); return w.length ? w[w.length - 1] : null; }
  function meanOfWindow(endDay, s = state, len = 7) {
    const start = addDays(endDay, -(len - 1));
    const vals = s.weights.filter((w) => w.day >= start && w.day <= endDay).map((w) => w.kg);
    return { mean: vals.length ? vals.reduce((a, b) => a + b, 0) / vals.length : null, count: vals.length, start, end: endDay };
  }
  function weeklyEvidence(s = state) {
    const recent = meanOfWindow(TODAY, s, 7), prior = meanOfWindow(addDays(TODAY, -7), s, 7);
    const valid = recent.mean != null && prior.mean != null && recent.mean > 0;
    return {
      recent, prior,
      changeKg: valid ? round2(recent.mean - prior.mean) : null,
      changePct: valid ? (recent.mean - prior.mean) / prior.mean * 100 : null
    };
  }
  function bmiInfo(s = state) {
    const w = latestWeight();
    if (!w) return null;
    const bmi = w.kg / Math.pow(s.profile.height / 100, 2);
    return { bmi: round1(bmi), weight: w.kg };
  }

  // ---------------------------------------------------------------- 周回顾规则（PRD §5.4 原型实现）
  function computeReview(s = state) {
    const ev = { effectiveDays: 0, effectiveWindow: 14, proteinDays: 0, readingsRecent: 0, readingsPrior: 0, recentMean: null, priorMean: null, changeKg: null, changePct: null, exerciseMinutes: 0 };
    for (let i = 0; i < 14; i++) { const day = addDays(TODAY, -i); if (isEffectiveDay(day)) ev.effectiveDays++; const t = targetsOn(s, day); if (t) { const d = dayTotals(day); if (d.p >= t.protein) ev.proteinDays++; } }
    ev.exerciseMinutes = s.exercises.filter((x) => x.day >= addDays(TODAY, -13) && x.day <= TODAY).reduce((n, x) => n + x.minutes, 0);
    if (s.manualOnly || !s.plan) return { mode: 'manual', ev };
    const w = weeklyEvidence(s);
    ev.recentMean = w.recent.mean; ev.priorMean = w.prior.mean; ev.readingsRecent = w.recent.count; ev.readingsPrior = w.prior.count; ev.changeKg = w.changeKg; ev.changePct = w.changePct;
    if (s.review && s.review.accepted) return { mode: 'accepted', ev };
    if (s.review && s.review.declined) return { mode: 'declined', ev };
    const floor = s.profile.sex === 'male' ? 1500 : 1200;
    const proteinGood = ev.proteinDays >= Math.ceil(ev.effectiveDays * 0.7) && ev.effectiveDays >= 7;
    const base = { ev, floor, proteinGood, weekly: w };
    if (ev.effectiveDays < 7 || w.recent.count < 3 || w.prior.count < 3 || w.changePct == null) return { ...base, mode: 'insufficient' };
    const bmi = bmiInfo(s);
    if (bmi && bmi.bmi < 18.5) return { ...base, mode: 'underweight' };
    const pct = w.changePct;
    if (pct < -1.0) {
      if (s.review.fastWatch) return { ...base, mode: 'increase', delta: 100, newKcal: s.plan.kcal + 100, newMacros: macrosFor(s.plan.kcal + 100, s.profile.goal) };
      return { ...base, mode: 'watch_fast' };
    }
    if (pct >= -0.2) {
      if (!s.review.plateauWatch) return { ...base, mode: 'watch_plateau' };
      if (!proteinGood) return { ...base, mode: 'protein_first' };
      const newKcal = s.plan.kcal - 100;
      if (newKcal >= floor) return { ...base, mode: 'plateau', delta: -100, newKcal, newMacros: macrosFor(newKcal, s.profile.goal) };
      return { ...base, mode: 'plateau_activity', alternative: '每天多走约 1500 步，或每周增加 2 次 20–30 分钟快走' };
    }
    return { ...base, mode: 'on_track' };
  }
  function reviewMini(s = state) {
    const r = computeReview(s);
    const map = {
      plateau: ['平台期？先看一眼', '有 1 条温和的调整建议'], plateau_activity: ['平台期？先看一眼', '不减少餐盘，先加一点活动'],
      watch_plateau: ['先观察这一周', '不急着改热量目标'], watch_fast: ['再观察一下', '体重变化有点快'],
      increase: ['掉得有点快', '建议把餐盘加回 100 千卡'], on_track: ['节奏刚刚好', '本周平稳，继续保持'], insufficient: ['再给数据一点时间', '记录还不够，本周不调整'],
      protein_first: ['先把蛋白质吃够', '平台期先不急着减热量'], underweight: ['体重偏轻了', '请先停下来，咨询专业人士'], manual: ['记录本身就有意义', '记录模式不提供热量调整'],
      accepted: ['新计划，明天开始', '今天仍按原目标'], declined: ['按自己的节奏来', '下一次评估在 14 天后']
    };
    return map[r.mode] || map.insufficient;
  }

  // ---------------------------------------------------------------- 插画与页面模板
  function heroArt() {
    return `<div class="hero-art" aria-hidden="true">
      <svg viewBox="0 0 360 316" fill="none">
        <defs>
          <radialGradient id="sunG" cx="38%" cy="32%" r="78%"><stop offset="0" stop-color="#fde4c3"/><stop offset="0.62" stop-color="#f4bd98"/><stop offset="1" stop-color="#ee9d76"/></radialGradient>
          <linearGradient id="bowlG" x1="120" y1="186" x2="228" y2="284" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#fffef8"/><stop offset="0.6" stop-color="#f4efe0"/><stop offset="1" stop-color="#dcd2bd"/></linearGradient>
          <radialGradient id="foodG" cx="42%" cy="34%" r="75%"><stop offset="0" stop-color="#f4e1bd"/><stop offset="0.7" stop-color="#e6c796"/><stop offset="1" stop-color="#d9b682"/></radialGradient>
          <linearGradient id="hillG" x1="20" y1="228" x2="330" y2="310" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#d7e3b7"/><stop offset="1" stop-color="#b7d09d"/></linearGradient>
          <filter id="softShadow" x="-30%" y="-30%" width="160%" height="170%"><feDropShadow dx="0" dy="14" stdDeviation="12" flood-color="#143e33" flood-opacity="0.2"/></filter>
        </defs>
        <circle cx="226" cy="112" r="92" fill="url(#sunG)"/>
        <circle cx="226" cy="112" r="110" stroke="#e4b48d" stroke-opacity="0.4" stroke-width="1.3" stroke-dasharray="2 8"/>
        <path d="M0 262c62-27 122-23 183-10 62 13 124 0 177-23v87H0v-54Z" fill="url(#hillG)"/>
        <path d="M-12 286c70-15 140-9 196 6 64 17 120 5 190-10v40H-12v-36Z" fill="#143e33" opacity="0.06"/>
        <path d="M296 86c12-22 28-39 50-55" stroke="#3f715d" stroke-width="2.4" stroke-linecap="round"/>
        <ellipse cx="329" cy="52" rx="6" ry="13" fill="#6f9a70" transform="rotate(36 329 52)"/>
        <ellipse cx="307" cy="66" rx="6" ry="13" fill="#8eb485" transform="rotate(-33 307 66)"/>
        <ellipse cx="337" cy="76" rx="5.5" ry="12" fill="#5f8d67" transform="rotate(62 337 76)"/>
        <ellipse cx="181" cy="284" rx="108" ry="11" fill="#143e33" opacity="0.18"/>
        <g filter="url(#softShadow)">
          <path d="M68 190c7 50 41 80 111 80s104-30 111-80H68Z" fill="url(#bowlG)"/>
          <ellipse cx="179" cy="190" rx="111" ry="43" fill="#f8f3e6" stroke="#e5dac3" stroke-width="2"/>
          <ellipse cx="179" cy="189" rx="99" ry="35" fill="url(#foodG)"/>
          <path d="M112 188c18-17 46-21 68-14s38 9 65-5" stroke="#c8a270" stroke-width="2" stroke-linecap="round" opacity="0.6"/>
          <path d="M118 196c21 12 51 13 76 7 20-5 36-11 46-5" stroke="#f6ead0" stroke-width="2.2" stroke-linecap="round" opacity="0.65"/>
          <circle cx="131" cy="180" r="5.5" fill="#c89a5e"/><circle cx="146" cy="198" r="4.5" fill="#b5844e"/>
          <circle cx="173" cy="169" r="5" fill="#d9af72"/><circle cx="191" cy="199" r="5.5" fill="#c49456"/>
          <circle cx="245" cy="183" r="4.5" fill="#d5a96b"/>
          <g transform="rotate(-12 156 185)"><circle cx="156" cy="185" r="16" fill="#fff3cf" stroke="#f0d78f" stroke-width="2"/><circle cx="156" cy="185" r="7" stroke="#e9c66e" stroke-width="1.6"/><path d="M156 183l-2 4h3" stroke="#b78c34" stroke-width="1.5" stroke-linecap="round"/></g>
          <g><circle cx="213" cy="194" r="15" fill="#93b866"/><circle cx="213" cy="194" r="10.5" fill="#dbe7b2"/><circle cx="213" cy="194" r="4" fill="#f1f3d7"/><g fill="#334332"><circle cx="213" cy="187" r="1.1"/><circle cx="218" cy="190" r="1.1"/><circle cx="220" cy="195" r="1.1"/><circle cx="217" cy="200" r="1.1"/><circle cx="212" cy="202" r="1.1"/><circle cx="207" cy="199" r="1.1"/><circle cx="206" cy="193" r="1.1"/><circle cx="208" cy="188" r="1.1"/></g></g>
          <g><circle cx="238" cy="172" r="13" fill="#83ab5d"/><circle cx="238" cy="172" r="9" fill="#d5e5a8"/><circle cx="238" cy="172" r="3.4" fill="#eff2d1"/><g fill="#334332"><circle cx="238" cy="166" r="1"/><circle cx="243" cy="170" r="1"/><circle cx="242" cy="176" r="1"/><circle cx="237" cy="178" r="1"/><circle cx="233" cy="175" r="1"/><circle cx="233" cy="169" r="1"/></g></g>
          <circle cx="185" cy="182" r="4.5" fill="#354b67"/><circle cx="183.5" cy="180.5" r="1.4" fill="#8ca3c5"/>
          <circle cx="116" cy="185" r="4" fill="#354b67"/><circle cx="176" cy="190" r="3.6" fill="#3d5573"/>
          <circle cx="228" cy="159" r="4" fill="#354b67"/><circle cx="226.6" cy="157.6" r="1.2" fill="#8ca3c5"/>
          <path d="M198 157c7-15 17-16 27-10-5 10-15 15-27 10Z" fill="#3d7b5f"/>
          <path d="M201 156c6-5 12-7 19-7" stroke="#9bc094" stroke-width="1.3" stroke-linecap="round"/>
          <path d="M209 155c6-8 13-9 20-5-4 7-11 9-20 5Z" fill="#5b9978"/>
        </g>
        <circle cx="84" cy="120" r="3.5" fill="#ef9368" opacity="0.8"/>
        <circle cx="63" cy="154" r="2.3" fill="#6d9b83" opacity="0.8"/>
        <circle cx="298" cy="116" r="2.8" fill="#e9b05a"/>
        <path d="M67 92l0 12M61 98l12 0" stroke="#ef9368" stroke-width="2" stroke-linecap="round"/>
        <path d="M290 232l0 9M285.5 236.5l9 0" stroke="#fffdf7" stroke-width="1.8" stroke-linecap="round" opacity="0.9"/>
        <path d="M312 172l1.5 4.5 4.5 1.5-4.5 1.5-1.5 4.5-1.5-4.5-4.5-1.5 4.5-1.5 1.5-4.5Z" fill="#e6b36e"/>
      </svg>
      <div class="float-note note-a"><span class="dot"></span><div><b>12 周温和计划</b><span>不赶路，也在往前走</span></div></div>
      <div class="float-note note-b">${icon('leaf')}<div><b>${state.plan ? targetsOn(state, TODAY).kcal : '1540'} 千卡</b><span>每日预算 · 吃够也吃好</span></div></div>
    </div>`;
  }

  function pageWelcome() {
    return {
      phoneClass: 'welcome', nav: '', html: `
      <div class="sun-glow"></div>
      <header class="brand-row">
        <div class="brand-lockup">${brandMarkMarkup()}<span class="brand-name">减肥</span></div>
        <span class="brand-edition">LOSEWEIGHT · DAILY</span>
      </header>
      ${heroArt()}
      <section class="welcome-copy">
        <div class="kicker">温和减脂 · 好好吃饭</div>
        <h1>把健康，<br>吃成一件<em>小事</em>。</h1>
        <p class="lead">不催你瘦得快，只陪你吃得好。用一个 12 周的小计划，把身体慢慢带回舒服的节奏。</p>
      </section>
      <div class="welcome-actions">
        <button class="btn primary" data-action="start-flow">开始我的减肥计划 ${icon('arrow-right')}</button>
        <button class="restore-btn" data-action="import-json">${icon('upload')} 已有备份？从文件恢复</button>
      </div>
      <p class="welcome-privacy">${icon('shield')} 数据只保存在这台手机 · 无需注册，不联网</p>
      <input type="file" id="import-file" accept=".json,application/json" hidden>
      <div class="leaf-deco">${icon('leaf')}</div>`
    };
  }

  function pageScreening() {
    const ans = state.screening.answers || {};
    const hits = SCREEN_QUESTIONS.filter((q) => ans[q.key]);
    const blocked = hits.length > 0;
    return {
      phoneClass: '', nav: '', actionbar: `<div class="action-bar">
        ${blocked
          ? `<button class="btn primary" data-action="manual-mode">仅开始记录，不自设热量目标 ${icon('arrow-right')}</button>`
          : `<button class="btn primary" data-action="continue-profile">我确认以上情况，继续 ${icon('arrow-right')}</button>`}
      </div>`, html: `
      ${topbar({ back: 'welcome', kicker: '开始之前 · 约 1 分钟', title: '先确认几件要紧事' })}
      <div class="steps-head">
        <div class="steps-row">
          <div class="step-dot on"><i>1</i><span>健康筛查</span></div><div class="step-line"></div>
          <div class="step-dot"><i>2</i><span>身体档案</span></div><div class="step-line"></div>
          <div class="step-dot"><i>3</i><span>12 周计划</span></div>
        </div>
        <p>「减肥」不做诊断。下面这些问题，是为了排除不适合自行减脂的情况。</p>
      </div>
      <div class="question-list">
        ${SCREEN_QUESTIONS.map((q) => {
          const yes = !!ans[q.key];
          return `<div class="question ${yes ? 'hit' : ''}" data-q="${q.key}">
            <div class="q-text">${q.text}${yes ? '<small>有这一项时，「减肥」不会生成减脂计划。</small>' : ''}</div>
            <div class="yesno" role="group" aria-label="${q.text}">
              <button type="button" data-action="screening-answer" data-key="${q.key}" data-value="no" aria-pressed="${!yes}">没有</button>
              <button type="button" data-action="screening-answer" data-key="${q.key}" data-value="yes" aria-pressed="${yes}">有</button>
            </div>
          </div>`;
        }).join('')}
      </div>
      ${blocked ? `
        <div class="blocked-card rise">
          <div class="bc-icon">${icon('shield')}</div>
          <h3>这次，我们先不急着算热量</h3>
          <p>你的回答里有一些需要被更温柔、也更专业地对待的情况。「减肥」不会为你生成减脂计划，也不会推荐代餐或任何产品。</p>
          <div class="blocked-reasons">${hits.map((q) => '· ' + q.hit).join('<br>')}</div>
        </div>
        <div class="safety-note">${icon('info')}<span>可以带着这些记录去咨询医生或注册营养师。你仍然可以使用「减肥」，只记录饮食、体重和活动，不设热量目标，也不评判。</span></div>
        <div style="height:16px"></div>
      ` : `
        <div class="safety-note">${icon('info')}<span>「减肥」提供日常自我管理的参考，不替代医生、营养师或心理专业人士的诊断与治疗。如果情况有变化，请先咨询专业人士。</span></div>
        <div style="height:16px"></div>
      `}`
    };
  }

  function planPreviewHTML(res) {
    if (!res.ok) {
      return `<div class="plan-preview rejected">
        <div class="pp-label"><span>初步方案</span><span class="badge">暂不能生成</span></div>
        <div class="pp-main"><span class="big">${res.message}</span></div>
      </div>`;
    }
    return `<div class="plan-preview">
      <div class="pp-label"><span>初步方案</span><span class="badge">${res.deficit} 千卡温和缺口</span></div>
      <div class="pp-main"><span class="big">${res.kcal}</span><span class="unit">千卡 / 天</span></div>
      <div class="pp-desc">基础代谢约 ${Math.round(res.bmr)} 千卡，日常消耗约 ${Math.round(res.tdee)} 千卡。每天留出约 ${res.deficit} 千卡，预计每周约减 ${res.predictedWeeklyKg.toFixed(2)} kg。${res.sexAssumed ? '未选择性别，采用偏保守的女性系数估算。' : ''}</div>
      <div class="pp-macros">
        <div><b>${res.protein} g</b><span>蛋白质</span></div>
        <div><b>${res.fat} g</b><span>脂肪</span></div>
        <div><b>${res.carbs} g</b><span>碳水</span></div>
      </div>
    </div>`;
  }

  function pageProfile() {
    const editing = !!state.onboarded;
    if (!ui.profileDraft) ui.profileDraft = { ...state.profile };
    const d = ui.profileDraft;
    const res = computePlan(d);
    const val = (k) => (d[k] === '' || d[k] === null || d[k] === undefined || !Number.isFinite(Number(d[k]))) ? '' : d[k];
    const sexOptions = [['female', '女性'], ['male', '男性'], ['unspecified', '不说明']];
    return {
      phoneClass: '', nav: '', actionbar: `<div class="action-bar">
        <button class="btn primary" id="profile-cta" data-action="profile-submit" ${res.ok ? '' : 'disabled'}>${editing ? '保存并更新计划' : '生成我的 12 周计划'} ${icon('arrow-right')}</button>
      </div>`, html: `
      ${topbar({ back: editing ? 'settings' : 'welcome', kicker: editing ? '身体档案' : '第 2 步 · 共 3 步', title: editing ? '调整我的档案' : '先认识一下你' })}
      <div class="steps-head">
        ${editing ? '' : `<div class="steps-row">
          <div class="step-dot done"><i>${icon('check')}</i><span>健康筛查</span></div><div class="step-line"></div>
          <div class="step-dot on"><i>2</i><span>身体档案</span></div><div class="step-line"></div>
          <div class="step-dot"><i>3</i><span>12 周计划</span></div>
        </div>`}
        <p>${editing ? '修改基础信息会重新估算每日目标。历史饮食和体重记录会保留，新计划从今天重新开始。' : '这些信息只用来估算每日能量目标，只保存在本机，不会上传。'}</p>
      </div>
      <div class="form-stack">
        <div class="field">
          <span class="field-label">生理性别（用于能量估算）</span>
          <div class="segmented" role="group" aria-label="生理性别">
            ${sexOptions.map(([id, label]) => `<button type="button" data-action="profile-sex" data-value="${id}" aria-pressed="${d.sex === id}">${label}</button>`).join('')}
          </div>
        </div>
        <div class="form-grid-2">
          <div class="field"><label for="pf-age">年龄</label><div class="input-wrap"><input id="pf-age" data-field="age" type="text" inputmode="numeric" maxlength="3" value="${val('age')}" placeholder="30"><span class="unit">岁</span></div></div>
          <div class="field"><label for="pf-height">身高</label><div class="input-wrap"><input id="pf-height" data-field="height" type="text" inputmode="decimal" maxlength="5" value="${val('height')}" placeholder="165"><span class="unit">cm</span></div></div>
          <div class="field"><label for="pf-weight">当前体重</label><div class="input-wrap"><input id="pf-weight" data-field="weight" type="text" inputmode="decimal" maxlength="5" value="${val('weight')}" placeholder="62"><span class="unit">kg</span></div></div>
          <div class="field"><label for="pf-goal">目标体重</label><div class="input-wrap"><input id="pf-goal" data-field="goal" type="text" inputmode="decimal" maxlength="5" value="${val('goal')}" placeholder="59"><span class="unit">kg</span></div></div>
        </div>
        <div class="field">
          <span class="field-label">日常活动水平</span>
          <div class="activity-list" role="group" aria-label="日常活动水平">
            ${ACTIVITIES.map((a) => `<button type="button" class="activity-option" data-action="profile-activity" data-value="${a.id}" aria-pressed="${d.activity === a.id}"><span class="ao-title">${a.name}<span class="ao-check">${icon('check')}</span></span><span class="ao-sub">${a.sub}</span></button>`).join('')}
          </div>
        </div>
      </div>
      <div id="plan-preview">${planPreviewHTML(res)}</div>
      <p class="safety-note">${icon('info')}<span>减脂速度参考：每周不超过体重的 1%。「减肥」不会推荐极低热量饮食；女性不低于 1200 千卡、男性不低于 1500 千卡。儿童、青少年、孕哺期及有相关疾病者请咨询专业人士。</span></p>
      <div style="height:24px"></div>`
    };
  }

  function pagePlan() {
    if (!state.plan) {
      return {
        phoneClass: '', nav: '', html: `
        ${topbar({ back: 'welcome', kicker: '12 周计划', title: '你的 12 周节奏' })}
        <div class="empty-state"><div class="es-icon">${icon('sprout')}</div><h3>还没有生成计划</h3><p>先完成健康筛查和身体档案，<br>「减肥」会和你一起排好这 12 周的节奏。</p><button class="btn primary" style="margin-top:16px" data-action="go" data-page="screening">开始建立计划 ${icon('arrow-right')}</button></div>`
      };
    }
    const p = state.profile, plan = state.plan;
    const weekly = plan.predictedWeeklyKg || round2((plan.bmr * 1.375) * 0.3 / 100);
    const toGoal = Math.max(1, Math.ceil((p.weight - p.goal) / Math.max(weekly, 0.05)));
    const phases = [
      { n: '01', week: '第 1–2 周', title: '先站稳，再出发', desc: '建立记录习惯、认识份量、稳定三餐；不因初期的水分波动调整热量。', tag: '适应期' },
      { n: '02', week: '第 3–8 周', title: '找到自己的节奏', desc: '保持缺口与蛋白质，根据两周回顾，在安全范围内微调餐盘或活动。', tag: '稳走期' },
      { n: '03', week: '第 9–12 周', title: '把好习惯留下来', desc: '复盘习惯、维持结果，为之后是维持还是开始新周期做准备。', tag: '巩固期' }
    ];
    return {
      phoneClass: '', nav: '', actionbar: `<div class="action-bar">
        <button class="btn primary" data-action="plan-start">开始第 1 天 ${icon('arrow-right')}</button>
      </div>`, html: `
      ${topbar({ back: 'profile', kicker: '第 3 步 · 共 3 步', title: '你的 12 周节奏' })}
      <section class="plan-hero rise">
        <div class="ph-kicker">${icon('leaf')} LOSEWEIGHT · 12-WEEK RHYTHM</div>
        <h2>不赶路，<br><span>也在往前走。</span></h2>
        <p class="ph-sub">按现在的信息估算，12 周约减 ${(weekly * 12).toFixed(1)} kg。实际速度会随身体适应变慢，第 14 天起每两周复盘，再决定要不要微调。</p>
        <div class="ph-stats">
          <div class="ph-stat"><span>预计每周变化</span><b>−${weekly.toFixed(2)}<small>kg / 周</small></b></div>
          <div class="ph-stat"><span>预计接近目标</span><b>约 ${toGoal}<small>周</small></b></div>
        </div>
      </section>
      <div class="section-head"><h2>三个阶段</h2><span class="tiny muted">每周不超过体重的 1%</span></div>
      <div class="phase-list">
        ${phases.map((ph, i) => `<div class="phase-item ${i === 0 ? 'now' : ''}"><div class="ph-num">${ph.n}</div><div class="ph-body"><div class="ph-top"><h4>${ph.title}</h4><span class="ph-tag">${ph.tag}</span></div><div class="ph-week">${ph.week}</div><p>${ph.desc}</p></div></div>`).join('')}
      </div>
      <div class="plan-today-card">
        <div class="pt-top"><h3>每天怎么吃</h3><span>以目标体重 ${p.goal.toFixed(1)} kg 估算</span></div>
        <div class="pt-grid"><div class="kcal"><b>${plan.kcal}</b><span>千卡</span></div><div><b>${plan.protein} g</b><span>蛋白质</span></div><div><b>${plan.fat} g</b><span>脂肪</span></div><div><b>${plan.carbs} g</b><span>碳水</span></div></div>
      </div>
      <div class="safety-card">${icon('shield')}<div><b>这是自我管理的参考计划。</b> 如有慢性病、进食障碍史、孕哺期或正在用药，请先咨询医生或营养师。计划不会替代治疗建议。</div></div>
      <div style="height:22px"></div>`
    };
  }

  function ringDash(progress, radius) { return 2 * Math.PI * radius * (1 - clamp(progress, 0, 1)); }
  function macroHtml(type, label, value, target, cls) {
    const pct = target ? clamp(value / target * 100, 0, 100) : 0;
    return `<div class="macro ${type}"><div class="m-top"><span class="m-label"><i class="m-dot"></i>${label}</span><b>${fmt1(value)}<small>/${target ? target : '—'}g</small></b></div><div class="m-bar"><i style="width:${pct.toFixed(1)}%"></i></div></div>`;
  }
  function budgetCard(todayLogs, totals, target, manual) {
    if (!target || manual) {
      const noPlan = !state.plan && !manual;
      return `<section class="budget-card manual rise">
        <div class="bc-top"><div class="bc-title">${icon('leaf')} ${noPlan ? '今天已经记录' : '只记录，不评判'}</div><div class="bc-pill">${icon('shield')} ${noPlan ? '还没有计划' : '记录模式'}</div></div>
        <div class="bc-main"><div class="manual-figure">
          <div class="mf-label">${noPlan ? '还没有每日目标' : '今天已摄入'}</div>
          <div class="mf-num">${totals.kcal}<small>千卡</small></div>
          <div class="mf-note">${noPlan ? '完成健康筛查与身体档案后，这里会出现你的每日餐盘预算。' : '记录不评判，只是看见。已完成 <b>${todayLogs.length}</b> 条记录，运动消耗不会加回餐盘。'}</div>
        </div></div>
      </section>`;
    }
    const remaining = target.kcal - totals.kcal;
    const over = remaining < 0;
    const progress = totals.kcal / target.kcal;
    return `<section class="budget-card rise">
      <div class="bc-top"><div class="bc-title">${icon('leaf')} 今日餐盘预算</div><div class="bc-pill">${icon('shield')} 温和缺口</div></div>
      <div class="bc-main">
        <div class="budget-ring">
          <svg class="ring" viewBox="0 0 150 150"><circle class="ring-track" cx="75" cy="75" r="64" fill="none" stroke-width="9"/><circle class="ring-value" cx="75" cy="75" r="64" fill="none" stroke-width="9" stroke-dasharray="${(2 * Math.PI * 64).toFixed(2)}" stroke-dashoffset="${ringDash(progress, 64).toFixed(2)}" style="${over ? 'stroke:#f4b58f' : ''}"/></svg>
          <div class="ring-center"><div class="rc-label">${over ? '今日已超出' : '还可摄入'}</div><div class="rc-num">${Math.abs(remaining)}</div><div class="rc-unit">千卡</div></div>
        </div>
        <div class="budget-info">
          <div class="bi-row"><span>已摄入</span><b>${totals.kcal}<small>千卡</small></b></div>
          <div class="bi-row"><span>每日目标</span><b>${target.kcal}<small>千卡</small></b></div>
          <div class="bi-msg">${over ? '没关系，下一餐<b>清淡一点</b>就好，不用补偿性节食。' : '缺口留得刚刚好。<br><b>慢慢吃</b>，不用赶。'}</div>
        </div>
      </div>
      <div class="bc-macros">
        ${macroHtml('p', '蛋白质', totals.p, target.protein)}
        ${macroHtml('c', '碳水', totals.c, target.carbs)}
        ${macroHtml('f', '脂肪', totals.f, target.fat)}
      </div>
    </section>`;
  }

  function pageToday() {
    const todayLogs = logsOn(TODAY), totals = dayTotals(TODAY), target = targetsOn(state, TODAY);
    const manual = state.manualOnly || !state.plan;
    const h = new Date().getHours();
    const greet = h < 5 ? '夜深了' : h < 11 ? '早上好' : h < 14 ? '中午好' : h < 18 ? '下午好' : '晚上好';
    const cells = [];
    for (let off = -3; off <= 3; off++) {
      const day = addDays(TODAY, off), d = parseDate(day);
      cells.push(`<button type="button" class="date-cell ${day === TODAY ? 'today' : ''} ${logsOn(day).length ? 'has-log' : ''}" data-action="${off <= 0 ? 'open-day' : 'future-day'}" data-day="${day}" aria-label="${monthDay(day)} ${weekdayFull(day)}${day === TODAY ? ' 今天' : ''}"><span class="dc-w">${day === TODAY ? '今天' : '周' + WEEK_SHORT[d.getDay()]}</span><span class="dc-d">${d.getDate()}</span><i class="dc-mark"></i></button>`);
    }
    const latest = latestWeight();
    const water = state.water[TODAY] || 0;
    const mealIcons = { breakfast: 'sun', lunch: 'bowl', dinner: 'utensils', snack: 'leaf' };
    const steps = state.steps[TODAY] || 0;
    const exToday = state.exercises.filter((x) => x.day === TODAY);
    const exMin = exToday.reduce((n, x) => n + x.minutes, 0), exKcal = exToday.reduce((n, x) => n + x.kcal, 0);
    const rv = reviewMini();
    return {
      phoneClass: '', nav: 'today', cls: 'today-screen', html: `
      ${topbar({ kicker: `${greet}，小禾 · ${monthDay(TODAY)} ${weekdayFull(TODAY)}`, title: '今天，也好好吃饭。', right: `<a class="avatar" href="settings.html" aria-label="我的">${icon('user')}</a>` })}
      <div class="date-strip">${cells.join('')}</div>
      ${budgetCard(todayLogs, totals, manual ? null : target, state.manualOnly)}
      <div class="quick-row">
        <button class="quick-btn" data-action="quick-food"><span class="qb-icon">${icon('utensils')}</span><span class="qb-text">记一餐<small>搜食物</small></span></button>
        <button class="quick-btn water" data-action="quick-water"><span class="qb-icon">${icon('drop')}</span><span class="qb-text">喝杯水<small>${water} / 1500 ml</small></span></button>
        <button class="quick-btn weight" data-action="open-weight-sheet"><span class="qb-icon">${icon('scale')}</span><span class="qb-text">称体重<small>${latest ? latest.kg.toFixed(1) + ' kg' : '还没记录'}</small></span></button>
      </div>
      <div class="section-head"><h2>今天的餐盘</h2><button class="text-btn" data-action="go" data-page="diary">饮食日记 ${icon('arrow-right')}</button></div>
      <div class="meal-list">
        ${MEALS.map((meal) => {
          const entries = todayLogs.filter((e) => e.meal === meal);
          const sum = entries.reduce((n, e) => n + e.kcal, 0);
          if (!entries.length) return `<button class="meal-row empty ${meal}" data-action="open-search-meal" data-meal="${meal}" data-from="today"><span class="mr-icon">${icon(mealIcons[meal])}</span><span class="mr-main"><span class="mr-name">${MEAL_LABEL[meal]}</span><span class="mr-items">还没记录，加一点喜欢的食物</span></span><span class="mr-add">${icon('plus')}</span></button>`;
          return `<button class="meal-row ${meal}" data-action="open-day" data-day="${TODAY}"><span class="mr-icon">${icon(mealIcons[meal])}</span><span class="mr-main"><span class="mr-name">${MEAL_LABEL[meal]} <span>${entries.length} 种 · ${sum} 千卡</span></span><span class="mr-items">${entries.map((e) => esc(e.name)).join(' · ')}</span></span><span class="mr-kcal">${sum}<small>kcal</small></span></button>`;
        }).join('')}
      </div>
      <div class="section-head"><h2>身体的小回音</h2><span class="tiny muted">只看趋势，不催进度</span></div>
      <div class="mini-grid" style="padding-bottom:10px">
        <button class="mini-card activity" data-action="go" data-page="exercise"><span class="mc-deco"></span><span class="mc-top"><span>今日活动</span>${icon('activity')}</span><span class="mc-big">${steps.toLocaleString('en-US')}<small>步</small></span><span class="mc-sub">${exToday.length ? `活动 ${exMin} 分钟 · 约 ${exKcal} 千卡` : '今天还没有专项活动'}<br>运动消耗不加回餐盘</span><span class="mc-arrow">${icon('arrow-right')}</span></button>
        <button class="mini-card review" data-action="go" data-page="review"><span class="mc-deco"></span><span class="mc-top"><span>本周回顾</span>${icon('sparkles')}</span><span class="mc-big">${rv[0]}</span><span class="mc-sub">${rv[1]}</span><span class="mc-arrow">${icon('arrow-right')}</span></button>
      </div>`
    };
  }

  function diaryMacro(type, label, value, target) {
    const pct = target ? clamp(value / target * 100, 0, 100) : 0;
    return `<div class="dm-item ${type}"><div class="dm-top"><span class="dm-name"><i class="dm-dot"></i>${label}</span><b>${fmt1(value)}<span style="font-weight:500;color:var(--faint)"> / ${target || '—'}g</span></b></div><div class="dm-bar"><i style="width:${pct.toFixed(1)}%"></i></div></div>`;
  }

  function pageDiary() {
    const day = ui.day > TODAY ? TODAY : ui.day;
    const entries = logsOn(day), totals = dayTotals(day), target = targetsOn(state, day);
    const remaining = target ? target.kcal - totals.kcal : null;
    const progress = target ? totals.kcal / target.kcal : 0;
    const exKcal = state.exercises.filter((x) => x.day === day).reduce((n, x) => n + x.kcal, 0);
    const prevDay = addDays(day, -1), nextDay = addDays(day, 1);
    const dayLabel = day === TODAY ? '今天' : day === addDays(TODAY, -1) ? '昨天' : day === addDays(TODAY, -2) ? '前天' : weekdayFull(day);
    const mealIcons = { breakfast: 'sun', lunch: 'bowl', dinner: 'utensils', snack: 'leaf' };
    return {
      phoneClass: '', nav: 'diary', html: `
      ${topbar({ kicker: '一日三餐，慢慢吃', title: '饮食日记' })}
      <div class="diary-date-nav">
        <div class="dd-label">${dayLabel} <span>${monthDay(day)} · ${weekdayFull(day)}</span></div>
        <div class="dd-btns"><button class="dd-btn" data-action="diary-prev" data-day="${prevDay}" aria-label="前一天">${icon('back')}</button><button class="dd-btn" data-action="diary-next" data-day="${nextDay}" aria-label="后一天" ${day >= TODAY ? 'disabled' : ''}>${icon('chevron-right')}</button></div>
      </div>
      <section class="diary-summary">
        <div class="ds-top">
          <div class="ds-ring">
            <svg viewBox="0 0 96 96"><circle class="ring-track" cx="48" cy="48" r="40" fill="none" stroke-width="7"/><circle class="ring-value" cx="48" cy="48" r="40" fill="none" stroke-width="7" stroke-dasharray="${(2 * Math.PI * 40).toFixed(2)}" stroke-dashoffset="${ringDash(progress, 40).toFixed(2)}"/></svg>
            <div class="ds-center"><b>${totals.kcal}</b><span>已摄入</span></div>
          </div>
          <div class="ds-stats">
            <div class="${remaining != null && remaining >= 0 ? 'remain' : ''}"><span>${remaining != null && remaining < 0 ? '已超出' : '还可摄入'}</span><b>${target ? Math.abs(remaining) : '—'}<small>${target ? '千卡' : ''}</small></b></div>
            <div><span>每日目标</span><b>${target ? target.kcal : '—'}<small>${target ? '千卡' : ''}</small></b></div>
            <div><span>运动消耗</span><b>${exKcal}<small>千卡</small></b></div>
            <div><span>${target ? '已摄入' : '记录条数'}</span><b>${target ? totals.kcal : entries.length}<small>${target ? '千卡' : '条'}</small></b></div>
          </div>
        </div>
        <div class="ds-macros">
          ${diaryMacro('p', '蛋白质', totals.p, target ? target.protein : null)}
          ${diaryMacro('c', '碳水', totals.c, target ? target.carbs : null)}
          ${diaryMacro('f', '脂肪', totals.f, target ? target.fat : null)}
        </div>
      </section>
      ${MEALS.map((meal) => {
        const es = entries.filter((e) => e.meal === meal), sum = es.reduce((n, e) => n + e.kcal, 0);
        return `<section class="meal-section"><div class="meal-card ${meal}">
          <div class="meal-card-head"><div class="mch-title"><span class="mch-ico">${icon(mealIcons[meal])}</span>${MEAL_LABEL[meal]}</div><span class="mch-kcal">共 <b>${sum}</b> 千卡</span></div>
          ${es.length ? es.map((e) => `<button class="meal-entry" data-action="open-entry" data-id="${e.id}">
            <div class="me-main"><div class="me-name">${esc(e.name)}</div><div class="me-meta"><span>${e.grams} 克${e.portionLabel ? ' · ' + esc(e.portionLabel) : ''}</span><span class="me-dot"></span><span>蛋白 ${fmt1(e.p)} g</span></div></div>
            <span class="me-kcal">${e.kcal}<small>千卡</small></span></button>`).join('') : `<div class="meal-empty">还没记录，慢慢来，不着急。</div>`}
          <button class="meal-add" data-action="open-search-meal" data-meal="${meal}" data-from="diary" data-day="${day}">${icon('plus')} 添加${MEAL_LABEL[meal]}</button>
        </div></section>`;
      }).join('')}
      <div class="diary-foot-note">${icon('lock')} 运动消耗不会加回餐盘预算 · 每一天都可以重新开始</div>`
    };
  }

  function filteredFoods() {
    const q = ui.searchQuery.trim().toLowerCase();
    let list = FOODS.filter((f) => (ui.searchCat === 'all' || f.cat === ui.searchCat) && (!q || f.name.toLowerCase().includes(q) || f.alias.toLowerCase().includes(q)));
    if (!q && ui.searchCat === 'all') {
      const fav = state.favorites || FAVORITES;
      list = list.slice().sort((a, b) => {
        const ia = fav.indexOf(a.id), ib = fav.indexOf(b.id);
        return (ia === -1 ? 999 : ia) - (ib === -1 ? 999 : ib);
      });
    }
    return list;
  }
  function searchResultsHTML() {
    const list = filteredFoods();
    const q = ui.searchQuery.trim();
    const title = q ? '搜索结果' : ui.searchCat === 'all' ? '常吃与最近' : `分类 · ${CATEGORIES[ui.searchCat]}`;
    if (!list.length) {
      return `<div class="search-empty"><div class="se-ico">${icon('search')}</div><h3>没找到“${esc(q || CATEGORIES[ui.searchCat])}”</h3><p>换个关键词试试，或者从分类里找找。<br>正式版支持录入自定义食物。</p><button class="btn soft sm" data-action="search-clear">清空搜索条件</button></div>`;
    }
    return `<div class="search-meta"><span class="sm-title">${title}</span><span class="sm-count">${list.length} 种食物</span></div>
      <div class="food-list">${list.map((f) => `<div class="food-row">
        <div class="food-tile ${f.cat}">${f.tile}</div>
        <div class="fr-main"><div class="fr-name">${f.name}</div><div class="fr-meta"><b>${f.kcal}</b> 千卡 / 100 克<span>·</span>蛋白 ${fmt1(f.p)} g</div></div>
        <button class="add-btn" data-action="pick-food" data-id="${f.id}" aria-label="添加 ${f.name}">${icon('plus')}</button>
      </div>`).join('')}</div>
      <div class="search-tip">${icon('info')}<span>营养数据为每 100 克估算值，份量与热量可以在下一步调整。原型使用示例数据，正式版将替换为经审核的本地食物库。</span></div>
      <div style="height:24px"></div>`;
  }
  function pageSearch() {
    const target = !state.manualOnly ? targetsOn(state, TODAY) : null;
    const remaining = target ? target.kcal - dayTotals(TODAY).kcal : null;
    const budgetText = target ? `今天还可摄入 <b id="search-budget">${remaining}</b> 千卡` : state.manualOnly ? '记录模式 · 不设热量目标' : '还没有每日目标';
    return {
      phoneClass: '', nav: '', html: `
      <div class="search-head">
        <button class="icon-btn ghost" data-action="search-back" aria-label="返回">${icon('back')}</button>
        <div class="grow"><h1>添加食物</h1><div class="sh-sub" id="search-budget-wrap">${budgetText}</div></div>
        <button class="text-btn" data-action="search-back">完成</button>
      </div>
      <div class="search-box">${icon('search')}<input id="food-search-input" type="search" autocomplete="off" placeholder="搜一搜：鸡蛋、燕麦、鸡胸肉…" value="${esc(ui.searchQuery)}" aria-label="搜索食物"><button class="clear-btn" id="search-clear-btn" data-action="search-clear" aria-label="清空搜索" ${ui.searchQuery ? '' : 'hidden'}>${icon('close')}</button></div>
      <div class="search-controls">
        <div class="segmented" role="group" aria-label="加入哪一餐">
          ${MEALS.map((m) => `<button type="button" data-action="search-meal" data-meal="${m}" aria-pressed="${ui.searchMeal === m}">${MEAL_LABEL[m]}</button>`).join('')}
        </div>
      </div>
      <div class="cat-scroll" style="margin-top:10px" role="group" aria-label="食物分类">
        ${Object.entries(CATEGORIES).map(([id, label]) => `<button type="button" class="chip" data-action="search-cat" data-cat="${id}" aria-pressed="${ui.searchCat === id}">${label}</button>`).join('')}
      </div>
      <div id="search-results">${searchResultsHTML()}</div>`
    };
  }

  const STEPS_GOAL = 7000;
  function exerciseKcal(ex, minutes) {
    const w = (latestWeight() || { kg: state.profile.weight || 60 }).kg;
    return Math.round(ex.met * 3.5 * w / 200 * minutes);
  }
  function pageExercise() {
    const steps = state.steps[TODAY] || 0;
    const pct = clamp(steps / STEPS_GOAL * 100, 0, 100);
    const items = state.exercises.filter((x) => x.day === TODAY).slice().reverse();
    return {
      phoneClass: '', nav: '', html: `
      ${topbar({ back: 'today', kicker: '动一动，也算照顾自己', title: '活动记录' })}
      <section class="activity-hero">
        <div class="ah-top"><div class="ah-label">${icon('steps')} 今日步数</div><button class="ah-edit" data-action="steps-sheet">${icon('edit')} 更新步数</button></div>
        <div class="ah-steps"><b>${steps.toLocaleString('en-US')}</b><span>步</span></div>
        <div class="ah-goal"><div class="ah-bar"><i style="width:${pct.toFixed(1)}%"></i></div><div class="ah-goal-text"><span>日常活动目标 ${STEPS_GOAL.toLocaleString('en-US')} 步</span><b>${steps >= STEPS_GOAL ? '已达成，真好' : `还差 ${(STEPS_GOAL - steps).toLocaleString('en-US')} 步`}</b></div></div>
      </section>
      <div class="budget-note">${icon('shield')}<div><b>运动消耗不加回餐盘预算。</b> 它只作为活动趋势参考，避免用运动「换」一口多吃。</div></div>
      <div class="section-head"><h2>今天的活动 <span class="count">${items.length} 条</span></h2><button class="text-btn" data-action="exercise-sheet">${icon('plus')} 添加活动</button></div>
      <div class="activity-list-card">
        ${items.length ? items.map((x) => `<div class="activity-item"><div class="ai-icon">${icon('activity')}</div><div class="ai-main"><div class="ai-name">${esc(x.name)}</div><div class="ai-meta">${x.minutes} 分钟 · ${x.isStrength ? '力量练习' : '中等强度'}</div></div><div class="ai-kcal">${x.kcal}<small>千卡</small></div><button class="ai-del" data-action="delete-exercise" data-id="${x.id}" aria-label="删除 ${esc(x.name)}">${icon('trash')}</button></div>`).join('') : `<div class="activity-empty">今天还没有活动记录。<br>从一次轻松的散步开始就很好。</div>`}
      </div>
      <div class="activity-tips">${icon('sprout')}<div><b>不用练得很狠</b><p>饭后走一走、提前一站下车，都算数。每周 2–3 次力量练习，对留住肌肉也很友好。</p></div></div>
      <div style="height:26px"></div>`
    };
  }

  function smoothPath(points) {
    if (!points.length) return '';
    if (points.length === 1) return `M ${points[0].x.toFixed(1)} ${points[0].y.toFixed(1)}`;
    let d = `M ${points[0].x.toFixed(1)} ${points[0].y.toFixed(1)}`;
    for (let i = 0; i < points.length - 1; i++) {
      const a = points[i], b = points[i + 1], mx = (a.x + b.x) / 2;
      d += ` C ${mx.toFixed(1)} ${a.y.toFixed(1)}, ${mx.toFixed(1)} ${b.y.toFixed(1)}, ${b.x.toFixed(1)} ${b.y.toFixed(1)}`;
    }
    return d;
  }
  function weightChartSVG(days) {
    const all = sortedWeights();
    const left = 36, right = 334, top = 16, bottom = 158;
    const rangeStart = addDays(TODAY, -(days - 1));
    const domainStart = all.length && all[0].day > rangeStart ? all[0].day : rangeStart;
    const spanDays = Math.max(1, diffDays(TODAY, domainStart));
    const raw = all.filter((w) => w.day >= domainStart).map((w) => ({ ...w }));
    const meanPts = [];
    for (let i = 0; i <= spanDays; i++) {
      const day = addDays(domainStart, i), m = meanOfWindow(day, state, 7);
      if (m.mean != null && m.count >= 2) meanPts.push({ x: left + (diffDays(day, domainStart) / spanDays) * (right - left), y: m.mean, day });
    }
    const ys = raw.map((w) => w.kg).concat(meanPts.map((p) => p.y));
    if (!ys.length) return '';
    let lo = Math.min(...ys), hi = Math.max(...ys);
    const pad = Math.max(0.3, (hi - lo) * 0.25);
    lo = Math.floor((lo - pad) * 10) / 10; hi = Math.ceil((hi + pad) * 10) / 10;
    if (hi - lo < 0.8) hi = lo + 0.8;
    const y = (kg) => bottom - (kg - lo) / (hi - lo) * (bottom - top);
    raw.forEach((w) => { w._x = left + (diffDays(w.day, domainStart) / spanDays) * (right - left); w._y = y(w.kg); });
    meanPts.forEach((p) => { p.y = y(p.y); });
    const midY = (lo + hi) / 2;
    const grid = [hi, midY, lo].map((v) => `<line x1="${left}" y1="${y(v).toFixed(1)}" x2="${right}" y2="${y(v).toFixed(1)}" stroke="#e7ece4" stroke-width="1" ${v === hi ? '' : 'stroke-dasharray="2 5"'}/><text x="${left - 8}" y="${(y(v) + 3.5).toFixed(1)}" text-anchor="end" font-size="10.5" fill="#8a988f" font-family="var(--font-num)">${v.toFixed(1)}</text>`).join('');
    const midDay = addDays(domainStart, Math.round(spanDays / 2));
    const xTicks = [[left, shortDate(domainStart)], [right, '今天']];
    if (spanDays >= 8) xTicks.splice(1, 0, [(left + right) / 2, shortDate(midDay)]);
    const xLabels = xTicks.map(([x, label]) => `<text x="${x.toFixed(1)}" y="178" text-anchor="${x === left ? 'start' : x === right ? 'end' : 'middle'}" font-size="10.5" fill="#8a988f" font-family="var(--font-ui)">${label}</text>`).join('');
    const line = smoothPath(meanPts);
    const area = meanPts.length ? `${line} L ${meanPts[meanPts.length - 1].x.toFixed(1)} ${bottom} L ${meanPts[0].x.toFixed(1)} ${bottom} Z` : '';
    const goalY = y(state.profile.goal);
    const goalLine = state.profile.goal >= lo && state.profile.goal <= hi ? `<line x1="${left}" y1="${goalY.toFixed(1)}" x2="${right}" y2="${goalY.toFixed(1)}" stroke="#236654" stroke-width="1.2" stroke-dasharray="4 5" opacity="0.7"/><text x="${right - 2}" y="${(goalY - 5).toFixed(1)}" text-anchor="end" font-size="10" fill="#1b5041" font-family="var(--font-ui)" font-weight="600">目标 ${state.profile.goal.toFixed(1)} kg</text>` : '';
    const meanLabel = meanPts.length ? `<path d="${area}" fill="url(#trendFill)"/><path d="${line}" fill="none" stroke="#236654" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>` : '';
    const lastMean = meanPts.length ? `<circle cx="${meanPts[meanPts.length - 1].x.toFixed(1)}" cy="${meanPts[meanPts.length - 1].y.toFixed(1)}" r="5.5" fill="#d8e8ab" stroke="#1b5041" stroke-width="2"/>` : '';
    const dots = raw.map((w) => `<circle cx="${w._x.toFixed(1)}" cy="${w._y.toFixed(1)}" r="3.2" fill="#fffdf7" stroke="#ef9368" stroke-width="1.7"><title>${monthDay(w.day)} · ${w.kg.toFixed(1)} kg</title></circle>`).join('');
    return `<svg viewBox="0 0 340 192" role="img" aria-label="近 ${days} 天体重变化趋势图">
      <defs><linearGradient id="trendFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#7eb79d" stop-opacity="0.26"/><stop offset="1" stop-color="#7eb79d" stop-opacity="0"/></linearGradient></defs>
      ${grid}${goalLine}${meanLabel}${dots}${lastMean}${xLabels}
    </svg>`;
  }
  function weightInsight(r) {
    const m = r.mode;
    if (m === 'plateau' || m === 'plateau_activity') return { icon: 'heart', title: '体重进入了平台期', text: '周均变化在 0.2% 以内。这不是你不够自律，而是身体在适应。<b>不必急着再少吃</b>，先看看这期的回顾。' };
    if (m === 'increase') return { icon: 'flame', title: '掉得有点快，慢一点', text: '周均下降超过 1%。身体需要多一点余量，建议把每日预算<b>加回 100 千卡</b>。' };
    if (m === 'watch_fast') return { icon: 'clock', title: '先确认，再决定', text: '这一周下降略快，单次称重也可能有波动。先继续记录，下一次评估仍偏快再调整。' };
    if (m === 'on_track') return { icon: 'sprout', title: '正在稳稳地下降', text: '本周 7 日均值处于 0.2%–1% 的温和区间。保持现在的节奏就好，不需要再加码。' };
    if (m === 'manual') return { icon: 'book', title: '只记录，也是一种照顾', text: '记录模式不设热量目标，也不催促体重变化。看看自己的节奏，就已经很有意义。' };
    return { icon: 'clock', title: '再给数据一点时间', text: '称重或饮食记录还不够完整，这一期先不下结论。继续按自己的节奏记录就好。' };
  }
  function pageWeight() {
    const all = sortedWeights(), latest = all[all.length - 1];
    if (!latest) {
      return {
        phoneClass: '', nav: 'trend', html: `
        ${topbar({ kicker: '身体的变化，不只看一天', title: '体重趋势' })}
        <div class="empty-state"><div class="es-icon">${icon('scale')}</div><h3>还没有称重记录</h3><p>体重会随饮水、睡眠和月经周期波动。<br>看 7 日均值，比盯着某一天更有意义。</p><button class="btn primary" style="margin-top:16px" data-action="open-weight-sheet">${icon('plus')} 记录第一次体重</button></div>`
      };
    }
    const ev = weeklyEvidence(), r = computeReview(), ins = weightInsight(r), p = state.profile;
    let chipCls = 'flat', chipIcon = 'clock', chipLabel = '等待更多称重';
    if (ev.changePct != null) {
      if (ev.changePct < -0.2) { chipCls = 'down'; chipIcon = 'trend-down'; chipLabel = `近周均值 ${ev.changePct.toFixed(2)}%`; }
      else if (ev.changePct > 0.05) { chipCls = 'up'; chipIcon = 'trend-up'; chipLabel = `近周均值 +${ev.changePct.toFixed(2)}%`; }
      else { chipCls = 'flat'; chipIcon = 'activity'; chipLabel = `近周均值 ${ev.changePct < 0 ? '−' : ''}${Math.abs(ev.changePct).toFixed(2)}% · 接近平台`; }
    }
    const sub = ev.changeKg != null ? `近 7 天均值 ${ev.recent.mean != null ? ev.recent.mean.toFixed(2) : '—'} kg · 较前 7 天 ${ev.changeKg > 0 ? '+' : ev.changeKg < 0 ? '−' : ''}${Math.abs(ev.changeKg).toFixed(2)} kg` : '记录 7 天以上的称重后，可以看到更可靠的周均变化。';
    const recent = all.slice().reverse().slice(0, 6);
    const historyLabel = (day) => day === TODAY ? '今天' : day === addDays(TODAY, -1) ? '昨天' : `${monthDay(day)} ${weekdayFull(day)}`;
    return {
      phoneClass: '', nav: 'trend', html: `
      ${topbar({ kicker: '身体的变化，不只看一天', title: '体重趋势', right: `<button class="icon-btn dark" data-action="open-weight-sheet" aria-label="记录体重">${icon('plus')}</button>` })}
      <section class="trend-hero">
        <div class="th-top">
          <div><div class="th-label"><i></i> 最新体重 · ${monthDay(latest.day)}</div><div class="th-weight"><b>${latest.kg.toFixed(1)}</b><span>kg</span></div><div class="th-sub">${sub}</div></div>
          <div class="th-trend-chip ${chipCls}">${icon(chipIcon)}${chipLabel}</div>
        </div>
        <div class="trend-chart-wrap">${weightChartSVG(ui.trendDays)}</div>
        <div class="chart-legend"><span><i></i>7 日均值</span><span><i class="dot"></i>称重记录</span><span style="margin-left:auto">单位：kg</span></div>
      </section>
      <div class="trend-controls"><div class="segmented" role="group" aria-label="趋势时间范围">
        ${[[7, '近 7 天'], [30, '近 30 天'], [90, '近 90 天']].map(([d, label]) => `<button type="button" data-action="trend-range" data-days="${d}" aria-pressed="${ui.trendDays === d}">${label}</button>`).join('')}
      </div></div>
      <section class="insight-card">
        <div class="ic-icon">${icon(ins.icon)}</div>
        <div class="ic-body"><div class="ic-title">${ins.title}</div><div class="ic-text">${ins.text}</div><button class="ic-link" data-action="go" data-page="review">查看本周回顾 ${icon('arrow-right')}</button></div>
      </section>
      <div class="weight-target-line">${icon('sprout')}<span>距离目标 ${p.goal.toFixed(1)} kg 还有 <b>${Math.max(0, latest.kg - p.goal).toFixed(1)} kg</b>。按自己的节奏，慢慢来。</span></div>
      <div class="section-head"><h2>称重记录 <span class="count">${all.length}</span></h2><button class="text-btn" data-action="open-weight-sheet">${icon('plus')} 记一笔</button></div>
      <div class="weight-history">
        ${recent.map((w) => `<div class="wh-item"><span class="wh-dot"></span><div class="wh-main"><div class="wh-date">${historyLabel(w.day)}</div><div class="wh-note">${esc(w.note || '晨起 · 空腹')}</div></div><div class="wh-weight">${w.kg.toFixed(1)}<small>kg</small></div></div>`).join('')}
      </div>
      <div style="height:18px"></div>`
    };
  }

  const REVIEW_HERO = {
    plateau: ['平台期，<br><em>不是失败。</em>', '连续两次评估，体重变化都在 0.2% 以内。身体在适应，不是你在偷懒。先看看数据，再决定要不要调整。'],
    plateau_activity: ['先加一点活动，<br><em>不减餐盘。</em>', '平台期已确认，而每日预算已接近安全下限。这一期不减热量，只给日常活动加一点温和的推动。'],
    watch_plateau: ['先观察，<br><em>不急着改。</em>', '这一次的周变化落在平台区间。按规则，先继续记录两周，不急着动热量。'],
    watch_fast: ['先确认，<br><em>别继续少吃。</em>', '这一周下降超过 1%，单次称重可能有波动。先确认记录是否完整，下一次评估仍偏快再调整。'],
    increase: ['慢一点，<br><em>反而更稳。</em>', '连续评估显示下降偏快。建议把每日预算加回 100 千卡，给身体多一点余量。'],
    on_track: ['稳稳地下降，<br><em>就很好。</em>', '本周 7 日均值处于 0.2%–1% 的温和区间。不需要再加码，保持现在的节奏。'],
    insufficient: ['先好好记录，<br><em>不急着调整。</em>', '目前的称重或饮食记录还不够完整，这一期先不下结论，也不改目标。'],
    protein_first: ['先把蛋白质<br><em>吃够。</em>', '平台期已确认，但蛋白质达标天数还偏少。先把每餐的蛋白质补足，再考虑调整热量。'],
    underweight: ['体重偏轻了，<br><em>先停下来。</em>', '按目前体重，BMI 已低于 18.5。「减肥」不建议继续减脂，请咨询医生或营养师。'],
    manual: ['记录本身，<br><em>就很有意义。</em>', '记录模式不设置热量目标，也不给出增减建议。你只是在看见自己的节奏。'],
    accepted: ['新的节奏，<br><em>明天开始。</em>', '调整已经准备好。今天仍按原来的目标，不需要在晚上补做任何事。'],
    declined: ['按自己的节奏，<br><em>慢慢来。</em>', '已尊重你的选择。未来 14 天内不会再提醒这条建议，想重新考虑时可以随时回来。']
  };
  function reviewCardHTML(r) {
    const m = r.mode;
    if (m === 'plateau' || m === 'increase') {
      const dec = r.delta < 0;
      return `<section class="recommend-card">
        <div class="rc-eyebrow">${icon('sparkles')} 「减肥」的建议 · 可采纳，也可不采纳</div>
        <h3>${dec ? '把每日预算，轻轻收一点' : '把每日预算，加回一点'}</h3>
        <p class="rc-desc">${dec ? '平台期已连续两次得到确认，饮食记录和蛋白质完成度都不错。每天减少 100 千卡，比继续少吃一顿更温和。' : '这一周的下降超过 1%。每天加回 100 千卡，仍然保留温和缺口，也给身体多一点余量。'}</p>
        <div class="rc-compare">
          <div class="rc-box"><span>现在</span><b>${state.plan.kcal}<small>千卡</small></b></div>
          <span class="rc-arrow">${icon('arrow-right')}</span>
          <div class="rc-box new"><span>建议</span><b>${r.newKcal}<small>千卡</small></b></div>
        </div>
        <div class="rc-macros"><span>蛋白质 <b>${r.newMacros.protein} g</b></span><span>脂肪 <b>${r.newMacros.fat} g</b></span><span>碳水 <b>${r.newMacros.carbs} g</b></span></div>
        <div class="rc-actions">
          <button class="btn primary" data-action="accept-adjust">采纳，明天开始生效</button>
          <button class="btn soft" data-action="decline-adjust">先不改，保持现在</button>
        </div>
      </section>`;
    }
    if (m === 'plateau_activity') {
      return `<section class="recommend-card warm">
        <div class="rc-eyebrow">${icon('activity')} 不减餐盘 · 换一种温和的推动</div>
        <h3>把活动量，轻轻加一点</h3>
        <p class="rc-desc">你的每日预算已经接近安全下限（${r.floor} 千卡），不建议继续往下减。平台期已确认，可以试试：${r.alternative}。饮食记录保持原样，不需要少吃一顿。</p>
        <div class="rc-actions">
          <button class="btn primary" data-action="go" data-page="exercise">去记录活动</button>
          <button class="btn soft" data-action="decline-adjust">先不改，过两周再看</button>
        </div>
      </section>`;
    }
    if (m === 'accepted') {
      const oldK = state.plan.previous ? state.plan.previous.kcal : state.plan.kcal;
      return `<section class="recommend-card">
        <div class="rc-accepted"><div class="rca-ico">${icon('check')}</div><div><h3>新的计划，已经准备好了</h3><p>从明天（${monthDay(addDays(TODAY, 1))}）开始，每日目标为 ${state.plan.kcal} 千卡、蛋白质 ${state.plan.protein} g。今天仍按 ${oldK} 千卡，不需要补做或补偿。</p></div></div>
        <div class="rc-compare">
          <div class="rc-box"><span>明天起</span><b>${state.plan.kcal}<small>千卡 / 天</small></b></div>
          <span class="rc-arrow">${icon('arrow-right')}</span>
          <div class="rc-box new"><span>生效时间</span><b style="font-family:var(--font-ui);font-size:16px">明日 ${shortDate(addDays(TODAY, 1))}</b></div>
        </div>
        <div class="rc-actions"><button class="btn primary" data-action="go" data-page="plan">看看我的 12 周计划 ${icon('arrow-right')}</button></div>
      </section>`;
    }
    if (m === 'declined') {
      return `<section class="recommend-card calm">
        <div class="rc-eyebrow">${icon('heart')} 你的选择</div>
        <h3>按自己的节奏来</h3>
        <p class="rc-desc">已经尊重你的选择，未来 14 天内不会再提醒这条建议。想重新考虑时，可以随时回来。</p>
        <div class="rc-actions"><button class="btn outline" data-action="undo-decline">重新考虑这条建议</button></div>
      </section>`;
    }
    if (m === 'on_track') {
      return `<section class="recommend-card calm">
        <div class="rc-eyebrow">${icon('sprout')} 「减肥」的观察</div>
        <h3>节奏刚刚好，保持就好</h3>
        <p class="rc-desc">本周 7 日均值下降 ${r.ev.changePct != null ? Math.abs(r.ev.changePct).toFixed(2) : '—'}%，处于温和区间。不需要减少热量，也不需要加练来「加速」。继续好好吃饭、按自己的节奏动一动。</p>
        <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">回到今天</button></div>
      </section>`;
    }
    if (m === 'watch_plateau' || m === 'watch_fast') {
      const plateau = m === 'watch_plateau';
      return `<section class="recommend-card warm">
        <div class="rc-eyebrow">${icon('clock')} 先观察 · 下一次评估在 14 天后</div>
        <h3>${plateau ? '先观察，不急着改' : '先确认，暂时别继续少吃'}</h3>
        <p class="rc-desc">${plateau ? '这一周的周均变化落在平台区间，但单次评估还不能确认平台期。继续按现在的目标吃饭、记录，两周后再看趋势；不需要提前少吃。' : '这一周下降超过 1%，可能受称重时间、饮水和睡眠影响。先确认记录是否完整；如果下一次评估仍然偏快，「减肥」会建议把每日预算加回 100 千卡。如果感到头晕、乏力或月经异常，请及时咨询专业人士。'}</p>
        <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">知道了，继续记录</button></div>
      </section>`;
    }
    if (m === 'protein_first') {
      return `<section class="recommend-card calm">
        <div class="rc-eyebrow">${icon('heart')} 先补蛋白质，不急着减热量</div>
        <h3>把蛋白质，分到每一餐</h3>
        <p class="rc-desc">近 14 天有 ${r.ev.proteinDays} 天蛋白质达标。平台期已确认，但先不减热量：每餐加一掌心的鱼、禽、蛋、奶或豆制品，把蛋白质吃够后再复评。如果吃不够，优先用一份高蛋白食物替换精制主食，而不是单纯少吃。</p>
        <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">我知道了，先这样吃</button></div>
      </section>`;
    }
    if (m === 'underweight') {
      const b = bmiInfo();
      return `<section class="recommend-card warm">
        <div class="rc-eyebrow">${icon('shield')} 请先停下来</div>
        <h3>体重偏轻了，先照顾好自己</h3>
        <p class="rc-desc">按目前的体重（${b ? b.bmi : '—'}，BMI 低于 18.5），「减肥」不会给出继续减脂的建议。这不是需要自责的事。请预约医生或注册营养师，一起看看接下来的体重与饮食安排；这段时间可以先使用记录模式。</p>
        <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">回到今天</button></div>
      </section>`;
    }
    if (m === 'manual') {
      return `<section class="recommend-card calm">
        <div class="rc-eyebrow">${icon('book')} 记录模式</div>
        <h3>只观察，不评判</h3>
        <p class="rc-desc">记录模式不设置热量目标，也不会给出减少热量的建议。${r.ev.effectiveDays ? `近 14 天你已经有 ${r.ev.effectiveDays} 天留下了饮食记录，` : '从今天开始留下第一条记录，'}这本身就是在认真照顾自己。如果之后想获得 12 周计划，可以先和医生或营养师聊聊。</p>
        <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">继续记录今天</button></div>
      </section>`;
    }
    return `<section class="recommend-card calm">
      <div class="rc-eyebrow">${icon('clock')} 数据还不够，这一期不调整</div>
      <h3>再给记录一点时间</h3>
      <p class="rc-desc">这一期的饮食有效记录 ${r.ev.effectiveDays} 天，称重 ${r.ev.readingsRecent + r.ev.readingsPrior} 次。「减肥」需要至少 7 天有效饮食记录、且前后 7 天各至少 3 次称重，才会评估是否调整。这一期不改变任何目标，你也不用补记。</p>
      <div class="rc-actions"><button class="btn soft" data-action="go" data-page="today">回到今天</button></div>
    </section>`;
  }
  function pageReview() {
    const r = computeReview(state), ev = r.ev, target = targetsOn(state, TODAY);
    const copy = REVIEW_HERO[r.mode] || REVIEW_HERO.insufficient;
    const pctTxt = ev.changePct != null ? `${ev.changePct > 0 ? '+' : ev.changePct < 0 ? '−' : ''}${Math.abs(ev.changePct).toFixed(2)}%` : '—';
    const isPlatform = ev.changePct != null && ev.changePct >= -0.2 && ev.changePct <= 0.2;
    const changeTxt = ev.changeKg != null ? `${ev.changeKg > 0 ? '+' : ev.changeKg < 0 ? '−' : ''}${Math.abs(ev.changeKg).toFixed(2)}` : '—';
    const manual = r.mode === 'manual';
    const proteinGood = ev.proteinDays >= Math.ceil(ev.effectiveDays * 0.7) && ev.effectiveDays >= 7;
    const proteinTarget = target ? target.protein : Math.round(state.profile.goal * 1.4);
    return {
      phoneClass: '', nav: '', html: `
      ${topbar({ back: 'today', kicker: '每两周，和身体对一次话', title: '本周回顾' })}
      <section class="review-hero">
        <div class="rh-top"><span class="rh-kicker">近 14 天 · 双周回顾</span><span class="rh-range">${shortDate(addDays(TODAY, -13))} – ${shortDate(TODAY)}</span></div>
        <h2>${copy[0]}</h2>
        <p class="rh-text">${copy[1]}</p>
      </section>
      <div class="review-stats">
        <div class="review-stat ${ev.changeKg != null && ev.changeKg < 0 ? 'good' : ''}"><div class="rs-label">7 日体重变化</div><div class="rs-val">${changeTxt}<small>kg</small></div><div class="rs-sub">${ev.changePct != null ? '周均 ' + pctTxt : '称重不足'}</div></div>
        <div class="review-stat ${ev.effectiveDays >= 7 ? 'good' : ''}"><div class="rs-label">有效饮食日</div><div class="rs-val">${ev.effectiveDays}<small>/14 天</small></div><div class="rs-sub">≥2 主餐且够 60%</div></div>
        <div class="review-stat ${proteinGood ? 'good' : ''}"><div class="rs-label">蛋白质达标</div><div class="rs-val">${manual ? '—' : ev.proteinDays}<small>${manual ? '' : '天'}</small></div><div class="rs-sub">${manual ? '记录模式不评估' : '目标 ' + proteinTarget + ' g/天'}</div></div>
      </div>
      <section class="evidence-card">
        <div class="ev-head"><h3>这期我们看了什么</h3><span>只使用你的记录</span></div>
        <div class="ev-row"><span class="ev-key">最近 7 天均重 · ${ev.readingsRecent} 次称重</span><span class="ev-val">${ev.recentMean != null ? `<b>${ev.recentMean.toFixed(2)}</b> kg` : '记录不足'}</span></div>
        <div class="ev-row"><span class="ev-key">前 7 天均重 · ${ev.readingsPrior} 次称重</span><span class="ev-val">${ev.priorMean != null ? `<b>${ev.priorMean.toFixed(2)}</b> kg` : '记录不足'}</span></div>
        <div class="ev-row"><span class="ev-key">周均变化率</span><span class="ev-val ${isPlatform ? '' : 'good'}">${pctTxt}${ev.changePct != null ? ` · ${ev.changePct < -1 ? '下降偏快' : ev.changePct < -0.2 ? '温和下降区间' : '平台区间 ±0.2%'}` : ''}</span></div>
        <div class="ev-row"><span class="ev-key">有效饮食记录</span><span class="ev-val ${ev.effectiveDays >= 7 ? 'good' : ''}">${ev.effectiveDays} / 14 天 · ${ev.effectiveDays >= 7 ? '足够评估' : '还不够，不调整'}</span></div>
        <div class="ev-row"><span class="ev-key">蛋白质达标天数</span><span class="ev-val ${proteinGood ? 'good' : ''}">${manual ? '记录模式不评估' : `${ev.proteinDays} / ${ev.effectiveDays || 0} 天 · ${proteinGood ? '达标良好' : '还需注意'}`}</span></div>
        <div class="ev-row"><span class="ev-key">近 14 天活动</span><span class="ev-val"><b>${ev.exerciseMinutes}</b> 分钟 · 不计入餐盘</span></div>
      </section>
      ${reviewCardHTML(r)}
      <p class="review-footnote">${icon('shield')} 以上为基于自报记录的规则化建议，不是医疗诊断；如有不适，请咨询专业人士。<br>每 14 天最多调整一次，单次最多 100 千卡。</p>
      <div style="height:22px"></div>`
    };
  }

  function pageSettings() {
    const p = state.profile, plan = state.plan, rv = reviewMini();
    const latest = latestWeight();
    const dayNum = plan ? clamp(diffDays(TODAY, plan.startDay) + 1, 1, 84) : 0;
    const pending = plan && plan.effectiveDay && plan.effectiveDay > TODAY;
    const miniTitle = state.manualOnly ? '记录模式' : plan ? `第 ${dayNum} 天` : '还没有计划';
    const miniBadge = pending ? '<span>明日生效</span>' : plan ? '<span>进行中</span>' : '';
    const miniSub = plan ? `${plan.kcal} 千卡 / 天 · 蛋白 ${plan.protein} g${pending ? ' · 明日切换' : ''}` : state.manualOnly ? '不自设热量目标，只观察记录' : '完成筛查与档案，生成 12 周计划';
    const remIconColor = { breakfast: 'warm', lunch: 'green', dinner: 'warm', weight: 'mist', weekly: 'green' };
    return {
      phoneClass: '', nav: 'me', html: `
      ${topbar({ kicker: '我的节奏', title: '个人中心' })}
      <div class="profile-hero">
        <div class="ph-avatar">${icon('leaf')}</div>
        <div class="profile-main"><div class="profile-name">小禾 <span>${state.manualOnly ? '慢慢记录' : plan ? '稳稳向前' : '新朋友'}</span></div><div class="profile-goal">${p.age} 岁 · ${p.height} cm · 目标 <b>${Number(p.goal).toFixed(1)} kg</b>${latest ? ` · 最新 ${latest.kg.toFixed(1)} kg` : ''}</div></div>
      </div>
      <button class="plan-mini" style="width:calc(100% - 40px);text-align:left" data-action="go" data-page="plan">
        <span class="pm-icon">${icon('sprout')}</span>
        <span class="pm-main" style="display:block"><span class="pm-title">${miniTitle} ${miniBadge}</span><span class="pm-sub" style="display:block">${miniSub}</span></span>
        <span class="pm-arrow">${icon('chevron-right')}</span>
      </button>
      <div class="settings-group-title">我的节奏</div>
      <div class="settings-card">
        <button class="settings-row" data-action="go" data-page="review"><span class="sr-icon warm">${icon('sparkles')}</span><div class="sr-main"><div class="sr-title">本周回顾</div><div class="sr-sub">${rv[1]} · 每 14 天一次</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
        <button class="settings-row" data-action="go" data-page="profile"><span class="sr-icon green">${icon('user')}</span><div class="sr-main"><div class="sr-title">身体档案</div><div class="sr-sub">${p.sex === 'male' ? '男性' : p.sex === 'female' ? '女性' : '不说明'} · ${p.age} 岁 · ${p.height} cm · 目标 ${p.goal.toFixed(1)} kg</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
      </div>
      <div class="settings-group-title">轻轻提醒</div>
      <div class="settings-card">
        ${Object.entries(REMINDERS).map(([key, meta]) => `<div class="settings-row reminder-row"><span class="sr-icon ${remIconColor[key]}">${icon(meta.icon)}</span><div class="sr-main"><div class="sr-title">${meta.label}<button class="time-pill" data-action="reminder-time" data-key="${key}" aria-label="修改${meta.label}时间"><span class="time-tag">${state.reminders[key].time}</span></button></div><div class="sr-sub">${meta.sub}</div></div><button class="toggle" role="switch" aria-checked="${!!state.reminders[key].on}" aria-label="${meta.label}" data-action="toggle-reminder" data-key="${key}"></button></div>`).join('')}
      </div>
      <div class="settings-group-title">数据与隐私</div>
      <div class="settings-card">
        <button class="settings-row" data-action="privacy-sheet"><span class="sr-icon green">${icon('shield')}</span><div class="sr-main"><div class="sr-title">隐私与数据说明</div><div class="sr-sub">不需要账号 · 不联网 · 不会上传</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
        <button class="settings-row" data-action="export-json"><span class="sr-icon green">${icon('download')}</span><div class="sr-main"><div class="sr-title">导出 JSON 备份</div><div class="sr-sub">完整数据 · 含 SHA-256 完整性校验</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
        <button class="settings-row" data-action="export-csv"><span class="sr-icon mist">${icon('download')}</span><div class="sr-main"><div class="sr-title">导出饮食 CSV</div><div class="sr-sub">仅饮食明细 · Excel 可打开（UTF-8 BOM）</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
        <button class="settings-row" data-action="import-json"><span class="sr-icon warm">${icon('upload')}</span><div class="sr-main"><div class="sr-title">从备份恢复</div><div class="sr-sub">校验后由你确认 · 恢复会替换当前数据</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
        <button class="settings-row danger" data-action="clear-data"><span class="sr-icon danger">${icon('trash')}</span><div class="sr-main"><div class="sr-title">清空全部数据</div><div class="sr-sub">永久删除本机上的记录，需再次确认</div></div><div class="sr-right">${icon('chevron-right')}</div></button>
      </div>
      <div class="settings-footer">
        <div class="privacy-pill">${icon('lock')} 本地存储 · 无网络权限 · 无账号系统</div>
        <br><br><b>减肥 LOSEWEIGHT</b>v1.0 交互原型 · 示例数据仅用于演示<br>好好吃饭，就是照顾自己。
      </div>
      <input type="file" id="import-file" accept=".json,application/json" hidden>`
    };
  }

  // ---------------------------------------------------------------- 交互层：路由、反馈与弹层
  const app = $('#app'), phone = $('#phone'), sheetRoot = $('#sheet-root'), toastRoot = $('#toast-root'), footerRoot = $('#footer-root');
  const PAGE_FILES = { welcome: 'index.html', screening: 'screening.html', profile: 'profile.html', plan: 'plan.html', today: 'today.html', diary: 'diary.html', search: 'search.html', exercise: 'exercise.html', weight: 'weight.html', review: 'review.html', settings: 'settings.html' };
  let toastTimer = null;

  function showToast(msg) {
    toastRoot.innerHTML = `<div class="toast" role="status">${icon('check')}<span>${esc(msg)}</span></div>`;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { toastRoot.innerHTML = ''; }, 2300);
  }
  function openSheet(html) { sheetRoot.innerHTML = html; }
  function closeSheet() { sheetRoot.innerHTML = ''; ui.portion = null; ui.exerciseForm = null; ui.reminderKey = null; ui.pendingImport = null; }
  function goTo(page, query = '') {
    const href = PAGE_FILES[page] || 'today.html';
    const next = query ? `${href}?${query}` : href;
    if (location.href.split('?')[0].endsWith('/' + href) && !query) { render(); return; }
    location.href = next;
  }
  function renderPage(name) {
    if (name === 'screening') return pageScreening();
    if (name === 'profile') return pageProfile();
    if (name === 'plan') return pagePlan();
    if (name === 'diary') return pageDiary();
    if (name === 'search') return pageSearch();
    if (name === 'exercise') return pageExercise();
    if (name === 'weight') return pageWeight();
    if (name === 'review') return pageReview();
    if (name === 'settings') return pageSettings();
    if (name === 'welcome') return pageWelcome();
    return pageToday();
  }
  function render(keepScroll = false) {
    const page = renderPage(ui.screen);
    const scrollTop = app.scrollTop;
    $('#statusbar').innerHTML = statusbar();
    phone.className = 'phone ' + (page.phoneClass || '') + (page.nav ? ' has-nav' : '') + (page.actionbar ? ' has-actionbar' : '');
    app.innerHTML = page.html;
    footerRoot.innerHTML = (page.actionbar || '') + (page.nav ? bottomNav(page.nav) : '');
    document.body.dataset.screen = ui.screen;
    app.scrollTop = keepScroll ? scrollTop : 0;
  }
  function dialogShell(o) {
    return `<div class="sheet-backdrop centered" data-action="close-sheet">
      <div class="dialog" data-action="noop" role="dialog" aria-modal="true" aria-label="${esc(o.title)}">
        <div class="dialog-icon">${icon(o.iconName || 'info')}</div>
        <h3>${o.title}</h3><p>${o.body}</p>
        <div class="sheet-actions">
          ${o.cancelLabel === null ? '' : `<button class="btn soft" data-action="close-sheet">${o.cancelLabel || '再想想'}</button>`}
          <button class="btn ${o.danger ? 'danger' : 'primary'}" data-action="${o.confirmAction}" ${o.confirmAttrs || ''}>${o.confirmLabel || '好的'}</button>
        </div>
      </div></div>`;
  }

  // ---------------------------------------------------------------- 食物份量与餐次
  function portionMealButtons() {
    return `<div class="segmented" role="group" aria-label="加入哪一餐">${MEALS.map((m) => `<button type="button" data-action="portion-meal" data-meal="${m}" aria-pressed="${ui.portion.meal === m}">${MEAL_LABEL[m]}</button>`).join('')}</div>`;
  }
  function syncPortionPreview() {
    const p = ui.portion; if (!p) return;
    const f = FOOD_MAP[p.foodId]; if (!f) return;
    const n = calcEntry(f, p.grams);
    const set = (id, val) => { const el = $(id); if (el) el.textContent = val; };
    set('#pn-kcal', n.kcal); set('#pn-p', fmt1(n.p)); set('#pn-f', fmt1(n.f)); set('#pn-c', fmt1(n.c));
    $$('[data-action="portion-chip"]').forEach((b) => b.setAttribute('aria-pressed', String(Number(b.dataset.grams) === p.grams && b.dataset.label === p.portionLabel)));
    const mealWrap = $('#portion-meal-wrap');
    if (mealWrap) mealWrap.innerHTML = portionMealButtons();
    const save = $('[data-action="save-portion"]');
    if (save) save.innerHTML = `${p.entryId ? '保存修改' : '加入' + MEAL_LABEL[p.meal]} ${icon('check')}`;
  }
  function openPortionSheet() {
    const p = ui.portion; if (!p) return;
    const f = FOOD_MAP[p.foodId]; if (!f) return;
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="调整份量">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>${p.entryId ? '调整份量' : '添加一份食物'}</h3><div class="sub">每 100 克约 ${f.kcal} 千卡 · 估算值</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="portion-hero"><div class="food-tile ${f.cat}">${f.tile}</div><div><div class="ph-name">${esc(f.name)}</div><div class="ph-base">蛋白 ${fmt1(f.p)} g · 碳水 ${fmt1(f.c)} g · 脂肪 ${fmt1(f.f)} g / 100 克</div></div></div>
      <div class="stepper">
        <button type="button" data-action="portion-step" data-delta="-10" aria-label="减少 10 克">${icon('minus')}</button>
        <div class="st-value"><input id="portion-grams" type="text" inputmode="decimal" autocomplete="off" value="${p.grams}" aria-label="食用克数"><span>克</span></div>
        <button type="button" data-action="portion-step" data-delta="10" aria-label="增加 10 克">${icon('plus')}</button>
      </div>
      <div class="portion-row"><span class="pr-label">常用份量</span><span class="tiny muted">也可以直接填克数</span></div>
      <div class="portion-chips">${f.portions.map((pt) => `<button type="button" class="chip" data-action="portion-chip" data-grams="${pt.grams}" data-label="${esc(pt.label)}" aria-pressed="${p.grams === pt.grams && p.portionLabel === pt.label}">${esc(pt.label)} · ${pt.grams}g</button>`).join('')}</div>
      <div class="portion-nutrition">
        <div class="pn-kcal"><span>热量</span><b id="pn-kcal">0</b><small>千卡</small></div>
        <div><span>蛋白</span><b id="pn-p">0</b><small>g</small></div>
        <div><span>碳水</span><b id="pn-c">0</b><small>g</small></div>
        <div><span>脂肪</span><b id="pn-f">0</b><small>g</small></div>
      </div>
      <div class="portion-meal"><div class="pr-label" style="margin-bottom:8px">记录到哪一餐</div><div id="portion-meal-wrap">${portionMealButtons()}</div></div>
      <div class="portion-note">${icon('info')}<span>营养值随份量按比例估算。保存的是此刻的快照，之后更新食物库不会改动历史记录。</span></div>
      <div class="sheet-actions">
        ${p.entryId ? `<button class="btn soft" data-action="delete-entry-current">${icon('trash')} 删除</button>` : `<button class="btn soft" data-action="close-sheet">先不加</button>`}
        <button class="btn primary" data-action="save-portion">${p.entryId ? '保存修改' : '加入' + MEAL_LABEL[p.meal]} ${icon('check')}</button>
      </div>
    </div></div>`);
    syncPortionPreview();
  }
  function savePortion() {
    const p = ui.portion; if (!p) return;
    const grams = Math.round(Number(p.grams) * 10) / 10;
    if (!Number.isFinite(grams) || grams < 1 || grams > 5000) { showToast('请填写 1–5000 克之间的份量'); return; }
    const f = FOOD_MAP[p.foodId]; if (!f) return;
    const n = calcEntry(f, grams);
    const snapshot = { foodId: f.id, name: f.name, grams, portionLabel: p.portionLabel || '', meal: p.meal, day: p.day, ...n };
    if (p.entryId) {
      const e = state.logs.find((x) => x.id === p.entryId);
      if (e) Object.assign(e, snapshot, { editedAt: Date.now() });
      closeSheet(); saveState(); showToast('已保存修改');
    } else {
      state.logs.push({ id: uid('e'), ...snapshot, at: Date.now() });
      const from = ui.from === 'today' ? 'today' : 'diary';
      const dayQ = p.day && p.day !== TODAY ? `?day=${p.day}` : '';
      saveState();
      if (ui.screen === 'search' && from === 'today' && ui.addDay === TODAY) { closeSheet(); goTo('today'); return; }
      if (ui.screen === 'search' && from === 'diary') { closeSheet(); saveState(); goTo('diary', dayQ ? dayQ.slice(1) : ''); return; }
      closeSheet(); saveState(); render(true); showToast(`已加入${MEAL_LABEL[p.meal]} · ${n.kcal} 千卡`);
    }
    if (ui.screen === 'diary' || ui.screen === 'today') render(true);
  }
  function deleteEntryCurrent() {
    const p = ui.portion; if (!p || !p.entryId) return;
    state.logs = state.logs.filter((e) => e.id !== p.entryId);
    closeSheet(); saveState(); render(true); showToast('已删除这条记录');
  }

  // ---------------------------------------------------------------- 体重、步数与活动弹层
  function openWeightSheet() {
    const latest = latestWeight();
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="记录体重">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>轻轻记一笔</h3><div class="sub">同一天多次称重只保留最后一次。可以在早上起床后、如厕后称。</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="field"><label for="weight-kg">今天称的体重</label><div class="input-wrap"><input id="weight-kg" type="text" inputmode="decimal" autocomplete="off" maxlength="5" placeholder="${latest ? latest.kg.toFixed(1) : '60.0'}" value=""><span class="unit">kg</span></div></div>
      <p class="tiny muted" style="line-height:1.7;margin-top:9px">体重会随饮水、睡眠和月经周期波动。我们更看重 7 日均值，不评价某一天的数字。</p>
      <div class="sheet-actions"><button class="btn soft" data-action="close-sheet">取消</button><button class="btn primary" data-action="save-weight">${icon('check')} 保存体重</button></div>
    </div></div>`);
    setTimeout(() => { const el = $('#weight-kg'); if (el) el.focus(); }, 120);
  }
  function saveWeight() {
    const raw = ($('#weight-kg') || {}).value || '';
    const kg = Math.round(Number(raw) * 10) / 10;
    if (!Number.isFinite(kg) || kg < 30 || kg > 250) { showToast('请填写 30–250 kg 之间的体重'); return; }
    const existing = state.weights.find((w) => w.day === TODAY);
    if (existing) { existing.kg = kg; existing.at = Date.now(); }
    else state.weights.push({ id: uid('w'), day: TODAY, kg, at: Date.now() });
    closeSheet(); saveState(); render(true); showToast(`已记录 ${kg.toFixed(1)} kg`);
  }
  function openStepsSheet() {
    const current = state.steps[TODAY] || 0;
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="更新步数">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>今天走了多少步？</h3><div class="sub">原型仅支持手动记录，不读取手机传感器或健康平台。</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="field"><label for="steps-input">今日累计步数</label><div class="input-wrap"><input id="steps-input" type="text" inputmode="numeric" autocomplete="off" maxlength="6" value="${current}" placeholder="6000"><span class="unit">步</span></div></div>
      <div class="sheet-actions"><button class="btn soft" data-action="close-sheet">取消</button><button class="btn primary" data-action="save-steps">${icon('check')} 保存步数</button></div>
    </div></div>`);
  }
  function saveSteps() {
    const n = Math.round(Number((($('#steps-input') || {}).value || '').replace(/,/g, '')));
    if (!Number.isFinite(n) || n < 0 || n > 200000) { showToast('请填写 0–200,000 之间的步数'); return; }
    state.steps[TODAY] = n; closeSheet(); saveState(); render(true); showToast(`已记录 ${n.toLocaleString('en-US')} 步`);
  }
  function openExerciseSheet() {
    if (!ui.exerciseForm) ui.exerciseForm = { type: 'walk', minutes: 30 };
    const f = ui.exerciseForm, ex = EXERCISE_MAP[f.type] || EXERCISE_MAP.walk;
    const kcal = exerciseKcal(ex, Number(f.minutes) || 0);
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="添加活动">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>记一次活动</h3><div class="sub">估算消耗只作参考，不会加回餐盘预算。</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="field"><div class="field-label">活动类型</div><div class="activity-list" role="group" aria-label="活动类型">${EXERCISES.map((x) => `<button type="button" class="activity-option" data-action="exercise-type" data-type="${x.id}" aria-pressed="${f.type === x.id}"><span class="ao-title">${x.name}<span class="ao-check">${icon('check')}</span></span><span class="ao-sub">约 ${exerciseKcal(x, 30)} 千卡 / 30 分钟</span></button>`).join('')}</div></div>
      <div class="field"><label for="exercise-minutes">持续时长（分钟）</label><div class="input-wrap"><input id="exercise-minutes" type="text" inputmode="numeric" autocomplete="off" maxlength="3" value="${f.minutes}" placeholder="30"><span class="unit">分钟</span></div></div>
      <div class="portion-note" style="margin-top:12px">${icon('info')}<span>本次估算消耗约 <b id="exercise-kcal" style="color:var(--green-800)">${kcal}</b> 千卡。数据基于活动代谢当量与你最近的体重粗估。</span></div>
      <div class="sheet-actions"><button class="btn soft" data-action="close-sheet">取消</button><button class="btn primary" data-action="save-exercise">${icon('check')} 保存活动</button></div>
    </div></div>`);
  }
  function syncExercisePreview() {
    const f = ui.exerciseForm; if (!f) return;
    const ex = EXERCISE_MAP[f.type] || EXERCISE_MAP.walk;
    const label = $('#exercise-kcal'); if (label) label.textContent = exerciseKcal(ex, Number(f.minutes) || 0);
  }
  function saveExercise() {
    const f = ui.exerciseForm; if (!f) return;
    const minutes = Math.round(Number((($('#exercise-minutes') || {}).value || '').trim()));
    if (!Number.isFinite(minutes) || minutes < 1 || minutes > 600) { showToast('请填写 1–600 分钟之间的时长'); return; }
    const ex = EXERCISE_MAP[f.type] || EXERCISE_MAP.walk;
    state.exercises.push({ id: uid('x'), day: TODAY, type: ex.id, name: ex.name, minutes, met: ex.met, kcal: exerciseKcal(ex, minutes), isStrength: ex.id === 'strength' });
    closeSheet(); saveState(); render(true); showToast(`已记录 ${ex.name} ${minutes} 分钟`);
  }

  // ---------------------------------------------------------------- 筛查、档案与计划
  function submitProfile() {
    const d = ui.profileDraft; if (!d) return;
    const res = computePlan(d);
    if (!res.ok) { showToast(res.message); return; }
    const hadPlan = !!state.plan;
    const profile = { sex: d.sex || 'unspecified', age: Number(d.age), height: Number(d.height), weight: Number(d.weight), goal: Number(d.goal), activity: d.activity || 'light' };
    state.profile = profile;
    state.onboarded = true; state.consent = true; state.manualOnly = false;
    if (state.screening) state.screening.completed = true;
    const prev = hadPlan && state.plan ? { kcal: state.plan.kcal, protein: state.plan.protein, fat: state.plan.fat, carbs: state.plan.carbs } : null;
    state.plan = { ...res, id: uid('plan'), startDay: TODAY, effectiveDay: TODAY, previous: prev && (prev.kcal !== res.kcal || prev.protein !== res.protein) ? prev : null };
    state.review = Object.assign({}, state.review, { declined: false, accepted: false, plateauWatch: false, fastWatch: false });
    ui.profileDraft = null;
    saveState();
    goTo('plan');
  }
  function manualMode() {
    state.manualOnly = true; state.onboarded = true; state.consent = true;
    state.screening.completed = true;
    state.plan = null;
    state.review = { plateauWatch: false, declined: false, accepted: false, fastWatch: false };
    saveState();
    goTo('today');
  }
  function acceptAdjust() {
    const r = computeReview();
    if (!(r.mode === 'plateau' || r.mode === 'increase') || !state.plan) return;
    const old = { kcal: state.plan.kcal, protein: state.plan.protein, fat: state.plan.fat, carbs: state.plan.carbs };
    state.plan = { ...state.plan, kcal: r.newKcal, protein: r.newMacros.protein, fat: r.newMacros.fat, carbs: r.newMacros.carbs, effectiveDay: addDays(TODAY, 1), previous: old, adjustedOn: TODAY };
    state.review = Object.assign({}, state.review, { accepted: true, declined: false });
    saveState(); render(true); showToast('已采纳 · 新目标明天开始生效，今天保持不变');
  }
  function declineAdjust() {
    state.review = Object.assign({}, state.review, { declined: true, accepted: false });
    saveState(); render(true); showToast('已保持现在的节奏');
  }

  // ---------------------------------------------------------------- 导出、校验与恢复
  const BACKUP_KEYS = ['onboarded', 'consent', 'manualOnly', 'screening', 'profile', 'plan', 'logs', 'weights', 'exercises', 'steps', 'water', 'reminders', 'favorites', 'review'];
  function stableStringify(value) {
    if (value === null || typeof value !== 'object') return JSON.stringify(value);
    if (Array.isArray(value)) return '[' + value.map(stableStringify).join(',') + ']';
    return '{' + Object.keys(value).sort().filter((k) => value[k] !== undefined).map((k) => JSON.stringify(k) + ':' + stableStringify(value[k])).join(',') + '}';
  }
  async function sha256Hex(text) {
    if (!(window.crypto && window.crypto.subtle)) throw new Error('当前环境不支持 Web Crypto，无法计算 SHA-256');
    const buf = await window.crypto.subtle.digest('SHA-256', new TextEncoder().encode(text));
    return Array.from(new Uint8Array(buf)).map((b) => b.toString(16).padStart(2, '0')).join('');
  }
  function backupPayload() {
    const data = {};
    BACKUP_KEYS.forEach((k) => { data[k] = state[k] === undefined ? blankState()[k] : state[k]; });
    return { schema: 'loseweight-backup', version: 1, app: '减肥 LOSEWEIGHT', exportedAt: new Date().toISOString(), data };
  }
  function triggerDownload(filename, content, mime) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a'); a.href = url; a.download = filename;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1500);
  }
  async function exportJson() {
    try {
      const payload = backupPayload();
      const checksum = await sha256Hex(stableStringify(payload));
      const envelope = { ...payload, integrity: { algorithm: 'SHA-256', checksum } };
      triggerDownload(`loseweight-backup-${TODAY}.json`, JSON.stringify(envelope, null, 2), 'application/json;charset=utf-8');
      showToast('JSON 备份已导出 · 含 SHA-256 校验');
    } catch (err) { showToast('导出失败：' + (err && err.message ? err.message : '未知错误')); }
  }
  function csvCell(v) {
    const s = v == null ? '' : String(v);
    return /[",\r\n]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s;
  }
  function exportCsv() {
    const header = ['日期', '餐次', '食物名称', '份量_克', '份量描述', '热量_千卡', '蛋白质_g', '碳水_g', '脂肪_g', '记录时间'];
    const rows = state.logs.slice().sort((a, b) => a.day === b.day ? (a.at || 0) - (b.at || 0) : a.day.localeCompare(b.day)).map((e) => [e.day, MEAL_LABEL[e.meal] || e.meal, e.name, e.grams, e.portionLabel || '', e.kcal, e.p, e.c, e.f, e.at ? new Date(e.at).toLocaleString('zh-CN', { hour12: false }) : '']);
    const csv = '\uFEFF' + [header, ...rows].map((r) => r.map(csvCell).join(',')).join('\r\n');
      triggerDownload(`loseweight-meals-${TODAY}.csv`, csv, 'text/csv;charset=utf-8');
    showToast(`饮食 CSV 已导出 · ${rows.length} 条记录`);
  }
  async function importJsonFile(file) {
    if (!file) return;
    try {
      if (file.size > 5 * 1024 * 1024) throw new Error('备份文件超过 5 MB，不支持导入');
      const text = await file.text();
      let obj;
      try { obj = JSON.parse(text.replace(/^\uFEFF/, '')); } catch (_) { throw new Error('这不是有效的 JSON 文件'); }
      if (!obj || obj.schema !== 'loseweight-backup' || obj.version !== 1) throw new Error('不是受支持的减肥备份（需为 v1）');
      if (!obj.data || typeof obj.data !== 'object' || !Array.isArray(obj.data.logs) || !Array.isArray(obj.data.weights)) throw new Error('备份缺少饮食或体重数据');
      if (!obj.integrity || obj.integrity.algorithm !== 'SHA-256' || !/^[a-f0-9]{64}$/i.test(obj.integrity.checksum || '')) throw new Error('备份缺少有效的 SHA-256 校验值，无法确认完整性');
      const { integrity, ...payload } = obj;
      const digest = await sha256Hex(stableStringify(payload));
      if (digest.toLowerCase() !== integrity.checksum.toLowerCase()) throw new Error('完整性校验失败：备份文件可能已损坏或被修改');
      ui.pendingImport = obj;
      const d = obj.data;
      const when = obj.exportedAt ? new Date(obj.exportedAt).toLocaleString('zh-CN', { hour12: false }) : '未知时间';
      openSheet(dialogShell({
        iconName: 'shield', title: '备份校验通过', confirmAction: 'confirm-import', confirmLabel: '替换并恢复',
        body: `导出时间：${esc(when)}<br>包含 <b>${d.logs.length}</b> 条饮食、<b>${d.weights.length}</b> 条体重${Array.isArray(d.exercises) ? `、<b>${d.exercises.length}</b> 条活动` : ''}。<br><br>恢复会用这份备份<b>替换当前全部本机数据</b>，不会合并。确认继续吗？`
      }));
    } catch (err) {
      openSheet(dialogShell({ iconName: 'info', title: '无法恢复这份备份', body: esc(err && err.message ? err.message : '读取文件失败') + '<br><br>当前数据没有被改动。', confirmAction: 'close-sheet', confirmLabel: '知道了', cancelLabel: null }));
    }
  }
  function confirmImport() {
    const obj = ui.pendingImport; if (!obj) return;
    const base = blankState();
    const next = Object.assign(base, obj.data);
    next.v = 1;
    next.reminders = Object.assign({}, base.reminders, obj.data.reminders || {});
    state = next;
    ui.pendingImport = null;
    saveState(); closeSheet();
    if (ui.screen === 'welcome') { location.href = 'today.html'; return; }
    render(); showToast('已从备份恢复，数据只保存在本机');
  }
  function confirmClear() {
    try { localStorage.removeItem(STORE_KEY); } catch (_) {}
    state = blankState();
    closeSheet();
    location.href = 'index.html';
  }
  function openPrivacySheet() {
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="隐私与数据说明">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>你的记录，留在自己手里</h3><div class="sub">减肥 v1.0 · 本地优先</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="portion-note" style="margin-top:0">${icon('lock')}<span><b>只存在本机。</b> 档案、饮食、体重、活动与提醒设置保存在这台设备的应用本地存储中，不需要账号，不向服务器上传，也不请求网络权限。</span></div>
      <div class="portion-note">${icon('download')}<span><b>你随时可以带走。</b> JSON 备份包含完整数据与 SHA-256 完整性校验；CSV 仅导出饮食明细，方便在表格软件中查看。请自行妥善保管导出的文件。</span></div>
      <div class="portion-note">${icon('info')}<span><b>卸载或清空会移除记录。</b> 原型阶段通过浏览器本地存储模拟；正式 Android 版卸载应用会清除数据库，请在卸载前先导出备份。</span></div>
      <div class="portion-note">${icon('heart')}<span><b>不是医疗器械。</b> 估算与建议仅用于日常自我管理，不用于诊断或治疗，也不能替代医生或注册营养师的意见。</span></div>
      <div class="sheet-actions"><button class="btn primary" data-action="close-sheet">知道了</button></div>
    </div></div>`);
  }
  function openReminderSheet(key) {
    const meta = REMINDERS[key]; if (!meta) return;
    const cur = state.reminders[key] || { on: false, time: '08:00' };
    openSheet(`<div class="sheet-backdrop" data-action="close-sheet"><div class="sheet" data-action="noop" role="dialog" aria-modal="true" aria-label="修改提醒时间">
      <div class="sheet-grab"></div>
      <div class="sheet-head"><div><h3>${meta.label}</h3><div class="sub">${meta.sub} · 原型只保存你的设置，不发送真实系统通知</div></div><button class="icon-btn ghost" data-action="close-sheet" aria-label="关闭">${icon('close')}</button></div>
      <div class="field"><label for="reminder-time-input">提醒时间</label><div class="input-wrap"><input id="reminder-time-input" type="time" value="${cur.time}" step="60"><span class="unit">每天</span></div></div>
      <div class="sheet-actions"><button class="btn soft" data-action="close-sheet">取消</button><button class="btn primary" data-action="save-reminder-time" data-key="${key}">${icon('check')} 保存时间</button></div>
    </div></div>`);
  }
  function saveReminderTime(key) {
    const el = $('#reminder-time-input');
    const val = el ? el.value : '';
    if (!/^\d{2}:\d{2}$/.test(val)) { showToast('请选择有效的时间'); return; }
    if (!state.reminders[key]) state.reminders[key] = { on: false, time: val };
    state.reminders[key].time = val;
    closeSheet(); saveState(); render(true); showToast(`提醒时间已设为 ${val}`);
  }

  // ---------------------------------------------------------------- 事件委托
  const CLICK_ACTIONS = {
    'go': (el) => goTo(el.dataset.page),
    'start-flow': () => goTo('screening'),
    'screening-answer': (el) => { state.screening.answers[el.dataset.key] = el.dataset.value === 'yes'; saveState(); render(true); },
    'continue-profile': () => { state.screening.completed = true; saveState(); goTo('profile'); },
    'manual-mode': manualMode,
    'profile-sex': (el) => { ui.profileDraft.sex = el.dataset.value; render(true); },
    'profile-activity': (el) => { ui.profileDraft.activity = el.dataset.value; render(true); },
    'profile-submit': submitProfile,
    'plan-start': () => goTo('today'),
    'open-day': (el) => goTo('diary', 'day=' + el.dataset.day),
    'future-day': () => showToast('还没到那一天，先把今天过好'),
    'quick-food': () => goTo('search', `meal=${encodeURIComponent(ui.searchMeal)}&from=today`),
    'quick-water': () => {
      const next = (state.water[TODAY] || 0) + 250;
      state.water[TODAY] = next; saveState(); render(true); showToast(`已记录 250 ml · 今天共 ${next} ml`);
    },
    'open-search-meal': (el) => {
      ui.searchMeal = el.dataset.meal || DEFAULT_MEAL;
      ui.from = el.dataset.from || 'diary';
      ui.addDay = el.dataset.day || TODAY;
      ui.searchQuery = ''; ui.searchCat = 'all';
      const q = new URLSearchParams({ meal: ui.searchMeal, from: ui.from });
      if (el.dataset.day) q.set('day', el.dataset.day);
      goTo('search', q.toString());
    },
    'open-entry': (el) => {
      const e = state.logs.find((x) => x.id === el.dataset.id); if (!e) return;
      const f = FOOD_MAP[e.foodId];
      if (!f) { showToast('这条示例记录暂不支持编辑'); return; }
      ui.portion = { foodId: f.id, grams: e.grams, meal: e.meal, portionLabel: e.portionLabel || '', entryId: e.id, day: e.day };
      openPortionSheet();
    },
    'diary-prev': (el) => { ui.day = el.dataset.day; history.replaceState(null, '', '?day=' + ui.day); render(); },
    'diary-next': (el) => { if (ui.day >= TODAY) return; ui.day = el.dataset.day; history.replaceState(null, '', '?day=' + ui.day); render(); },
    'search-back': () => {
      if (ui.from === 'today') goTo('today');
      else goTo('diary', ui.searchMeal && ui.addDay && ui.addDay !== TODAY ? 'day=' + ui.addDay : '');
    },
    'search-meal': (el) => { ui.searchMeal = el.dataset.meal; render(true); },
    'search-cat': (el) => { ui.searchCat = el.dataset.cat; render(true); },
    'search-clear': () => { ui.searchQuery = ''; ui.searchCat = 'all'; render(true); const inp = $('#food-search-input'); if (inp) inp.focus(); },
    'pick-food': (el) => {
      const f = FOOD_MAP[el.dataset.id]; if (!f) return;
      const pt = f.portions.find((x) => x.grams === f.defaultGrams);
      ui.portion = { foodId: f.id, grams: f.defaultGrams, meal: ui.searchMeal, portionLabel: pt ? pt.label : '', entryId: null, day: ui.addDay <= TODAY ? ui.addDay : TODAY };
      openPortionSheet();
    },
    'portion-step': (el) => { const p = ui.portion; if (!p) return; p.grams = clamp(Math.round((Number(p.grams) || 0) + Number(el.dataset.delta)), 10, 5000); p.portionLabel = ''; const inp = $('#portion-grams'); if (inp) inp.value = p.grams; syncPortionPreview(); },
    'portion-chip': (el) => { const p = ui.portion; if (!p) return; p.grams = Number(el.dataset.grams); p.portionLabel = el.dataset.label || ''; const inp = $('#portion-grams'); if (inp) inp.value = p.grams; syncPortionPreview(); },
    'portion-meal': (el) => { if (!ui.portion) return; ui.portion.meal = el.dataset.meal; syncPortionPreview(); },
    'save-portion': savePortion,
    'delete-entry-current': deleteEntryCurrent,
    'open-weight-sheet': openWeightSheet,
    'save-weight': saveWeight,
    'trend-range': (el) => { ui.trendDays = Number(el.dataset.days); render(true); },
    'steps-sheet': openStepsSheet,
    'save-steps': saveSteps,
    'exercise-sheet': openExerciseSheet,
    'exercise-type': (el) => { if (!ui.exerciseForm) ui.exerciseForm = { minutes: 30 }; ui.exerciseForm.type = el.dataset.type; openExerciseSheet(); },
    'save-exercise': saveExercise,
    'delete-exercise': (el) => { state.exercises = state.exercises.filter((x) => x.id !== el.dataset.id); saveState(); render(true); showToast('已删除这条活动'); },
    'accept-adjust': acceptAdjust,
    'decline-adjust': declineAdjust,
    'undo-decline': () => { state.review = Object.assign({}, state.review, { declined: false }); saveState(); render(true); showToast('可以重新考虑这条建议了'); },
    'privacy-sheet': openPrivacySheet,
    'export-json': exportJson,
    'export-csv': exportCsv,
    'import-json': () => { const input = $('#import-file'); if (input) { input.value = ''; input.click(); } },
    'confirm-import': confirmImport,
    'clear-data': () => openSheet(dialogShell({
      iconName: 'trash', title: '清空全部本机数据？', danger: true, confirmAction: 'confirm-clear', confirmLabel: '确认清空', cancelLabel: '先保留',
      body: '这会永久删除这台设备上的身体档案、计划、全部饮食、体重、活动记录与设置。该操作无法撤销。<br><br>如果还想保留，建议先取消并导出一份 JSON 备份。'
    })),
    'confirm-clear': confirmClear,
    'close-sheet': closeSheet,
    'noop': () => {},
    'toggle-reminder': (el) => {
      const key = el.dataset.key; if (!state.reminders[key]) return;
      state.reminders[key].on = !state.reminders[key].on; saveState(); render(true);
      showToast(`${REMINDERS[key].label}已${state.reminders[key].on ? '开启' : '关闭'} · 原型不发送真实通知`);
    },
    'reminder-time': (el) => openReminderSheet(el.dataset.key),
    'save-reminder-time': (el) => saveReminderTime(el.dataset.key)
  };
  document.addEventListener('click', (e) => {
    const el = e.target.closest('[data-action]');
    if (!el) return;
    const fn = CLICK_ACTIONS[el.dataset.action];
    if (fn) { e.preventDefault(); fn(el); }
  });
  document.addEventListener('input', (e) => {
    const t = e.target;
    if (t.id === 'food-search-input') {
      ui.searchQuery = t.value;
      const results = $('#search-results'); if (results) results.innerHTML = searchResultsHTML();
      const clear = $('#search-clear-btn'); if (clear) clear.hidden = !t.value;
      return;
    }
    if (t.id === 'portion-grams') {
      if (!ui.portion) return;
      const clean = t.value.replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1');
      if (clean !== t.value) t.value = clean;
      ui.portion.grams = clean === '' ? 0 : Number(clean);
      ui.portion.portionLabel = '';
      syncPortionPreview();
      return;
    }
    if (t.dataset && t.dataset.field && ui.profileDraft) {
      const k = t.dataset.field;
      let clean = t.value.replace(/[^\d.]/g, '').replace(/(\..*)\./g, '$1');
      if (k === 'age') clean = clean.replace(/\./g, '');
      if (clean !== t.value) t.value = clean;
      ui.profileDraft[k] = clean;
      const res = computePlan(ui.profileDraft);
      const preview = $('#plan-preview'); if (preview) preview.innerHTML = planPreviewHTML(res);
      const cta = $('#profile-cta'); if (cta) cta.disabled = !res.ok;
      return;
    }
    if (t.id === 'exercise-minutes') {
      if (!ui.exerciseForm) ui.exerciseForm = { type: 'walk', minutes: 30 };
      const clean = t.value.replace(/[^\d]/g, ''); if (clean !== t.value) t.value = clean;
      ui.exerciseForm.minutes = clean;
      syncExercisePreview();
    }
  });
  document.addEventListener('change', (e) => {
    if (e.target && e.target.id === 'import-file') importJsonFile(e.target.files && e.target.files[0]);
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && sheetRoot.innerHTML) closeSheet();
    if (e.key === 'Enter' && e.target) {
      if (e.target.id === 'weight-kg') { e.preventDefault(); saveWeight(); }
      if (e.target.id === 'steps-input') { e.preventDefault(); saveSteps(); }
      if (e.target.id === 'exercise-minutes') { e.preventDefault(); saveExercise(); }
      if (e.target.id === 'portion-grams') { e.preventDefault(); const btn = $('[data-action="save-portion"]'); if (btn) btn.click(); }
    }
  });

  render();
})();
