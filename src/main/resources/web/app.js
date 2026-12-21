/* 图书管理系统 · Web 前端
   单页应用：登录、工作台、图书、借阅、读者、统计、读者消息中心。
   所有数据来自 /api/*，前端不做业务判断，只负责渲染与交互。 */

const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));

const state = {
  user: null,
  page: '',
  categories: [],
  bookQuery: { keyword: '', fuzzy: true, categoryId: 0, availability: "all", page: 1, size: 10 },
  bookTotal: 0,
  readerQuery: { keyword: '', role: '', status: '' },
  readerRows: [],
  messageFilter: 'all',
  unread: 0,
};

let modalConfirmResolve = null;
const isAdmin = () => state.user && state.user.role === 'ADMIN';

const PAGES = {
  dashboard: { title: '工作台', sub: '馆藏与借阅概览', admin: true },
  books: { title: '图书管理', sub: '支持模糊查询，多个关键词用空格分隔，如“红楼 曹雪芹”', admin: false },
  borrow: { title: '借阅办理', sub: '借出、归还与续借', admin: false },
  readers: { title: '读者管理', sub: '读者账号与借阅权限', admin: true },
  stats: { title: '统计报表', sub: '借阅排行、分类与逾期', admin: true },
  messages: { title: '消息中心', sub: '借阅通知与逾期提醒', admin: false, readerOnly: true },
};

/* ------------------------------ 基础工具 ------------------------------ */

function esc(v) {
  return String(v == null ? '' : v).replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[c]));
}

function toast(message, type = '') {
  const el = $('#toast');
  el.textContent = message;
  el.className = 'toast show ' + type;
  clearTimeout(el._t);
  el._t = setTimeout(() => { el.className = 'toast ' + type; }, 2400);
}

async function api(path, options = {}) {
  const res = await fetch(path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  let data = {};
  try { data = await res.json(); } catch (e) { /* 非 JSON 响应 */ }
  if (res.status === 401) {
    showLogin();
    throw new Error(data.message || '请先登录');
  }
  if (!res.ok || data.ok === false) {
    throw new Error(data.message || `请求失败（${res.status}）`);
  }
  return data;
}

async function post(path, body) {
  return api(path, { method: 'POST', body: JSON.stringify(body || {}) });
}

function setUnread(count) {
  state.unread = Math.max(0, Number(count) || 0);
  const badge = $('#msgBadge');
  if (!badge) return;
  badge.textContent = state.unread > 99 ? '99+' : String(state.unread);
  badge.classList.toggle('hidden', state.unread === 0);
}

async function refreshUnread() {
  if (!state.user || isAdmin()) {
    setUnread(0);
    return;
  }
  try {
    const d = await api('/api/messages/unread');
    setUnread(d.unread);
  } catch (e) {
    // 网络异常交给统一的数据同步提示，不打断当前页面
  }
}

/* ------------------------------ 登录 ------------------------------ */

function showLogin() {
  closeModal();
  state.user = null;
  setUnread(0);
  $('#app').classList.add('hidden');
  $('#login').classList.remove('hidden');
  $('#loginError').textContent = '';
  $('#password').value = '';
  setTimeout(() => $('#username').focus(), 60);
}

function showApp(user) {
  $('#password').value = '';
  state.user = user;
  seenRevision = null;
  $('#login').classList.add('hidden');
  $('#app').classList.remove('hidden');
  $('#userName').textContent = user.name;
  $('#userRole').textContent = user.roleLabel;
  $('#sideUser').textContent = user.name;
  $$('.nav-item').forEach(b => {
    const cfg = PAGES[b.dataset.page];
    b.classList.toggle('hidden', !!((cfg.admin && !isAdmin()) || (cfg.readerOnly && isAdmin())));
  });
  refreshUnread();
  const start = isAdmin() ? 'dashboard' : 'books';
  go(start);
}

$('#loginForm').addEventListener('submit', async e => {
  e.preventDefault();
  const btn = e.target.querySelector('button');
  btn.disabled = true;
  try {
    const data = await post('/api/login', {
      username: $('#username').value.trim(),
      password: $('#password').value,
    });
    showApp(data.user);
  } catch (err) {
    $('#loginError').textContent = err.message;
  } finally {
    btn.disabled = false;
  }
});

$('#logout').addEventListener('click', async () => {
  try { await post('/api/logout'); } catch (e) { /* 忽略 */ }
  showLogin();
});

/* ------------------------------ 导航 ------------------------------ */

$$('.nav-item').forEach(btn => {
  btn.addEventListener('click', () => go(btn.dataset.page));
});

// 有编辑框或未提交的输入时延后刷新，避免覆盖用户操作。
let seenRevision = null;
let syncing = false;
function editing() {
  return !$('#modal').classList.contains('hidden') || $('#content').contains(document.activeElement)
      && document.activeElement.matches('input,select,textarea')
      || $('#bReader')?.value || $('#bBook')?.value
      || ($('#kw') && $('#kw').value !== state.bookQuery.keyword)
      || ($('#rkw') && $('#rkw').value !== state.readerQuery.keyword);
}

async function syncChanges() {
  if (!state.user || document.hidden || syncing || editing()) return;
  syncing = true;
  try {
    // 即使没有数据库写入，跨日后也要更新逾期天数和罚金。
    const {revision: version, today} = await api('/api/revision');
    const revision = today + '/' + version;
    if (revision === seenRevision || !state.user || editing()) return;
    await refreshUnread();
    const refresh = {dashboard:loadDashboard, books:loadBooks, borrow:loadBorrow,
      readers:loadReaders, stats:loadStats, messages:loadMessages}[state.page];
    if (refresh) {
      await refresh();
      seenRevision = revision;
    }
  } catch (err) {
    if (state.user) $('#pageSub').textContent = '同步暂时不可用，正在重试';
  } finally {
    syncing = false;
  }
}
setInterval(syncChanges, 3000);
window.addEventListener('focus', syncChanges);

function go(page) {
  const cfg = PAGES[page];
  if (!cfg || (cfg.admin && !isAdmin()) || (cfg.readerOnly && isAdmin())) return;
  state.page = page;
  $('#pageTitle').textContent = cfg.title;
  $('#pageSub').textContent = cfg.sub;
  $$('.nav-item').forEach(b => b.classList.toggle('active', b.dataset.page === page));
  const content = $('#content');
  content.innerHTML = '<div class="card"><div class="empty">加载中…</div></div>';
  const loaders = {
    dashboard: loadDashboard,
    books: loadBooks,
    borrow: loadBorrow,
    readers: loadReaders,
    stats: loadStats,
    messages: loadMessages,
  };
  loaders[page]().catch(err => {
    content.innerHTML = `<div class="card"><div class="empty">${esc(err.message)}</div></div>`;
  });
}

function refreshCurrentPage() {
  const loaders = {
    dashboard: loadDashboard,
    books: loadBooks,
    borrow: loadBorrow,
    readers: loadReaders,
    stats: loadStats,
    messages: loadMessages,
  };
  return loaders[state.page] ? loaders[state.page]() : Promise.resolve();
}

/** 页面居中的确认弹窗，返回 Promise<boolean>，不再使用浏览器顶部原生 confirm。 */
function confirmDialog(title, lines, confirmText = '确定') {
  if (modalConfirmResolve) {
    const previous = modalConfirmResolve;
    modalConfirmResolve = null;
    previous(false);
  }
  return new Promise(resolve => {
    modalConfirmResolve = resolve;
    const info = (Array.isArray(lines) ? lines : [lines])
      .map(line => `<div class="confirm-line">${esc(line)}</div>`).join('');
    openModal(`
      <div class="confirm-box">
        <div class="confirm-head">
          <span class="confirm-icon" aria-hidden="true">?</span>
          <h3>${esc(title)}</h3>
        </div>
        <div class="confirm-info">${info}</div>
        <div class="modal-actions">
          <button class="btn" type="button" data-close>取消</button>
          <button class="btn primary" type="button" id="confirmOk">${esc(confirmText)}</button>
        </div>
      </div>`);
    const ok = $('#confirmOk');
    ok.onclick = () => {
      const done = modalConfirmResolve;
      modalConfirmResolve = null;
      closeModal();
      if (done) done(true);
    };
    ok.focus({ preventScroll: true });
  });
}

/** 读者自助借书：只提交图书编号，借阅人由后端会话决定。 */
async function borrowSelf(bookId, title, availableCount) {
  const lines = [
    `图书：《${title}》`,
    `借阅人：${state.user ? state.user.name : ''}`,
  ];
  if (availableCount !== undefined && availableCount !== null && availableCount !== '') {
    lines.push(`当前可借：${availableCount} 册`);
  }
  lines.push(
    '借阅成功后，应还日期按你的可借天数自动计算。',
    '逾期将按每日 0.2 元计收罚金，单笔最高 20 元。'
  );
  if (!(await confirmDialog('借阅确认', lines, '确定借阅'))) return;
  try {
    const r = await post('/api/borrows/self', { bookId: Number(bookId) });
    toast(`借阅成功，应还日期 ${r.record.dueDate}`, 'ok');
    await refreshUnread();
    await refreshCurrentPage();
  } catch (e) {
    toast(e.message, 'error');
  }
}

/* ------------------------------ 工作台 ------------------------------ */

async function loadDashboard() {
  const d = await api('/api/dashboard');
  if (state.page !== 'dashboard' || !state.user) return;
  const week = d.week || [];
  const max = Math.max(1, ...week);
  const today = new Date();
  const cols = week.map((v, i) => {
    const h = Math.round(v / max * 150) + 6;
    const hot = i === week.length - 1;
    const date = new Date(today);
    date.setDate(today.getDate() - (week.length - 1 - i));
    return `<div class="week-col">
      <div class="week-val">${v}</div>
      <div class="week-bar${hot ? ' hot' : ''}" style="height:${h}px"></div>
      <div class="week-day">${hot ? '今天' : (date.getMonth()+1) + '/' + date.getDate()}</div>
    </div>`;
  }).join('');

  const rows = (d.recent || []).map(r => `
    <tr>
      <td>${esc(r.readerName)}</td>
      <td><button class="book-link" data-book="${r.bookId}">${esc(r.bookTitle)}</button></td>
      <td class="num">${esc(r.dueDate)}</td>
      <td>${statusTag(r)}</td>
    </tr>`).join('') || '<tr><td colspan="4"><div class="empty">暂无在借记录</div></td></tr>';

  const overdueRows = (d.overdue || []).map(r => `
    <tr>
      <td>${esc(r.readerName)} <span class="muted">${esc(r.readerNo || '')}</span></td>
      <td><button class="book-link" data-book="${r.bookId}">${esc(r.bookTitle)}</button></td>
      <td class="num">${esc(r.dueDate)}</td>
      <td><span class="tag danger">${r.overdueDays} 天</span></td>
      <td class="num">${(Number(r.overdueDays) * 0.2 > 20 ? 20 : Number(r.overdueDays) * 0.2).toFixed(2)}</td>
    </tr>`).join('') || '<tr><td colspan="5"><div class="empty">没有逾期记录，保持得不错</div></td></tr>';

  $('#content').innerHTML = `
    <div class="kpis">
      ${kpi('馆藏总册数', d.totalCopies, 'blue', '所有图书的复本合计')}
      ${kpi('当前借出', d.activeCount, 'teal', '未归还的记录数')}
      ${kpi('今日借出', d.todayCount, '', '按借出日期统计')}
      ${kpi('逾期未还', d.overdueCount, 'danger', '已超过应还日期')}
    </div>
    <div class="grid-2">
      <section class="card">
        <div class="card-head"><h3>最近借阅</h3><button class="link" onclick="go('borrow')">全部记录</button></div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>读者</th><th>图书</th><th>应还日期</th><th>状态</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </section>
      <section class="card">
        <div class="card-head"><h3>近 7 日借阅量</h3><span class="muted">近七日共 ${week.reduce((a, b) => a + b, 0)} 次</span></div>
        <div class="card-body"><div class="week-chart">${cols}</div></div>
      </section>
    </div>
    <section class="card">
      <div class="card-head"><h3>逾期提醒</h3><span class="muted">逾期按每日 0.2 元计，封顶 20 元</span></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>读者</th><th>图书</th><th>应还日期</th><th>逾期</th><th>应缴罚金</th></tr></thead>
          <tbody>${overdueRows}</tbody>
        </table>
      </div>
    </section>`;
}

function kpi(label, value, color, foot) {
  return `<div class="card kpi">
    <div class="kpi-label">${label}</div>
    <div class="kpi-value ${color}">${value}</div>
    <div class="kpi-foot">${foot}</div>
  </div>`;
}

function statusTag(r) {
  if (r.status === 2) return `<span class="tag danger">逾期 ${r.overdueDays} 天</span>`;
  if (r.status === 1) return '<span class="tag">已归还</span>';
  return '<span class="tag ok">借阅中</span>';
}

/* ------------------------------ 图书 ------------------------------ */

async function ensureCategories() {
  if (state.categories.length) return;
  const d = await api('/api/categories');
  state.categories = d.items || [];
}

let bookRequest = 0;
async function loadBooks() {
  const request = ++bookRequest;
  await ensureCategories();
  const q = state.bookQuery;
  const params = new URLSearchParams({
    keyword: q.keyword, fuzzy: q.fuzzy ? '1' : '0', page: q.page, size: q.size,
  });
  if (q.categoryId) params.set('categoryId', q.categoryId);
  if (q.availability === 'available') params.set('onlyAvailable', '1');
  if (q.availability === 'out') params.set('onlyBorrowedOut', '1');
  const d = await api('/api/books?' + params);
  if (request !== bookRequest || state.page !== 'books') return;
  if (q.page > 1 && !d.items.length) {
    q.page = Math.max(1, Math.ceil(d.total / q.size));
    return loadBooks();
  }
  state.bookTotal = d.total;
  renderBooks(d.items || [], d.total, q.page, q.size);
}

function renderBooks(items, total, page, size) {
  $('#pageSub').textContent = state.bookQuery.fuzzy
    ? '模糊匹配 · 多个关键词用空格分隔，如“红楼 曹雪芹”'
    : '精确匹配 · 请输入完整书名、作者、出版社、ISBN 或索书号';
  const catOptions = ['<option value="0">全部分类</option>']
    .concat(state.categories.map(c => `<option value="${c.id}"${state.bookQuery.categoryId === c.id ? ' selected' : ''}>${esc(c.name)}</option>`))
    .join('');

  const rows = items.map(b => `
    <tr class="catalog-row" data-book="${b.bookId}">
      <td><img class="cover-thumb" src="${esc(b.coverUrl)}" alt="" width="46" height="64"></td>
      <td><button class="book-link" type="button">${esc(b.title)}</button>
        <div class="catalog-author">${esc(b.author || '作者未著录')}</div></td>
      <td class="num">${esc(b.isbn)}</td>
      <td>${esc(b.publisher || '—')}</td>
      <td>${esc(b.categoryName || '—')}</td>
      <td class="num">${b.availableCount} / ${b.totalCount}</td>
      <td>${b.available ? '<span class="tag ok">在架</span>' : '<span class="tag">已借完</span>'}</td>
      <td>${isAdmin() ? `<button class="btn sm" data-edit="${b.bookId}">编辑</button>
        <button class="btn sm ghost-danger" data-del="${b.bookId}" data-title="${esc(b.title)}">删除</button>`
        : (b.available
          ? `<button class="btn sm primary" data-borrow="${b.bookId}"
               data-title="${esc(b.title)}" data-available="${b.availableCount}">借阅</button>`
          : '<span class="catalog-author">已借完</span>')}</td>
    </tr>`).join('') || `<tr><td colspan="8"><div class="empty">${state.bookQuery.fuzzy ? '没有匹配的图书，请尝试其他关键词' : '未找到完全匹配的图书，可开启模糊匹配'}</div></td></tr>`;

  $('#content').innerHTML = `
    <section class="card">
      <div class="card-head">
        <div class="filters">
          <input id="kw" class="input search" placeholder="书名 / 作者 / ISBN / 索书号" value="${esc(state.bookQuery.keyword)}">
          <label class="fuzzy-switch" title="关闭后按完整书名、作者、出版社、ISBN 或索书号匹配">
            <input type="checkbox" role="switch" id="fuzzy" ${state.bookQuery.fuzzy ? 'checked' : ''}>模糊匹配
          </label>
          <select id="cat" class="select">${catOptions}</select>
          <select id="onlyAvail" class="select" aria-label="馆藏状态">
            <option value="all">全部状态</option>
            <option value="available" ${state.bookQuery.availability === 'available' ? 'selected' : ''}>仅在架</option>
            <option value="out" ${state.bookQuery.availability === 'out' ? 'selected' : ''}>仅借完</option>
          </select>
          <button class="btn primary" id="searchBtn">查询</button>
          <button class="btn" id="resetBtn">重置</button>
        </div>
        ${isAdmin() ? '<button class="btn primary" id="addBtn">+ 新增图书</button>' : ''}
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr>
            <th>封面</th><th>书名 / 作者</th><th>ISBN</th><th>出版社</th><th>分类</th><th>可借 / 总数</th><th>状态</th><th>操作</th>
          </tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
      ${pager(total, page, size)}
    </section>`;

  const doSearch = () => {
    state.bookQuery.fuzzy = $('#fuzzy').checked;
    state.bookQuery.keyword = $('#kw').value.trim();
    state.bookQuery.categoryId = Number($('#cat').value);
    state.bookQuery.availability = $('#onlyAvail').value;
    state.bookQuery.page = 1;
    loadBooks().catch(e => toast(e.message, 'error'));
  };
  $('#searchBtn').onclick = doSearch;
  $('#kw').onkeydown = e => { if (e.key === 'Enter') doSearch(); };
  $('#cat').onchange = doSearch;
  $('#onlyAvail').onchange = doSearch;
  $('#fuzzy').onchange = doSearch;
  $('#resetBtn').onclick = () => {
    state.bookQuery = { keyword: '', fuzzy: true, categoryId: 0, availability: "all", page: 1, size: 10 };
    loadBooks().catch(e => toast(e.message, 'error'));
  };
  if (isAdmin()) {
    $('#addBtn').onclick = () => bookModal(null);
    $$('[data-edit]').forEach(b => b.onclick = () => {
      const item = items.find(x => x.bookId === Number(b.dataset.edit));
      bookModal(item);
    });
    $$('[data-del]').forEach(b => b.onclick = async () => {
      if (!(await confirmDialog('删除确认', [
        `确定删除《${b.dataset.title}》？`,
        '删除后不可恢复，有借阅历史的图书将无法删除。',
      ], '确定删除'))) return;
      try {
        await post('/api/books/delete', { bookId: Number(b.dataset.del) });
        toast('已删除', 'ok');
        loadBooks();
      } catch (e) { toast(e.message, 'error'); }
    });
  } else {
    $$('[data-borrow]').forEach(btn => btn.onclick = e => {
      e.stopPropagation();
      borrowSelf(btn.dataset.borrow, btn.dataset.title, btn.dataset.available);
    });
  }
  bindPager(p => { state.bookQuery.page = p; loadBooks(); });
}

function pager(total, page, size) {
  const pages = Math.max(1, Math.ceil(total / size));
  let btns = `<button data-p="${page - 1}" ${page <= 1 ? 'disabled' : ''}>‹</button>`;
  const start = Math.max(1, Math.min(page - 2, pages - 4));
  for (let i = start; i <= Math.min(pages, start + 4); i++) {
    btns += `<button data-p="${i}" class="${i === page ? 'on' : ''}">${i}</button>`;
  }
  btns += `<button data-p="${page + 1}" ${page >= pages ? 'disabled' : ''}>›</button>`;
  return `<div class="pager">
    <span>共 ${total} 条 · 第 ${page} / ${pages} 页</span>
    <div class="pager-btns">${btns}</div>
  </div>`;
}

function bindPager(cb) {
  $$('[data-p]').forEach(b => b.onclick = () => {
    const p = Number(b.dataset.p);
    if (p >= 1) cb(p);
  });
}

/* ------------------------------ 借阅 ------------------------------ */

async function loadBorrow() {
  const scope = isAdmin() ? 'active' : 'mine';
  const d = await api('/api/borrows?scope=' + scope);
  if (state.page !== 'borrow' || !state.user) return;
  const items = d.items || [];
  const rows = items.map(r => `
    <tr>
      <td class="num">${r.recordId}</td>
      ${isAdmin() ? `<td>${esc(r.readerName)} <span class="muted">${esc(r.readerNo || '')}</span></td>` : ''}
      <td><button class="book-link" data-book="${r.bookId}">${esc(r.bookTitle)}</button></td>
      <td class="num">${esc(r.borrowDate)}</td>
      <td class="num">${esc(r.dueDate)}</td>
      <td>${statusTag(r)}</td>
      <td>${r.status !== 1 ? `<button class="btn sm" data-ret="${r.recordId}"
        data-ret-title="${esc(r.bookTitle)}" data-ret-due="${esc(r.dueDate)}"
        data-ret-overdue="${r.overdueDays || 0}" data-ret-fine="${Number(r.fine || 0)}">归还</button>
        <button class="btn sm" data-renew="${r.recordId}">续借</button>` : ''}</td>
    </tr>`).join('') || `<tr><td colspan="${isAdmin() ? 7 : 6}"><div class="empty">${isAdmin() ? '暂无在借记录' : '你还没有借过书'}</div></td></tr>`;

  const form = isAdmin() ? `
    <section class="card">
      <div class="card-head"><h3>借书办理</h3><span class="muted">应还日期按读者可借天数自动计算</span></div>
      <div class="card-body">
        <div class="borrow-form">
          <div class="field">
            <label>读者（卡号或姓名）</label>
            <input id="bReader" class="input" placeholder="例如 R001 或 李明">
          </div>
          <div class="field">
            <label>图书（ISBN、书名或编号）</label>
            <input id="bBook" class="input" placeholder="例如 9787111213826">
          </div>
          <button class="btn primary" id="borrowBtn">借 出</button>
          <button class="btn" id="quotaBtn">查可借额度</button>
        </div>
      </div>
    </section>` : '';

  $('#content').innerHTML = `
    ${form}
    <section class="card">
      <div class="card-head">
        <h3>${isAdmin() ? '当前在借记录' : '我的借阅'}</h3>
        <span class="muted">共 ${items.length} 条</span>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr>
            <th>记录号</th>${isAdmin() ? '<th>读者</th>' : ''}<th>图书</th><th>借出日</th><th>应还日</th><th>状态</th><th>操作</th>
          </tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
    </section>`;

  if (isAdmin()) {
    $('#borrowBtn').onclick = async () => {
      const reader = $('#bReader').value.trim();
      const book = $('#bBook').value.trim();
      if (!reader || !book) return toast('请填写读者与图书', 'error');
      try {
        const r = await post('/api/borrows/borrow', { reader, book });
        toast(`借出成功，应还 ${r.record.dueDate}`, 'ok');
        $('#bBook').value = '';
        loadBorrow();
      } catch (e) { toast(e.message, 'error'); }
    };
    $('#quotaBtn').onclick = async () => {
      const q = $('#bReader').value.trim();
      if (!q) return toast('先填写读者', 'error');
      try {
        const d2 = await api('/api/borrows/reader?q=' + encodeURIComponent(q));
        toast(`${d2.user.name}（${d2.user.readerNo}）还可借 ${d2.user.quota} 本`, 'ok');
      } catch (e) { toast(e.message, 'error'); }
    };
  }
  $$('[data-ret]').forEach(b => b.onclick = async () => {
    const overdue = Number(b.dataset.retOverdue) || 0;
    const fine = Number(b.dataset.retFine) || 0;
    const lines = [
      `图书：《${b.dataset.retTitle || ''}》`,
      `应还日期：${b.dataset.retDue || ''}`,
      overdue > 0
        ? `已逾期 ${overdue} 天，应缴罚金 ${fine.toFixed(2)} 元。`
        : '当前按期归还，不会产生罚金。',
      '归还后图书库存将由系统自动恢复。',
    ];
    if (!(await confirmDialog('归还确认', lines, '确定归还'))) return;
    try {
      const r = await post('/api/borrows/return', { recordId: Number(b.dataset.ret) });
      toast(Number(r.fine) > 0 ? `已归还，罚金 ${r.fine} 元` : '已归还', 'ok');
      await refreshUnread();
      loadBorrow();
    } catch (e) { toast(e.message, 'error'); }
  });
  $$('[data-renew]').forEach(b => b.onclick = async () => {
    const recordId = Number(b.dataset.renew);
    const loan = items.find(item => item.recordId === recordId);
    if (!loan || !(await confirmDialog('续借确认', [
      `图书：《${loan.bookTitle}》`,
      `当前应还日期：${loan.dueDate}`,
      '续借后应还日期顺延 15 天，每册只能续借一次。',
    ], '确定续借'))) return;
    try {
      const r = await post('/api/borrows/renew', { recordId });
      toast(`续借成功，应还日期 ${r.dueDate}`, 'ok');
      loadBorrow();
    } catch (e) { toast(e.message, 'error'); }
  });
}

/* ------------------------------ 消息 ------------------------------ */

async function loadMessages() {
  const params = new URLSearchParams();
  if (state.messageFilter === 'unread') params.set('unread', '1');
  const query = params.toString();
  const d = await api('/api/messages' + (query ? '?' + query : ''));
  if (state.page !== 'messages' || !state.user) return;
  state.unread = Number(d.unread) || 0;
  setUnread(state.unread);
  const items = d.items || [];
  const rows = items.map(m => {
    const typeClass = m.type === 'OVERDUE' ? 'danger'
      : m.type === 'BORROW' ? 'ok'
      : m.type === 'RETURN' ? 'blue' : '';
    return `<tr>
      <td>${m.read ? '<span class="muted">已读</span>' : '<span class="tag warn">未读</span>'}</td>
      <td><span class="tag ${typeClass}">${esc(m.typeLabel)}</span></td>
      <td class="title-cell">${esc(m.title)}</td>
      <td class="message-content" title="${esc(m.content)}">${esc(m.content)}</td>
      <td class="num">${esc(m.createTime || '')}</td>
      <td>${m.read ? '' : `<button class="btn sm primary" data-read="${m.messageId}">标为已读</button>`}</td>
    </tr>`;
  }).join('') || `<tr><td colspan="6"><div class="empty">${state.messageFilter === 'unread'
    ? '没有未读消息' : '暂无消息，借阅或逾期后会在这里提醒你'}</div></td></tr>`;

  $('#content').innerHTML = `
    <section class="card">
      <div class="card-head">
        <div class="filters">
          <button class="btn sm ${state.messageFilter === 'all' ? 'primary' : ''}" id="msgAll">全部</button>
          <button class="btn sm ${state.messageFilter === 'unread' ? 'primary' : ''}" id="msgUnread">未读</button>
          <span class="muted">共 ${items.length} 条 · 未读 ${state.unread} 条</span>
        </div>
        <button class="btn" id="readAll" ${state.unread === 0 ? 'disabled' : ''}>全部标为已读</button>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>状态</th><th>类型</th><th>标题</th><th>内容</th><th>时间</th><th>操作</th></tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
    </section>`;

  $('#msgAll').onclick = () => {
    state.messageFilter = 'all';
    loadMessages().catch(e => toast(e.message, 'error'));
  };
  $('#msgUnread').onclick = () => {
    state.messageFilter = 'unread';
    loadMessages().catch(e => toast(e.message, 'error'));
  };
  $('#readAll').onclick = async () => {
    try {
      await post('/api/messages/read-all');
      toast('已全部标为已读', 'ok');
      await loadMessages();
    } catch (e) {
      toast(e.message, 'error');
    }
  };
  $$('[data-read]').forEach(btn => btn.onclick = async () => {
    try {
      await post('/api/messages/read', { messageId: Number(btn.dataset.read) });
      await loadMessages();
    } catch (e) {
      toast(e.message, 'error');
    }
  });
}

/* ------------------------------ 读者 ------------------------------ */

async function loadReaders() {
  if (!isAdmin()) return;
  const q = state.readerQuery;
  const params = new URLSearchParams({ keyword: q.keyword });
  if (q.role) params.set('role', q.role);
  if (q.status) params.set('status', q.status);
  const d = await api('/api/readers?' + params);
  if (state.page !== 'readers' || !state.user) return;
  state.readerRows = d.items || [];
  const rows = state.readerRows.map(u => `
    <tr>
      <td class="num">${esc(u.username)}</td>
      <td class="title-cell">${esc(u.name)}</td>
      <td>${esc(u.roleLabel)}</td>
      <td class="num">${esc(u.readerNo || '—')}</td>
      <td class="num">${esc(u.phone || '—')}</td>
      <td class="num">${u.maxBorrow || '—'}</td>
      <td>${u.status === 1 ? '<span class="tag ok">启用</span>' : '<span class="tag danger">停用</span>'}</td>
      <td>
        <button class="btn sm" data-edit="${u.userId}">编辑</button>
        <button class="btn sm ${u.status === 1 ? 'ghost-danger' : ''}" data-toggle="${u.userId}" data-on="${u.status === 1 ? 0 : 1}">
          ${u.status === 1 ? '停用' : '启用'}
        </button>
      </td>
    </tr>`).join('') || '<tr><td colspan="8"><div class="empty">没有匹配的读者</div></td></tr>';

  $('#content').innerHTML = `
    <section class="card">
      <div class="card-head">
        <div class="filters">
          <input id="rkw" class="input search" placeholder="姓名 / 登录名 / 读者号" value="${esc(q.keyword)}">
          <select id="rrole" class="select">
            <option value="">全部角色</option>
            <option value="READER"${q.role === 'READER' ? ' selected' : ''}>读者</option>
            <option value="ADMIN"${q.role === 'ADMIN' ? ' selected' : ''}>管理员</option>
          </select>
          <select id="rstatus" class="select">
            <option value="">全部状态</option>
            <option value="1"${q.status === '1' ? ' selected' : ''}>启用</option>
            <option value="0"${q.status === '0' ? ' selected' : ''}>停用</option>
          </select>
          <button class="btn primary" id="rsearch">查询</button>
        </div>
        <button class="btn primary" id="radd">+ 新增读者</button>
      </div>
      <div class="table-wrap">
        <table>
          <thead><tr>
            <th>登录名</th><th>姓名</th><th>角色</th><th>读者号</th><th>手机</th><th>可借上限</th><th>状态</th><th>操作</th>
          </tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>
    </section>`;

  $('#rsearch').onclick = () => {
    state.readerQuery = {
      keyword: $('#rkw').value.trim(),
      role: $('#rrole').value,
      status: $('#rstatus').value,
    };
    loadReaders().catch(e => toast(e.message, 'error'));
  };
  $('#rkw').onkeydown = e => { if (e.key === 'Enter') $('#rsearch').click(); };
  $('#radd').onclick = () => readerModal(null);
  $$('[data-edit]').forEach(b => b.onclick = () => {
    readerModal(state.readerRows.find(x => x.userId === Number(b.dataset.edit)));
  });
  $$('[data-toggle]').forEach(b => b.onclick = async () => {
    const userId = Number(b.dataset.toggle);
    const user = state.readerRows.find(item => item.userId === userId);
    const enabled = b.dataset.on === '1';
    const action = enabled ? '启用' : '停用';
    if (!user || !(await confirmDialog(action + '账号确认', [
      `账号：${user.name}（${user.username}）`,
      enabled ? '启用后，该账号可重新登录。' : '停用后，该账号将无法登录。',
    ], '确定' + action))) return;
    try {
      await post('/api/readers/toggle', { userId, enabled });
      toast('状态已更新', 'ok');
      loadReaders();
    } catch (e) { toast(e.message, 'error'); }
  });
}

/* ------------------------------ 统计 ------------------------------ */

async function loadStats() {
  const d = await api('/api/stats');
  if (state.page !== 'stats' || !state.user) return;
  const rank = d.rank || [];
  const maxRank = Math.max(1, ...rank.map(r => Number(r.count)));
  const rankRows = rank.map((r, i) => `
    <div class="rank-row">
      <button class="book-link rank-name" data-book="${r.bookId}">${i + 1}. ${esc(r.title)}</button>
      <div class="rank-track"><div class="rank-fill" style="width:${Math.round(Number(r.count) / maxRank * 100)}%"></div></div>
      <span class="rank-count">${r.count}</span>
    </div>`).join('') || '<div class="empty">暂无借阅数据</div>';

  const totalLoans = (d.categories || []).reduce((sum, c) => sum + Number(c.count), 0);
  const cats = (d.categories || []).map(c => `
    <tr><td>${esc(c.name)}</td><td class="num">${c.count}</td><td>${totalLoans ? (100 * c.count / totalLoans).toFixed(1) : "0.0"}%</td></tr>`).join('')
    || '<tr><td colspan="3"><div class="empty">暂无数据</div></td></tr>';

  const overdue = (d.overdue || []).map(r => `
    <tr>
      <td>${esc(r.readerName)}</td>
      <td><button class="book-link" data-book="${r.bookId}">${esc(r.bookTitle)}</button></td>
      <td class="num">${esc(r.dueDate)}</td>
      <td><span class="tag danger">${r.overdueDays} 天</span></td>
      <td class="num">${Number(r.overdueDays) * 0.2 > 20 ? '20.00' : (Number(r.overdueDays) * 0.2).toFixed(2)}</td>
    </tr>`).join('') || '<tr><td colspan="5"><div class="empty">没有逾期记录</div></td></tr>';

  $('#content').innerHTML = `
    <div class="grid-2">
      <section class="card">
        <div class="card-head"><h3>图书借阅排行 TOP 6</h3><span class="muted">按累计借阅次数</span></div>
        <div class="card-body">${rankRows}</div>
      </section>
      <section class="card">
        <div class="card-head"><h3>分类借阅占比</h3><span class="muted">按分类汇总</span></div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>分类</th><th>借阅次数</th><th>占比</th></tr></thead>
            <tbody>${cats}</tbody>
          </table>
        </div>
      </section>
    </div>
    <section class="card">
      <div class="card-head"><h3>逾期清单</h3><span class="muted">罚金按每日 0.2 元、封顶 20 元</span></div>
      <div class="table-wrap">
        <table>
          <thead><tr><th>读者</th><th>图书</th><th>应还日期</th><th>逾期天数</th><th>应缴罚金</th></tr></thead>
          <tbody>${overdue}</tbody>
        </table>
      </div>
    </section>`;
}

/* ------------------------------ 弹窗 ------------------------------ */

$('#content').addEventListener('click', async event => {
  const row = event.target.closest('[data-book]');
  if (!row || event.target.closest('[data-edit], [data-del], [data-borrow]')) return;
  try {
    const result = await api('/api/books?id=' + encodeURIComponent(row.dataset.book));
    showBook(result.item);
  } catch (err) { toast(err.message, 'error'); }
});

function showBook(b) {
  const fields = [
    ['作者', b.author], ['出版社', b.publisher], ['出版日期', b.publishDate],
    ['ISBN', b.isbn], ['分类', b.categoryName], ['语种', b.language],
    ['页数', b.pages ? b.pages + ' 页' : ''], ['定价', '¥ ' + Number(b.price).toFixed(2)],
    ['索书号', b.callNumber], ['馆藏位置', b.shelf]
  ];
  openModal(`
    <div class="book-detail">
      <aside><img alt="图书封面" src="${esc(b.coverUrl)}">
        <strong>${b.available ? '在架可借' : '已全部借出'}</strong>
        <div>可借 ${b.availableCount} 册 / 共 ${b.totalCount} 册</div>
        <small>馆藏编号　${b.bookId}</small>
      </aside>
      <section>
        <h3>${esc(b.title)}</h3>
        <dl>${fields.map(([label, value]) => `<dt>${label}</dt><dd>${esc(value || '未著录')}</dd>`).join('')}</dl>
        <h4>内容简介</h4><p>${esc(b.synopsis || '暂无简介')}</p>
      </section>
    </div>
    <div class="modal-actions">
      ${!isAdmin() && b.available ? '<button class="btn primary" id="borrowDetail">借阅此书</button>' : ''}
      ${isAdmin() ? '<button class="btn" id="editDetail">编辑图书</button>' : ''}
      <button class="btn ${!isAdmin() && b.available ? '' : 'primary'}" data-close>关闭</button>
    </div>`);
  if (isAdmin()) $('#editDetail').onclick = () => bookModal(b);
  if (!isAdmin() && b.available) {
    $('#borrowDetail').onclick = () => {
      closeModal();
      borrowSelf(b.bookId, b.title, b.availableCount);
    };
  }
  $('#modalBox [data-close]').focus({preventScroll: true});
}

document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && !$('#modal').classList.contains('hidden')) closeModal();
});

function openModal(html) {
  $('#modalBox').scrollTop = 0;
  $('#modalBox').innerHTML = html;
  $('#modal').classList.remove('hidden');
  $$('#modalBox [data-close]').forEach(b => b.onclick = closeModal);
  $('#modal').onclick = e => { if (e.target.id === 'modal') closeModal(); };
}
function closeModal() {
  $('#modal').classList.add('hidden');
  $('#modalBox').innerHTML = '';
  if (modalConfirmResolve) {
    const resolve = modalConfirmResolve;
    modalConfirmResolve = null;
    resolve(false);
  }
}

async function bookModal(book) {
  await ensureCategories();
  const isNew = !book;
  const opts = state.categories.map(c =>
    `<option value="${c.id}"${book && book.categoryId === c.id ? ' selected' : ''}>${esc(c.name)}</option>`).join('');
  openModal(`
    <h3>${isNew ? '新增图书' : '编辑图书'}</h3>
    <p class="muted">ISBN 需唯一；总册数减少时不能低于已借出数量</p>
    <div class="form-grid">
      <div class="field full"><label>书名</label><input id="fTitle" class="input" value="${book ? esc(book.title) : ''}"></div>
      <div class="field"><label>ISBN</label><input id="fIsbn" class="input" value="${book ? esc(book.isbn) : ''}"></div>
      <div class="field"><label>作者</label><input id="fAuthor" class="input" value="${book ? esc(book.author) : ''}"></div>
      <div class="field"><label>出版社</label><input id="fPublisher" class="input" value="${book ? esc(book.publisher) : ''}"></div>
      <div class="field"><label>分类</label><select id="fCat" class="select">${opts}</select></div>
      <div class="field"><label>价格</label><input id="fPrice" class="input" value="${book ? book.price : '0'}"></div>
      <div class="field"><label>总册数</label><input id="fTotal" class="input" type="number" min="1" value="${book ? book.totalCount : 1}"></div>
      <div class="field"><label>出版日期</label><input id="fDate" class="input" type="date" value="${esc(book?.publishDate)}"></div>
      <div class="field"><label for="fPages">页数</label><input class="input" id="fPages" type="number" min="1" value="${esc(book?.pages)}"></div>
      <div class="field"><label for="fLanguage">语种</label><input class="input" id="fLanguage" maxlength="32" value="${esc(book?.language)}"></div>
      <div class="field"><label for="fCall">索书号</label><input class="input" id="fCall" maxlength="64" value="${esc(book?.callNumber)}"></div>
      <div class="field full"><label for="fShelf">馆藏位置</label><input class="input" id="fShelf" maxlength="100" value="${esc(book?.shelf)}"></div>
      <div class="field full"><label for="fIntro">内容简介</label><textarea class="input" id="fIntro" maxlength="2000" rows="4">${esc(book?.synopsis)}</textarea></div>
      <div class="full cover-edit">
        <img id="fPreview" alt="封面预览" ${book ? `src="${esc(book.coverUrl)}"` : 'hidden'}>
        <div class="field">
          <label for="fCover">图书封面 · JPG / PNG，最大 5 MB，未上传时按书名生成</label>
          <input id="fCover" type="file" accept="image/jpeg,image/png">
          <button class="btn sm" id="resetCover" type="button">恢复默认封面</button>
        </div>
      </div>
    </div>
    <div class="modal-actions">
      <button class="btn" data-close>取消</button>
      <button class="btn primary" id="saveBook">保存</button>
    </div>`);
  const picker = $('#fCover'), preview = $('#fPreview'), save = $('#saveBook');
  let cover;
  picker.onchange = async () => {
    const file = picker.files[0];
    if (!file) return;
    if (!['image/png', 'image/jpeg'].includes(file.type) || file.size > 5 * 1024 * 1024) {
      picker.value = '';
      return toast('请选择 5 MB 以内的 JPG 或 PNG 图片', 'error');
    }
    const reader = new FileReader();
    save.disabled = picker.disabled = $('#resetCover').disabled = true;
    reader.onload = () => {
      cover = reader.result.split(',')[1];
      preview.src = reader.result;
      preview.hidden = false;
    };
    reader.onerror = () => toast('读取图片失败', 'error');
    const reset = $('#resetCover');
    reader.onloadend = () => { save.disabled = picker.disabled = reset.disabled = false; };
    reader.readAsDataURL(file);
  };
  $('#resetCover').onclick = () => {
    cover = '';
    picker.value = '';
    preview.hidden = true;
  };
  save.onclick = async () => {
    const body = {
      bookId: book ? book.bookId : 0,
      title: $('#fTitle').value.trim(),
      isbn: $('#fIsbn').value.trim(),
      author: $('#fAuthor').value.trim(),
      publisher: $('#fPublisher').value.trim(),
      categoryId: Number($('#fCat').value),
      price: $('#fPrice').value,
      totalCount: Number($('#fTotal').value),
      publishDate: $('#fDate').value,
      pages: $('#fPages').value,
      language: $('#fLanguage').value.trim(),
      callNumber: $('#fCall').value.trim(),
      shelf: $('#fShelf').value.trim(),
      synopsis: $('#fIntro').value.trim(),
      cover,
    };
    if (!body.title || !body.isbn) return toast('书名与 ISBN 必填', 'error');
    try {
      await post('/api/books/save', body);
      closeModal();
      toast('已保存', 'ok');
      loadBooks();
    } catch (e) { toast(e.message, 'error'); }
  };
}

function passwordFields(label) {
  return `<div class="field full"><label for="newPassword">${label}</label>
      <input id="newPassword" class="input" autocomplete="new-password" type="password" required minlength="6" placeholder="至少 6 位"></div>
    <div class="field full"><label for="confirmPassword">确认${label}</label>
      <input id="confirmPassword" class="input" autocomplete="new-password" type="password" required placeholder="再次输入${label}"></div>`;
}

function passwordError() {
  const password = $('#newPassword').value;
  if (!password.trim() || password.length < 6) return '密码至少 6 位，且不能全为空白';
  if (!$('#confirmPassword').value) return '请再次输入密码进行确认';
  if (password !== $('#confirmPassword').value) return '两次输入的密码不一致';
  return '';
}

$('#changePassword').onclick = () => {
  openModal(`
    <form id="passwordForm" novalidate>
      <h3>修改密码</h3>
      <p class="muted">修改成功后，所有网页登录会话将退出，请使用新密码登录。</p>
      <div class="form-grid">
        <div class="field full"><label for="oldPassword">当前密码</label>
          <input class="input" id="oldPassword" type="password" autocomplete="current-password" required></div>
        ${passwordFields('新密码')}
      </div>
      <p id="pwdError" class="login-error" role="alert"></p>
      <div class="modal-actions">
        <button class="btn" type="button" data-close>取消</button>
        <button class="btn primary" type="submit">确认修改</button>
      </div>
    </form>`);
  $('#oldPassword').focus();
  $('#passwordForm').onsubmit = async event => {
    event.preventDefault();
    const oldPassword = $('#oldPassword').value;
    const newPassword = $('#newPassword').value;
    const confirmPassword = $('#confirmPassword').value;
    const error = $('#pwdError');
    error.textContent = !oldPassword ? '请输入当前密码' : passwordError();
    if (error.textContent) return;
    const submit = event.currentTarget.querySelector('[type=submit]');
    submit.disabled = true;
    try {
      await post('/api/password', {oldPassword, newPassword, confirmPassword});
      showLogin();
      toast('密码已修改，请使用新密码登录', 'ok');
    } catch (e) {
      error.textContent = e.message;
    } finally {
      submit.disabled = false;
    }
  };
};

function readerModal(user) {
  const isNew = !user;
  openModal(`
    <h3>${isNew ? '新增读者' : '编辑读者'}</h3>
    <p class="muted">${isNew ? '请设置初始密码并再次输入确认' : '登录名与读者号创建后不可修改'}</p>
    <div class="form-grid">
      <div class="field"><label>登录名</label><input id="uName" class="input" value="${user ? esc(user.username) : ''}" ${isNew ? '' : 'disabled'}></div>
      <div class="field"><label>姓名</label><input id="uReal" class="input" value="${user ? esc(user.name) : ''}"></div>
      <div class="field"><label>读者号</label><input id="uNo" class="input" value="${user ? esc(user.readerNo) : ''}" ${isNew ? '' : 'disabled'}></div>
      <div class="field"><label>手机</label><input id="uPhone" class="input" value="${user ? esc(user.phone) : ''}"></div>
      ${isNew ? passwordFields('初始密码') : ''}
      ${isNew || user.role === 'READER' ? `<div class="field"><label>可借天数</label><input id="uDays" class="input" type="number" min="1" value="${user ? user.borrowDays : 30}"></div>` : ''}
      <div class="field"><label>可借上限</label><input id="uMax" class="input" type="number" min="1" value="${user ? user.maxBorrow : 5}"></div>
    </div>
    <div class="modal-actions">
      <button class="btn" data-close>取消</button>
      <button class="btn primary" id="saveReader">保存</button>
    </div>`);
  $('#saveReader').onclick = async () => {
    const body = {
      userId: user ? user.userId : 0,
      username: $('#uName').value.trim(),
      name: $('#uReal').value.trim(),
      readerNo: $('#uNo').value.trim(),
      phone: $('#uPhone').value.trim(),
      maxBorrow: Number($('#uMax').value),
      borrowDays: Number($('#uDays')?.value || 30),
      ...(isNew ? {password: $('#newPassword').value, confirmPassword: $('#confirmPassword').value} : {}),
    };
    if (!body.name) return toast('姓名必填', 'error');
    if (isNew && (!body.username || !body.readerNo)) return toast('登录名与读者号必填', 'error');
    if (isNew && passwordError()) return toast(passwordError(), 'error');
    try {
      await post('/api/readers/save', body);
      closeModal();
      toast('已保存', 'ok');
      loadReaders();
    } catch (e) { toast(e.message, 'error'); }
  };
}

/* ------------------------------ 启动 ------------------------------ */

(async function boot() {
  try {
    const d = await api('/api/me');
    showApp(d.user);
  } catch (e) {
    showLogin();
  }
})();
