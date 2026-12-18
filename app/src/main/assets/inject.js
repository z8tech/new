/* Mothers BD app helpers – runs inside mothersbdsoft.com pages. */
(function () {
  if (window.__mbAppReady) return;
  window.__mbAppReady = true;
  var A = window.AndroidApp;
  if (!A) return;
  window.Android = window.Android || A; // alias for site code

  /* ---------- Web Notifications -> Android notifications ---------- */
  try {
    var MBNotification = function (title, opts) {
      opts = opts || {};
      A.showNotification(String(title || ''), String(opts.body || ''));
      this.title = title; this.body = opts.body;
      this.close = function () {};
      this.onclick = null;
    };
    Object.defineProperty(MBNotification, 'permission', {
      get: function () { return A.notificationsAllowed() ? 'granted' : 'default'; }
    });
    MBNotification.requestPermission = function (cb) {
      A.requestNotificationPermission();
      var r = 'granted';
      if (typeof cb === 'function') cb(r);
      return Promise.resolve(r);
    };
    window.Notification = MBNotification;
  } catch (e) {}

  /* ---------- Contact picker ---------- */
  var PHONE_RE = /(mobile|phone|number|msisdn|recharge|receiver|মোবাইল|নম্বর|নাম্বার|ফোন)/i;

  function isPhoneInput(el) {
    if (!el || el.tagName !== 'INPUT') return false;
    var t = (el.type || 'text').toLowerCase();
    if (t === 'tel') return true;
    if (t !== 'text' && t !== 'number' && t !== 'search') return false;
    var s = [el.name, el.id, el.placeholder, el.getAttribute('aria-label'),
             el.getAttribute('v-model'), el.className].join(' ');
    return PHONE_RE.test(s);
  }

  function css() {
    if (document.getElementById('mb-contact-css')) return;
    var st = document.createElement('style');
    st.id = 'mb-contact-css';
    st.textContent =
      '.mb-cbtn{position:absolute;z-index:5;width:34px;height:34px;border:0;border-radius:50%;' +
      'background:#E30A0B;color:#fff;display:flex;align-items:center;justify-content:center;' +
      'box-shadow:0 2px 6px rgba(0,0,0,.25);padding:0;cursor:pointer}' +
      '.mb-cbtn svg{width:18px;height:18px;fill:#fff}' +
      '#mb-cmodal{position:fixed;inset:0;z-index:2147483646;background:rgba(0,0,0,.5);' +
      'display:flex;align-items:center;justify-content:center;font-family:system-ui,sans-serif}' +
      '#mb-cmodal .card{background:#fff;width:88%;max-width:420px;max-height:80vh;border-radius:18px;' +
      'display:flex;flex-direction:column;overflow:hidden;box-shadow:0 10px 40px rgba(0,0,0,.35)}' +
      '#mb-cmodal .hd{display:flex;align-items:center;justify-content:space-between;padding:16px 18px 8px}' +
      '#mb-cmodal .hd b{font-size:19px;color:#222}' +
      '#mb-cmodal .x{border:0;background:none;font-size:26px;color:#E30A0B;line-height:1}' +
      '#mb-cmodal input{margin:4px 16px 10px;padding:11px 14px;border:1px solid #ddd;border-radius:10px;font-size:15px;outline:none}' +
      '#mb-cmodal input:focus{border-color:#E30A0B}' +
      '#mb-cmodal .ls{overflow-y:auto;padding:0 6px 10px}' +
      '#mb-cmodal .it{padding:11px 12px;border-bottom:1px solid #f1f1f1}' +
      '#mb-cmodal .it:active{background:#fdecec}' +
      '#mb-cmodal .nm{font-weight:600;font-size:15px;color:#222}' +
      '#mb-cmodal .ph{font-size:13px;color:#777;margin-top:2px}' +
      '#mb-cmodal .msg{padding:24px;text-align:center;color:#777}';
    (document.head || document.documentElement).appendChild(st);
  }

  function normalize(n) {
    n = String(n || '').replace(/[^\d+]/g, '');
    if (n.indexOf('+880') === 0) n = '0' + n.slice(4);
    else if (n.indexOf('880') === 0 && n.length === 13) n = '0' + n.slice(3);
    else if (n.indexOf('+') === 0) n = n.slice(1);
    return n;
  }

  function setValue(input, v) {
    var proto = Object.getPrototypeOf(input);
    var d = Object.getOwnPropertyDescriptor(proto, 'value') ||
            Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');
    d.set.call(input, v);
    input.dispatchEvent(new Event('input', { bubbles: true }));
    input.dispatchEvent(new Event('change', { bubbles: true }));
    input.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true }));
  }

  var target = null, contacts = null;

  function esc(s) {
    return String(s).replace(/[&<>"]/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c];
    });
  }

  function render(list, q) {
    var box = document.querySelector('#mb-cmodal .ls');
    if (!box) return;
    if (list === null) { box.innerHTML = '<div class="msg">Loading contacts…</div>'; return; }
    q = (q || '').toLowerCase().replace(/\s|-/g, '');
    var out = [], n = 0;
    for (var i = 0; i < list.length && n < 400; i++) {
      var c = list[i];
      var key = (c.name + c.phone).toLowerCase().replace(/\s|-/g, '');
      if (q && key.indexOf(q) === -1 && normalize(c.phone).indexOf(q) === -1) continue;
      out.push('<div class="it" data-p="' + esc(c.phone) + '"><div class="nm">' + esc(c.name || c.phone) +
               '</div><div class="ph">' + esc(c.phone) + '</div></div>');
      n++;
    }
    box.innerHTML = out.length ? out.join('') : '<div class="msg">No contacts found</div>';
  }

  function closeModal() {
    var m = document.getElementById('mb-cmodal');
    if (m) m.remove();
  }

  function openModal(input) {
    target = input;
    css();
    closeModal();
    var m = document.createElement('div');
    m.id = 'mb-cmodal';
    m.innerHTML = '<div class="card"><div class="hd"><b>Select Contact</b><button class="x">&times;</button></div>' +
      '<input type="search" placeholder="Search name or phone number"><div class="ls"></div></div>';
    document.body.appendChild(m);
    m.addEventListener('click', function (e) { if (e.target === m) closeModal(); });
    m.querySelector('.x').onclick = closeModal;
    var search = m.querySelector('input');
    search.addEventListener('input', function () { render(contacts || [], search.value); });
    m.querySelector('.ls').addEventListener('click', function (e) {
      var it = e.target.closest('.it');
      if (!it || !target) return;
      setValue(target, normalize(it.getAttribute('data-p')));
      closeModal();
      target.focus();
    });
    render(contacts);
    A.requestContacts();
  }

  /* Called by the app with the phone's contacts (or null if not allowed). */
  window.__mbContactsLoaded = function (list, err) {
    if (err === 'denied') {
      var b = document.querySelector('#mb-cmodal .ls');
      if (b) b.innerHTML = '<div class="msg">Contacts permission is off.<br>Allow it in Settings &gt; Apps &gt; Mothers BD &gt; Permissions.</div>';
      return;
    }
    contacts = list || [];
    var s = document.querySelector('#mb-cmodal input');
    render(contacts, s ? s.value : '');
  };

  /* Lets site code open the picker directly: AndroidApp / window.mbPickContact(inputEl) */
  window.mbPickContact = function (input) {
    openModal(input || document.activeElement);
  };

  var ICON = '<svg viewBox="0 0 24 24"><path d="M20 0H4v2h16V0zM4 24h16v-2H4v2zM20 4H4c-1.1 0-2 .9-2 2v12c0 ' +
    '1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm-8 2.75c1.24 0 2.25 1.01 2.25 2.25S13.24 11.25 12 11.25 ' +
    '9.75 10.24 9.75 9 10.76 6.75 12 6.75zM17 17H7v-1.5c0-1.67 3.33-2.5 5-2.5s5 .83 5 2.5V17z"/></svg>';

  function place(input, btn) {
    if (!input.isConnected || !btn.isConnected) return;
    var visible = input.offsetParent !== null && input.offsetWidth > 0;
    btn.style.display = visible ? 'flex' : 'none';
    if (!visible) return;
    var parent = btn.parentNode;
    var pr = parent.getBoundingClientRect(), ir = input.getBoundingClientRect();
    btn.style.top = (ir.top - pr.top + parent.scrollTop + (ir.height - 34) / 2) + 'px';
    btn.style.left = (ir.right - pr.left + parent.scrollLeft - 40) + 'px';
  }

  var tracked = [];
  function attach(input) {
    if (input.__mbContact) return;
    input.__mbContact = true;
    css();
    var parent = input.parentNode;
    if (!parent) return;
    if (getComputedStyle(parent).position === 'static') parent.style.position = 'relative';
    var pad = parseFloat(getComputedStyle(input).paddingRight) || 0;
    if (pad < 44) input.style.paddingRight = '44px';
    var btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'mb-cbtn';
    btn.setAttribute('aria-label', 'Select contact');
    btn.innerHTML = ICON;
    btn.addEventListener('click', function (e) {
      e.preventDefault(); e.stopPropagation();
      openModal(input);
    });
    parent.appendChild(btn);
    tracked.push([input, btn]);
    place(input, btn);
  }

  function scan() {
    var ins = document.querySelectorAll('input');
    for (var i = 0; i < ins.length; i++) if (isPhoneInput(ins[i])) attach(ins[i]);
    for (var j = tracked.length - 1; j >= 0; j--) {
      var t = tracked[j];
      if (!t[0].isConnected) { if (t[1].isConnected) t[1].remove(); tracked.splice(j, 1); }
      else place(t[0], t[1]);
    }
  }

  var pending = false;
  function schedule() {
    if (pending) return;
    pending = true;
    setTimeout(function () { pending = false; scan(); }, 250);
  }

  function start() {
    scan();
    new MutationObserver(schedule).observe(document.documentElement,
      { childList: true, subtree: true, attributes: true, attributeFilter: ['style', 'class'] });
    window.addEventListener('resize', schedule);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start);
  else start();
})();
