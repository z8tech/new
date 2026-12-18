/* Mothers BD app helpers – runs inside mothersbdsoft.com pages. */
(function () {
  if (window.__mbAppReady) return;
  window.__mbAppReady = true;
  var A = window.AndroidApp;
  if (!A) return;

  /* ---------- Web Notifications -> Android notifications ---------- */
  if (!window.Notification) try {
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


  /* ---------- Premium look for every page ---------- */
  (function theme() {
    if (document.getElementById('mb-theme')) return;
    var st = document.createElement('style');
    st.id = 'mb-theme';
    st.textContent = [
      ':root{--mb-red:#E30A0B;--mb-red2:#B30608;--mb-ink:#1A1A2E;--mb-soft:#F4F5FA}',
      'html{-webkit-tap-highlight-color:transparent;scroll-behavior:smooth}',
      'body{background:var(--mb-soft)!important;-webkit-font-smoothing:antialiased;text-rendering:optimizeLegibility}',
      '::-webkit-scrollbar{width:0;height:4px}::-webkit-scrollbar-thumb{background:#ccc;border-radius:4px}',
      /* cards */
      '.card,.box,.panel{border:0!important;border-radius:18px!important;box-shadow:0 8px 28px rgba(26,26,46,.08)!important;overflow:hidden;background:#fff;animation:mbUp .5s cubic-bezier(.2,.8,.2,1) both}',
      '.card:nth-of-type(2){animation-delay:.08s}.card:nth-of-type(3){animation-delay:.16s}',
      '.card-header,.panel-heading,.box-header{background:linear-gradient(135deg,#FF3B2F 0%,var(--mb-red) 45%,var(--mb-red2) 100%)!important;color:#fff!important;border:0!important;letter-spacing:.3px;font-weight:600;box-shadow:inset 0 -1px 0 rgba(255,255,255,.15)}',
      '.card-header *,.panel-heading *,.box-header *{color:#fff!important}',
      /* inputs */
      'input[type=text],input[type=tel],input[type=number],input[type=password],input[type=email],input[type=search],input[type=date],select,textarea,.form-control{border:1.5px solid #E2E4EC!important;border-radius:14px!important;background:#fff!important;box-shadow:0 1px 2px rgba(16,24,40,.04)!important;transition:border-color .2s,box-shadow .2s!important;outline:none!important}',
      'input:focus,select:focus,textarea:focus,.form-control:focus{border-color:var(--mb-red)!important;box-shadow:0 0 0 4px rgba(227,10,11,.12)!important}',
      'input::placeholder,textarea::placeholder{color:#A3A7B7!important;font-weight:400!important}',
      'input[type=radio],input[type=checkbox]{accent-color:var(--mb-red);width:20px;height:20px;vertical-align:middle}',
      'label{font-weight:500}',
      /* buttons */
      'button,.btn,input[type=submit],input[type=button]{border-radius:14px!important;transition:transform .15s,box-shadow .2s,filter .2s!important}',
      'button:active,.btn:active,input[type=submit]:active{transform:scale(.96)!important}',
      '.btn-primary,button[type=submit],input[type=submit],.btn-success{background:linear-gradient(135deg,#FF3B2F,var(--mb-red2))!important;border:0!important;color:#fff!important;font-weight:600!important;box-shadow:0 8px 20px rgba(227,10,11,.28)!important;padding-left:28px!important;padding-right:28px!important}',
      '.btn-danger{background:linear-gradient(135deg,#FF6B6B,#D62828)!important;border:0!important}',
      '.btn-info,.btn-secondary{border:0!important;box-shadow:0 6px 14px rgba(0,0,0,.12)!important}',
      '.badge{border-radius:999px!important;padding:.4em .8em!important}',
      /* tables */
      'table{border-collapse:separate!important;border-spacing:0!important;border-radius:14px!important;overflow:hidden;background:#fff}',
      'table thead th,table th{background:var(--mb-ink)!important;color:#fff!important;border:0!important;font-weight:600;white-space:nowrap}',
      'table td{border-color:#F0F1F5!important}',
      'table tbody tr:nth-child(even) td{background:#FAFAFD}',
      'table tfoot td,table tfoot th{background:#2B2D42!important;color:#fff!important;border:0!important}',
      '.table-responsive{border-radius:14px;-webkit-overflow-scrolling:touch}',
      /* popups / modals */
      '.modal-content,.swal2-popup,.popup,.dropdown-menu{border:0!important;border-radius:22px!important;box-shadow:0 24px 60px rgba(0,0,0,.25)!important;animation:mbPop .35s cubic-bezier(.2,1.2,.3,1) both}',
      '.dropdown-menu{border-radius:14px!important}',
      '.modal-header{border-bottom:1px solid #F0F1F5!important}.modal-footer{border-top:1px solid #F0F1F5!important}',
      '.modal-backdrop.show{opacity:.55!important}',
      '.alert{border:0!important;border-radius:14px!important;box-shadow:0 6px 18px rgba(0,0,0,.06)}',
      /* sidebar / header */
      '.navbar,.main-header,.topbar,header{box-shadow:0 4px 18px rgba(26,26,46,.08)!important}',
      '.sidebar,.main-sidebar,.offcanvas{box-shadow:8px 0 30px rgba(0,0,0,.18)!important}',
      'a{transition:opacity .2s}a:active{opacity:.6}',
      '@keyframes mbUp{from{opacity:0;transform:translateY(16px)}to{opacity:1;transform:none}}',
      '@keyframes mbPop{from{opacity:0;transform:scale(.9)}to{opacity:1;transform:none}}'
    ].join('\n');
    (document.head || document.documentElement).appendChild(st);
  })();

  /* ---------- Contact picker ---------- */
  var PHONE_RE = /(mobile|phone|number|msisdn|receiver|মোবাইল|নম্বর|নাম্বার|ফোন)/i;
  var NOT_PHONE_RE = /(amount|taka|tk|price|balance|টাকা|পরিমাণ|pin|pass|otp|code|search|nid|account|trx|transaction)/i;

  function isPhoneInput(el) {
    if (!el || el.tagName !== 'INPUT') return false;
    var t = (el.type || 'text').toLowerCase();
    if (t === 'tel') return true;
    if (t !== 'text' && t !== 'number' && t !== 'search') return false;
    var s = [el.name, el.id, el.placeholder, el.getAttribute('aria-label'),
             el.getAttribute('v-model'), el.className].join(' ');
    return PHONE_RE.test(s) && !NOT_PHONE_RE.test(s);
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
    var top = (ir.top - pr.top + parent.scrollTop + (ir.height - 34) / 2) + 'px';
    var left = (ir.right - pr.left + parent.scrollLeft - 42) + 'px';
    if (btn.style.top !== top) btn.style.top = top;
    if (btn.style.left !== left) btn.style.left = left;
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
    new MutationObserver(function (muts) {
      for (var i = 0; i < muts.length; i++) {
        var t = muts[i].target;
        if (!(t.id === 'mb-cmodal' || (t.closest && t.closest('#mb-cmodal')))) { schedule(); return; }
      }
    }).observe(document.body || document.documentElement, { childList: true, subtree: true });
    window.addEventListener('resize', schedule);
    document.addEventListener('click', function () { setTimeout(schedule, 400); }, true);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start);
  else start();
})();
