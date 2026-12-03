/* MediCare HMS - client side behaviour (plain JavaScript, no framework) */
(function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var esc = function (t) { return String(t == null ? '' : t).replace(/[&<>"']/g, function (c) { return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]; }); };
  var csrf = function () { var m = $('meta[name=_csrf]'); return m ? m.content : ''; };
  var pad = function (n) { return (n < 10 ? '0' : '') + n; };
  var iso = function (d) { return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()); };
  var parseIso = function (s) { var p = s.split('-'); return new Date(+p[0], +p[1] - 1, +p[2]); };
  var MONTHS = ['January','February','March','April','May','June','July','August','September','October','November','December'];
  var DAYS = ['Mon','Tue','Wed','Thu','Fri','Sat','Sun'];
  var pretty = function (s) { return String(s).replace(/_/g, ' '); };
  var pill = function (s) { return '<span class="pill pill-' + String(s).toLowerCase() + '">' + esc(pretty(s)) + '</span>'; };

  /* ---------- toasts ---------- */
  function toast(msg, kind) {
    var box = $('#toasts'); if (!box || !msg) return;
    var t = document.createElement('div');
    t.className = 'toast' + (kind === 'error' ? ' error' : '');
    t.setAttribute('role', kind === 'error' ? 'alert' : 'status');
    t.innerHTML = '<span>' + esc(msg) + '</span><button type="button" aria-label="Dismiss">&times;</button>';
    t.querySelector('button').onclick = function () { t.remove(); };
    box.appendChild(t);
    setTimeout(function () { t.remove(); }, kind === 'error' ? 8000 : 5000);
  }
  var td = $('#toast-data');
  if (td) { toast(td.dataset.success, 'success'); toast(td.dataset.error, 'error'); }

  /* ---------- confirmation dialog ---------- */
  var dlg = $('#confirm-dialog');
  function confirmBox(message) {
    return new Promise(function (resolve) {
      if (!dlg || !dlg.showModal) { resolve(window.confirm(message)); return; }
      $('#confirm-msg').textContent = message;
      dlg.returnValue = '';
      dlg.showModal();
      dlg.addEventListener('close', function once() { dlg.removeEventListener('close', once); resolve(dlg.returnValue === 'yes'); });
    });
  }
  document.addEventListener('submit', function (e) {
    var f = e.target;
    if (f.getAttribute('method') === 'dialog') return;
    if (f.dataset && f.dataset.confirm && !f.dataset.confirmed) {
      e.preventDefault();
      confirmBox(f.dataset.confirm).then(function (ok) { if (ok) { f.dataset.confirmed = '1'; if (f.requestSubmit) f.requestSubmit(); else f.submit(); } });
      return;
    }
    var btn = f.querySelector('button[type=submit]:not([data-no-loading]), button:not([type]):not([data-no-loading])');
    if (btn && !e.defaultPrevented) setTimeout(function () { btn.classList.add('is-loading'); }, 0);
  });

  /* ---------- dropdowns & navigation ---------- */
  document.addEventListener('click', function (e) {
    var tg = e.target.closest('[data-toggle]');
    $$('.dropdown.open, .mainnav li.open').forEach(function (d) { if (!tg || !d.contains(tg)) d.classList.remove('open'); });
    if (tg) { var host = tg.closest('.dropdown, li'); host.classList.toggle('open'); tg.setAttribute('aria-expanded', host.classList.contains('open')); }
  });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') $$('.open').forEach(function (d) { d.classList.remove('open'); }); });
  var navBtn = $('.nav-toggle');
  if (navBtn) navBtn.onclick = function () { $('#mainnav').classList.toggle('open'); };
  (function highlightNav() {
    var path = location.pathname, best = null, len = -1;
    $$('#mainnav a[href]').forEach(function (a) {
      var h = a.getAttribute('href').split('?')[0];
      if ((path === h || path.indexOf(h + '/') === 0) && h.length > len && h !== '/') { best = a; len = h.length; }
    });
    if (best) { best.classList.add('active'); var li = best.closest('li.has-sub'); if (li) li.classList.add('active'); else best.closest('li').classList.add('active'); }
  })();

  /* ---------- pagination (keeps the other query parameters) ---------- */
  document.addEventListener('click', function (e) {
    var a = e.target.closest('[data-page]'); if (!a) return;
    e.preventDefault();
    var u = new URL(location.href); u.searchParams.set('page', a.dataset.page); location.href = u.toString();
  });

  /* ---------- tabs ---------- */
  $$('[data-tabs]').forEach(function (box) {
    var tabs = $$('.tab', box), panels = $$('.tab-panel');
    function show(name) {
      tabs.forEach(function (t) { t.classList.toggle('active', t.dataset.tab === name); });
      panels.forEach(function (p) { p.classList.toggle('active', p.id === 'tab-' + name); });
    }
    tabs.forEach(function (t) { t.onclick = function () { show(t.dataset.tab); history.replaceState(null, '', '#' + t.dataset.tab); }; });
    var h = location.hash.replace('#', '');
    show(tabs.some(function (t) { return t.dataset.tab === h; }) ? h : tabs[0].dataset.tab);
  });

  /* ---------- print ---------- */
  $$('[data-print]').forEach(function (b) { b.onclick = function () { window.print(); }; });

  /* ---------- patient picker ---------- */
  $$('[data-picker]').forEach(function (box) {
    var hidden = $('input[type=hidden]', box), input = $('[data-picker-input]', box), list = $('.picker-list', box), chosen = $('.picker-chosen', box);
    var timer;
    function choose(id, label) {
      hidden.value = id; chosen.hidden = false; input.hidden = true; list.hidden = true;
      $('span', chosen).textContent = label;
      hidden.dispatchEvent(new Event('change', {bubbles: true}));
    }
    function clear() { hidden.value = ''; chosen.hidden = true; input.hidden = false; input.value = ''; input.focus(); }
    $('button', chosen).onclick = clear;
    if (hidden.value && box.dataset.label) choose(hidden.value, box.dataset.label); else chosen.hidden = true;
    input.addEventListener('input', function () {
      clearTimeout(timer);
      var q = input.value.trim();
      if (q.length < 2) { list.hidden = true; return; }
      timer = setTimeout(function () {
        fetch('/api/patients/search?q=' + encodeURIComponent(q), {credentials: 'same-origin'}).then(function (r) { return r.json(); }).then(function (rows) {
          list.innerHTML = rows.length ? '' : '<div class="empty small">No matching patients</div>';
          rows.forEach(function (p) {
            var b = document.createElement('button'); b.type = 'button';
            b.innerHTML = '<strong>' + esc(p.name) + '</strong> <span class="muted small">' + esc(p.code) + ' &middot; ' + esc(p.phone) + '</span>';
            b.onclick = function () { choose(p.id, p.name + ' (' + p.code + ')'); };
            list.appendChild(b);
          });
          list.hidden = false;
        });
      }, 250);
    });
    document.addEventListener('click', function (e) { if (!box.contains(e.target)) list.hidden = true; });
  });

  /* ---------- booking: department -> doctor -> date -> time slot ---------- */
  var booking = $('[data-booking]');
  if (booking) {
    var dept = $('#departmentId'), doc = $('#doctorId'), date = $('#date'), slotsBox = $('#slots'), timeInput = $('#time'), fee = $('#feeInfo');
    var exclude = booking.dataset.exclude || '';
    var loadSlots = function () {
      timeInput.value = '';
      if (!doc.value || !date.value) { slotsBox.innerHTML = '<span class="muted small">Choose a doctor and date to see free slots.</span>'; return; }
      slotsBox.innerHTML = '<span class="muted small">Loading slots...</span>';
      fetch('/api/slots?doctorId=' + doc.value + '&date=' + date.value + (exclude ? '&excludeId=' + exclude : ''), {credentials: 'same-origin'})
        .then(function (r) { return r.json(); }).then(function (rows) {
          if (!rows.length) { slotsBox.innerHTML = '<span class="muted small">No free slots on this day. Try another date.</span>'; return; }
          slotsBox.innerHTML = '';
          rows.forEach(function (t) {
            var b = document.createElement('button'); b.type = 'button'; b.className = 'slot'; b.textContent = t;
            if (booking.dataset.time === t) { b.classList.add('on'); timeInput.value = t; }
            b.onclick = function () { $$('.slot', slotsBox).forEach(function (s) { s.classList.remove('on'); }); b.classList.add('on'); timeInput.value = t; };
            slotsBox.appendChild(b);
          });
        });
    };
    if (dept && doc.tagName === 'SELECT') {
      var loadDoctors = function (selected) {
        doc.innerHTML = '<option value="">Select doctor</option>';
        if (!dept.value) return;
        fetch('/api/doctors?departmentId=' + dept.value, {credentials: 'same-origin'}).then(function (r) { return r.json(); }).then(function (rows) {
          rows.forEach(function (d) {
            var o = document.createElement('option'); o.value = d.id; o.dataset.fee = d.fee;
            o.textContent = d.name + ' - ' + d.specialization + (d.availability === 'ON_LEAVE' ? ' (on leave)' : '');
            if (String(d.id) === String(selected)) o.selected = true;
            doc.appendChild(o);
          });
          showFee(); loadSlots();
        });
      };
      var showFee = function () { var o = doc.options[doc.selectedIndex]; if (fee) fee.textContent = o && o.dataset.fee ? 'Consultation fee: \u20B9' + Number(o.dataset.fee).toFixed(2) : ''; };
      dept.addEventListener('change', function () { loadDoctors(''); });
      doc.addEventListener('change', function () { showFee(); loadSlots(); });
      if (dept.value) loadDoctors(booking.dataset.doctor);
    }
    date.addEventListener('change', loadSlots);
    if (doc.value && date.value) loadSlots(); else slotsBox.innerHTML = '<span class="muted small">Choose a doctor and date to see free slots.</span>';
  }

  /* ---------- prescription rows ---------- */
  var rxBox = $('#rx-rows');
  if (rxBox) {
    var rxAdd = function () {
      var i = rxBox.children.length ? Math.max.apply(null, $$('.rx-row', rxBox).map(function (r) { return +r.dataset.i; })) + 1 : 0;
      var row = document.createElement('div'); row.className = 'rx-row'; row.dataset.i = i;
      row.innerHTML =
        '<input name="items[' + i + '].medicineName" list="meds" placeholder="Medicine" aria-label="Medicine">' +
        '<input name="items[' + i + '].dosage" placeholder="e.g. 500 mg" aria-label="Dosage">' +
        '<input name="items[' + i + '].frequency" placeholder="e.g. twice daily" aria-label="Frequency">' +
        '<input name="items[' + i + '].duration" placeholder="e.g. 5 days" aria-label="Duration">' +
        '<input type="number" min="1" name="items[' + i + '].quantity" value="1" aria-label="Quantity">' +
        '<input name="items[' + i + '].instructions" placeholder="Instructions" aria-label="Instructions">' +
        '<button type="button" class="btn btn-ghost btn-sm" data-rx-remove aria-label="Remove row">&times;</button>';
      rxBox.appendChild(row);
    };
    $('#rx-add').onclick = rxAdd;
    rxBox.addEventListener('click', function (e) {
      var b = e.target.closest('[data-rx-remove]'); if (!b) return;
      var row = b.closest('.rx-row');
      if ($$('.rx-row', rxBox).length > 1) row.remove(); else $$('input', row).forEach(function (i) { i.value = i.type === 'number' ? 1 : ''; });
    });
  }

  /* ---------- bed map ---------- */
  var bedPanel = $('#bed-panel');
  if (bedPanel) {
    document.addEventListener('click', function (e) {
      var b = e.target.closest('.bed'); if (!b) return;
      $$('.bed.selected').forEach(function (x) { x.classList.remove('selected'); }); b.classList.add('selected');
      var d = b.dataset, role = document.body.dataset.role, html = '<h3>Bed ' + esc(d.label) + '</h3><p class="muted small">' + esc(d.type) + ' &middot; ' + esc(d.ward || 'No ward') + ' &middot; \u20B9' + esc(d.rate) + '/day</p><p>' + pill(d.status) + '</p>';
      if (d.status === 'OCCUPIED') html += '<dl class="kv"><dt>Patient</dt><dd>' + esc(d.patient) + '</dd><dt>Admission</dt><dd><a href="/admissions/' + esc(d.admission) + '">' + esc(d.code) + '</a></dd><dt>Doctor</dt><dd>' + esc(d.doctor) + '</dd><dt>Since</dt><dd>' + esc(d.since) + '</dd></dl>';
      var f = function (action, label, cls, st) { return '<form method="post" action="/admissions/beds/' + d.id + '/status" class="inline-form"><input type="hidden" name="_csrf" value="' + csrf() + '"><input type="hidden" name="status" value="' + st + '"><button class="btn ' + cls + ' btn-sm">' + label + '</button></form> '; };
      if (d.status === 'AVAILABLE' || d.status === 'RESERVED') {
        if (role === 'ADMIN' || role === 'RECEPTIONIST') html += '<p><a class="btn" href="/admissions/new?bedId=' + d.id + '">Admit patient here</a></p>';
        if (role === 'ADMIN' || role === 'RECEPTIONIST') html += '<p>' + (d.status === 'AVAILABLE' ? f('', 'Reserve', 'btn-outline', 'RESERVED') : f('', 'Release reservation', 'btn-outline', 'AVAILABLE')) + f('', 'Maintenance', 'btn-ghost', 'MAINTENANCE') + '</p>';
      } else if (d.status === 'MAINTENANCE' && (role === 'ADMIN' || role === 'RECEPTIONIST')) html += '<p>' + f('', 'Mark available', 'btn-outline', 'AVAILABLE') + '</p>';
      bedPanel.innerHTML = html;
    });
  }

  /* ---------- appointment calendar ---------- */
  var cal = $('#calendar');
  if (cal) {
    var role = document.body.dataset.role;
    var state = {view: 'month', date: new Date(), events: [], selected: null};
    var title = $('#cal-title'), body = $('#cal-body'), panel = $('#cal-panel'), fDoc = $('#fDoctor'), fDept = $('#fDept');
    var todayIso = iso(new Date());
    var mondayOf = function (d) { var x = new Date(d); x.setDate(x.getDate() - ((x.getDay() + 6) % 7)); return x; };
    var addDays = function (d, n) { var x = new Date(d); x.setDate(x.getDate() + n); return x; };
    function range() {
      var d = state.date;
      if (state.view === 'month') { var f = mondayOf(new Date(d.getFullYear(), d.getMonth(), 1)); return [f, addDays(f, 41)]; }
      if (state.view === 'week') { var m = mondayOf(d); return [m, addDays(m, 6)]; }
      return [d, d];
    }
    function load() {
      var r = range();
      var q = '/api/calendar?from=' + iso(r[0]) + '&to=' + iso(r[1]) + (fDoc && fDoc.value ? '&doctorId=' + fDoc.value : '') + (fDept && fDept.value ? '&departmentId=' + fDept.value : '');
      body.innerHTML = '<div class="empty">Loading appointments...</div>';
      fetch(q, {credentials: 'same-origin'}).then(function (x) { return x.json(); }).then(function (rows) { state.events = rows; draw(); if (state.pendingOpen) { var ev = rows.filter(function (e) { return String(e.id) === state.pendingOpen; })[0]; state.pendingOpen = null; if (ev) select(ev); } })
        .catch(function () { body.innerHTML = '<div class="empty">Could not load appointments.</div>'; });
    }
    function chip(e) { return '<button type="button" class="chip s-' + e.status + '" data-id="' + e.id + '" title="' + esc(e.patient) + '">' + esc(e.time) + ' ' + esc(e.patient) + '</button>'; }
    function eventsOn(day) { return state.events.filter(function (e) { return e.date === day; }); }
    function draw() {
      var d = state.date, h = '';
      if (state.view === 'month') {
        title.textContent = MONTHS[d.getMonth()] + ' ' + d.getFullYear();
        h = '<div class="cal-month">' + DAYS.map(function (n) { return '<div class="cal-dow">' + n + '</div>'; }).join('');
        var cur = range()[0];
        for (var i = 0; i < 42; i++) {
          var day = iso(cur), ev = eventsOn(day), other = cur.getMonth() !== d.getMonth();
          h += '<div class="cal-cell' + (other ? ' other' : '') + (day === todayIso ? ' today' : '') + '" data-day="' + day + '"><span class="dn">' + cur.getDate() + '</span>' +
            ev.slice(0, 3).map(chip).join('') + (ev.length > 3 ? '<span class="small muted">+' + (ev.length - 3) + ' more</span>' : '') + '</div>';
          cur = addDays(cur, 1);
        }
        h += '</div>';
      } else if (state.view === 'week') {
        var m = mondayOf(d); title.textContent = m.getDate() + ' ' + MONTHS[m.getMonth()].slice(0, 3) + ' - ' + addDays(m, 6).getDate() + ' ' + MONTHS[addDays(m, 6).getMonth()].slice(0, 3) + ' ' + addDays(m, 6).getFullYear();
        h = '<div class="cal-week">';
        for (var k = 0; k < 7; k++) { var dd = addDays(m, k), id = iso(dd); h += '<div class="cal-col' + (id === todayIso ? ' today' : '') + '"><h4>' + DAYS[k] + ' ' + dd.getDate() + '</h4>' + (eventsOn(id).map(chip).join('') || '<span class="small muted">-</span>') + '</div>'; }
        h += '</div>';
      } else {
        title.textContent = DAYS[(d.getDay() + 6) % 7] + ', ' + d.getDate() + ' ' + MONTHS[d.getMonth()] + ' ' + d.getFullYear();
        var ev2 = eventsOn(iso(d));
        h = '<div class="cal-day">' + (ev2.length ? ev2.map(function (e) { return '<div class="slot-row"><div class="t">' + esc(e.time) + '</div><div>' + chip(e).replace('chip', 'chip" style="font-size:.9rem;padding:6px 10px') + '<div class="small muted">' + esc(e.doctor) + ' &middot; ' + esc(e.department) + '</div></div></div>'; }).join('') : '<div class="empty"><strong>No appointments</strong>Nothing is scheduled for this day.</div>') + '</div>';
      }
      body.innerHTML = h;
    }
    function select(e) {
      state.selected = e;
      var post = function (path, label, cls, confirmText) { return '<form method="post" action="/appointments/' + e.id + '/' + path + '" class="inline-form"' + (confirmText ? ' data-confirm="' + esc(confirmText) + '"' : '') + '><input type="hidden" name="_csrf" value="' + csrf() + '"><button class="btn ' + cls + ' btn-sm">' + label + '</button></form> '; };
      var open = e.status === 'PENDING' || e.status === 'CONFIRMED', acts = '';
      if (e.status === 'PENDING') acts += post('confirm', 'Confirm', '');
      if (open && (role === 'ADMIN' || role === 'RECEPTIONIST') && !e.checkedIn) acts += post('checkin', 'Check in', 'btn-outline');
      if (open && role === 'DOCTOR') acts += '<a class="btn btn-sm" href="/consultations/new?appointmentId=' + e.id + '">Start consultation</a> ';
      if (open) acts += '<a class="btn btn-outline btn-sm" href="/appointments/' + e.id + '/reschedule">Reschedule</a> ';
      if (open && (role === 'ADMIN')) acts += post('complete', 'Mark completed', 'btn-outline');
      if (open) acts += post('cancel', 'Cancel', 'btn-danger', 'Cancel this appointment? The patient and doctor will be notified.');
      panel.innerHTML = '<div class="card-h"><h3>Appointment ' + esc(e.code) + '</h3>' + pill(e.status) + '</div><div class="card-b"><dl class="kv">' +
        '<dt>Patient</dt><dd><a href="/patients/' + e.patientId + '">' + esc(e.patient) + '</a><div class="muted small">' + esc(e.patientCode) + '</div></dd>' +
        '<dt>Doctor</dt><dd>' + esc(e.doctor) + '</dd><dt>Department</dt><dd>' + esc(e.department) + '</dd>' +
        '<dt>Date &amp; time</dt><dd>' + esc(e.date) + ' at ' + esc(e.time) + '</dd><dt>Reason</dt><dd>' + esc(e.reason || '-') + '</dd>' +
        (e.notes ? '<dt>Notes</dt><dd>' + esc(e.notes) + '</dd>' : '') + (e.checkedIn ? '<dt>Front desk</dt><dd>Checked in</dd>' : '') + '</dl>' +
        (acts ? '<div class="actions" style="margin-top:16px">' + acts + '</div>' : '') + '</div>';
    }
    body.addEventListener('click', function (ev) {
      var c = ev.target.closest('.chip');
      if (c) { ev.stopPropagation(); var e = state.events.filter(function (x) { return String(x.id) === c.dataset.id; })[0]; if (e) select(e); return; }
      var cell = ev.target.closest('.cal-cell');
      if (cell) { state.date = parseIso(cell.dataset.day); setView('day'); }
    });
    function setView(v) { state.view = v; $$('[data-view]').forEach(function (b) { b.classList.toggle('on', b.dataset.view === v); }); load(); }
    $$('[data-view]').forEach(function (b) { b.onclick = function () { setView(b.dataset.view); }; });
    function step(n) {
      var d = state.date;
      if (state.view === 'month') state.date = new Date(d.getFullYear(), d.getMonth() + n, 1);
      else state.date = addDays(d, n * (state.view === 'week' ? 7 : 1));
      load();
    }
    $('#cal-prev').onclick = function () { step(-1); };
    $('#cal-next').onclick = function () { step(1); };
    $('#cal-today').onclick = function () { state.date = new Date(); load(); };
    [fDoc, fDept].forEach(function (f) { if (f) f.onchange = load; });
    var qs = new URLSearchParams(location.search);
    if (qs.get('date')) state.date = parseIso(qs.get('date'));
    if (qs.get('open')) { state.pendingOpen = qs.get('open'); state.view = 'week'; $$('[data-view]').forEach(function (b) { b.classList.toggle('on', b.dataset.view === 'week'); }); }
    load();
  }

  /* ---------- charts (Chart.js is loaded from a CDN) ---------- */
  window.MediCare = {
    toast: toast,
    chart: function (id, type, labels, values, label, color) {
      var el = document.getElementById(id); if (!el) return;
      if (typeof Chart === 'undefined') { el.parentNode.innerHTML = '<div class="empty small">Charts need an internet connection (Chart.js CDN).</div>'; return; }
      var teal = color || '#087F8C', multi = ['#087F8C', '#16A36A', '#E9A23B', '#D9535D', '#637381', '#5BB5B5', '#193B45'];
      new Chart(el, {
        type: type,
        data: {labels: labels, datasets: [{label: label, data: values, borderColor: teal, backgroundColor: (type === 'doughnut' || type === 'pie') ? multi : (type === 'line' ? 'rgba(8,127,140,.12)' : teal), fill: type === 'line', tension: .3, borderRadius: 4, pointRadius: 3}]},
        options: {responsive: true, maintainAspectRatio: false, plugins: {legend: {display: type === 'doughnut' || type === 'pie', position: 'bottom'}}, scales: (type === 'doughnut' || type === 'pie') ? {} : {y: {beginAtZero: true, ticks: {precision: 0}}}}
      });
    }
  };
})();
