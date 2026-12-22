// PortfolioMind widget. Load once with a deferred classic <script> tag.
(() => {
  'use strict';
  const script = document.currentScript;
  if (!script || document.getElementById('portfoliomind-widget')) return;
  const cfg = script.dataset;
  const api = new URL(cfg.api || '/api/conversations', script.src);
  const endpoint = api.href.replace(/\/$/, '');
  const owner = cfg.owner || 'the portfolio owner';
  const host = document.createElement('div');
  host.id = 'portfoliomind-widget';
  document.body.append(host);
  const root = host.attachShadow({mode:'open'});
  const arrow = '<svg viewBox="0 0 24 24"><path d="M6 18 18 6M6 6h12v12"/></svg>';
  const mark = '<svg viewBox="0 0 40 40" aria-hidden="true"><path d="M20 3v6"/><circle cx="20" cy="3" r="2" fill="currentColor"/><rect x="4" y="10" width="32" height="25" rx="10" fill="currentColor" stroke="none"/><path d="M14 19v4m12-4v4m-10 5q4 3 8 0" stroke="var(--blue)" stroke-width="3"/></svg>';
  // Only fixed markup here. All messages, settings and source names use textContent.
  root.innerHTML = `
  <style>
    :host{all:initial;--blue:#4445da;--ink:#1a203c;--surface:#fff;--muted:#555b73;--soft:#f2f3fa;--line:#dfe1f3;--link:#393bbb;--error:#a33222;font:15px/1.5 system-ui,sans-serif;color:var(--ink);position:fixed;right:max(22px,env(safe-area-inset-right));bottom:max(22px,env(safe-area-inset-bottom));z-index:2147483000;color-scheme:light}
    :host([data-theme=dark]){color-scheme:dark;--blue:#5755d8;--ink:#f5f6ff;--surface:#171929;--muted:#bdc0d9;--soft:#282c44;--line:#424765;--link:#bcbfff;--error:#ffab9c}
    *{box-sizing:border-box} [hidden]{display:none!important}
    button,textarea{font:inherit;color:inherit} button{border:0;padding:0;background:none;cursor:pointer;display:inline-flex;align-items:center;justify-content:center;gap:9px;transition:background .15s}
    button:disabled{opacity:.48;cursor:default}button:focus-visible{outline:3px solid #df8d17;outline-offset:2px}
    svg{width:19px;height:19px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round;flex:none}
    #launch{border-radius:40px;color:var(--on-accent,white);background:var(--blue);padding:12px 21px;font-weight:650;box-shadow:0 8px 30px #27238638}
    #launch svg{width:28px;height:28px}#launch:hover,#send:hover:enabled{outline:2px solid var(--link);outline-offset:2px}
    section{background:var(--surface);border:1px solid var(--line);border-radius:24px;overflow:hidden;width:min(402px,calc(100vw - 44px));height:min(630px,calc(100vh - 44px));height:min(630px,calc(100dvh - 44px));display:flex;flex-direction:column;box-shadow:0 18px 70px #1a194625,0 3px 10px #1a194609}
    header{padding:17px 14px 17px 19px;display:flex;gap:9px;align-items:center;border-bottom:1px solid var(--line)}
    .avatar{display:grid;place-items:center;width:43px;height:43px;border-radius:15px;background:var(--blue);color:var(--on-accent,white);flex:none}
    .avatar svg{width:31px;height:31px}
    .identity{flex:1;min-width:0;margin-left:2px}.identity strong{font-size:16px;display:block;white-space:nowrap;text-overflow:ellipsis;overflow:hidden}
    small{font-size:12px;color:var(--muted);display:block}header button{width:40px;height:40px;border-radius:10px;color:var(--muted)}header button:hover{background:var(--soft)}
    main{flex:1;min-height:0;overflow:auto;overscroll-behavior:contain;padding:22px 19px;scrollbar-width:thin}
    .bubble{width:fit-content;max-width:94%;padding:12px 15px;border-radius:16px 16px 16px 4px;background:var(--soft);white-space:pre-wrap;overflow-wrap:anywhere;font-size:14px;line-height:1.6;margin:0 0 14px}
    .user{margin-left:auto;color:var(--on-accent,white);background:var(--blue);border-radius:16px 16px 4px 16px}
    #suggest{display:grid;gap:9px;margin-top:25px}#suggest small{font-weight:600;margin-bottom:2px}
    #suggest button{font-size:13px;text-align:left;justify-content:space-between;padding:11px 13px;border:1px solid var(--line);border-radius:13px;color:var(--link);font-weight:550;overflow-wrap:anywhere}
    #suggest button:hover{background:var(--soft)}#suggest svg{width:16px}
    .source{font-size:12px;color:var(--muted);overflow-wrap:anywhere;margin:-7px 0 16px 3px}
    #notice{font-size:13px;color:var(--muted);padding:4px 0}#notice.error{color:var(--error)}
    #ready{color:var(--link);font-weight:650;margin-bottom:8px}
    footer{padding:10px 16px 13px}form{display:flex;align-items:flex-end;gap:8px;border-radius:18px;border:1px solid var(--line);padding:9px;background:var(--surface)}
    form:focus-within{border-color:var(--link);box-shadow:0 0 0 3px #4445da12}
    textarea{width:100%;height:38px;resize:none;max-height:104px;line-height:22px;font-size:16px;padding:8px 5px;outline:0;border:0;background:transparent}
    textarea::placeholder{color:var(--muted);font-size:14px}
    #send{border-radius:12px;background:var(--blue);color:var(--on-accent,white);width:38px;height:38px;flex:none}
    footer small{text-align:center;margin-top:10px;font-size:11px}
    @media(max-width:530px){:host{right:10px;bottom:max(10px,env(safe-area-inset-bottom))}section{width:calc(100vw - 20px);height:calc(100dvh - 22px - env(safe-area-inset-bottom));border-radius:19px}header{padding:13px;gap:5px}}
    @media(max-height:460px){header{padding:5px 12px}footer{padding:3px 10px 5px}footer small{margin-top:3px}main{padding:10px}textarea{max-height:60px}}
  </style>
  <button id="launch" aria-controls="panel" aria-expanded="false"></button>
  <section id="panel" role="dialog" aria-labelledby="title" hidden>
    <header>
      <span class="avatar"></span>
      <div class="identity"><strong id="title"></strong><small>AI portfolio assistant</small></div>
      <button id="clear" title="Delete conversation" aria-label="Delete conversation" disabled>
        <svg viewBox="0 0 24 24"><path d="M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7"/></svg>
      </button>
      <button id="close" title="Close" aria-label="Close chat"><svg viewBox="0 0 24 24"><path d="M6 6l12 12M18 6 6 18"/></svg></button>
    </header>
    <main tabindex="0" aria-label="Conversation">
      <small id="ready" hidden></small>
      <div class="bubble" id="hello"></div>
      <div id="suggest"><small>Try a question</small></div>
      <div id="log" role="log" aria-live="polite"></div>
      <div id="notice" role="status"></div>
    </main>
    <footer>
      <form><textarea rows="1" maxlength="2000" aria-label="Message" placeholder="Ask a question..."></textarea>
        <button id="send" aria-label="Send message" disabled><svg viewBox="0 0 24 24"><path d="M12 20V4m-7 7 7-7 7 7" stroke-width="2.2"/></svg></button>
      </form>
      <small>Chats are stored and sent to Gemini. Avoid sensitive details. Check AI answers.</small>
    </footer>
  </section>`;
  const el = sel => root.querySelector(sel);
  const input = el('textarea'), log = el('#log'), panel = el('#panel'), launch = el('#launch');
  el('.avatar').innerHTML = mark;
  launch.innerHTML = mark;
  launch.append(cfg.label || 'Ask AI');
  let ready = '';
  if (location.pathname === '/portfoliomind/ask.html') {
    try {
      const key = 'portfoliomind:publish';
      const receipt = JSON.parse(sessionStorage.getItem(key));
      sessionStorage.removeItem(key);
      const age = Date.now() - receipt?.at;
      if (age >= 0 && age < 60000 && ['INSERTED','UPDATED','SKIPPED'].includes(receipt.result)) {
        ready = receipt.result === 'SKIPPED'
          ? 'Profile up to date'
          : 'Profile published';
      }
    } catch { /* Use the normal welcome if tab storage is unavailable. */ }
  }
  el('#ready').hidden = !ready;
  el('#ready').textContent = ready;
  const dark = matchMedia('(prefers-color-scheme: dark)');
  let theme;
  function applyTheme() {
    host.dataset.theme = theme === 'auto' ? (dark.matches ? 'dark' : 'light') : theme;
  }
  function configure(settings = {}) {
    const title = cfg.title || settings.name || 'Portfolio assistant';
    el('#title').textContent = title;
    el('#title').title = title;
    el('#hello').textContent = cfg.welcome || settings.welcome ||
      'Hi! I can answer questions about ' + owner + ' using the portfolio. What would you like to know?';
    theme = [cfg.theme,settings.theme,'light'].find(v => ['light','dark','auto'].includes(v));
    const accent = [cfg.accent, settings.color].find(v => typeof v === 'string' && /^#[0-9a-f]{6}$/i.test(v));
    if (accent) {
      // Choose the higher-contrast foreground for any user-selected sRGB color.
      const [r,g,b] = [1,3,5].map(i => {
        const x = parseInt(accent.slice(i,i+2),16) / 255;
        return x <= .04045 ? x/12.92 : ((x+.055)/1.055) ** 2.4;
      });
      host.style.setProperty('--blue',accent);
      host.style.setProperty('--on-accent', .2126*r + .7152*g + .0722*b > .179 ? '#000' : '#fff');
    }
    applyTheme();
  }
  async function loadSettings() {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 5000);
    try {
      const response = await fetch(new URL('/api/widget/config',api), {
        credentials:'omit', cache:'no-store', redirect:'error', referrerPolicy:'no-referrer', signal:controller.signal
      });
      if (response.ok) configure(await response.json());
    } catch { /* Keep local defaults for older deployments and temporary outages. */ }
    finally { clearTimeout(timer); }
  }
  dark.addEventListener('change',applyTheme);
  configure();
  loadSettings();
  let session = null, busy = false;
  const storageKey = 'portfoliomind:' + endpoint + ':' + owner;
  function remember(value) {
    session = value;
    try {
      if (value) sessionStorage.setItem(storageKey, JSON.stringify(value));
      else sessionStorage.removeItem(storageKey);
    } catch { /* Private browsing may restrict storage. Keep the in-memory session. */ }
  }
  function valid(s) {
    return /^[a-f0-9-]{36}$/i.test(s?.conversationId) && /^pm_[a-f0-9]{64}$/.test(s?.ownerToken);
  }
  function resize() {
    input.style.height = '38px';
    input.style.height = Math.min(104,input.scrollHeight) + 'px';
    el('#send').disabled = busy || !input.value.trim();
  }
  function lock(value) {
    busy = value;
    input.readOnly = value;
    el('#clear').disabled = value || !session;
    el('#suggest').hidden = value || !!log.childElementCount;
    resize();
  }
  function status(text = '', error = false) {
    el('#notice').textContent = text;
    el('#notice').classList.toggle('error',error);
    el('main').scrollTop = el('main').scrollHeight;
  }
  function bubble(text,user = false) {
    const item = document.createElement('div');
    item.className = user ? 'bubble user' : 'bubble';
    if (user || typeof text !== 'string') {
      item.textContent = text;
    } else {
      const lines = text.replace(/^[ \t]*[-*][ \t]+/gm, '• ');
      for (const part of lines.split(/(\*\*[^*\n]+\*\*)/g)) {
        if (part.length > 4 && part.startsWith('**') && part.endsWith('**')) {
          const strong = document.createElement('strong');
          strong.textContent = part.slice(2, -2);
          item.append(strong);
        } else {
          item.append(part);
        }
      }
    }
    log.append(item);
    return item;
  }
  function reset() {
    remember(null);
    log.replaceChildren();
    input.value = '';
  }
  async function request(method, route, message) {
    const headers = {};
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), message ? 65000 : 12000);
    try {
      if (route !== null) headers['X-Conversation-Token'] = session.ownerToken;
      if (message) headers['Content-Type'] = 'application/json';
      const url = endpoint + (route === null ? '' : '/' + session.conversationId + route);
      const res = await fetch(url, {method, headers, credentials:'omit', cache:'no-store', redirect:'error', referrerPolicy:'no-referrer',
        signal:controller.signal, body:message ? JSON.stringify({message}) : undefined});
      if (!res.ok) throw Object.assign(new Error('Request failed'),{status:res.status});
      return res.status === 204 ? null : await res.json();
    } finally { clearTimeout(timer); }
  }
  async function restore() {
    lock(true);
    status('Loading recent messages...');
    try {
      const history = await request('GET','/messages');
      for (const m of history) bubble(m.content,m.role === 'USER');
      status();
    } catch (e) {
      if (e.status === 404) reset();
      status(e.status === 404 ? 'Your previous chat expired.' : 'Could not load recent messages.',true);
    } finally { lock(false); }
  }
  async function send() {
    const question = input.value.trim();
    if (busy || !question) return;
    input.value = '';
    lock(true);
    const pending = bubble(question,true);
    status('Looking through the portfolio...');
    try {
      if (!session) {
        const created = await request('POST',null);
        if (!valid(created)) throw new Error('Invalid session');
        remember(created);
      }
      const answer = await request('POST','/chat',question);
      if (!answer?.reply) throw new Error('Empty response');
      bubble(answer.reply);
      const names = [...new Set((answer.sources || []).map(s => String(s.source || '').split(/[\\/]/).pop()).filter(Boolean))];
      if (names.length) {
        const cite = document.createElement('div');
        cite.className = 'source';
        cite.textContent = 'Retrieved from · ' + names.join(', ');
        log.append(cite);
      }
      status();
    } catch (e) {
      pending.remove();
      let hint = 'Could not send. Check your connection and try again.';
      if (e.status === 404 && session) { reset(); hint = 'Chat expired. Send again to start a new chat.'; }
      else if (e.status === 404) hint = 'Conversation API unavailable. Check the server and memory settings.';
      else if (e.name === 'AbortError') hint = 'Request timed out. Reload to check history before retrying.';
      else if (e.status === 429) hint = 'Too many requests. Wait a moment and try again.';
      else if (e.status >= 500) hint = 'The assistant is temporarily unavailable. Please try again.';
      input.value = question;
      status(hint,true);
    } finally { lock(false); }
  }
  el('#clear').onclick = async () => {
    if (!session || busy || !confirm('Delete this conversation and its messages?')) return;
    lock(true);
    try { await request('DELETE',''); reset(); status('Conversation deleted.'); }
    catch (e) {
      if (e.status === 404) { reset(); status('Conversation no longer exists.'); }
      else status('Could not delete. Please retry.',true);
    } finally { lock(false); }
  };
  function openPanel(show) {
    launch.hidden = show;
    panel.hidden = !show;
    launch.setAttribute('aria-expanded',String(show));
    if (!show) launch.focus();
    else {
      el('main').scrollTop = log.childElementCount ? el('main').scrollHeight : 0;
      if (matchMedia('(pointer:fine)').matches) input.focus({preventScroll:true});
      else el('#close').focus({preventScroll:true});
    }
  }
  const questions = cfg.questions ? cfg.questions.split('|') : [
    'What are the technical skills of ' + owner + '?',
    'What projects has ' + owner + ' developed?',
    'What experience does ' + owner + ' have?'
  ];
  for (const q of questions) {
    const button = document.createElement('button');
    button.textContent = q;
    button.insertAdjacentHTML('beforeend',arrow);
    button.onclick = () => { input.value = q; send(); input.focus(); };
    el('#suggest').append(button);
  }
  launch.onclick = () => openPanel(true);
  el('#close').onclick = () => openPanel(false);
  root.addEventListener('keydown',e => { if (e.key === 'Escape') openPanel(false); });
  input.oninput = resize;
  input.onkeydown = e => {
    if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) { e.preventDefault(); send(); }
  };
  el('form').onsubmit = e => { e.preventDefault(); send(); };
  try {
    // Start the owner preview fresh. Existing server-side conversations are untouched.
    if (ready) sessionStorage.removeItem(storageKey);
    const saved = JSON.parse(sessionStorage.getItem(storageKey));
    if (valid(saved)) session = saved;
  } catch { /* Start fresh. */ }
  if (session) restore();
  if (cfg.open === 'true') openPanel(true);
})();
