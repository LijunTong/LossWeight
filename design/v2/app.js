'use strict';

/* =========================================================
   减肥 · 夜色琥珀原型
   单页 HTML 原型：hash 路由 + localStorage 演示数据。
   只用于确认信息架构、视觉、文案和交互，不是 Android 实现。
   ========================================================= */

/* ---------- 小工具 ---------- */
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const clamp = (n, min, max) => Math.min(max, Math.max(min, n));
const fmt = (n) => Math.round(n).toLocaleString('zh-CN');
const one = (n) => (Math.round(n * 10) / 10).toFixed(1);
const pad2 = (n) => String(n).padStart(2, '0');
const isoOf = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
const TODAY = isoOf(new Date());
const WEEKDAYS = '日一二三四五六';
const dateLabel = (iso) => {
  const d = new Date(iso + 'T00:00:00');
  return `${d.getMonth() + 1}月${d.getDate()}日 · 周${WEEKDAYS[d.getDay()]}`;
};
const dateShort = (iso) => {
  const d = new Date(iso + 'T00:00:00');
  return `${d.getMonth() + 1}/${d.getDate()}`;
};
const addDays = (iso, n) => {
  const d = new Date(iso + 'T00:00:00');
  d.setDate(d.getDate() + n);
  return isoOf(d);
};
const sum = (arr, fn) => arr.reduce((s, x) => s + fn(x), 0);
const average = (arr) => (arr.length ? arr.reduce((a, b) => a + b, 0) / arr.length : null);
const uid = () => Math.random().toString(36).slice(2, 9);

/* ---------- 图标（线性 SVG，不用 emoji） ---------- */
const ICON = {
  back: '<svg class="ico" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg>',
  home: '<svg class="ico" viewBox="0 0 24 24"><path d="M4 11l8-6.5 8 6.5v8.5a1 1 0 0 1-1 1h-4.5v-6h-5v6H5a1 1 0 0 1-1-1z"/></svg>',
  list: '<svg class="ico" viewBox="0 0 24 24"><path d="M5 6h14M5 12h14M5 18h9"/></svg>',
  chart: '<svg class="ico" viewBox="0 0 24 24"><path d="M4 19V5M4 19h16M8 15l4-5 3 3 5-7"/></svg>',
  user: '<svg class="ico" viewBox="0 0 24 24"><circle cx="12" cy="8" r="3.4"/><path d="M5 20c.8-4 3.4-6 7-6s6.2 2 7 6"/></svg>',
  plus: '<svg class="ico" viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></svg>',
  search: '<svg class="ico" viewBox="0 0 24 24"><circle cx="11" cy="11" r="6.5"/><path d="M16 16l4 4"/></svg>',
  water: '<svg class="ico" viewBox="0 0 24 24"><path d="M12 3.5c3.2 4 5.5 6.8 5.5 9.6a5.5 5.5 0 1 1-11 0c0-2.8 2.3-5.6 5.5-9.6Z"/></svg>',
  scale: '<svg class="ico" viewBox="0 0 24 24"><rect x="4" y="4" width="16" height="16" rx="4"/><path d="M9 10a3 3 0 0 1 6 0M12 10l2-2"/></svg>',
  run: '<svg class="ico" viewBox="0 0 24 24"><circle cx="14.5" cy="5" r="1.6"/><path d="M9 20l2.5-5-3-2.5L9 8l4 1 2 3 3 .5M4 13l4-1M13 15l3 5"/></svg>',
  food: '<svg class="ico" viewBox="0 0 24 24"><path d="M5 4v7a3 3 0 0 0 6 0V4M8 4v16M17 4c-1.7 1.2-2.5 3-2.5 5.5 0 2 .8 3.2 2.5 3.5V20"/></svg>',
  chevron: '<svg class="ico" viewBox="0 0 24 24"><path d="M9 5l7 7-7 7"/></svg>',
  trash: '<svg class="ico" viewBox="0 0 24 24"><path d="M4 7h16M9 7V4.5h6V7M6.5 7l1 13h9l1-13"/></svg>',
  check: '<svg class="ico" viewBox="0 0 24 24"><path d="M5 12.5l4.5 4.5L19 7"/></svg>',
  alert: '<svg class="ico" viewBox="0 0 24 24"><path d="M12 4.5 21 20H3L12 4.5Z"/><path d="M12 10v4.5M12 17.4v.1"/></svg>',
  shield: '<svg class="ico" viewBox="0 0 24 24"><path d="M12 3.5 19 6v5.5c0 4.4-3 7.6-7 9-4-1.4-7-4.6-7-9V6l7-2.5Z"/><path d="M9 12l2 2 4-4.5"/></svg>',
  clock: '<svg class="ico" viewBox="0 0 24 24"><circle cx="12" cy="12" r="8"/><path d="M12 7.5V12l3 2"/></svg>',
  spark: '<svg class="ico" viewBox="0 0 24 24"><path d="M12 3.5 13.8 9l5.7 1.8-5.7 1.8L12 18l-1.8-5.4L4.5 10.8 10.2 9 12 3.5Z"/></svg>',
};

/* ---------- 食物库（演示数据，不是正式营养库） ---------- */
const FOODS = [
  { id: 'oats', name: '燕麦片', cat: '主食', kcal: 367, p: 13.0, c: 60.0, f: 7.0 },
  { id: 'yogurt', name: '无糖酸奶', cat: '奶类', kcal: 62, p: 3.5, c: 5.0, f: 3.0 },
  { id: 'rice', name: '米饭', cat: '主食', kcal: 116, p: 2.6, c: 25.9, f: 0.3 },
  { id: 'brown', name: '糙米饭', cat: '主食', kcal: 112, p: 2.6, c: 24.0, f: 0.9 },
  { id: 'egg', name: '鸡蛋', cat: '蛋白质', kcal: 144, p: 13.3, c: 2.8, f: 8.8 },
  { id: 'chicken', name: '鸡胸肉', cat: '蛋白质', kcal: 133, p: 24.6, c: 0.6, f: 3.4 },
  { id: 'beef', name: '瘦牛肉', cat: '蛋白质', kcal: 125, p: 20.2, c: 0.9, f: 4.2 },
  { id: 'salmon', name: '三文鱼', cat: '蛋白质', kcal: 139, p: 17.2, c: 0.0, f: 7.8 },
  { id: 'tofu', name: '北豆腐', cat: '蛋白质', kcal: 116, p: 12.2, c: 3.0, f: 6.5 },
  { id: 'milk', name: '纯牛奶', cat: '奶类', kcal: 54, p: 3.0, c: 3.4, f: 3.2 },
  { id: 'soy', name: '无糖豆浆', cat: '饮品', kcal: 31, p: 3.0, c: 1.2, f: 1.6 },
  { id: 'banana', name: '香蕉', cat: '蔬果', kcal: 93, p: 1.4, c: 22.0, f: 0.2 },
  { id: 'apple', name: '苹果', cat: '蔬果', kcal: 53, p: 0.4, c: 13.7, f: 0.2 },
  { id: 'broccoli', name: '西兰花', cat: '蔬果', kcal: 36, p: 4.1, c: 4.3, f: 0.6 },
  { id: 'tomato', name: '番茄', cat: '蔬果', kcal: 15, p: 0.9, c: 3.3, f: 0.2 },
  { id: 'sweet', name: '红薯', cat: '主食', kcal: 86, p: 1.6, c: 20.1, f: 0.1 },
  { id: 'corn', name: '玉米', cat: '主食', kcal: 112, p: 4.0, c: 22.8, f: 1.2 },
  { id: 'bread', name: '全麦面包', cat: '主食', kcal: 246, p: 9.0, c: 41.0, f: 3.4 },
  { id: 'noodle', name: '番茄牛肉面', cat: '菜品', kcal: 129, p: 6.2, c: 14.8, f: 4.3 },
  { id: 'bao', name: '菜包子', cat: '菜品', kcal: 198, p: 6.0, c: 30.0, f: 5.0 },
  { id: 'latte', name: '拿铁（无糖）', cat: '饮品', kcal: 55, p: 3.0, c: 4.5, f: 2.8 },
  { id: 'nuts', name: '混合坚果', cat: '其他', kcal: 607, p: 20.0, c: 20.0, f: 50.0 },
  { id: 'dumpling', name: '水饺（猪肉白菜）', cat: '菜品', kcal: 218, p: 8.4, c: 24.0, f: 9.4 },
  { id: 'veg', name: '清炒时蔬', cat: '菜品', kcal: 68, p: 2.0, c: 5.0, f: 4.6 },
];

const CATS = ['全部', '主食', '蛋白质', '蔬果', '奶类', '饮品', '菜品', '其他'];

const ACTIVITIES = [
  { name: '快走', met: 3.5 },
  { name: '慢跑', met: 7.0 },
  { name: '骑行', met: 6.0 },
  { name: '力量训练', met: 5.5 },
  { name: '瑜伽', met: 2.5 },
  { name: '跳绳', met: 11.0 },
  { name: '游泳', met: 6.5 },
];

const QUESTIONS = [
  { id: 'organ', q: '过去 12 个月，医生说过你的心脏、肾脏或肝脏有问题吗？', hint: '比如心律不齐、肾功能异常、肝病。', short: '心脏 / 肾脏 / 肝脏相关问题' },
  { id: 'ed', q: '你有没有过进食障碍，或正在接受相关治疗？', hint: '比如暴食、催吐、厌食。', short: '进食障碍相关经历' },
];

/* ---------- 状态 ---------- */
const STORE = 'lw_proto_v2';

const blankState = () => ({
  onboarded: false,
  mode: 'plan',
  profile: null,
  plan: null,
  logs: {},
  weights: [],
  waists: [],
  review: { adopted: false, dismissed: false },
});

function loadState() {
  try {
    const raw = localStorage.getItem(STORE);
    if (!raw) return blankState();
    const parsed = JSON.parse(raw);
    const merged = { ...blankState(), ...parsed };
    merged.review = merged.review || { adopted: false, dismissed: false };
    return merged;
  } catch (err) {
    return blankState();
  }
}

let state = loadState();

function saveState() {
  try { localStorage.setItem(STORE, JSON.stringify(state)); } catch (err) { /* 原型里忽略存储失败 */ }
}

function dayLog(date = TODAY) {
  if (!state.logs[date]) state.logs[date] = { meals: [], exercise: [], water: 0, weight: null };
  return state.logs[date];
}

const ui = {
  screeningStep: 0,
  screeningAnswers: {},
  search: '',
  cat: '全部',
  slot: '晚餐',
  trendRange: 7,
  activity: '快走',
  portion: null,
};

/* ---------- 体重 / 腰围 ---------- */
const weightSeries = () => [...state.weights].sort((a, b) => a.date.localeCompare(b.date));

function latestWeight() {
  const s = weightSeries();
  if (s.length) return s[s.length - 1].kg;
  return state.profile && state.profile.weight ? state.profile.weight : null;
}

function upsertWeight(kg, date = TODAY) {
  const i = state.weights.findIndex((w) => w.date === date);
  if (i >= 0) state.weights[i].kg = kg;
  else state.weights.push({ date, kg });
}

function latestWaist() {
  if (!state.waists || !state.waists.length) return null;
  return [...state.waists].sort((a, b) => a.date.localeCompare(b.date)).slice(-1)[0];
}

function upsertWaist(cm, date = TODAY) {
  state.waists = state.waists || [];
  const i = state.waists.findIndex((w) => w.date === date);
  if (i >= 0) state.waists[i].cm = cm;
  else state.waists.push({ date, cm });
}

/* ---------- 计划计算（演示口径，正式规则以 TDD 为准） ---------- */
function calcPlan(p) {
  // 未选择性别的用户按女性公式保守估算。
  const bmr = p.sex === 'male'
    ? 10 * p.weight + 6.25 * p.height - 5 * p.age + 5
    : 10 * p.weight + 6.25 * p.height - 5 * p.age - 161;
  const factor = { sed: 1.2, light: 1.375, active: 1.55 }[p.activity] || 1.375;
  const tdee = bmr * factor;
  const raw = tdee - 350;
  const kcal = Math.max(1200, Math.round(raw / 10) * 10);
  const protein = Math.round(clamp(p.weight * 1.4, 55, 140));
  const fat = Math.round(kcal * 0.28 / 9);
  const carbs = Math.max(40, Math.round((kcal - protein * 4 - fat * 9) / 4));
  return {
    kcal,
    protein,
    carbs,
    fat,
    weeks: 12,
    start: TODAY,
    bmr: Math.round(bmr),
    tdee: Math.round(tdee),
    capped: raw < 1200,
  };
}

/* ---------- 演示数据 ---------- */
function seedDemo() {
  const s = blankState();
  s.onboarded = true;
  s.profile = { name: '林', sex: 'female', age: 28, height: 163, weight: 62.4, goal: 56, activity: 'light' };
  s.plan = calcPlan(s.profile);

  const history = [
    { d: -30, kg: 63.6 }, { d: -27, kg: 63.4 }, { d: -24, kg: 63.5 }, { d: -21, kg: 63.2 },
    { d: -18, kg: 63.1 }, { d: -15, kg: 62.9 }, { d: -12, kg: 62.9 }, { d: -9, kg: 62.7 },
    { d: -6, kg: 62.6 }, { d: -3, kg: 62.5 }, { d: -1, kg: 62.4 }, { d: 0, kg: 62.4 },
  ];
  s.weights = history.map((x) => ({ date: addDays(TODAY, x.d), kg: x.kg }));
  s.waists = [{ date: addDays(TODAY, -14), cm: 74.5 }, { date: addDays(TODAY, -1), cm: 74.0 }];

  s.logs[TODAY] = {
    meals: [
      { id: 'm1', slot: '早餐', name: '燕麦酸奶碗', grams: 280, kcal: 320, p: 12, c: 48, f: 8 },
      { id: 'm2', slot: '午餐', name: '番茄牛肉面', grams: 420, kcal: 540, p: 26, c: 62, f: 18 },
    ],
    exercise: [{ id: 'e1', name: '快走', minutes: 35, kcal: 173 }],
    water: 5,
    weight: 62.4,
  };

  for (let i = 1; i <= 6; i++) {
    const date = addDays(TODAY, -i);
    s.logs[date] = {
      meals: [
        { id: `p${i}a`, slot: '早餐', name: '全麦面包配鸡蛋', grams: 200, kcal: 380, p: 18, c: 40, f: 14 },
        { id: `p${i}b`, slot: '午餐', name: '鸡胸肉糙米饭', grams: 450, kcal: 560, p: 38, c: 64, f: 14 },
      ],
      exercise: i % 2 ? [{ id: `x${i}`, name: '快走', minutes: 30, kcal: 148 }] : [],
      water: 6,
      weight: null,
    };
  }

  state = s;
  saveState();
}

/* ---------- 通用片段 ---------- */
const app = $('#app');

function statusbar() {
  const now = new Date();
  return `<div class="statusbar"><span>${pad2(now.getHours())}:${pad2(now.getMinutes())}</span><span class="sig"><i></i><i></i><i></i><span class="bat"></span></span></div>`;
}

function head(title, { back = true, action = '' } = {}) {
  return `<div class="screen-head">
    ${back ? `<button class="back" data-back aria-label="返回">${ICON.back}</button>` : '<span class="head-spacer"></span>'}
    <span class="screen-title">${esc(title)}</span>
    ${action ? `<span class="head-action">${action}</span>` : ''}
  </div>`;
}

function tabbar(route) {
  return `<nav class="tabbar" aria-label="主导航">
    <a class="tab ${route === 'today' ? 'on' : ''}" href="#/today">${ICON.home}<span>今日</span></a>
    <a class="tab ${route === 'record' ? 'on' : ''}" href="#/record">${ICON.list}<span>记录</span></a>
    <button class="tab plus" data-action="quick" aria-label="快捷记录"><span class="fab">${ICON.plus}</span></button>
    <a class="tab ${route === 'trends' ? 'on' : ''}" href="#/trends">${ICON.chart}<span>趋势</span></a>
    <a class="tab ${route === 'settings' ? 'on' : ''}" href="#/settings">${ICON.user}<span>我的</span></a>
  </nav>`;
}

/* ---------- 欢迎 ---------- */
function welcome() {
  return `<div class="screen"><div class="welcome">
    <div class="welcome-top"><span class="mark">减</span></div>
    <div class="welcome-art"><img class="brand-logo" src="logo.svg" alt="减肥" width="108" height="108"></div>
    <div class="welcome-copy">
      <p class="eyebrow">一本会算账的减肥手账</p>
      <h1 class="display">好好吃饭，<br><em>慢慢变轻。</em></h1>
    </div>
    <div class="welcome-actions">
      <a class="btn btn-primary" href="#/screening">开始，先认识你</a>
      <button class="btn btn-quiet" data-action="seed-demo">载入演示档案，先逛逛</button>
      <p class="privacy">数据只留在这台手机里。没有账号，也没有云端。</p>
    </div>
  </div></div>`;
}

/* ---------- 筛查 ---------- */
function riskyAnswers() {
  return QUESTIONS.filter((q) => ui.screeningAnswers[q.id] && ui.screeningAnswers[q.id] !== '没有');
}

function screening() {
  const i = ui.screeningStep;
  const q = QUESTIONS[i];
  const picked = ui.screeningAnswers[q.id];
  const pct = Math.round((i / QUESTIONS.length) * 100);
  return `<div class="screen">
    ${head('适用性筛查', { action: `${i + 1} / ${QUESTIONS.length}` })}
    <div class="progress"><i style="width:${pct}%"></i></div>
    <div class="screen-q">
      <h2 class="h2">${q.q}</h2>
      <p class="hint">${q.hint}</p>
    </div>
    <div class="options">
      ${['没有', '有', '不确定'].map((v) => `<button class="option ${picked === v ? 'on' : ''}" data-answer="${v}">
        <span class="mark">${picked === v ? ICON.check : ''}</span><span>${v}</span>
      </button>`).join('')}
    </div>
    <div class="screening-foot">
      <button class="btn btn-primary" data-action="screening-next" ${picked ? '' : 'disabled'}>${i === QUESTIONS.length - 1 ? '看看结果' : '下一题'}</button>
      ${i > 0 ? '<button class="btn btn-quiet" data-action="screening-prev">上一题</button>' : ''}
    </div>
  </div>`;
}

function screeningResult() {
  const risky = riskyAnswers();
  return `<div class="screen">
    ${head('筛查结果')}

    <div class="result-hero">
      <span class="result-icon">${ICON.shield}</span>
      <p class="eyebrow">先照顾好自己</p>
      <h2 class="h2">先别急着减。<br>让医生先看一眼。</h2>
      <p class="lead">你选了「有」或「不确定」的项目。这不代表一定有问题，只是现在更需要专业的人帮你判断。</p>
    </div>

    <div class="card reason-card">
      <div class="card-head"><b>需要留意的项目</b><span>${risky.length} 项</span></div>
      <ul class="reason-list">
        ${risky.length ? risky.map((q) => `<li><span class="dot"></span><span>${q.short}</span></li>`).join('') : '<li><span class="dot"></span><span>筛查还没完成</span></li>'}
      </ul>
    </div>

    <div class="card note-card">
      <p>我们不会为你生成减脂计划。你可以先只记录饮食和体重，等确认后再回来。</p>
    </div>

    <div class="screening-foot">
      <button class="btn btn-primary" data-action="record-mode">先仅记录</button>
      <button class="btn btn-quiet" data-action="screening-restart">返回，重新回答</button>
    </div>
    <p class="privacy" style="margin-top:16px">这不是诊断，只是提醒。</p>
  </div>`;
}

/* ---------- 档案 ---------- */
function setup() {
  const p = state.profile || { name: '', sex: 'female', age: '', height: '', weight: '', goal: '', activity: 'light' };
  const val = (x) => (x == null ? '' : x);
  return `<div class="screen">
    ${head('你的档案', { action: '最后一步' })}
    <h2 class="h2">几分钟，算出你的节奏。</h2>
    <p class="lead">这些只用来估算基础代谢和每日预算，不会上传到任何地方。</p>
    <form id="setup-form" novalidate>
      <div class="field" style="margin-top:20px">
        <label for="f-name">怎么称呼你</label>
        <input class="input" id="f-name" name="name" placeholder="比如 小林" value="${esc(val(p.name))}" maxlength="12">
      </div>
      <div class="field">
        <label>性别（用于公式估算）</label>
        <div class="seg" data-seg="sex">
          ${[['female', '女'], ['male', '男'], ['none', '不选']].map(([v, l]) => `<button type="button" data-value="${v}" class="${p.sex === v ? 'on' : ''}">${l}</button>`).join('')}
        </div>
      </div>
      <div class="field" id="preg-field" ${p.sex === 'female' ? '' : 'hidden'}>
        <label class="check-row">
          <input type="checkbox" id="f-pregnant" ${p.pregnant ? 'checked' : ''}>
          <span>怀孕或哺乳中</span>
        </label>
        <p class="hint" id="preg-hint" ${p.pregnant ? '' : 'hidden'}>这期间不生成减脂计划，只做记录；热量需求请和医生确认。</p>
      </div>
      <div class="grid-2">
        <div class="field"><label for="f-age">年龄</label><input class="input" id="f-age" inputmode="numeric" placeholder="28" value="${esc(val(p.age))}"></div>
        <div class="field"><label for="f-height">身高 cm</label><input class="input" id="f-height" inputmode="decimal" placeholder="163" value="${esc(val(p.height))}"></div>
      </div>
      <div class="grid-2">
        <div class="field"><label for="f-weight">当前体重 kg</label><input class="input" id="f-weight" inputmode="decimal" placeholder="62.4" value="${esc(val(p.weight))}"></div>
        <div class="field"><label for="f-goal">目标体重 kg</label><input class="input" id="f-goal" inputmode="decimal" placeholder="56" value="${esc(val(p.goal))}"></div>
      </div>
      <div class="field">
        <label>平时动得多吗</label>
        <div class="seg" data-seg="activity">
          ${[['sed', '大部分坐着'], ['light', '常走动'], ['active', '常运动']].map(([v, l]) => `<button type="button" data-value="${v}" class="${p.activity === v ? 'on' : ''}">${l}</button>`).join('')}
        </div>
      </div>
      <p class="form-error" id="setup-error" hidden></p>
      <button class="btn btn-primary" type="submit">算出我的计划</button>
    </form>
  </div>`;
}

/* ---------- 计划 ---------- */
function plan() {
  const p = state.profile;
  const pl = state.plan;
  if (!p || !pl) return setup();
  const loss = Math.max(0, (pl.tdee - pl.kcal) * 7 * 12 / 7700);
  return `<div class="screen">
    ${head('12 周计划', { action: '可以调整' })}
    <p class="eyebrow">为你算的 · ${dateLabel(TODAY)}</p>
    <h2 class="h2" style="margin-top:10px">不急，按你的节奏来。</h2>
    <div class="plan-hero">
      <div class="k">每日热量预算</div>
      <div class="big">${fmt(pl.kcal)}<small>kcal</small></div>
      <div class="estimate">12 周大约 −${one(loss)} kg · 每周约 −${one(loss / 12)} kg</div>
    </div>
    <div class="plan-macros">
      <div><span>蛋白质</span><b>${pl.protein} g</b></div>
      <div><span>碳水</span><b>${pl.carbs} g</b></div>
      <div><span>脂肪</span><b>${pl.fat} g</b></div>
    </div>
    <ul class="note-list">
      <li>基础代谢约 ${fmt(pl.bmr)} kcal，日常消耗约 ${fmt(pl.tdee)} kcal。</li>
      <li>运动消耗不会加回餐盘预算，吃了多少就是多少。</li>
      <li>${pl.capped ? '已经接近安全下限，我们按 1,200 kcal 来，不再往下压。' : '如果连续两周没变化，先看记录是否完整，再考虑调整。'}</li>
    </ul>
    <div style="margin-top:18px">
      <a class="btn btn-primary" href="#/today">开始记录</a>
      <a class="btn btn-quiet" href="#/setup">回去改改</a>
    </div>
  </div>`;
}

/* ---------- 今日 ---------- */
const WATER_GOAL = 8;
const EXERCISE_GOAL_MIN = 30;

function weeksSince(startIso) {
  if (!startIso) return 1;
  const days = Math.round((new Date(TODAY + 'T00:00:00') - new Date(startIso + 'T00:00:00')) / 86400000);
  return clamp(Math.floor(days / 7) + 1, 1, 12);
}

function coachLine() {
  const d = dayLog();
  const pl = state.plan;
  const ex = sum(d.exercise, (e) => e.minutes);
  if (pl && sum(d.meals, (m) => m.kcal) > pl.kcal) return '今天超预算了。没关系，<b>明天照常记</b>就好。';
  if (ex < EXERCISE_GOAL_MIN) return '运动还差一点。<b>晚饭后快走 10 分钟</b>也算。';
  if (d.water < WATER_GOAL) return '水还可以再补几杯，<b>不用一次喝完</b>。';
  if (!d.weight) return '今天还没称体重。<b>早上空腹</b>最稳。';
  if (pl) return '今天的计划差不多齐了。<b>剩下的交给明天。</b>';
  return '记录本身就是进展。<b>不用急着做决定。</b>';
}

function today() {
  const p = state.profile || { name: '你' };
  const pl = state.plan;
  const d = dayLog();
  const intake = sum(d.meals, (m) => m.kcal);
  const exMin = sum(d.exercise, (e) => e.minutes);
  const weight = d.weight ?? latestWeight();
  const goal = p.goal;
  const budget = pl ? pl.kcal : null;
  const remain = budget ? Math.max(0, budget - intake) : null;
  const hour = new Date().getHours();
  const greet = hour < 11 ? '早上好' : hour < 14 ? '中午好' : hour < 18 ? '下午好' : '晚上好';

  const rows = [
    {
      name: '卡路里',
      icon: ICON.food,
      now: fmt(intake),
      target: budget ? `${fmt(budget)} kcal` : '记录模式',
      pct: budget ? clamp(intake / budget * 100, 0, 100) : 0,
      tag: budget ? (intake > budget ? '超预算' : `${Math.round(intake / budget * 100)}%`) : (intake > 0 ? '已记' : '未记'),
      foot: budget ? (intake > budget ? `超出 ${fmt(intake - budget)} kcal` : `还差 ${fmt(budget - intake)} kcal`) : '没有预算，只记录',
      tone: budget && intake > budget ? 'warn' : '',
      done: budget ? intake > 0 && intake <= budget : intake > 0,
    },
    {
      name: '运动',
      icon: ICON.run,
      now: exMin,
      target: `${EXERCISE_GOAL_MIN} 分钟`,
      pct: clamp(exMin / EXERCISE_GOAL_MIN * 100, 0, 100),
      tag: exMin >= EXERCISE_GOAL_MIN ? '达标' : `${Math.round(clamp(exMin / EXERCISE_GOAL_MIN * 100, 0, 100))}%`,
      foot: exMin >= EXERCISE_GOAL_MIN ? '今天动够了' : `还差 ${EXERCISE_GOAL_MIN - exMin} 分钟`,
      tone: exMin >= EXERCISE_GOAL_MIN ? 'good' : '',
      done: exMin >= EXERCISE_GOAL_MIN,
    },
    {
      name: '饮水',
      icon: ICON.water,
      now: d.water,
      target: `${WATER_GOAL} 杯`,
      pct: clamp(d.water / WATER_GOAL * 100, 0, 100),
      tag: d.water >= WATER_GOAL ? '达标' : `${Math.round(clamp(d.water / WATER_GOAL * 100, 0, 100))}%`,
      foot: d.water >= WATER_GOAL ? '今天喝够了' : `还差 ${WATER_GOAL - d.water} 杯`,
      tone: d.water >= WATER_GOAL ? 'good' : '',
      done: d.water >= WATER_GOAL,
    },
    {
      name: '体重',
      icon: ICON.scale,
      now: weight == null ? '—' : one(weight),
      target: goal ? `${one(goal)} kg` : '未设目标',
      pct: d.weight ? 100 : 0,
      tag: d.weight ? '已记' : '未记',
      foot: weight != null && goal ? `距目标还差 ${one(Math.max(0, weight - goal))} kg` : '今天还没称',
      tone: d.weight ? 'good' : '',
      done: !!d.weight,
    },
  ];

  const doneCount = rows.filter((r) => r.done).length;
  const donePct = Math.round(doneCount / rows.length * 100);
  const week = weeksSince(pl ? pl.start : TODAY);
  const pace = pl ? Math.max(0, (pl.tdee - pl.kcal) * 7 / 7700) : 0;

  return `<div class="screen">
    <div class="today-head">
      <div>
        <p class="eyebrow">${dateLabel(TODAY)}</p>
        <h1 class="display">${greet}，${esc(p.name || '你')}。<br><em>${d.meals.length || d.exercise.length ? `今天记了 ${d.meals.length + d.exercise.length} 笔。` : '今天慢慢来。'}</em></h1>
        ${pl ? '' : '<span class="mode-pill">记录模式 · 暂无减脂计划</span>'}
      </div>
      <a class="avatar" href="#/settings" aria-label="我的">${esc((p.name || '你').slice(0, 1))}</a>
    </div>

    <div class="card hero">
      <div class="ring" style="--p:${donePct}"><div class="ring-in"><b>${doneCount}/4</b><span>项完成</span></div></div>
      <div class="hero-txt">
        <span class="label">${budget ? '今天还能吃' : '今天已摄入'}</span>
        <b class="big">${fmt(budget ? remain : intake)}<small>kcal</small></b>
        <p>${budget ? `预算 ${fmt(budget)} · 已摄入 ${fmt(intake)}` : '没有预算，只记录'}</p>
      </div>
    </div>

    <div class="card" style="margin-top:10px">
      <div class="card-head"><b>今日计划</b><span>4 项 · 已完成 ${doneCount} 项</span></div>
      ${rows.map((r) => `<div class="plan-row ${r.tone}">
        <span class="plan-ico">${r.icon}</span>
        <div class="plan-main">
          <div class="plan-line"><span class="name">${r.name}</span><span class="nums"><b>${r.now}</b> / ${r.target}</span></div>
          <div class="plan-bar"><i style="width:${r.pct.toFixed(0)}%"></i></div>
          <div class="plan-foot"><span>${r.foot}</span><span class="tag">${r.tag}</span></div>
        </div>
      </div>`).join('')}
    </div>

    ${pl ? `<div class="card plan-weeks">
      <div class="card-head"><b>12 周计划</b><span>第 ${week} 周 / 共 12 周</span></div>
      <div class="week-track">${Array.from({ length: 12 }, (_, i) => `<i class="${i + 1 < week ? 'past' : i + 1 === week ? 'now' : ''}"></i>`).join('')}</div>
      <div class="plan-meta"><span>目标 ${goal ? `${one(goal)} kg` : '未设置'}</span><span>预计每周 −${one(pace)} kg</span></div>
    </div>` : ''}

    <p class="coach">${coachLine()}</p>
  </div>`;
}

/* ---------- 记录 ---------- */
function record() {
  const d = dayLog();
  const pl = state.plan;
  const intake = sum(d.meals, (m) => m.kcal);
  const exMin = sum(d.exercise, (e) => e.minutes);
  const exKcal = sum(d.exercise, (e) => e.kcal);
  const weight = d.weight ?? latestWeight();
  const budget = pl ? pl.kcal : null;

  return `<div class="screen">
    ${head('记录', { back: false, action: dateLabel(TODAY) })}
    <h2 class="h2">今天都记了什么。</h2>
    <div class="metric-grid">
      <div class="metric"><span class="k">摄入 ${ICON.food}</span><b>${fmt(intake)}<small>kcal</small></b><span class="sub">${budget ? `预算 ${fmt(budget)}` : '记录模式'}</span><div class="mini-bar"><i style="width:${budget ? clamp(intake / budget * 100, 0, 100) : 0}%"></i></div></div>
      <div class="metric"><span class="k">运动 ${ICON.run}</span><b>${exMin}<small>分钟</small></b><span class="sub">消耗 ${exKcal} kcal</span></div>
      <div class="metric"><span class="k">饮水 ${ICON.water}</span><b>${d.water}<small>杯</small></b><span class="sub">目标 8 杯</span></div>
      <div class="metric"><span class="k">体重 ${ICON.scale}</span><b>${weight == null ? '—' : one(weight)}<small>${weight == null ? '' : 'kg'}</small></b><span class="sub">${d.weight ? '今天称过' : '沿用最近一次'}</span></div>
    </div>

    <div class="section-title"><span>今天的明细</span><b>${d.meals.length + d.exercise.length} 条</b></div>
    <div class="card flush">
      ${d.meals.length + d.exercise.length === 0 ? '<div class="list-empty">还没有记录。</div>' : ''}
      ${d.meals.map((m) => `<div class="row">
        <span class="thumb">${m.slot[0]}</span>
        <span class="main"><span class="name">${esc(m.name)}</span><span class="sub">${esc(m.slot)} · ${m.grams}g · 蛋白 ${one(m.p)}g</span></span>
        <span class="val">${Math.round(m.kcal)}</span>
        <button class="row-del" data-action="del-meal" data-id="${m.id}" aria-label="删除${esc(m.name)}">${ICON.trash}</button>
      </div>`).join('')}
      ${d.exercise.map((e) => `<div class="row">
        <span class="thumb">动</span>
        <span class="main"><span class="name">${esc(e.name)}</span><span class="sub">${e.minutes} 分钟 · 不计回预算</span></span>
        <span class="val">${e.kcal}<small> kcal</small></span>
        <button class="row-del" data-action="del-exercise" data-id="${e.id}" aria-label="删除${esc(e.name)}">${ICON.trash}</button>
      </div>`).join('')}
    </div>

    <div class="btn-row" style="margin-top:14px">
      <button class="btn btn-ghost btn-sm" data-action="add-food" data-slot="晚餐">补记饮食</button>
      <a class="btn btn-ghost btn-sm" href="#/exercise">记运动</a>
      <button class="btn btn-ghost btn-sm" data-action="weight-sheet">改体重</button>
    </div>

    <p class="trend-note">运动消耗只作参考，不会加回餐盘预算。</p>
  </div>`;
}

/* ---------- 搜索食物 ---------- */
function foodList() {
  const q = ui.search.trim();
  const items = FOODS.filter((f) => (ui.cat === '全部' || f.cat === ui.cat) && (!q || f.name.includes(q) || f.cat.includes(q)));
  if (!items.length) return '<div class="list-empty">没找到这个食物。<br>换个说法试试，或直接在份量里记。</div>';
  return items.map((f) => `<button class="row food-row" data-food="${f.id}">
    <span class="thumb">${f.cat[0]}</span>
    <span class="main"><span class="name">${esc(f.name)}</span><span class="sub">${f.cat} · 蛋白 ${f.p}g · 碳水 ${f.c}g</span></span>
    <span class="val">${f.kcal}<small> /100g</small></span>
  </button>`).join('');
}

function search() {
  return `<div class="screen">
    ${head('添加食物')}
    <div class="searchbar">${ICON.search}<input id="food-search" placeholder="搜食物，比如 鸡蛋、米饭" autocomplete="off" value="${esc(ui.search)}"></div>
    <div class="cat-row" id="cat-row">
      ${CATS.map((c) => `<button class="cat ${ui.cat === c ? 'on' : ''}" data-cat="${c}">${c}</button>`).join('')}
    </div>
    <div id="food-list">${foodList()}</div>
  </div>`;
}

/* ---------- 趋势 ---------- */
function weightChart(data) {
  if (data.length < 2) return '<div class="chart-empty">再称一次，就能画出线了。</div>';
  const W = 346;
  const H = 150;
  const pad = 14;
  const kgs = data.map((d) => d.kg);
  let min = Math.min(...kgs);
  let max = Math.max(...kgs);
  if (max - min < 1) {
    const mid = (max + min) / 2;
    min = mid - 0.6;
    max = mid + 0.6;
  }
  min -= 0.3;
  max += 0.3;
  const x = (i) => pad + i * (W - pad * 2) / (data.length - 1);
  const y = (kg) => pad + (max - kg) / (max - min) * (H - pad * 2 - 10);
  const pts = data.map((d, i) => `${x(i).toFixed(1)},${y(d.kg).toFixed(1)}`).join(' ');
  const area = `${pad},${H - pad} ${pts} ${W - pad},${H - pad}`;
  return `<svg viewBox="0 0 ${W} ${H}" role="img" aria-label="体重折线图">
    <defs><linearGradient id="wg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="rgba(245,176,91,.3)"/><stop offset="1" stop-color="rgba(245,176,91,0)"/></linearGradient></defs>
    <polyline points="${area}" fill="url(#wg)" stroke="none"/>
    <polyline points="${pts}" fill="none" stroke="#f5b05b" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
    ${data.map((d, i) => `<circle cx="${x(i).toFixed(1)}" cy="${y(d.kg).toFixed(1)}" r="2.6" fill="#111312" stroke="#f5b05b" stroke-width="1.5"/>`).join('')}
    <text x="${pad}" y="${H - 1}" fill="rgba(242,239,230,.35)" font-size="8" font-family="monospace">${dateShort(data[0].date)}</text>
    <text x="${W - pad}" y="${H - 1}" text-anchor="end" fill="rgba(242,239,230,.35)" font-size="8" font-family="monospace">${dateShort(data[data.length - 1].date)}</text>
  </svg>`;
}

function trends() {
  const range = ui.trendRange;
  const data = weightSeries().filter((w) => w.date >= addDays(TODAY, -(range - 1)));
  const cur = latestWeight();
  const first = data.length ? data[0].kg : cur;
  const delta = cur != null && first != null ? cur - first : null;
  const avg7 = average(weightSeries().filter((w) => w.date >= addDays(TODAY, -6)).map((w) => w.kg));
  const goal = state.profile ? state.profile.goal : null;
  const waist = latestWaist();

  return `<div class="screen">
    ${head('趋势')}
    <div class="seg">
      ${[7, 30, 90].map((r) => `<button data-range="${r}" class="${range === r ? 'on' : ''}">${r} 天</button>`).join('')}
    </div>

    <div class="card trend-hero">
      <span class="k">当前体重</span>
      <div class="big">${cur == null ? '还没记' : one(cur)}${cur == null ? '' : '<small>kg</small>'}</div>
      <div class="delta ${delta == null ? '' : delta <= 0 ? 'down' : 'up'}">${data.length > 1 ? `${delta > 0 ? '+' : ''}${one(delta)} kg · ${range} 天内` : '还没有对比数据'}</div>
      <div class="chart">${weightChart(data)}</div>
      <div class="stat-row">
        <div class="stat"><span class="k">7 日均</span><span class="v">${avg7 == null ? '—' : one(avg7)}<small> kg</small></span></div>
        <div class="stat"><span class="k">目标</span><span class="v">${goal == null ? '—' : one(goal)}<small> kg</small></span></div>
        <div class="stat"><span class="k">还差</span><span class="v">${goal == null || cur == null ? '—' : one(Math.max(0, cur - goal))}<small> kg</small></span></div>
      </div>
    </div>

    <div class="card" style="margin-top:10px">
      <div class="card-head"><b>腰围</b><span>${waist ? dateLabel(waist.date) : '还没记录'}</span></div>
      <div class="row" style="border-bottom:0;padding-bottom:0">
        <span class="main"><span class="name">${waist ? `${one(waist.cm)} cm` : '量一次，和体重一起看'}</span><span class="sub">早上空腹、肚脐一圈最稳定</span></span>
        <button class="mini-btn" data-action="waist-sheet">记录</button>
      </div>
    </div>

    <button class="btn btn-ghost" style="margin-top:14px" data-action="weight-sheet">＋ 记录今天的体重</button>
    <p class="trend-note">折线只画你真正称过的日子，不插值。单次数字会波动，看趋势就好。</p>
  </div>`;
}

/* ---------- 运动 ---------- */
function exercise() {
  const d = dayLog();
  const weight = (d.weight ?? latestWeight()) ?? 60;
  const totalMin = sum(d.exercise, (e) => e.minutes);
  const totalKcal = sum(d.exercise, (e) => e.kcal);
  const act = ACTIVITIES.find((a) => a.name === ui.activity) || ACTIVITIES[0];
  const preview = Math.round(act.met * weight * (30 / 60));

  return `<div class="screen">
    ${head('记运动', { action: dateLabel(TODAY) })}
    <div class="card ex-total">
      <div class="ring" style="--p:${clamp(totalMin / 60 * 100, 0, 100)}"><div class="ring-in"><b>${totalMin}</b><span>分钟</span></div></div>
      <div><span class="k">今天动了</span><b class="big">${totalKcal}<small>kcal</small></b><p>只是参考，不会加回餐盘预算。</p></div>
    </div>

    <div class="section-title"><span>动了什么</span></div>
    <div class="act-grid">
      ${ACTIVITIES.map((a) => `<button class="act ${a.name === ui.activity ? 'on' : ''}" data-act="${a.name}">${a.name}</button>`).join('')}
    </div>

    <form id="ex-form" style="margin-top:16px">
      <div class="field"><label for="ex-min">多久（分钟）</label><input class="input" id="ex-min" inputmode="numeric" value="30"></div>
      <div class="ex-preview"><b id="ex-kcal">${preview}</b><span>kcal · 按最新体重估算</span></div>
      <button class="btn btn-primary" type="submit">记下这次运动</button>
    </form>

    <div class="section-title"><span>今天</span><b>${d.exercise.length} 次</b></div>
    <div class="card flush">
      ${d.exercise.length ? d.exercise.map((e) => `<div class="row">
        <span class="thumb">动</span>
        <span class="main"><span class="name">${esc(e.name)}</span><span class="sub">${e.minutes} 分钟</span></span>
        <span class="val">${e.kcal}<small> kcal</small></span>
        <button class="row-del" data-action="del-exercise" data-id="${e.id}" aria-label="删除${esc(e.name)}">${ICON.trash}</button>
      </div>`).join('') : '<div class="list-empty">今天还没动，也没关系。</div>'}
    </div>
  </div>`;
}

/* ---------- 周回顾 ---------- */
function review() {
  const pl = state.plan;
  if (!pl) {
    return `<div class="screen">${head('本周回顾')}<h2 class="h2">还没有计划可以回顾。</h2><p class="lead">先完成筛查和档案，或者先记录几天再来。</p><a class="btn btn-ghost" style="margin-top:18px" href="#/today">回到今日</a></div>`;
  }

  const dates = Array.from({ length: 7 }, (_, i) => addDays(TODAY, -i));
  const logged = dates.filter((dt) => {
    const l = state.logs[dt];
    return l && (l.meals.length || l.exercise.length || l.water > 0);
  });
  const mealDays = dates.filter((dt) => state.logs[dt] && state.logs[dt].meals.length);
  const totalIntake = mealDays.reduce((s, dt) => s + sum(state.logs[dt].meals, (m) => m.kcal), 0);
  const avg = mealDays.length ? Math.round(totalIntake / mealDays.length) : 0;
  const proteinDays = dates.filter((dt) => sum((state.logs[dt] && state.logs[dt].meals) || [], (m) => m.p) >= pl.protein * 0.8).length;
  const inWeek = weightSeries().filter((w) => w.date >= addDays(TODAY, -6));
  const delta = inWeek.length > 1 ? inWeek[inWeek.length - 1].kg - inWeek[0].kg : null;
  const lowProtein = proteinDays < 3;
  const canCut = !lowProtein && (delta == null || delta > -0.2) && avg > 0;

  const { adopted, dismissed } = state.review;
  let kind = 'steady';
  if (dismissed) kind = 'dismissed';
  else if (adopted) kind = 'adopted';
  else if (lowProtein) kind = 'protein';
  else if (canCut) kind = 'cut';

  const copy = {
    protein: {
      title: '这周先把蛋白质补上。',
      text: `${proteinDays === 0 ? '7 天里几乎没有一天接近目标' : `7 天里只有 ${proteinDays} 天接近目标`}。先别急着减热量，晚餐加一份蛋白质更值得。`,
      actions: '<button class="btn btn-ghost btn-sm" data-action="review-dismiss">这周先这样</button>',
    },
    cut: {
      title: '要不要把预算下调 100 kcal？',
      text: `本周平均摄入约 ${fmt(avg)} kcal，体重${delta == null ? '变化不明显' : delta > 0 ? '略升' : `只降了 ${one(-delta)} kg`}。减 100 更温和，你也可以拒绝。`,
      actions: '<button class="btn btn-ghost btn-sm" data-action="review-dismiss">这周先不变</button><button class="btn btn-primary btn-sm" data-action="review-adopt">采纳</button>',
    },
    adopted: {
      title: '已采纳：预算 −100 kcal。',
      text: `从明天开始按 ${fmt(pl.kcal)} kcal 执行。想反悔随时可以撤销。`,
      actions: '<button class="btn btn-ghost btn-sm" data-action="review-undo">撤销</button>',
    },
    dismissed: {
      title: '这周保持原样。',
      text: `预算仍是 ${fmt(pl.kcal)} kcal。下周再看数据。`,
      actions: '<button class="btn btn-ghost btn-sm" data-action="review-undo">再看看建议</button>',
    },
    steady: {
      title: '这周看着不错。',
      text: '体重在往下走，记录也稳。保持就好。',
      actions: '',
    },
  }[kind];

  return `<div class="screen">
    ${head('本周回顾', { action: '7 天' })}
    <div class="review-hero">
      <div class="k">本周回顾</div>
      <div class="big">${logged.length}<small>/ 7 天有记录</small></div>
      <p>${logged.length >= 5 ? '这周记得挺稳。' : '有几天没记，也没关系。'}</p>
    </div>

    <div class="card review-rows">
      <div class="row"><span class="main"><span class="name">平均摄入</span><span class="sub">有饮食记录的日子</span></span><span class="val">${avg ? fmt(avg) : '—'}<small> kcal</small></span></div>
      <div class="row"><span class="main"><span class="name">蛋白质达标</span><span class="sub">≥ 目标的 80%</span></span><span class="val">${proteinDays}<small> / 7 天</small></span></div>
      <div class="row"><span class="main"><span class="name">体重变化</span><span class="sub">本周称重记录</span></span><span class="val">${delta == null ? '—' : `${delta > 0 ? '+' : ''}${one(delta)}`}<small> kg</small></span></div>
    </div>

    <div class="suggest">
      <h3>${copy.title}</h3>
      <p>${copy.text}</p>
      ${copy.actions ? `<div class="btn-row">${copy.actions}</div>` : ''}
    </div>

    <p class="trend-note">任何调整都从明天开始，且只在你同意时生效。</p>
  </div>`;
}

/* ---------- 设置 ---------- */
function settings() {
  const p = state.profile || { name: '你', height: null, goal: null };
  const pl = state.plan;
  return `<div class="screen">
    ${head('我的', { back: false })}
    <a class="card profile-card" href="#/setup">
      <span class="avatar">${esc((p.name || '你').slice(0, 1))}</span>
      <span><span class="name">${esc(p.name || '你')}</span><span class="meta">${p.height ? `${p.height} cm · ` : ''}目标 ${p.goal ? one(p.goal) + ' kg' : '还没设'}</span></span>
      ${ICON.chevron}
    </a>

    <div class="section-title"><span>日常目标</span></div>
    <div class="card flush">
      <button class="set-row" data-action="toast" data-text="预算调整在周回顾里做"><span class="k">每日预算</span><span class="v">${pl ? `${fmt(pl.kcal)} kcal` : '未建立'}</span>${ICON.chevron}</button>
      <button class="set-row" data-action="toast" data-text="目标体重在档案里改"><span class="k">目标体重</span><span class="v">${p.goal ? `${one(p.goal)} kg` : '未设置'}</span>${ICON.chevron}</button>
      <button class="set-row" data-action="toast" data-text="原型只演示提醒，不触发系统通知"><span class="k">记录提醒</span><span class="v">早 8:00 · 午 12:30 · 晚 19:00</span>${ICON.chevron}</button>
    </div>

    <div class="section-title"><span>数据与提醒</span></div>
    <div class="card flush">
      <button class="set-row" data-action="export"><span class="k">导出备份</span><span class="v">JSON</span>${ICON.chevron}</button>
      <button class="set-row" data-action="toast" data-text="原型里暂不开放恢复备份"><span class="k">恢复备份</span><span class="v">演示原型</span>${ICON.chevron}</button>
      <button class="set-row" data-action="privacy-sheet"><span class="k">隐私说明</span><span class="v">本地优先</span>${ICON.chevron}</button>
      <button class="set-row danger" data-action="reset"><span class="k">清空本机数据</span>${ICON.chevron}</button>
    </div>

    <div class="section-title"><span>关于</span></div>
    <div class="card flush">
      <div class="set-row"><span class="k">版本</span><span class="v">v2 原型 · 夜色琥珀</span></div>
      <button class="set-row" data-action="replay"><span class="k">重看首次使用</span>${ICON.chevron}</button>
    </div>

    <p class="trend-note" style="margin-top:18px">数据只存在这台设备的浏览器里。没有账号，也没有云端。</p>
  </div>`;
}

/* ---------- 弹层 ---------- */
function openSheet(inner) {
  closeSheet();
  const layer = document.createElement('div');
  layer.id = 'sheet-layer';
  layer.innerHTML = `<div class="backdrop" data-close-sheet></div>
    <div class="sheet" role="dialog" aria-modal="true">
      <div class="sheet-handle"></div>
      ${inner}
    </div>`;
  app.append(layer);
}

function closeSheet() {
  const layer = $('#sheet-layer');
  if (layer) layer.remove();
}

function toast(message) {
  $$('.toast').forEach((t) => t.remove());
  const el = document.createElement('div');
  el.className = 'toast';
  el.textContent = message;
  app.append(el);
  setTimeout(() => el.remove(), 2400);
}

function quickSheet() {
  openSheet(`<div class="sheet-head">
    <div><h3>记一笔</h3><p class="sub">想记什么？</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <div class="quick-grid">
    <button class="quick" data-action="quick-food"><span class="qi">${ICON.food}</span><b>记饮食</b><span>搜索食物或补记一餐</span></button>
    <button class="quick" data-action="quick-water"><span class="qi">${ICON.water}</span><b>喝水</b><span>一杯大约 250 ml</span></button>
    <button class="quick" data-action="quick-weight"><span class="qi">${ICON.scale}</span><b>体重</b><span>称一次，记一笔</span></button>
    <button class="quick" data-action="quick-exercise"><span class="qi">${ICON.run}</span><b>运动</b><span>按分钟估算消耗</span></button>
  </div>`);
}

function weightSheet() {
  const cur = dayLog().weight ?? latestWeight();
  openSheet(`<div class="sheet-head">
    <div><h3>记录体重</h3><p class="sub">早上空腹称最稳定。</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <div class="field"><label for="w-input">今天的体重（kg）</label><input class="input" id="w-input" inputmode="decimal" value="${cur == null ? '' : one(cur)}" placeholder="62.4"></div>
  <button class="btn btn-primary" data-action="save-weight">保存</button>`);
}

function waistSheet() {
  const cur = latestWaist();
  openSheet(`<div class="sheet-head">
    <div><h3>记录腰围</h3><p class="sub">肚脐一圈，早上空腹。</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <div class="field"><label for="waist-input">腰围（cm）</label><input class="input" id="waist-input" inputmode="decimal" value="${cur ? one(cur.cm) : ''}" placeholder="74"></div>
  <button class="btn btn-primary" data-action="save-waist">保存</button>`);
}

function privacySheet() {
  openSheet(`<div class="sheet-head">
    <div><h3>隐私说明</h3><p class="sub">本地优先，不是口号。</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <p class="lead" style="margin-top:0">这个原型把档案、饮食、体重都放在本机浏览器的 localStorage 里。没有账号，没有服务器，也没有统计 SDK。</p>
  <p class="lead">正式 Android 版本同样本地优先，只有检查更新时会读取公开的 GitHub 发布信息，不上传健康数据。</p>
  <button class="btn btn-ghost" style="margin-top:18px" data-close-sheet>知道了</button>`);
}

function resetSheet() {
  openSheet(`<div class="sheet-head">
    <div><h3>清空本机数据？</h3><p class="sub">档案、记录和体重都会删掉，不能恢复。</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <div class="btn-row">
    <button class="btn btn-ghost" data-close-sheet>再想想</button>
    <button class="btn btn-danger" data-action="reset-confirm">确认清空</button>
  </div>`);
}

/* ---------- 份量弹层 ---------- */
function openPortion(foodId) {
  const food = FOODS.find((f) => f.id === foodId);
  if (!food) return;
  const slot = ['早餐', '午餐', '晚餐', '加餐'].includes(ui.slot) ? ui.slot : '晚餐';
  ui.portion = { food, grams: 100, slot };
  openSheet(`<div class="sheet-head">
    <div><h3>${esc(food.name)}</h3><p class="sub">每 100g · ${food.kcal} kcal</p></div>
    <button class="sheet-close" data-close-sheet aria-label="关闭">×</button>
  </div>
  <div class="portion-grams">
    <button class="step" data-portion="-10" aria-label="减少 10 克">−</button>
    <div class="grams"><b id="p-grams">100</b><span>克</span></div>
    <button class="step" data-portion="10" aria-label="增加 10 克">＋</button>
  </div>
  <div class="quick-grams">${[50, 100, 150, 200].map((g) => `<button data-grams="${g}">${g}g</button>`).join('')}</div>
  <div class="portion-preview" id="p-preview"></div>
  <div class="field">
    <label>记到哪一餐</label>
    <div class="seg" id="p-slots">${['早餐', '午餐', '晚餐', '加餐'].map((s) => `<button data-pslot="${s}">${s}</button>`).join('')}</div>
  </div>
  <button class="btn btn-primary" data-action="save-portion">加入</button>`);
  paintPortion();
}

function paintPortion() {
  if (!ui.portion) return;
  const { food, grams, slot } = ui.portion;
  const k = grams / 100;
  const g = $('#p-grams');
  if (g) g.textContent = grams;
  const pv = $('#p-preview');
  if (pv) {
    pv.innerHTML = `<div class="pv-main"><b>${Math.round(food.kcal * k)}</b><span>kcal</span></div>
      <div class="pv-macros">蛋白 ${one(food.p * k)}g · 碳水 ${one(food.c * k)}g<br>脂肪 ${one(food.f * k)}g</div>`;
  }
  $$('#p-slots button').forEach((b) => b.classList.toggle('on', b.dataset.pslot === slot));
  $$('.quick-grams button').forEach((b) => b.classList.toggle('on', Number(b.dataset.grams) === grams));
  const save = $('[data-action="save-portion"]');
  if (save) save.textContent = `加入${slot}`;
}

function savePortion() {
  if (!ui.portion) return;
  const { food, grams, slot } = ui.portion;
  const k = grams / 100;
  dayLog().meals.push({
    id: uid(),
    slot,
    name: food.name,
    grams,
    kcal: Math.round(food.kcal * k),
    p: Math.round(food.p * k * 10) / 10,
    c: Math.round(food.c * k * 10) / 10,
    f: Math.round(food.f * k * 10) / 10,
  });
  saveState();
  closeSheet();
  ui.portion = null;
  render();
  toast(`已加入${slot}`);
}

/* ---------- 动作 ---------- */
function go(route) {
  const target = '#/' + route;
  if (location.hash === target) render();
  else location.hash = target;
}

function goBack() {
  if (history.length > 1) history.back();
  else go(state.onboarded ? 'today' : 'welcome');
}

function nextQuestion() {
  const q = QUESTIONS[ui.screeningStep];
  if (!ui.screeningAnswers[q.id]) return;
  if (ui.screeningStep < QUESTIONS.length - 1) {
    ui.screeningStep += 1;
    render();
    return;
  }
  go(riskyAnswers().length ? 'screening-result' : 'setup');
}

function startRecordMode() {
  state.mode = 'record';
  state.onboarded = true;
  state.profile = state.profile || { name: '你', sex: 'none', age: null, height: null, weight: null, goal: null, activity: 'light', pregnant: false };
  state.plan = null;
  saveState();
  go('today');
}

function saveWeight() {
  const v = parseFloat($('#w-input') && $('#w-input').value);
  if (!(v >= 30 && v <= 250)) { toast('体重填 30–250 kg 之间'); return; }
  const kg = Math.round(v * 10) / 10;
  dayLog().weight = kg;
  upsertWeight(kg);
  if (state.profile) state.profile.weight = kg;
  saveState();
  closeSheet();
  render();
  toast('体重已记下');
}

function saveWaist() {
  const v = parseFloat($('#waist-input') && $('#waist-input').value);
  if (!(v >= 40 && v <= 200)) { toast('腰围填 40–200 cm 之间'); return; }
  upsertWaist(Math.round(v * 10) / 10);
  saveState();
  closeSheet();
  render();
  toast('腰围已记下');
}

function exportBackup() {
  const payload = { app: 'loseweight', version: 2, exportedAt: new Date().toISOString(), state };
  const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `loseweight-backup-${TODAY}.json`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  toast('备份已导出');
}

function resetAll() {
  try { localStorage.removeItem(STORE); } catch (err) { /* ignore */ }
  state = blankState();
  ui.screeningStep = 0;
  ui.screeningAnswers = {};
  ui.portion = null;
  closeSheet();
  go('welcome');
}

function handleAction(action, el) {
  switch (action) {
    case 'seed-demo':
      seedDemo();
      go('today');
      toast('已载入演示档案');
      break;
    case 'quick':
      quickSheet();
      break;
    case 'water': {
      const d = dayLog();
      if (d.water >= 8) { toast('今天已经喝够了'); break; }
      d.water += 1;
      saveState();
      render();
      toast('记下一杯水');
      break;
    }
    case 'add-food':
      ui.slot = el.dataset.slot || '晚餐';
      go('search');
      break;
    case 'del-meal': {
      const d = dayLog();
      d.meals = d.meals.filter((m) => m.id !== el.dataset.id);
      saveState();
      render();
      toast('已删除');
      break;
    }
    case 'del-exercise': {
      const d = dayLog();
      d.exercise = d.exercise.filter((x) => x.id !== el.dataset.id);
      saveState();
      render();
      toast('已删除');
      break;
    }
    case 'weight-sheet':
      weightSheet();
      break;
    case 'waist-sheet':
      waistSheet();
      break;
    case 'save-weight':
      saveWeight();
      break;
    case 'save-waist':
      saveWaist();
      break;
    case 'quick-food':
      closeSheet();
      ui.slot = '晚餐';
      go('search');
      break;
    case 'quick-water': {
      closeSheet();
      const d = dayLog();
      d.water = Math.min(8, d.water + 1);
      saveState();
      render();
      toast('记下一杯水');
      break;
    }
    case 'quick-weight':
      weightSheet();
      break;
    case 'quick-exercise':
      closeSheet();
      go('exercise');
      break;
    case 'screening-next':
      nextQuestion();
      break;
    case 'screening-prev':
      ui.screeningStep = Math.max(0, ui.screeningStep - 1);
      render();
      break;
    case 'record-mode':
      startRecordMode();
      break;
    case 'screening-restart':
      ui.screeningStep = 0;
      ui.screeningAnswers = {};
      go('screening');
      break;
    case 'review-adopt':
      if (state.plan) {
        state.plan.kcal = Math.max(1200, state.plan.kcal - 100);
        state.review = { adopted: true, dismissed: false };
        saveState();
        render();
        toast('已采纳，从明天开始生效');
      }
      break;
    case 'review-dismiss':
      state.review = { adopted: false, dismissed: true };
      saveState();
      render();
      break;
    case 'review-undo':
      if (state.review.adopted && state.plan) state.plan.kcal += 100;
      state.review = { adopted: false, dismissed: false };
      saveState();
      render();
      break;
    case 'export':
      exportBackup();
      break;
    case 'reset':
      resetSheet();
      break;
    case 'reset-confirm':
      resetAll();
      break;
    case 'replay':
      go('welcome');
      break;
    case 'privacy-sheet':
      privacySheet();
      break;
    case 'toast':
      toast(el.dataset.text || '原型里只做演示');
      break;
    case 'save-portion':
      savePortion();
      break;
    default:
      break;
  }
}

/* ---------- 表单 ---------- */
function submitSetup() {
  const err = $('#setup-error');
  const name = ($('#f-name').value || '').trim() || '你';
  const age = Number($('#f-age').value);
  const height = Number($('#f-height').value);
  const weight = Number($('#f-weight').value);
  const goal = Number($('#f-goal').value);
  const sex = ($('[data-seg="sex"] .on') && $('[data-seg="sex"] .on').dataset.value) || 'none';
  const activity = ($('[data-seg="activity"] .on') && $('[data-seg="activity"] .on').dataset.value) || 'light';
  const pregnant = sex === 'female' && !!($('#f-pregnant') && $('#f-pregnant').checked);

  const problems = [];
  if (!(age >= 16 && age <= 80)) problems.push('年龄填 16–80 之间');
  if (!(height >= 130 && height <= 210)) problems.push('身高填 130–210 cm');
  if (!(weight >= 40 && weight <= 200)) problems.push('体重填 40–200 kg');
  if (!(goal >= 35 && goal <= 200)) problems.push('目标体重填 35–200 kg');
  if (!problems.length && !pregnant && goal >= weight) problems.push('目标体重需要低于当前体重，或先去咨询医生');

  if (problems.length) {
    err.hidden = false;
    err.textContent = problems.join('；') + '。';
    return;
  }

  state.profile = { name, sex, age, height, weight, goal, activity, pregnant };
  state.onboarded = true;
  upsertWeight(weight);

  if (pregnant) {
    state.plan = null;
    state.mode = 'record';
    saveState();
    go('today');
    toast('已按记录模式开始');
    return;
  }

  state.plan = calcPlan(state.profile);
  state.mode = 'plan';
  saveState();
  go('plan');
}

function syncPregnancyUI() {
  const field = $('#preg-field');
  const box = $('#f-pregnant');
  const hint = $('#preg-hint');
  const submit = $('#setup-form button[type="submit"]');
  if (!field || !box) return;
  const sex = ($('[data-seg="sex"] .on') && $('[data-seg="sex"] .on').dataset.value) || 'none';
  field.hidden = sex !== 'female';
  if (field.hidden) box.checked = false;
  if (hint) hint.hidden = !box.checked;
  if (submit) submit.textContent = box.checked ? '先按记录模式开始' : '算出我的计划';
}

function submitExercise() {
  const mins = clamp(Number($('#ex-min').value) || 0, 1, 600);
  const act = ACTIVITIES.find((a) => a.name === ui.activity) || ACTIVITIES[0];
  const weight = (dayLog().weight ?? latestWeight()) ?? 60;
  const kcal = Math.round(act.met * weight * (mins / 60));
  dayLog().exercise.push({ id: uid(), name: act.name, minutes: mins, kcal });
  saveState();
  render();
  toast(`记下 ${act.name} ${mins} 分钟`);
}

function updateExPreview() {
  const input = $('#ex-min');
  const out = $('#ex-kcal');
  if (!input || !out) return;
  const act = ACTIVITIES.find((a) => a.name === ui.activity) || ACTIVITIES[0];
  const weight = (dayLog().weight ?? latestWeight()) ?? 60;
  const mins = clamp(Number(input.value) || 0, 0, 600);
  out.textContent = Math.round(act.met * weight * (mins / 60));
}

/* ---------- 页面表 ---------- */
const SCREENS = {
  welcome,
  screening,
  'screening-result': screeningResult,
  setup,
  plan,
  today,
  record,
  search,
  trends,
  exercise,
  review,
  settings,
};

const TAB_ROUTES = ['today', 'record', 'trends', 'settings'];

/* ---------- 路由 ---------- */
function currentRoute() {
  const m = location.hash.match(/^#\/([\w-]+)/);
  if (m) return m[1];
  return state.onboarded ? 'today' : 'welcome';
}

let lastRoute = null;

function render() {
  const route = currentRoute();
  const view = SCREENS[route] || SCREENS.today;
  app.innerHTML = statusbar() + view() + (TAB_ROUTES.includes(route) ? tabbar(route) : '');
  afterRender(route);
}

function afterRender(route) {
  if (route !== lastRoute) {
    const sc = $('.screen');
    if (sc) sc.scrollTop = 0;
    lastRoute = route;
  }
  if (route === 'search') {
    const input = $('#food-search');
    if (input) {
      input.addEventListener('input', () => {
        ui.search = input.value;
        $('#food-list').innerHTML = foodList();
      });
    }
  }
  if (route === 'exercise') {
    const input = $('#ex-min');
    if (input) input.addEventListener('input', updateExPreview);
  }
  if (route === 'setup') {
    syncPregnancyUI();
    const box = $('#f-pregnant');
    if (box) box.addEventListener('change', syncPregnancyUI);
  }
}

/* ---------- 事件 ---------- */
app.addEventListener('click', (e) => {
  const close = e.target.closest('[data-close-sheet]');
  if (close) { closeSheet(); return; }

  const back = e.target.closest('[data-back]');
  if (back) { goBack(); return; }

  const segBtn = e.target.closest('[data-seg] [data-value]');
  if (segBtn) {
    $$('button', segBtn.parentElement).forEach((b) => b.classList.toggle('on', b === segBtn));
    syncPregnancyUI();
    return;
  }

  const answer = e.target.closest('[data-answer]');
  if (answer) {
    ui.screeningAnswers[QUESTIONS[ui.screeningStep].id] = answer.dataset.answer;
    render();
    return;
  }

  const cat = e.target.closest('[data-cat]');
  if (cat) {
    ui.cat = cat.dataset.cat;
    $$('#cat-row .cat').forEach((x) => x.classList.toggle('on', x === cat));
    $('#food-list').innerHTML = foodList();
    return;
  }

  const range = e.target.closest('[data-range]');
  if (range) {
    ui.trendRange = Number(range.dataset.range);
    render();
    return;
  }

  const act = e.target.closest('[data-act]');
  if (act) {
    ui.activity = act.dataset.act;
    $$('.act-grid .act').forEach((x) => x.classList.toggle('on', x === act));
    updateExPreview();
    return;
  }

  const food = e.target.closest('[data-food]');
  if (food) { openPortion(food.dataset.food); return; }

  const step = e.target.closest('[data-portion]');
  if (step) {
    if (ui.portion) {
      ui.portion.grams = clamp(ui.portion.grams + Number(step.dataset.portion), 10, 1000);
      paintPortion();
    }
    return;
  }

  const grams = e.target.closest('[data-grams]');
  if (grams) {
    if (ui.portion) {
      ui.portion.grams = Number(grams.dataset.grams);
      paintPortion();
    }
    return;
  }

  const pslot = e.target.closest('[data-pslot]');
  if (pslot) {
    if (ui.portion) {
      ui.portion.slot = pslot.dataset.pslot;
      paintPortion();
    }
    return;
  }

  const action = e.target.closest('[data-action]');
  if (action) handleAction(action.dataset.action, action);
});

app.addEventListener('submit', (e) => {
  if (e.target.id === 'setup-form') { e.preventDefault(); submitSetup(); }
  if (e.target.id === 'ex-form') { e.preventDefault(); submitExercise(); }
});

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') closeSheet();
});

window.addEventListener('hashchange', render);

/* ---------- 启动 ---------- */
(function init() {
  try {
    const params = new URLSearchParams(location.search);
    if (params.get('demo') === '1' && !state.onboarded) seedDemo();
  } catch (err) { /* ignore */ }
  render();
})();
