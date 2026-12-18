/* 减肥 · 重设计原型（HTML/CSS/JS）
   只用于确认信息架构、视觉与交互，不是正式 App 实现，也不进 android/。 */
(function () {
  'use strict';

  // ---------------------------------------------------------------- 基础工具
  const STORAGE_KEY = 'loseweight_redesign_v1';
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const pad2 = (n) => String(n).padStart(2, '0');
  const dateStr = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
  const parseDate = (s) => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d); };
  const addDays = (s, n) => { const d = parseDate(s); d.setDate(d.getDate() + n); return dateStr(d); };
  const round1 = (x) => Math.round((x + Number.EPSILON) * 10) / 10;
  const clamp = (x, lo, hi) => Math.max(lo, Math.min(hi, x));
  const esc = (s) => String(s).replace(/[&<>"']/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));
  const uid = (prefix) => prefix + '_' + Math.random().toString(36).slice(2, 10);
  const TODAY = dateStr(new Date());
  const WEEK_FULL = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'];
  const WEEK_SHORT = ['日', '一', '二', '三', '四', '五', '六'];
  const MEALS = ['breakfast', 'lunch', 'dinner', 'snack'];
  const MEAL_LABEL = { breakfast: '早餐', lunch: '午餐', dinner: '晚餐', snack: '加餐' };
  const monthDay = (s) => { const d = parseDate(s); return `${d.getMonth() + 1}月${d.getDate()}日`; };
  const weekdayFull = (s) => WEEK_FULL[parseDate(s).getDay()];
  const shortDate = (s) => { const d = parseDate(s); return `${d.getMonth() + 1}/${d.getDate()}`; };
  const weekdayShort = (s) => '周' + WEEK_SHORT[parseDate(s).getDay()];
  const MAIN_MEALS = ['breakfast', 'lunch', 'dinner'];

  // ---------------------------------------------------------------- 线性图标
  const ICON_PATHS = {
    home: '<path d="M3.5 10.8 12 3.8l8.5 7"/><path d="M5.5 9.5V20h13V9.5"/><path d="M9.8 20v-5.5h4.4V20"/>',
    book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v15H6.5A2.5 2.5 0 0 0 4 20.5v-15Z"/><path d="M4 20.5A2.5 2.5 0 0 1 6.5 18H20v3H6.5A2.5 2.5 0 0 1 4 20.5Z"/><path d="M8.5 7.5h7"/>',
    chart: '<path d="M4 19V5"/><path d="M4 19h16"/><path d="m7 15 4-4 3 2 4-6"/>',
    user: '<circle cx="12" cy="8" r="3.5"/><path d="M4.5 20c.8-3.8 3.6-5.8 7.5-5.8s6.7 2 7.5 5.8"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    close: '<path d="m6 6 12 12M18 6 6 18"/>',
    check: '<path d="m4.5 12.5 5 5L20 6.5"/>',
    drop: '<path d="M12 3.5c3.2 4 6 7 6 10.3a6 6 0 0 1-12 0c0-3.3 2.8-6.3 6-10.3Z"/>',
    scale: '<rect x="3.5" y="4" width="17" height="16" rx="4"/><path d="M8 9.5a5 5 0 0 1 8 0"/><path d="M12 10.5v3.2"/><circle cx="12" cy="14.5" r="1.4" fill="currentColor" stroke="none"/>',
    activity: '<path d="M3 12.5h4l2.2-6.5 4.2 13 2.3-6.5H21"/>',
    bowl: '<path d="M3.5 11h17c-.4 5-3.8 8-8.5 8s-8.1-3-8.5-8Z"/><path d="M8 7.5c0-1.5 1-2.2 1-3.5M12 7.5c0-1.5 1-2.2 1-3.5M16 7.5c0-1.5 1-2.2 1-3.5"/>',
    edit: '<path d="M4 20h4L19.2 8.8a2.1 2.1 0 0 0-3-3L5 17v3Z"/><path d="m14.5 7.5 3 3"/>',
    trash: '<path d="M4.5 7h15M9 7V4.8h6V7M6.8 7l.8 12.2h8.8L17.2 7M10 10.5v5.5M14 10.5v5.5"/>',
    chevron: '<path d="m9 5 7 7-7 7"/>',
    arrow: '<path d="M5 12h14"/><path d="m13 6 6 6-6 6"/>'
  };

  function icon(name, cls = '') {
    return `<svg class="icon ${cls}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICON_PATHS[name] || ''}</svg>`;
  }

  // ---------------------------------------------------------------- 演示数据
  function seedState() {
    const today = TODAY;
    const yesterday = addDays(today, -1);

    const days = {
      [today]: {
        meals: {
          breakfast: [
            { id: 'b1', name: '燕麦粥', kcal: 250, grams: 250, time: '08:10' },
            { id: 'b2', name: '鸡蛋', kcal: 170, grams: 100, time: '08:12' }
          ],
          lunch: [
            { id: 'l1', name: '米饭', kcal: 200, grams: 150, time: '12:20' },
            { id: 'l2', name: '鸡胸', kcal: 220, grams: 120, time: '12:22' },
            { id: 'l3', name: '西兰花', kcal: 140, grams: 180, time: '12:25' }
          ],
          dinner: [],
          snack: []
        },
        waterMl: 1200,
        exerciseMin: 20,
        weightKg: 69.8
      },
      [yesterday]: {
        meals: {
          breakfast: [{ id: 'yb1', name: '全麦面包', kcal: 180, grams: 70, time: '07:50' }],
          lunch: [{ id: 'yl1', name: '牛肉面', kcal: 620, grams: 450, time: '12:30' }],
          dinner: [{ id: 'yd1', name: '清蒸鱼', kcal: 320, grams: 200, time: '18:40', isBackfill: true }],
          snack: []
        },
        waterMl: 1500,
        exerciseMin: 35,
        weightKg: 70.0
      }
    };

    const weights = [];
    for (let i = 29; i >= 0; i--) {
      const t = (29 - i) / 29;
      const kg = 72.2 - 2.4 * t + Math.sin(i * 1.7) * 0.16;
      weights.push({ date: addDays(today, -i), kg: round1(kg) });
    }

    const intake = [1520, 1680, 1490, 1720, 1610, 1650, 1650];
    const burn = [1910, 1950, 1880, 2010, 1920, 1980, 1980];
    const energy = [];
    for (let i = 7; i >= 1; i--) {
      const idx = 7 - i;
      energy.push({ date: addDays(today, -i), intakeKcal: intake[idx], burnKcal: burn[idx] });
    }

    return {
      seedDate: today,
      profile: {
        nickname: '小林',
        startKg: 72.2,
        currentKg: 69.8,
        goalKg: 62,
        budgetKcal: 1400,
        proteinGoalG: 83,
        carbGoalG: 150,
        fatGoalG: 47,
        waterGoalMl: 1500,
        exerciseGoalMin: 30,
        mealGoal: 3
      },
      days,
      weights,
      energy
    };
  }

  // ---------------------------------------------------------------- 状态
  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      if (!parsed || !parsed.profile || parsed.seedDate !== TODAY) return null;
      return parsed;
    } catch (err) {
      return null;
    }
  }

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (err) {
      /* 本地存储不可用时只保留内存状态 */
    }
  }

  function dayOf(date) {
    if (!state.days[date]) {
      state.days[date] = {
        meals: { breakfast: [], lunch: [], dinner: [], snack: [] },
        waterMl: 0,
        exerciseMin: 0,
        weightKg: null
      };
    }
    return state.days[date];
  }

  let state = loadState() || seedState();

  // ---------------------------------------------------------------- 壳
  const NAV = [
    { key: 'today', label: '今日', href: 'today.html' },
    { key: 'record', label: '记录', href: 'record.html' },
    { key: 'trends', label: '趋势', href: 'trends.html' },
    { key: 'profile', label: '我的', href: 'profile.html' }
  ];

  function tabMarkup(item, active) {
    const isActive = item.key === active;
    return `<a class="tab${isActive ? ' is-active' : ''}" href="${item.href}"${isActive ? ' aria-current="page"' : ''}><span>${item.label}</span></a>`;
  }

  function bottomNav(active) {
    const [today, record, trends, profile] = NAV;
    return `<nav class="tabbar" aria-label="主导航">
      ${tabMarkup(today, active)}
      ${tabMarkup(record, active)}
      <button class="tab-add" type="button" aria-label="快捷记录">${icon('plus')}</button>
      ${tabMarkup(trends, active)}
      ${tabMarkup(profile, active)}
    </nav>`;
  }

  // ---------------------------------------------------------------- 今日
  function totalsFor(date) {
    const day = dayOf(date);
    let kcal = 0;
    MEALS.forEach((meal) => day.meals[meal].forEach((entry) => { kcal += entry.kcal; }));
    return {
      kcal,
      mealsDone: MAIN_MEALS.filter((meal) => day.meals[meal].length > 0).length,
      waterMl: day.waterMl,
      exerciseMin: day.exerciseMin,
      weightKg: day.weightKg
    };
  }

  function completion(date) {
    const day = dayOf(date);
    const done = MAIN_MEALS.filter((meal) => day.meals[meal].length > 0).length
      + (day.waterMl >= state.profile.waterGoalMl ? 1 : 0)
      + (day.exerciseMin >= state.profile.exerciseGoalMin ? 1 : 0)
      + (day.weightKg != null ? 1 : 0);
    return { done, total: 6 };
  }

  function completionRing(done, total, size = 22) {
    const r = (size - 3) / 2;
    const c = 2 * Math.PI * r;
    return `<svg width="${size}" height="${size}" viewBox="0 0 ${size} ${size}" aria-hidden="true">
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--line-strong)" stroke-width="2.5"/>
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--green-700)" stroke-width="2.5" stroke-linecap="round" stroke-dasharray="${c.toFixed(2)}" stroke-dashoffset="${(c * (1 - done / total)).toFixed(2)}" transform="rotate(-90 ${size / 2} ${size / 2})"/>
      </svg>`;
  }

  function goalRail(start, current, goal) {
    const ratio = clamp((start - current) / (start - goal), 0, 1);
    return `<div class="rail" aria-hidden="true">
        <span class="rail-track"></span>
        <span class="rail-dot" style="left:${(ratio * 100).toFixed(1)}%"></span>
      </div>
      <div class="rail-ends"><span>起点 ${start}</span><span>目标 ${goal}</span></div>`;
  }

  function energyCompare(yesterday, history) {
    if (!yesterday) return '';
    const max = Math.max(yesterday.intakeKcal, yesterday.burnKcal, 1);
    const gap = yesterday.intakeKcal - yesterday.burnKcal;
    const gaps = history.map((entry) => entry.intakeKcal - entry.burnKcal);
    const maxGap = Math.max(...gaps.map((value) => Math.abs(value)), 1);
    const bars = gaps.map((value) => `<i class="${value > 0 ? 'is-surplus' : ''}" style="height:${Math.round(6 + (Math.abs(value) / maxGap) * 16)}px"></i>`).join('');
    return `<section class="energy" aria-label="昨日能量对照">
        <p class="energy-label">昨日 · 能量对照（估算）</p>
        <div class="energy-row"><span>摄入</span><span class="bar"><i style="width:${Math.round((yesterday.intakeKcal / max) * 100)}%"></i></span><b>${yesterday.intakeKcal}</b></div>
        <div class="energy-row"><span>消耗</span><span class="bar is-burn"><i style="width:${Math.round((yesterday.burnKcal / max) * 100)}%"></i></span><b>${yesterday.burnKcal}</b></div>
        <div class="energy-foot">
          <span class="energy-gap">缺口 <b>${gap > 0 ? '+' + gap : gap}</b> 千卡</span>
          <span class="spark-wrap"><span class="spark-label">近 7 天</span><span class="spark">${bars}</span></span>
        </div>
      </section>`;
  }

  function taskRow({ name, value, ratio, done = false }) {
    return `<div class="task-row" data-testid="today-task">
        <span class="task-name">${name}</span>
        <span class="task-meta">${value}</span>
        ${done
          ? `<span class="task-check" aria-label="已完成">${icon('check')}</span>`
          : `<span class="task-micro" aria-hidden="true"><i style="width:${Math.round(clamp(ratio, 0, 1) * 100)}%"></i></span>`}
      </div>`;
  }

  function coachText() {
    const yesterday = state.energy[state.energy.length - 1];
    const gap = yesterday ? yesterday.intakeKcal - yesterday.burnKcal : 0;
    if (gap <= -300) return '昨天缺口偏大，今天正常吃，走够 30 分钟就行。';
    if (gap > 0) return '昨天略超一点，今天照常记就好。';
    return '今天按计划吃，剩下的交给时间。';
  }

  function renderToday() {
    const profile = state.profile;
    const totals = totalsFor(TODAY);
    const ring = completion(TODAY);
    const currentKg = totals.weightKg ?? profile.currentKg;
    const toGoal = round1(currentKg - profile.goalKg);
    const lost = round1(profile.startKg - currentKg);
    const yesterday = state.energy[state.energy.length - 1];
    const toL = (ml) => (ml / 1000).toFixed(1);

    return `<section class="page">
        <header class="today-head">
          <p class="today-date">${monthDay(TODAY)} · ${weekdayShort(TODAY)}</p>
          <span class="done-ring">${completionRing(ring.done, ring.total)}<span>${ring.done}/${ring.total}</span></span>
        </header>

        <section class="hero" aria-label="体重与目标">
          <div class="hero-top">
            <p class="hero-weight"><span class="hero-num">${currentKg.toFixed(1)}</span><span class="hero-unit">kg</span></p>
            <p class="hero-gap">距目标 <b>${toGoal.toFixed(1)}</b> kg</p>
          </div>
          <p class="hero-sub">已减 ${lost.toFixed(1)} kg</p>
          ${goalRail(profile.startKg, currentKg, profile.goalKg)}
        </section>

        ${energyCompare(yesterday, state.energy)}

        <section class="tasks" aria-label="今日任务">
          ${taskRow({ name: '饮食', value: `${totals.mealsDone}/${profile.mealGoal} 餐 · ${totals.kcal}/${profile.budgetKcal} 千卡`, ratio: totals.kcal / profile.budgetKcal })}
          ${taskRow({ name: '饮水', value: `${toL(totals.waterMl)} / ${toL(profile.waterGoalMl)} L`, ratio: totals.waterMl / profile.waterGoalMl })}
          ${taskRow({ name: '运动', value: `${totals.exerciseMin} / ${profile.exerciseGoalMin} 分钟`, ratio: totals.exerciseMin / profile.exerciseGoalMin })}
          ${taskRow({ name: '体重', value: totals.weightKg != null ? '已记' : '待记', ratio: totals.weightKg != null ? 1 : 0, done: totals.weightKg != null })}
        </section>

        <p class="coach">「${coachText()}」</p>
      </section>`;
  }

  // ---------------------------------------------------------------- 记录
  let selectedDate = TODAY;

  function ring(ratio, size = 40, color = 'var(--green-600)') {
    const r = (size - 5) / 2;
    const c = 2 * Math.PI * r;
    const value = clamp(ratio, 0, 1);
    return `<svg class="metric-ring" width="${size}" height="${size}" viewBox="0 0 ${size} ${size}" aria-hidden="true">
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="var(--surface-sink)" stroke-width="4"/>
        <circle cx="${size / 2}" cy="${size / 2}" r="${r}" fill="none" stroke="${color}" stroke-width="4" stroke-linecap="round" stroke-dasharray="${c.toFixed(2)}" stroke-dashoffset="${(c * (1 - value)).toFixed(2)}" transform="rotate(-90 ${size / 2} ${size / 2})"/>
      </svg>`;
  }

  function sparkline(values, width = 56, height = 20) {
    if (values.length < 2) return '';
    const min = Math.min(...values);
    const max = Math.max(...values);
    const span = max - min || 1;
    const points = values.map((value, i) => {
      const x = (i / (values.length - 1)) * width;
      const y = height - 2 - ((value - min) / span) * (height - 4);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    }).join(' ');
    return `<svg class="sparkline" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" aria-hidden="true"><polyline points="${points}" fill="none" stroke="var(--green-600)" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
  }

  function segments(value, total, count = 6) {
    const on = Math.round(clamp(value / total, 0, 1) * count);
    return `<span class="segments" aria-hidden="true">${Array.from({ length: count }, (_, i) => `<i class="${i < on ? 'is-on' : ''}"></i>`).join('')}</span>`;
  }

  function weekStrip(selected) {
    const monday = addDays(selected, -((parseDate(selected).getDay() + 6) % 7));
    const days = [];
    for (let i = 0; i < 7; i++) {
      const date = addDays(monday, i);
      const future = date > TODAY;
      days.push(`<button class="week-day${date === selected ? ' is-selected' : ''}${date === TODAY ? ' is-today' : ''}" type="button" data-date="${date}"${future ? ' disabled' : ''} aria-pressed="${date === selected}">
          <span>${WEEK_SHORT[parseDate(date).getDay()]}</span><b>${parseDate(date).getDate()}</b>
        </button>`);
    }
    return `<div class="week-strip" role="group" aria-label="选择日期">${days.join('')}</div>`;
  }

  function metricCard({ title, main, unit, note, micro }) {
    return `<article class="metric-card">
        <p class="metric-title">${title}</p>
        <p class="metric-main">${main}<span>${unit}</span></p>
        <div class="metric-bottom"><span class="metric-note">${note}</span>${micro}</div>
      </article>`;
  }

  function entryRow(entry, meal) {
    return `<div class="swipe-row" data-entry="${entry.id}" data-meal="${meal}">
        <div class="swipe-actions" aria-hidden="true">
          <button class="swipe-action" type="button" data-action="edit" tabindex="-1">编辑</button>
          <button class="swipe-action is-danger" type="button" data-action="delete" tabindex="-1">删除</button>
        </div>
        <button class="swipe-content entry-row" type="button" aria-label="${esc(entry.name)}，${entry.kcal} 千卡">
          <span class="entry-name">${esc(entry.name)}${entry.isBackfill ? '<em class="tag">补记</em>' : ''}</span>
          <span class="entry-time">${entry.time || ''}</span>
          <span class="entry-kcal">${entry.kcal}</span>
        </button>
      </div>`;
  }

  function mealGroup(meal, date) {
    const entries = dayOf(date).meals[meal];
    const total = entries.reduce((sum, entry) => sum + entry.kcal, 0);
    const emptyText = meal === 'dinner' ? '待记' : '无';
    return `<section class="group" data-group="${meal}">
        <div class="group-head">
          <span class="group-name">${MEAL_LABEL[meal]}</span>
          <span class="group-total">${entries.length ? `${total} 千卡` : emptyText}</span>
          <button class="group-add" type="button" data-add="${meal}" aria-label="添加${MEAL_LABEL[meal]}">${icon('plus')}</button>
        </div>
        ${entries.map((entry) => entryRow(entry, meal)).join('')}
      </section>`;
  }

  function otherGroup({ key, label, value, ratio = 0, done = false }) {
    return `<section class="group" data-group="${key}">
        <div class="group-head">
          <span class="group-name">${label}</span>
          <span class="group-total">${done ? value : `<span class="mini-bar" aria-hidden="true"><i style="width:${Math.round(clamp(ratio, 0, 1) * 100)}%"></i></span>${value}`}</span>
          <button class="group-add" type="button" data-add="${key}" aria-label="添加${label}">${icon('plus')}</button>
        </div>
      </section>`;
  }

  function previousWeight(date) {
    const earlier = state.weights.filter((point) => point.date < date).sort((a, b) => a.date.localeCompare(b.date));
    return earlier.length ? earlier[earlier.length - 1].kg : null;
  }

  function renderRecord() {
    const date = selectedDate;
    const totals = totalsFor(date);
    const profile = state.profile;
    const weight = totals.weightKg;
    const prev = previousWeight(date);
    const delta = weight != null && prev != null ? round1(weight - prev) : null;
    const deltaText = delta == null ? '还没有前一次' : delta === 0 ? '持平' : `${delta < 0 ? '↓' : '↑'}${Math.abs(delta).toFixed(1)}`;
    const recentWeights = state.weights.filter((point) => point.date <= date).slice(-7).map((point) => point.kg);
    const toL = (ml) => (ml / 1000).toFixed(1);

    return `<section class="page record-page">
        <header class="record-head">
          <h1 class="page-title">${monthDay(date)} · ${weekdayShort(date)}</h1>
          <span class="record-mode">${date === TODAY ? '今天' : '补记'}</span>
        </header>

        ${weekStrip(date)}

        <div class="metric-grid">
          ${metricCard({ title: '摄入', main: totals.kcal, unit: '千卡', note: `目标 ${profile.budgetKcal}`, micro: ring(totals.kcal / profile.budgetKcal) })}
          ${metricCard({ title: '饮水', main: toL(totals.waterMl), unit: 'L', note: `目标 ${toL(profile.waterGoalMl)} L`, micro: ring(totals.waterMl / profile.waterGoalMl, 40, 'var(--mist-strong)') })}
          ${metricCard({ title: '运动', main: totals.exerciseMin, unit: '分钟', note: `目标 ${profile.exerciseGoalMin}`, micro: segments(totals.exerciseMin, profile.exerciseGoalMin) })}
          ${metricCard({ title: '体重', main: weight != null ? weight.toFixed(1) : '—', unit: 'kg', note: deltaText, micro: sparkline(recentWeights) })}
        </div>

        ${MEALS.map((meal) => mealGroup(meal, date)).join('')}
        ${otherGroup({ key: 'water', label: '饮水', value: `${toL(totals.waterMl)} / ${toL(profile.waterGoalMl)} L`, ratio: totals.waterMl / profile.waterGoalMl })}
        ${otherGroup({ key: 'exercise', label: '运动', value: `${totals.exerciseMin} 分钟`, ratio: totals.exerciseMin / profile.exerciseGoalMin })}
        ${otherGroup({ key: 'weight', label: '体重', value: weight != null ? `${weight.toFixed(1)} kg · 已记` : '待记', done: weight != null })}
      </section>`;
  }

  // ---------------------------------------------------------------- 编辑、删除与撤销
  const SWIPE_WIDTH = 112;
  let lastDeleted = null;
  let deleteToken = 0;

  function setSwipe(row, open) {
    row.classList.toggle('is-open', open);
    const content = $('.swipe-content', row);
    if (content) content.style.transform = open ? `translateX(-${SWIPE_WIDTH}px)` : '';
    const actions = $('.swipe-actions', row);
    if (!actions) return;
    actions.setAttribute('aria-hidden', String(!open));
    actions.querySelectorAll('button').forEach((button) => { button.tabIndex = open ? 0 : -1; });
  }

  function closeSwipes(except) {
    $$('.swipe-row.is-open').forEach((row) => { if (row !== except) setSwipe(row, false); });
  }

  function bindSwipeRow(row) {
    const content = $('.swipe-content', row);
    if (!content) return;
    let startX = null;
    let delta = 0;
    let moved = false;

    content.addEventListener('pointerdown', (event) => {
      if (event.pointerType === 'mouse' && event.button !== 0) return;
      startX = event.clientX;
      delta = 0;
      moved = false;
      try { content.setPointerCapture(event.pointerId); } catch (err) { /* 合成事件没有真实指针 */ }
    });

    content.addEventListener('pointermove', (event) => {
      if (startX == null) return;
      delta = event.clientX - startX;
      if (Math.abs(delta) > 6) moved = true;
      const base = row.classList.contains('is-open') ? -SWIPE_WIDTH : 0;
      content.style.transform = `translateX(${clamp(base + delta, -SWIPE_WIDTH, 0)}px)`;
    });

    const finish = () => {
      if (startX == null) return;
      const base = row.classList.contains('is-open') ? -SWIPE_WIDTH : 0;
      setSwipe(row, base + delta < -SWIPE_WIDTH / 2);
      content.style.transform = '';
      startX = null;
    };
    content.addEventListener('pointerup', finish);
    content.addEventListener('pointercancel', finish);

    content.addEventListener('click', (event) => {
      if (moved) {
        event.preventDefault();
        moved = false;
        return;
      }
      if (row.classList.contains('is-open')) {
        setSwipe(row, false);
        return;
      }
      openEntryEditor(row.dataset.meal, row.dataset.entry);
    });

    $$('.swipe-action', row).forEach((button) => {
      button.addEventListener('click', () => {
        if (button.dataset.action === 'edit') openEntryEditor(row.dataset.meal, row.dataset.entry);
        else deleteEntry(row.dataset.meal, row.dataset.entry);
      });
    });

    setSwipe(row, false);
  }

  function openEntryEditor(meal, entryId) {
    closeSwipes();
    const entry = dayOf(selectedDate).meals[meal].find((item) => item.id === entryId);
    if (!entry) return;
    const density = entry.grams > 0 ? entry.kcal / entry.grams : 0;

    openSheet(`<div class="sheet-head">
        <h2 class="sheet-title">${esc(entry.name)}</h2>
        <button class="icon-btn" type="button" data-close-sheet aria-label="关闭">${icon('close')}</button>
      </div>
      <div class="editor-row">
        <span>份量</span>
        <div class="stepper">
          <button type="button" data-step="-10" aria-label="减少 10 克">−</button>
          <input class="grams-input" type="number" inputmode="numeric" min="10" max="2000" step="10" value="${entry.grams}" aria-label="克数">
          <span class="stepper-unit">g</span>
          <button type="button" data-step="10" aria-label="增加 10 克">+</button>
        </div>
      </div>
      <div class="editor-row"><span>热量</span><span class="editor-kcal">${entry.kcal}<small>千卡</small></span></div>
      <div class="sheet-actions">
        <button class="btn-ghost" type="button" data-close-sheet>取消</button>
        <button class="btn-primary" type="button" data-save>保存</button>
      </div>
      <button class="sheet-danger" type="button" data-delete>删除这条</button>`, { label: '编辑食物' });

    const input = $('.grams-input');
    const kcalOut = $('.editor-kcal');
    const sync = () => {
      const grams = clamp(Number(input.value) || 0, 10, 2000);
      kcalOut.innerHTML = `${Math.round(density * grams)}<small>千卡</small>`;
    };
    input.addEventListener('input', sync);
    $$('[data-step]').forEach((button) => {
      button.addEventListener('click', () => {
        input.value = String(clamp((Number(input.value) || 0) + Number(button.dataset.step), 10, 2000));
        sync();
      });
    });
    $('[data-save]').addEventListener('click', () => {
      entry.grams = clamp(Number(input.value) || 0, 10, 2000);
      entry.kcal = Math.round(density * entry.grams);
      saveState();
      closeSheet();
      renderApp();
    });
    $('[data-delete]').addEventListener('click', () => {
      closeSheet();
      deleteEntry(meal, entryId);
    });
  }

  function deleteEntry(meal, entryId) {
    const list = dayOf(selectedDate).meals[meal];
    const index = list.findIndex((item) => item.id === entryId);
    if (index < 0) return;
    const entry = list.splice(index, 1)[0];
    lastDeleted = { date: selectedDate, meal, index, entry };
    const token = ++deleteToken;
    setTimeout(() => { if (token === deleteToken) lastDeleted = null; }, 5000);
    saveState();
    renderApp();
    toast(`已删除 ${entry.name}`, '撤销', undoLastDelete);
  }

  function undoLastDelete() {
    if (!lastDeleted) return;
    const { date, meal, index, entry } = lastDeleted;
    const list = dayOf(date).meals[meal];
    list.splice(Math.min(index, list.length), 0, entry);
    lastDeleted = null;
    saveState();
    renderApp();
  }

  function renderPage(screen) {
    if (screen === 'today') return renderToday();
    if (screen === 'record') return renderRecord();
    const titles = { record: '记录', trends: '趋势', profile: '我的' };
    return `<section class="page">
      <header class="page-head"><h1 class="page-title">${titles[screen] || ''}</h1></header>
      <p class="placeholder">这一页正在搭建。</p>
    </section>`;
  }

  function bindShell() {
    const add = $('.tab-add');
    if (add) add.addEventListener('click', () => openQuickAdd());
    $$('.week-day[data-date]').forEach((button) => {
      button.addEventListener('click', () => {
        selectedDate = button.dataset.date;
        renderApp();
      });
    });
    $$('.group-add').forEach((button) => {
      button.addEventListener('click', () => openQuickAdd(button.dataset.add));
    });
    $$('.swipe-row').forEach(bindSwipeRow);
  }

  function renderApp() {
    const screen = document.body.dataset.screen || 'today';
    $('#app').innerHTML = renderPage(screen) + bottomNav(screen);
    bindShell();
  }

  // ---------------------------------------------------------------- 弹层与轻提示
  let lastFocus = null;

  function openSheet(html, opts = {}) {
    const root = $('#sheet-root');
    if (!root) return;
    lastFocus = document.activeElement;
    root.innerHTML = `<div class="sheet-backdrop" data-close-sheet></div>
      <section class="sheet" role="dialog" aria-modal="true" aria-label="${esc(opts.label || '面板')}">
        <div class="sheet-grip" aria-hidden="true"></div>
        ${html}
      </section>`;
    root.classList.add('is-open');
    requestAnimationFrame(() => root.classList.add('is-shown'));
    root.querySelectorAll('[data-close-sheet]').forEach((el) => el.addEventListener('click', closeSheet));
    document.addEventListener('keydown', onSheetKey);
    document.body.classList.add('has-sheet');
    const first = root.querySelector('button, input, [href]');
    if (first) setTimeout(() => first.focus(), 60);
  }

  function onSheetKey(event) {
    if (event.key === 'Escape') closeSheet();
  }

  function closeSheet() {
    const root = $('#sheet-root');
    if (!root) return;
    root.classList.remove('is-shown');
    document.body.classList.remove('has-sheet');
    document.removeEventListener('keydown', onSheetKey);
    setTimeout(() => {
      if (root.classList.contains('is-shown')) return;
      root.classList.remove('is-open');
      root.innerHTML = '';
    }, 280);
    if (lastFocus && lastFocus.isConnected) lastFocus.focus();
    lastFocus = null;
  }

  function toast(text, actionLabel, onAction) {
    const root = $('#toast-root');
    if (!root) return;
    const el = document.createElement('div');
    el.className = 'toast';
    el.innerHTML = `<span>${esc(text)}</span>${actionLabel ? `<button class="toast-action" type="button">${esc(actionLabel)}</button>` : ''}`;
    root.appendChild(el);
    const timer = setTimeout(() => el.remove(), 5000);
    const action = el.querySelector('.toast-action');
    if (action && onAction) {
      action.addEventListener('click', () => {
        clearTimeout(timer);
        el.remove();
        onAction();
      });
    }
  }

  function openQuickAdd(target) {
    const targetLabel = target ? (MEAL_LABEL[target] || { water: '喝水', exercise: '运动', weight: '体重' }[target] || '') : '';
    openSheet(`<div class="sheet-head">
        <h2 class="sheet-title">快捷记录</h2>
        <button class="icon-btn" type="button" data-close-sheet aria-label="关闭">${icon('close')}</button>
      </div>
      <p class="sheet-note">${targetLabel ? `从「${targetLabel}」进入 · ` : ''}饮食 / 喝水 / 体重 / 运动，下一步接上。</p>`, { label: '快捷记录' });
  }

  // ---------------------------------------------------------------- 启动
  renderApp();
})();
