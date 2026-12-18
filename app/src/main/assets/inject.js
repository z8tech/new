/* Mothers BD app helpers – runs inside mothersbdsoft.com pages. */
(function () {
  if (window.__mbAppReady) return;
  window.__mbAppReady = true;
  var A = window.AndroidApp;
  if (!A) return;

  /* ---------- Site menu fix: metisMenu plugin missing ----------
     The site calls $(...).metisMenu() but the plugin isn't loaded, which throws
     an error and stops the rest of the menu code (incl. the ☰ button).
     This listener runs before jQuery's own ready handlers. */
  document.addEventListener('DOMContentLoaded', function () {
    var $ = window.jQuery;
    if (!$ || !$.fn || $.fn.metisMenu) return;
    $.fn.metisMenu = function () {
      return this.each(function () {
        var menu = $(this);
        if (menu.data('mbMetis')) return;
        menu.data('mbMetis', true).addClass('metismenu');
        menu.find('li').each(function () {
          var sub = $(this).children('ul');
          if (sub.length && !$(this).hasClass('mm-active')) sub.hide();
        });
        menu.on('click', 'li > a', function (e) {
          var li = $(this).parent(), sub = li.children('ul');
          if (!sub.length) return;              // normal link: let it navigate
          e.preventDefault();
          li.siblings('.mm-active').removeClass('mm-active').children('ul').slideUp(200);
          li.toggleClass('mm-active');
          sub.stop(true, true).slideToggle(200);
        });
      });
    };
  });

  /* ---------- Popup close buttons: make sure they always close ---------- */
  function isShown(el) {
    if (!el || !el.isConnected) return false;
    var cs = getComputedStyle(el);
    return cs.display !== 'none' && cs.visibility !== 'hidden' && el.offsetParent !== null || cs.position === 'fixed' && cs.display !== 'none';
  }
  function forceHide(modal) {
    try { if (window.jQuery && jQuery.fn.modal) jQuery(modal).modal('hide'); } catch (e) {}
    try { if (window.bootstrap && bootstrap.Modal) bootstrap.Modal.getOrCreateInstance(modal).hide(); } catch (e) {}
    setTimeout(function () {
      if (!isShown(modal)) return cleanup();
      modal.classList.remove('show', 'in', 'active', 'open');
      modal.style.display = 'none';
      modal.setAttribute('aria-hidden', 'true');
      modal.removeAttribute('aria-modal');
      cleanup();
    }, 350);
  }
  function cleanup() {
    if (document.querySelector('.modal.show, .modal.in')) return;
    var bds = document.querySelectorAll('.modal-backdrop');
    for (var i = 0; i < bds.length; i++) bds[i].remove();
    document.body.classList.remove('modal-open');
    document.body.style.removeProperty('overflow');
    document.body.style.removeProperty('padding-right');
  }
  var CLOSE_SEL = '[data-dismiss="modal"],[data-bs-dismiss="modal"],.modal .close,.modal .btn-close,' +
                  '.modal [aria-label="Close"],.modal .modal-close';
  document.addEventListener('click', function (e) {
    var btn = e.target.closest && e.target.closest(CLOSE_SEL);
    if (!btn) {
      // plain "Close" / "বন্ধ" buttons inside a modal footer or header
      var b = e.target.closest && e.target.closest('.modal button, .modal a');
      if (b && /^\s*(close|বন্ধ|×|x|✕)\s*$/i.test(b.textContent || '')) btn = b;
    }
    if (!btn) return;
    var modal = btn.closest('.modal, [role="dialog"]');
    if (!modal) return;
    setTimeout(function () { if (isShown(modal) && modal.classList.contains('show') || modal.style.display === 'block') forceHide(modal); }, 400);
  }, true);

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


  /* ---------- Copy buttons (clipboard) ---------- */
  try {
    var appCopy = function (t) { A.copyText(String(t == null ? '' : t)); return Promise.resolve(); };
    if (!navigator.clipboard) {
      Object.defineProperty(navigator, 'clipboard', { value: { writeText: appCopy }, configurable: true });
    } else {
      var orig = navigator.clipboard.writeText && navigator.clipboard.writeText.bind(navigator.clipboard);
      navigator.clipboard.writeText = function (t) {
        A.copyText(String(t == null ? '' : t));
        return orig ? orig(t).catch(function () {}) : Promise.resolve();
      };
    }
    var origExec = document.execCommand.bind(document);
    document.execCommand = function (cmd) {
      if (String(cmd).toLowerCase() === 'copy') {
        var sel = '';
        var ae = document.activeElement;
        if (ae && (ae.tagName === 'INPUT' || ae.tagName === 'TEXTAREA')) {
          sel = ae.value.substring(ae.selectionStart || 0, ae.selectionEnd || ae.value.length);
        }
        if (!sel && window.getSelection) sel = String(window.getSelection());
        if (sel) A.copyText(sel);
      }
      return origExec.apply(document, arguments);
    };
  } catch (e) {}

  /* ---------- Contact picker ---------- */
  var PHONE_RE = /(mobile|phone|msisdn|মোবাইল|ফোন)/i;
  var NOT_PHONE_RE = /(amount|taka|tk|price|balance|টাকা|পরিমাণ|pin|pass|otp|code|search|nid|account|trx|transaction)/i;

  function noContactsHere(el) {
    var path = location.pathname.replace(/\/+$/, '');
    if (path === '' || /login|register|add-agent|support-chat/i.test(path)) return true;   // login / sign-up pages
    var f = el.form || (el.closest && el.closest('form'));
    return !!(f && f.querySelector('input[type=password]'));                   // forms with PIN/password
  }

  function isPhoneInput(el) {
    if (!el || el.tagName !== 'INPUT') return false;
    if (noContactsHere(el)) return false;
    var t = (el.type || 'text').toLowerCase();
    if (t === 'tel') return true;
    if (t !== 'text' && t !== 'number' && t !== 'search') return false;
    var s = [el.name, el.id, el.placeholder, el.getAttribute('aria-label') || '',
             el.getAttribute('v-model') || ''].join(' ');
    return PHONE_RE.test(s) && !NOT_PHONE_RE.test(s);
  }

  function css() {
    if (document.getElementById('mb-contact-css')) return;
    var st = document.createElement('style');
    st.id = 'mb-contact-css';
    st.textContent =
      '.mb-cbtn{display:inline-flex;vertical-align:middle;margin-left:8px;width:42px;height:42px;border:0;' +
      'border-radius:8px;background:#3B5BCC;align-items:center;justify-content:center;padding:0;cursor:pointer;' +
      'box-shadow:0 1px 3px rgba(0,0,0,.2)}' +
      '.mb-cbtn:active{opacity:.8}' +
      '.mb-cbtn svg{width:22px;height:22px;fill:none;stroke:#fff;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}' +
      '.mb-cfield{display:inline-block!important;vertical-align:middle;width:calc(100% - 54px)!important}' +
      '#mb-cmodal{position:fixed;inset:0;z-index:2147483646;background:rgba(0,0,0,.5);' +
      'display:flex;align-items:center;justify-content:center;font-family:system-ui,sans-serif}' +
      '#mb-cmodal .mb-card{background:#fff!important;width:88%;max-width:420px;max-height:80vh;border-radius:18px;' +
      'display:flex;flex-direction:column;overflow:hidden;box-shadow:0 10px 40px rgba(0,0,0,.35)}' +
      '#mb-cmodal .mb-hd{background:#fff!important;color:#222!important;display:flex;align-items:center;justify-content:space-between;padding:16px 18px 8px}' +
      '#mb-cmodal .mb-hd b{font-size:19px;color:#222}' +
      '#mb-cmodal .mb-x{border:0;background:none;font-size:26px;color:#3B5BCC;line-height:1}' +
      '#mb-cmodal input{margin:4px 16px 10px;padding:11px 14px;border:1px solid #ddd;border-radius:10px;font-size:15px;outline:none}' +
      '#mb-cmodal input:focus{border-color:#3B5BCC}' +
      '#mb-cmodal .mb-ls{overflow-y:auto;padding:0 6px 10px}' +
      '#mb-cmodal .mb-it{padding:11px 12px;border-bottom:1px solid #f1f1f1}' +
      '#mb-cmodal .mb-it:active{background:#eef1fb}' +
      '#mb-cmodal .mb-nm{font-weight:600;font-size:15px;color:#222}' +
      '#mb-cmodal .mb-ph{font-size:13px;color:#777;margin-top:2px}' +
      '#mb-cmodal .mb-msg{padding:24px;text-align:center;color:#777}';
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
    var box = document.querySelector('#mb-cmodal .mb-ls');
    if (!box) return;
    if (list === null) { box.innerHTML = '<div class="mb-msg">Loading contacts…</div>'; return; }
    q = (q || '').toLowerCase().replace(/\s|-/g, '');
    var out = [], n = 0;
    for (var i = 0; i < list.length && n < 400; i++) {
      var c = list[i];
      var key = (c.name + c.phone).toLowerCase().replace(/\s|-/g, '');
      if (q && key.indexOf(q) === -1 && normalize(c.phone).indexOf(q) === -1) continue;
      out.push('<div class="mb-it" data-p="' + esc(c.phone) + '"><div class="mb-nm">' + esc(c.name || c.phone) +
               '</div><div class="mb-ph">' + esc(c.phone) + '</div></div>');
      n++;
    }
    box.innerHTML = out.length ? out.join('') : '<div class="mb-msg">No contacts found</div>';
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
    m.innerHTML = '<div class="mb-card"><div class="mb-hd"><b>Select Contact</b><button class="mb-x">&times;</button></div>' +
      '<input type="search" placeholder="Search name or phone number"><div class="mb-ls"></div></div>';
    document.body.appendChild(m);
    m.addEventListener('click', function (e) { if (e.target === m) closeModal(); });
    m.querySelector('.mb-x').onclick = closeModal;
    var search = m.querySelector('input');
    search.addEventListener('input', function () { render(contacts || [], search.value); });
    m.querySelector('.mb-ls').addEventListener('click', function (e) {
      var it = e.target.closest('.mb-it');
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
      var b = document.querySelector('#mb-cmodal .mb-ls');
      if (b) b.innerHTML = '<div class="mb-msg">Contacts permission is off.<br>Allow it in Settings &gt; Apps &gt; Mothers BD &gt; Permissions.</div>';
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

  var ICON = '<svg viewBox="0 0 24 24"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.6-7 8-7s8 3 8 7"/></svg>';

  function place(input, btn) {
    if (!input.isConnected || !btn.isConnected) return;
    var visible = input.offsetParent !== null && input.offsetWidth > 0;
    var want = visible ? 'inline-flex' : 'none';
    if (btn.style.display !== want) btn.style.display = want;
  }

  var tracked = [];
  function attach(input) {
    if (input.__mbContact) return;
    input.__mbContact = true;
    css();
    if (!input.parentNode) return;
    input.classList.add('mb-cfield');
    var btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'mb-cbtn';
    btn.setAttribute('aria-label', 'Select contact');
    btn.innerHTML = ICON;
    btn.addEventListener('click', function (e) {
      e.preventDefault(); e.stopPropagation();
      openModal(input);
    });
    input.insertAdjacentElement('afterend', btn);
    tracked.push([input, btn]);
    place(input, btn);
  }

  function scan() {
    var ins = document.querySelectorAll('input');
    for (var i = 0; i < ins.length; i++) if (isPhoneInput(ins[i])) attach(ins[i]);
    for (var j = tracked.length - 1; j >= 0; j--) {
      var t = tracked[j];
      if (!t[0].isConnected || !isPhoneInput(t[0])) {
        if (t[1].isConnected) t[1].remove();
        t[0].classList.remove('mb-cfield');
        t[0].__mbContact = false;
        tracked.splice(j, 1);
      }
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
