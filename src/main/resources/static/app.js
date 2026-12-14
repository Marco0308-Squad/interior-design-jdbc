/* Niva - Interior Design Project System
 * Frontend talks to the Java JDBC backend via /api/*.
 */
const state = {
  projects: [],
  clients: [],
  filter: '',
  selectedId: null,
  detail: null,
};

const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (m) => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
const fmtINR = (n) => '₹' + Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 0 });
const fmtDate = (d) => {
  if (!d) return '—';
  const dt = new Date(d + 'T00:00:00');
  return isNaN(dt) ? d : dt.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
};
const statusLabel = (s) => ({ PLANNED: 'Planned', IN_PROGRESS: 'In progress', COMPLETED: 'Completed' }[s] || s);
const statusClass = (s) => ({ PLANNED: 'planned', IN_PROGRESS: 'in_progress', COMPLETED: 'completed' }[s] || 'planned');

async function api(path, opts = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(opts.headers || {}) },
    ...opts,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = { raw: text }; }
  if (!res.ok) {
    const msg = (data && data.error) || res.statusText || 'Request failed';
    throw new Error(msg);
  }
  return data;
}

/* ---------- init ---------- */
document.addEventListener('DOMContentLoaded', () => {
  bindNav();
  bindFilters();
  bindModal();
  bindProjectForm();
  bindClientForm();
  bindDetailActions();
  bindMaterialForm();
  refreshAll();
});

async function refreshAll() {
  await Promise.all([loadStats(), loadClients(), loadProjects()]);
  $('footer-status').textContent = 'Connected to MySQL';
}

/* ---------- nav ---------- */
function bindNav() {
  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.nav-item').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      const view = btn.dataset.view;
      $('view-projects').hidden = view !== 'projects';
      $('view-clients').hidden = view !== 'clients';
      if (view === 'clients') loadClients();
    });
  });
}

/* ---------- stats ---------- */
async function loadStats() {
  try {
    const s = await api('/api/stats');
    $('stat-total').textContent = s.total ?? 0;
    $('stat-progress').textContent = s.inProgress ?? 0;
    $('stat-done').textContent = s.completed ?? 0;
    $('stat-budget').textContent = fmtINR(s.totalBudget);
  } catch (e) {
    $('footer-status').textContent = 'DB error: ' + e.message;
  }
}

/* ---------- projects ---------- */
async function loadProjects() {
  try {
    const q = state.filter ? '?status=' + encodeURIComponent(state.filter) : '';
    state.projects = await api('/api/projects' + q);
    renderProjects();
  } catch (e) {
    $('project-rows').innerHTML = `<tr><td colspan="8" class="empty">Could not load projects: ${esc(e.message)}</td></tr>`;
  }
}

function renderProjects() {
  const tbody = $('project-rows');
  if (!state.projects.length) {
    tbody.innerHTML = '<tr><td colspan="8" class="empty">No projects yet. Create one to get started.</td></tr>';
    return;
  }
  tbody.innerHTML = state.projects.map((p) => `
    <tr data-id="${p.id}" class="${p.id === state.selectedId ? 'selected' : ''}">
      <td>
        <span class="t-title">${esc(p.title)}</span>
        <span class="t-sub">#${p.id}</span>
      </td>
      <td>${esc(p.clientName || '—')}</td>
      <td>${esc(p.roomType)}</td>
      <td>${esc(p.style)}</td>
      <td>${fmtINR(p.budget)}</td>
      <td><span class="pill ${statusClass(p.status)}">${statusLabel(p.status)}</span></td>
      <td>${fmtDate(p.dueDate)}</td>
      <td><button class="icon-btn" data-open="${p.id}" title="Open" aria-label="Open project">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7"><path d="m9 6 6 6-6 6"/></svg>
      </button></td>
    </tr>
  `).join('');

  tbody.querySelectorAll('tr[data-id]').forEach((tr) => {
    tr.addEventListener('click', (e) => {
      if (e.target.closest('[data-del-row]')) return;
      openProject(Number(tr.dataset.id));
    });
  });
}

function bindFilters() {
  $('filters').addEventListener('click', (e) => {
    const btn = e.target.closest('.filter');
    if (!btn) return;
    document.querySelectorAll('.filter').forEach((b) => b.classList.remove('active'));
    btn.classList.add('active');
    state.filter = btn.dataset.status || '';
    loadProjects();
  });
}

async function openProject(id) {
  state.selectedId = id;
  renderProjects();
  try {
    state.detail = await api('/api/projects/' + id);
    renderDetail();
  } catch (e) {
    alert('Could not load project: ' + e.message);
  }
}

function renderDetail() {
  const d = state.detail;
  if (!d || !d.project) {
    $('detail-empty').hidden = false;
    $('detail-body').hidden = true;
    return;
  }
  const p = d.project;
  $('detail-empty').hidden = true;
  $('detail-body').hidden = false;
  $('detail-room').textContent = p.roomType;
  $('detail-title').textContent = p.title;
  $('detail-client').textContent = 'Client: ' + (p.clientName || '—');
  $('detail-style').textContent = p.style || '—';
  $('detail-budget').textContent = fmtINR(p.budget);
  $('detail-start').textContent = fmtDate(p.startDate);
  $('detail-due').textContent = fmtDate(p.dueDate);
  $('detail-notes').textContent = p.notes || '';
  $('detail-status').value = p.status || 'PLANNED';
  renderMaterials(d.materials || [], d.materialTotal || 0);
}

function renderMaterials(items, total) {
  $('material-total').textContent = fmtINR(total);
  const list = $('material-list');
  if (!items.length) {
    list.innerHTML = '<p class="material-empty">No materials added yet.</p>';
    return;
  }
  list.innerHTML = items.map((m) => {
    const amount = Number(m.quantity || 0) * Number(m.unitCost || 0);
    return `
      <div class="material-item">
        <span class="material-name" title="${esc(m.name)}">${esc(m.name)}</span>
        <span class="material-meta">${Number(m.quantity)} × ${fmtINR(m.unitCost)}</span>
        <span class="material-amount">${fmtINR(amount)}</span>
        <button class="material-del" data-del-mat="${m.id}" title="Remove" aria-label="Remove material">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M6 6l12 12M18 6 6 18"/></svg>
        </button>
      </div>`;
  }).join('');

  list.querySelectorAll('[data-del-mat]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      try {
        await api('/api/materials/' + btn.dataset.delMat, { method: 'DELETE' });
        await openProject(state.selectedId);
        await loadStats();
      } catch (e) { alert(e.message); }
    });
  });
}

function bindDetailActions() {
  $('detail-status').addEventListener('change', async (e) => {
    if (!state.selectedId) return;
    try {
      await api('/api/projects/' + state.selectedId + '/status', {
        method: 'PATCH',
        body: JSON.stringify({ status: e.target.value }),
      });
      await Promise.all([loadProjects(), openProject(state.selectedId), loadStats()]);
    } catch (err) { alert(err.message); }
  });

  $('btn-delete-project').addEventListener('click', async () => {
    if (!state.selectedId) return;
    if (!confirm('Delete this project and its materials?')) return;
    try {
      await api('/api/projects/' + state.selectedId, { method: 'DELETE' });
      state.selectedId = null;
      state.detail = null;
      $('detail-empty').hidden = false;
      $('detail-body').hidden = true;
      await Promise.all([loadProjects(), loadStats()]);
    } catch (e) { alert(e.message); }
  });
}

function bindMaterialForm() {
  $('material-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!state.selectedId) return;
    const payload = {
      name: $('mat-name').value.trim(),
      quantity: Number($('mat-qty').value),
      unitCost: Number($('mat-cost').value),
    };
    try {
      await api('/api/projects/' + state.selectedId + '/materials', {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      e.target.reset();
      await openProject(state.selectedId);
    } catch (err) { alert(err.message); }
  });
}

/* ---------- modal / project create ---------- */
function bindModal() {
  const open = () => { $('project-modal').classList.add('open'); $('project-modal').setAttribute('aria-hidden', 'false'); };
  const close = () => { $('project-modal').classList.remove('open'); $('project-modal').setAttribute('aria-hidden', 'true'); $('project-msg').textContent = ''; $('project-msg').className = 'form-msg'; };
  $('btn-new-project').addEventListener('click', async () => { await loadClients(); fillClientSelect(); open(); });
  $('modal-close').addEventListener('click', close);
  $('modal-cancel').addEventListener('click', close);
  $('modal-backdrop').addEventListener('click', close);
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); });
  window._closeProjectModal = close;
}

function fillClientSelect() {
  const sel = $('p-client');
  if (!state.clients.length) {
    sel.innerHTML = '<option value="">No clients — add one first</option>';
    return;
  }
  sel.innerHTML = '<option value="">Select a client…</option>' +
    state.clients.map((c) => `<option value="${c.id}">${esc(c.name)} (${esc(c.city || '—')})</option>`).join('');
}

function bindProjectForm() {
  $('project-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const msg = $('project-msg');
    msg.textContent = '';
    msg.className = 'form-msg';
    const payload = {
      clientId: Number($('p-client').value),
      title: $('p-title').value.trim(),
      roomType: $('p-room').value,
      style: $('p-style').value,
      budget: Number($('p-budget').value),
      status: $('p-status').value,
      startDate: $('p-start').value || null,
      dueDate: $('p-due').value || null,
      notes: $('p-notes').value.trim(),
    };
    try {
      const created = await api('/api/projects', { method: 'POST', body: JSON.stringify(payload) });
      e.target.reset();
      window._closeProjectModal();
      await Promise.all([loadProjects(), loadStats()]);
      if (created && created.id) openProject(created.id);
    } catch (err) {
      msg.textContent = err.message;
      msg.className = 'form-msg error';
    }
  });
}

/* ---------- clients ---------- */
async function loadClients() {
  try {
    state.clients = await api('/api/clients');
    renderClients();
    fillClientSelect();
  } catch (e) {
    $('client-rows').innerHTML = `<tr><td colspan="5" class="empty">Could not load clients: ${esc(e.message)}</td></tr>`;
  }
}

function renderClients() {
  const tbody = $('client-rows');
  if (!state.clients.length) {
    tbody.innerHTML = '<tr><td colspan="5" class="empty">No clients yet.</td></tr>';
    return;
  }
  tbody.innerHTML = state.clients.map((c) => `
    <tr>
      <td><span class="t-title">${esc(c.name)}</span></td>
      <td>${esc(c.phone || '—')}</td>
      <td>${esc(c.email || '—')}</td>
      <td>${esc(c.city || '—')}</td>
      <td style="text-align:right">
        <button class="icon-btn danger" data-del-client="${c.id}" title="Delete client" aria-label="Delete client">
          <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="1.7"><path d="M4 7h16M9 7V5h6v2M7 7l1 12h8l1-12"/></svg>
        </button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('[data-del-client]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!confirm('Delete this client? (Clients with projects cannot be deleted.)')) return;
      try {
        await api('/api/clients/' + btn.dataset.delClient, { method: 'DELETE' });
        await loadClients();
        await loadStats();
      } catch (e) { alert(e.message); }
    });
  });
}

function bindClientForm() {
  $('client-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const msg = $('client-msg');
    msg.textContent = ''; msg.className = 'form-msg';
    const payload = {
      name: $('c-name').value.trim(),
      phone: $('c-phone').value.trim(),
      email: $('c-email').value.trim(),
      city: $('c-city').value.trim(),
    };
    try {
      await api('/api/clients', { method: 'POST', body: JSON.stringify(payload) });
      e.target.reset();
      msg.textContent = 'Client saved.';
      msg.className = 'form-msg success';
      await loadClients();
      await loadStats();
    } catch (err) {
      msg.textContent = err.message;
      msg.className = 'form-msg error';
    }
  });
}
