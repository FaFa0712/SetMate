// =====================================================================
// SETMATE: a gym social app prototype (plain HTML, CSS and JavaScript)
// =====================================================================

// ---- Helpers and app state ----
const $ = (s) => document.querySelector(s);
const esc = (s) =>
  String(s).replace(
    /[&<>"']/g,
    (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c],
  );
const EM = ['💪', '🔥', '👏'];
const PARTS = ['Lower back', 'Knees', 'Shoulders', 'Wrists', 'Neck', 'Elbows', 'Hips', 'Ankles'];
const MEAS = [
  ['height', 'Height', 'cm'],
  ['weight', 'Weight', 'kg'],
  ['chest', 'Chest', 'cm'],
  ['waist', 'Waist', 'cm'],
  ['arms', 'Arms', 'cm'],
  ['thighs', 'Thighs', 'cm'],
];
const blankMe = () => ({
  name: '',
  handle: '',
  bio: '',
  yrs: '',
  mo: '',
  m: {},
  sup: [],
  fol: [],
  pro: 0,
  bud: [],
  min: 3,
  chk: {},
  rp: {},
  ch: {},
  pr: [],
  cal: {},
  chDone: '',
});
let me = blankMe(),
  mine = [],
  tab = 'feed',
  ft = 'all',
  qv = '',
  user = null;

// ---- Saving: everything goes to Firebase through window.DB (firebase.js) ----
// Saves are bundled: many quick edits become one write after 600 ms
let saveT = null;
const save = () => {
  clearTimeout(saveT);
  saveT = setTimeout(flush, 600);
};
function flush() {
  clearTimeout(saveT);
  saveT = null;
  if (!user) return Promise.resolve();
  syncPublic();
  return DB.saveProfile(me, mine).catch((e) => toast('Not saved: ' + e.message));
}
// Firestore keeps unsent changes on the device and sends them when it can
addEventListener('pagehide', () => saveT && flush());
// ---- Shared feed: real posts from everyone, loaded from Firebase ----
let posts = [],
  feedAt = 0, // when the feed was last loaded
  feedLast = null, // where the next page starts
  feedMore = false,
  feedBusy = false,
  myPosts = null; // your own posts, for the profile
const COLORS = ['#8B5CF6', '#2F855A', '#E0527A', '#3B82C4', '#E08A1E', '#1F9D8A', '#7C3AED'];
const colorFor = (id) => COLORS[[...String(id)].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 7) % COLORS.length];
const author = () => ({ n: (me.name || '').trim() || '@' + user.username, u: user.username, c: colorFor(user.id) });
// "5m", "3h", "Yesterday", "3 days ago"
function since(ms) {
  const m = Math.floor((Date.now() - ms) / 60000);
  if (m < 1) return 'Just now';
  if (m < 60) return m + 'm';
  const h = Math.floor(m / 60);
  if (h < 24) return h + 'h';
  const d = Math.floor(h / 24);
  if (d === 1) return 'Yesterday';
  if (d < 7) return d + ' days ago';
  return new Date(ms).toLocaleDateString(undefined, { day: 'numeric', month: 'short' });
}
// Firestore post -> what the post card draws. r = other people's reaction counts.
function toPost(d) {
  const rx = d.rx || {},
    r = {};
  Object.entries(rx).forEach(([u, l]) => u !== user.id && (l || []).forEach((e) => (r[e] = (r[e] || 0) + 1)));
  return {
    id: d.id,
    uid: d.uid,
    own: d.uid === user.id,
    at: d.at,
    u: { n: d.author.n, h: d.author.u, c: d.author.c },
    title: d.title,
    ex: d.ex || [],
    good: d.good || '',
    avoid: d.avoid || [],
    r,
    mine: [...(rx[user.id] || [])],
    c: null, // comments load when the thread is opened
    cc: d.cc || 0,
  };
}
async function loadFeed(more) {
  if (feedBusy) return;
  feedBusy = true;
  try {
    const page = await DB.feed(more ? feedLast : null);
    const list = page.list.map(toPost);
    posts = more ? [...posts, ...list.filter((p) => !posts.some((x) => x.id === p.id))] : list;
    feedLast = page.last;
    feedMore = page.more;
    feedAt = Date.now();
  } catch (e) {
    toast(e.message);
  } finally {
    feedBusy = false;
  }
  if (tab === 'feed' && $('#fd')) fd();
}
// Loads a saved account into the app
function applyState(s) {
  me = Object.assign(blankMe(), (s && s.me) || {});
  // posts saved in the profile by older versions (moved to the feed on log in)
  mine = (s && s.posts) || [];
  // follows are usernames now; drop names from the old sample people
  me.fol = (me.fol || []).filter((n) => /^[a-zA-Z0-9_.]{3,24}$/.test(n));
  posts = [];
  feedAt = 0;
  myPosts = null;
}
const open = new Set();
const toast = (m) => {
  const d = document.createElement('div');
  d.className = 'toast';
  d.textContent = m;
  document.body.appendChild(d);
  setTimeout(() => d.remove(), 2200);
};
const avatar = (u) => `<span class="av" style="background:${u.c}">${esc(u.n[0] || 'Y')}</span>`;
const me_u = () => ({ n: me.name || 'You', c: '#8B5CF6' });

// ---- Motivational quotes, shown in a few places around the app ----
// Each spot ("slot") gets its own quote, picked at random once per visit,
// so a quote doesn't jump around every time the screen redraws.
const QUOTES = [
  'Strong is built one rep at a time.',
  'You don’t have to be extreme. Just consistent.',
  'The hardest lift of the day is getting out the door.',
  'Progress, not perfection.',
  'Your only competition is who you were yesterday.',
  'Small steps every day add up to big results.',
  'Show up, especially on the days you don’t feel like it.',
  'Motivation starts it. Habit keeps it going.',
  'Earn your rest day.',
  'The weight doesn’t get lighter. You get stronger.',
  'Make your future self proud.',
  'Consistency beats intensity.',
  'Hard sessions build quiet confidence.',
  'Don’t wish for it. Train for it.',
  'Bad days make good stories. Train anyway.',
  'Good form first. Heavy weights later.',
  'Every session is a promise you kept to yourself.',
  'The bar doesn’t care about excuses.',
  'Slow progress is still progress.',
  'Discipline is doing it when nobody is watching.',
];
const FOOD_QUOTES = [
  'Fuel the body, train the mind.',
  'Eat well, lift well, sleep well. Repeat.',
  'You can’t out-train a bad diet.',
  'Abs are built in the gym and revealed in the kitchen.',
  'Food is fuel. Choose premium.',
  'Protein first, excuses never.',
];
const shuffled = (l) => {
  const a = [...l];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
};
const qDeck = { gen: shuffled(QUOTES), food: shuffled(FOOD_QUOTES) },
  qNext = { gen: 0, food: 0 },
  qSlot = new Map();
function quoteText(slot, pool = 'gen', fresh) {
  if (fresh || !qSlot.has(slot)) {
    const d = qDeck[pool];
    qSlot.set(slot, d[qNext[pool]++ % d.length]);
  }
  return qSlot.get(slot);
}
// big = card with a label and "Another one"; otherwise a slim line
function quoteHTML(slot, pool, big) {
  const t = esc(quoteText(slot, pool));
  return big
    ? `<figure class="quote" id="q-${slot}"><div class="qm" aria-hidden="true">“</div><p>${t}</p><div class="qf"><small>${pool === 'food' ? 'Fuel up' : 'Daily push'}</small><button data-a="q-next" data-s="${slot}" data-p="${pool || 'gen'}">Another one ↻</button></div></figure>`
    : `<figure class="quote slim"><div class="qm" aria-hidden="true">“</div><p>${t}</p></figure>`;
}
document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-a="q-next"]');
  if (!b) return;
  quoteText(b.dataset.s, b.dataset.p, true);
  $('#q-' + b.dataset.s).outerHTML = quoteHTML(b.dataset.s, b.dataset.p, true);
});

// ---- Line icons used on post cards ----
const ICON = {
  strong:
    '<svg viewBox="0 0 24 24"><path d="M6.5 6.5v11M17.5 6.5v11M3.5 9v6M20.5 9v6M6.5 12h11"/></svg>',
  fire: '<svg viewBox="0 0 24 24"><path d="M12 3c.8 3.2 4.5 5 4.5 9.5a4.5 4.5 0 0 1-9 0c0-2 .9-3.4 2.1-4.4.1 1.8 1 2.9 2.2 3.3-.5-3 0-5.8.2-8.4z"/></svg>',
  star: '<svg viewBox="0 0 24 24"><path d="M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.8z"/></svg>',
  chat: '<svg viewBox="0 0 24 24"><path d="M20 12a8 8 0 0 1-11.6 7.1L4 20l1-4.1A8 8 0 1 1 20 12z"/></svg>',
  send: '<svg viewBox="0 0 24 24"><path d="M21 3L10 14M21 3l-7 18-4-7-7-4z"/></svg>',
  search: '<svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>',
  play: '<svg viewBox="0 0 10 10"><path d="M2 1l7 4-7 4z"/></svg>',
  go: '<svg class="go" viewBox="0 0 24 24"><path d="M9 6l6 6-6 6"/></svg>',
};
const RX = { '💪': ['strong', 'Strong'], '🔥': ['fire', 'Fire'], '👏': ['star', 'Respect'] };

// ---- Feed: how one workout post is drawn ----
function postHTML(p) {
  const cnt = (e) => (p.r[e] || 0) + (p.mine.includes(e) ? 1 : 0);
  // "Bench press 4×8" -> name "Bench press" and "4×8"
  const parts = (x) => {
    const m = /\s+(\d+\s*[×x]\s*\S+)\s*$/i.exec(x);
    return m ? [x.slice(0, m.index), m[1].replace(/\s*[×x]\s*/i, '×')] : [x, ''];
  };
  const sets = p.ex.reduce((t, x) => t + (parseInt(parts(x)[1], 10) || 3), 0),
    mins = Math.max(10, Math.round((sets * 2.5) / 5) * 5);
  return `<article class="card post">
  <div class="who"><span class="avr" style="--c:${p.u.c}">${avatar(p.u)}</span><div><b>${esc(p.u.n)}</b><small>${esc(since(p.at))}<span class="dot">·</span>${p.ex.length} exercises<span class="dot">·</span>≈ ${mins} min</small></div>${p.own ? `<button class="x" data-a="delpost" data-id="${p.id}" aria-label="Delete this workout" title="Delete">×</button>` : fbtn(p.u.h)}</div>
  <h3 class="ptitle">${esc(p.title)}</h3>
  <ol class="exl">${p.ex
    .map((x, i) => {
      const [n, sr] = parts(x);
      return `<li><button class="exb2" data-a="ex" data-n="${esc(x)}" aria-label="How to do ${esc(n)}"><span class="no">${String(i + 1).padStart(2, '0')}</span><span class="nm">${esc(n)}</span>${sr ? `<span class="sr">${esc(sr)}</span>` : ''}${hasAnim(clean(x)) ? `<span class="pl" title="Has an animation">${ICON.play}</span>` : ''}${ICON.go}</button></li>`;
    })
    .join('')}</ol>
  <div class="good"><span class="lbl">Good for</span><p>${esc(p.good)}</p></div>
  ${p.avoid.length ? `<div class="inj"><span class="lbl">Go easy with</span>${p.avoid.map((a) => `<span class="chip">${esc(a)}</span>`).join('')}</div>` : ''}
  <div class="acts2">
    ${EM.map((e) => `<button class="rx ${p.mine.includes(e) ? 'on' : ''}" data-a="react" data-id="${p.id}" data-e="${e}" aria-pressed="${p.mine.includes(e)}" aria-label="${RX[e][1]}, ${cnt(e)}" title="${RX[e][1]}">${ICON[RX[e][0]]}${cnt(e)}</button>`).join('')}
    <button class="rx" data-a="thread" data-id="${p.id}" aria-label="Comments, ${p.cc}" title="Comments">${ICON.chat}${p.cc}</button>
    <button class="rx send" data-a="send" data-id="${p.id}">${ICON.send}<span>Send yours</span></button>
  </div>
  ${
    open.has(p.id)
      ? `<div class="thread">${!p.c ? '<p class="empty">Loading comments…</p>' : p.c.map((c) => `<div class="cm ${c.k ? 'wk' : ''}"><b>${esc(c.n)}</b><small class="when">${esc(since(c.at))}</small>${c.k ? '<span class="tag">Sent a workout</span>' : ''}<p>${esc(c.t)}</p></div>`).join('') || '<p class="empty">No comments yet. Say something nice.</p>'}
  <div class="row"><input id="ci-${p.id}" placeholder="Add a comment" maxlength="300"><button class="btn" data-a="comment" data-id="${p.id}">Send</button></div></div>`
      : ''
  }
  </article>`;
}

function gymSum() {
  const y = +me.yrs || 0,
    m = +me.mo || 0;
  return y || m
    ? `You’ve been training for ${y ? y + (y === 1 ? ' year' : ' years') : ''}${y && m ? ' and ' : ''}${m ? m + (m === 1 ? ' month' : ' months') : ''}.`
    : 'Set how long you’ve been training.';
}
function supHTML() {
  return me.sup.length
    ? me.sup
        .map(
          (s, i) =>
            `<span class="chip">${esc(s)}<button class="x" data-a="rmsup" data-i="${i}" aria-label="Remove ${esc(s)}">×</button></span>`,
        )
        .join('')
    : '<span class="empty">No supplements added yet.</span>';
}

// ---- Screens: draws the Feed, Buddies, Food or Profile tab ----
function render() {
  if (!user) {
    authView();
    return;
  }
  ['feed', 'bud', 'food', 'me'].forEach((t) => ($('#t-' + t).className = tab === t ? 'on' : ''));
  const m = $('#main');
  if (tab === 'bud') {
    budView();
    return;
  }
  if (tab === 'food') {
    foodView();
    return;
  }
  if (tab === 'feed') {
    // refresh when opened, at most once a minute
    if (!feedBusy && Date.now() - feedAt > 60000) loadFeed();
    if ($('#fd')) {
      fd();
      return;
    }
    const h = new Date().getHours(),
      hi = h < 5 ? 'Late night' : h < 12 ? 'Good morning' : h < 18 ? 'Good afternoon' : 'Good evening';
    m.innerHTML = `<div id="top"><section class="hello"><p class="kicker">${new Date().toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })}</p><h1>${hi},<br><span>${esc(me.name || '@' + user.username)}</span></h1></section>${quoteHTML('hero', 'gen', true)}</div><div class="search">${ICON.search}<input id="q" type="search" placeholder="Search workouts, exercises or people" aria-label="Search" value="${esc(qv)}"></div><div class="seg" id="seg"><button data-a="seg" data-s="all">Everyone</button><button data-a="seg" data-s="fol">Following</button></div><div id="fd"></div>`;
    fd();
    return;
  }
  if (meView === 'settings') {
    settingsView();
    return;
  }
  m.innerHTML = `<div class="hero"><button class="gear" data-a="settings" aria-label="Settings"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/></svg></button>${avatar(me_u())}
    <input class="nm" data-f="name" value="${esc(me.name)}" placeholder="Your name" maxlength="30" aria-label="Your name">
    <input data-f="handle" value="${esc(me.handle)}" placeholder="@username" maxlength="24" aria-label="Username" style="color:var(--mut)">
    <input data-f="bio" value="${esc(me.bio)}" placeholder="Add a short bio" maxlength="90" aria-label="Bio" style="color:var(--mut)"></div>
  ${quoteHTML('profile')}
  <h2>Time in the gym</h2>
  <div class="grid"><div class="fld"><label for="yrs">Years</label><input id="yrs" type="number" min="0" max="80" inputmode="numeric" data-f="yrs" value="${esc(me.yrs)}" placeholder="0"></div>
  <div class="fld"><label for="mo">Months</label><input id="mo" type="number" min="0" max="11" inputmode="numeric" data-f="mo" value="${esc(me.mo)}" placeholder="0"></div></div>
  <p class="sum" id="gs">${gymSum()}</p>
  <h2>Measurements</h2>
  <div class="grid">${MEAS.map(([k, l, u]) => `<div class="fld"><label for="m-${k}">${l}</label><div class="row" style="align-items:baseline"><input id="m-${k}" type="number" min="0" inputmode="decimal" data-m="${k}" value="${esc(me.m[k] || '')}" placeholder="0"><span>${u}</span></div></div>`).join('')}</div>
  <div class="row" style="align-items:center"><h2 style="flex:1">Personal records</h2><button class="fbtn" data-a="newpr">Add record</button></div>
  ${prHTML()}
  <h2>Supplements</h2>
  <div class="chips" id="sups" style="margin-bottom:10px">${supHTML()}</div>
  <div class="row"><input id="supin" placeholder="e.g. Creatine, whey protein" maxlength="40"><button class="btn" data-a="addsup">Add</button></div>
  <h2>Following</h2>
  <div class="chips">${me.fol.length ? me.fol.map((n) => `<span class="chip">@${esc(n)}<button class="x" data-a="follow" data-n="${esc(n)}" aria-label="Unfollow ${esc(n)}">×</button></span>`).join('') : '<span class="empty">You’re not following anyone yet.</span>'}</div>
  <h2>My workouts</h2>
  ${myPostsHTML()}`;
  if (!myPosts)
    DB.myPosts()
      .then((l) => {
        myPosts = l.map(toPost);
        if (tab === 'me' && meView === 'profile' && $('#myposts')) $('#myposts').outerHTML = myPostsHTML();
      })
      .catch(() => {});
}

// =====================================================================
// ACCOUNTS: log in / sign up screen
// =====================================================================
let authMode = 'login';
function authView() {
  document.body.classList.add('signed-out');
  const up = authMode === 'signup',
    out = sessionStorage.getItem('setmate-signed-out');
  sessionStorage.removeItem('setmate-signed-out');
  $('#main').innerHTML = `${out ? '<div class="info wr" style="margin-top:10px"><b>You were logged out</b>Your password was changed or your account was signed out on another device. Please log in again.</div>' : ''}<div class="brand"><span class="mark" aria-hidden="true">${$('header .mark').innerHTML}</span><h1>Setmate</h1><p>Train together. Eat smarter. Get stronger.</p></div><div class="auth">
    <h3>${up ? 'Create your account' : 'Welcome back'}</h3>
    <p class="hint" style="margin-top:0">${up ? 'Your workouts, records and food log are saved to your account.' : 'Log in to see your feed, buddies and food log.'}</p>
    <form id="authf" novalidate>
      <label for="au-e">Email</label>
      <input id="au-e" type="email" autocomplete="email" maxlength="120" required>
      ${up ? '<label for="au-u">Username</label><input id="au-u" autocomplete="username" maxlength="24" placeholder="e.g. maya_lifts" required>' : ''}
      <label for="au-p">Password</label>
      <input id="au-p" type="password" autocomplete="${up ? 'new-password' : 'current-password'}" minlength="8" required>
      ${up ? '<p class="hint">At least 8 characters. By signing up you agree to the <button type="button" class="link" data-a="terms">terms and conditions</button>.</p>' : ''}
      ${up ? '' : '<p class="hint" style="text-align:right;margin:8px 2px 0"><button type="button" class="link" data-a="forgot">Forgot password?</button></p>'}
      <p class="err" id="au-err" role="alert"></p>
      <button class="btn" style="width:100%;margin-top:6px" type="submit">${up ? 'Sign up' : 'Log in'}</button>
    </form>
    <p class="sum" style="text-align:center;margin-top:16px">${up ? 'Already have an account?' : 'New to Setmate?'} <button class="link" data-a="authmode">${up ? 'Log in' : 'Create an account'}</button></p>
  </div>${quoteHTML('auth')}`;
  $('#au-e').focus();
}
document.addEventListener('submit', async (e) => {
  if (e.target.id !== 'authf') return;
  e.preventDefault();
  const up = authMode === 'signup',
    btn = e.target.querySelector('button[type=submit]'),
    err = $('#au-err');
  err.textContent = '';
  btn.disabled = true;
  try {
    if (up) await DB.register($('#au-e').value, $('#au-u').value, $('#au-p').value);
    else await DB.login($('#au-e').value, $('#au-p').value);
    await loadAccount();
    toast(up ? 'Account created' : 'Logged in');
  } catch (x) {
    err.textContent = x.message;
    btn.disabled = false;
  }
});
// Forgot password: Firebase emails a reset link
document.addEventListener('click', async (e) => {
  if (!e.target.closest('[data-a="forgot"]')) return;
  const em = $('#au-e').value.trim(),
    err = $('#au-err');
  if (!em) {
    err.textContent = 'Enter your email above first';
    $('#au-e').focus();
    return;
  }
  try {
    await DB.resetPassword(em);
    err.textContent = '';
    toast('If that email has an account, a reset link is on its way');
  } catch (x) {
    err.textContent = x.message;
  }
});
async function loadAccount() {
  const d = await DB.load();
  if (!d.user.username) {
    setupView();
    return;
  }
  user = d.user;
  applyState(d.state);
  if (mine.length) {
    try {
      await DB.movePosts(mine, author());
      mine = [];
    } catch (e) {
      toast('Couldn’t move your old posts yet: ' + e.message);
    }
  }
  food = {};
  syncPublic();
  loadRequests();
  document.body.classList.remove('signed-out');
  tab = 'feed';
  render();
}
// ---- Finish setting up: for a sign-up that was interrupted (e.g. no signal) ----
function setupView() {
  document.body.classList.add('signed-out');
  $('#main').innerHTML = `<div class="brand"><span class="mark" aria-hidden="true">${$('header .mark').innerHTML}</span><h1>Almost there</h1><p>Your sign-up didn’t finish. Choose a username to start using Setmate.</p></div><div class="auth">
    <form id="setupf" novalidate>
      <label for="su-u">Username</label>
      <input id="su-u" autocomplete="username" maxlength="24" placeholder="e.g. maya_lifts" required>
      <p class="hint">3–24 letters, numbers, dots or underscores. This is how friends find you.</p>
      <p class="err" id="su-err" role="alert"></p>
      <button class="btn" style="width:100%;margin-top:6px" type="submit">Continue</button>
    </form>
    <p class="sum" style="text-align:center;margin-top:16px">Wrong account? <button class="link" data-a="logout">Log out</button></p>
  </div>`;
}
document.addEventListener('submit', async (e) => {
  if (e.target.id !== 'setupf') return;
  e.preventDefault();
  const btn = e.target.querySelector('button[type=submit]');
  $('#su-err').textContent = '';
  btn.disabled = true;
  try {
    await DB.finishSetup($('#su-u').value);
    await loadAccount();
    toast('You’re all set');
  } catch (x) {
    $('#su-err').textContent = x.message;
    btn.disabled = false;
  }
});

// ---- Delete account: asks for the password, then removes everything ----
function deleteSheet() {
  sheet(`<h3>Delete your account?</h3>
  <p class="hint" style="margin-top:0">This removes <b>@${esc(user.username)}</b>, your profile, workouts, records, check-ins and food log. It can’t be undone.</p>
  <label for="dp">Enter your password to confirm</label>
  <input id="dp" type="password" autocomplete="current-password">
  <p class="err" id="dp-err" role="alert"></p>
  <button class="btn danger" style="width:100%;margin-top:6px" data-a="delacct">Delete my account</button>
  <button class="pill" style="width:100%;margin-top:10px" data-a="close">Keep my account</button>`);
}
async function deleteAccount(b) {
  const pw = $('#dp').value;
  if (!pw) {
    $('#dp-err').textContent = 'Enter your password';
    return;
  }
  b.disabled = true;
  try {
    clearTimeout(saveT);
    saveT = null;
    leaving = true;
    await DB.deleteAccount(pw);
    user = null;
    location.reload();
  } catch (x) {
    leaving = false;
    $('#dp-err').textContent = x.message;
    b.disabled = false;
  }
}

// =====================================================================
// LIGHT / DARK MODE: "system" follows the device, or pick one yourself
// =====================================================================
const darkMQ = matchMedia('(prefers-color-scheme: dark)');
const themePref = () => localStorage.getItem('setmate-theme') || localStorage.getItem('gimmy-theme') || 'system';
function applyTheme() {
  const p = themePref(),
    root = document.documentElement,
    dark = p === 'dark' || (p === 'system' && darkMQ.matches);
  if (p === 'system') delete root.dataset.theme;
  else root.dataset.theme = p;
  root.classList.toggle('is-dark', dark);
  document.querySelector('meta[name=theme-color]').content = dark ? '#0B1320' : '#F6F4FF';
  const b = $('#themeb');
  b.setAttribute('aria-label', dark ? 'Switch to light mode' : 'Switch to dark mode');
  document
    .querySelectorAll('#themeseg button')
    .forEach((x) => x.classList.toggle('on', x.dataset.s === p));
}
function setTheme(p) {
  localStorage.removeItem('gimmy-theme'); // old name
  if (p === 'system') localStorage.removeItem('setmate-theme');
  else localStorage.setItem('setmate-theme', p);
  applyTheme();
}
darkMQ.addEventListener('change', applyTheme);
applyTheme();

let leaving = false; // true while you log out or delete your account yourself
async function logout() {
  if (saveT) await flush();
  leaving = true;
  await DB.logout().catch(() => {});
  location.reload();
}

function myPostsHTML() {
  return `<div id="myposts">${
    !myPosts
      ? '<p class="empty">Loading…</p>'
      : myPosts.length
        ? myPosts
            .map(
              (p) =>
                `<div class="mini row" style="align-items:center"><div style="flex:1"><b>${esc(p.title)}</b><br><small>${esc(since(p.at))} · ${p.ex.length} exercises · ${p.cc} comments</small></div><button class="x" data-a="delpost" data-id="${p.id}" aria-label="Delete ${esc(p.title)}">×</button></div>`,
            )
            .join('')
        : '<p class="empty">Workouts you post will show up here and in everyone’s feed.</p>'
  }</div>`;
}

// ---- Bottom sheets (popups) ----
// Each sheet adds a history entry, so the phone's back button closes it
// instead of leaving the app.
let skipPop = 0;
function sheet(html) {
  const old = document.querySelector('.scrim');
  if (old) old.remove();
  else history.pushState({ sheet: 1 }, '');
  const s = document.createElement('div');
  s.className = 'scrim';
  s.innerHTML = `<div class="sheet" role="dialog" aria-modal="true">${html}</div>`;
  s.addEventListener('click', (e) => {
    if (e.target === s) closeSheet();
  });
  document.body.appendChild(s);
  const f = s.querySelector('input,textarea');
  if (f && matchMedia('(pointer: fine)').matches) f.focus();
  return s;
}
function closeSheet() {
  const s = document.querySelector('.scrim');
  if (!s) return;
  s.remove();
  if (history.state && history.state.sheet) {
    skipPop++;
    history.back();
  }
}
addEventListener('popstate', () => {
  if (skipPop) {
    skipPop--;
    return;
  }
  const s = document.querySelector('.scrim');
  if (s) s.remove();
});

// ---- Form for posting a workout ----
function newPost() {
  npEx = [];
  sheet(`<h3>Post a workout</h3>
  <label for="np-t">Workout name</label><input id="np-t" placeholder="e.g. Pull day" maxlength="60">
  <label for="np-x">Exercises</label>
  <div id="np-list"></div>
  <div class="ac"><input id="np-x" role="combobox" aria-autocomplete="list" aria-expanded="false" aria-controls="np-sug" placeholder="Type to search, e.g. sq for squat" autocomplete="off" maxlength="60">
  <div id="np-sug" class="sug" role="listbox" aria-label="Exercise suggestions" hidden></div></div>
  <label for="np-g">What is it good for?</label><textarea id="np-g" rows="3" placeholder="Who is it for and what does it build?" maxlength="300"></textarea>
  <label>Go easy if you have an injury in</label>
  <div class="chips" id="np-a">${PARTS.map((p) => `<button type="button" class="chip sel" data-a="part" aria-pressed="false">${p}</button>`).join('')}</div>
  <p class="hint">Injury tags are friendly tips, not medical advice.</p>
  <button class="btn" style="width:100%" data-a="publish">Post workout</button>`);
}

// ---- Exercise picker for the workout form ----
// Type a letter or two and pick from the suggestions. Each exercise gets
// sets and reps; a name that isn't in the list can still be added.
const COMMON = [
  'Back squat', 'Front squat', 'Bulgarian split squat', 'Hack squat', 'Deadlift',
  'Sumo deadlift', 'Hip thrust', 'Glute bridge', 'Leg extension', 'Lying leg curl',
  'Seated leg curl', 'Hip abduction', 'Step-up', 'Box jump', 'Push-up', 'Dips',
  'Chest fly', 'Cable fly', 'Pec deck', 'Decline bench press', 'Dumbbell bench press',
  'Arnold press', 'Front raise', 'Reverse fly', 'Upright row', 'Shrugs', 'Barbell row',
  'Dumbbell row', 'T-bar row', 'Lat pulldown', 'Chin-up', 'Bicep curl', 'Hammer curl',
  'Preacher curl', 'Skull crushers', 'Overhead triceps extension', 'Cable kickback',
  'Kettlebell swing', 'Farmer’s walk', 'Russian twist', 'Crunches', 'Hanging leg raise',
  'Side plank', 'Mountain climbers', 'Burpees', 'Battle ropes', 'Rowing machine',
  'Treadmill running', 'Stationary bike', 'Stair climber', 'Jump rope',
];
let npEx = [],
  sugAt = -1;
const allExercises = () => {
  const m = new Map();
  [...exNames(), ...COMMON].forEach((n) => {
    const k = n.toLowerCase();
    if (!m.has(k)) m.set(k, n);
  });
  return [...m.values()];
};
const hasAnim = (n) => {
  const g = find(n);
  return media.has(slug(g ? g.n : n));
};
function suggest(q) {
  q = q.trim().toLowerCase();
  if (!q) return [];
  const rank = (n) => {
    const l = n.toLowerCase();
    return l.startsWith(q) ? 0 : l.split(/[\s-]+/).some((w) => w.startsWith(q)) ? 1 : l.includes(q) ? 2 : 9;
  };
  return allExercises()
    .map((n) => [n, rank(n)])
    .filter((x) => x[1] < 9)
    .sort((a, b) => a[1] - b[1] || a[0].localeCompare(b[0]))
    .slice(0, 6)
    .map((x) => x[0]);
}
function showSug() {
  const i = $('#np-x'),
    box = $('#np-sug'),
    q = i.value.trim(),
    l = suggest(q);
  sugAt = l.length ? 0 : -1;
  const mark = (n) => {
    const p = n.toLowerCase().indexOf(q.toLowerCase());
    return p < 0 ? esc(n) : esc(n.slice(0, p)) + '<mark>' + esc(n.slice(p, p + q.length)) + '</mark>' + esc(n.slice(p + q.length));
  };
  const typed = q && !l.some((n) => n.toLowerCase() === q.toLowerCase());
  box.innerHTML =
    l
      .map(
        (n, k) =>
          `<button type="button" class="sg ${k === sugAt ? 'on' : ''}" role="option" id="sg-${k}" aria-selected="${k === sugAt}" data-a="np-pick" data-n="${esc(n)}"><span>${mark(n)}</span>${hasAnim(n) ? '<small class="tag">Animation</small>' : ''}</button>`,
      )
      .join('') +
    (typed
      ? `<button type="button" class="sg add" role="option" id="sg-${l.length}" data-a="np-pick" data-n="${esc(q)}"><span>Add “${esc(q)}”</span></button>`
      : '');
  box.hidden = !q;
  i.setAttribute('aria-expanded', String(!!q));
  i.setAttribute('aria-activedescendant', sugAt > -1 ? 'sg-' + sugAt : '');
}
function hideSug() {
  const box = $('#np-sug');
  if (!box) return;
  box.hidden = true;
  $('#np-x').setAttribute('aria-expanded', 'false');
  sugAt = -1;
}
function moveSug(d) {
  const b = [...document.querySelectorAll('#np-sug .sg')];
  if (!b.length) return;
  sugAt = (sugAt + d + b.length) % b.length;
  b.forEach((x, k) => {
    x.classList.toggle('on', k === sugAt);
    x.setAttribute('aria-selected', String(k === sugAt));
  });
  b[sugAt].scrollIntoView({ block: 'nearest' });
  $('#np-x').setAttribute('aria-activedescendant', 'sg-' + sugAt);
}
function pickExercise(n) {
  n = n.trim().slice(0, 60);
  if (!n) return;
  n = n[0].toUpperCase() + n.slice(1);
  npEx.push({ n, s: 3, r: '10' });
  const i = $('#np-x');
  i.value = '';
  hideSug();
  drawExList();
  i.focus();
}
function drawExList() {
  $('#np-list').innerHTML = npEx.length
    ? npEx
        .map(
          (x, k) => `<div class="exrow"><b>${esc(x.n)}</b>
      <input type="number" min="1" max="20" inputmode="numeric" value="${esc(x.s)}" data-ni="${k}" data-nk="s" aria-label="Sets for ${esc(x.n)}">
      <span>×</span>
      <input value="${esc(x.r)}" maxlength="8" data-ni="${k}" data-nk="r" aria-label="Reps or time for ${esc(x.n)}">
      <button type="button" class="x" data-a="np-rm" data-i="${k}" aria-label="Remove ${esc(x.n)}">×</button></div>`,
        )
        .join('') + '<p class="hint" style="margin:4px 2px 0">Sets × reps (or a time, like 45s)</p>'
    : '';
}
// "Bench press" + 4 sets + "8" -> "Bench press 4×8"
const exLine = (x) => {
  const s = parseInt(x.s, 10),
    r = String(x.r).trim();
  return x.n + (s && r ? ` ${s}×${r}` : '');
};
document.addEventListener('input', (e) => {
  const t = e.target;
  if (t.id === 'np-x') showSug();
  else if (t.dataset.ni !== undefined) npEx[+t.dataset.ni][t.dataset.nk] = t.value;
});
// Capture phase so Escape closes the suggestions before it closes the sheet
document.addEventListener(
  'keydown',
  (e) => {
    if (e.target.id !== 'np-x') return;
    const open = !$('#np-sug').hidden;
    if (e.key === 'ArrowDown' && open) {
      e.preventDefault();
      moveSug(1);
    } else if (e.key === 'ArrowUp' && open) {
      e.preventDefault();
      moveSug(-1);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const b = document.querySelectorAll('#np-sug .sg')[sugAt];
      pickExercise(open && b ? b.dataset.n : e.target.value);
    } else if (e.key === 'Escape' && open) {
      e.preventDefault();
      e.stopPropagation();
      hideSug();
    }
  },
  true,
);
// Keep focus in the field when tapping a suggestion
document.addEventListener('mousedown', (e) => {
  if (e.target.closest('#np-sug')) e.preventDefault();
});
document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-a]');
  if (b && b.dataset.a === 'np-pick') pickExercise(b.dataset.n);
  else if (b && b.dataset.a === 'np-rm') {
    npEx.splice(+b.dataset.i, 1);
    drawExList();
  } else if (!e.target.closest('.ac')) hideSug();
});

// ---- Events: every tap goes through this one handler. Buttons use data-a="action" ----
document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-a]');
  if (!b) return;
  const a = b.dataset.a,
    id = b.dataset.id,
    p = posts.find((x) => x.id === id) || (myPosts || []).find((x) => x.id === id);
  if (a === 'tab') {
    tab = b.dataset.t;
    meView = 'profile';
    render();
    $('#main').scrollTop = 0;
  } else if (a === 'new') newPost();
  else if (a === 'logout') logout();
  else if (a === 'theme') setTheme(document.documentElement.classList.contains('is-dark') ? 'light' : 'dark');
  else if (a === 'themeset') setTheme(b.dataset.s);
  else if (a === 'delsheet') deleteSheet();
  else if (a === 'delacct') deleteAccount(b);
  else if (a === 'authmode') {
    authMode = authMode === 'login' ? 'signup' : 'login';
    authView();
  } else if (a.startsWith('f-')) foodAction(a, b);
  else if (a === 'part') {
    b.setAttribute('aria-pressed', b.getAttribute('aria-pressed') !== 'true');
    b.classList.toggle('sel');
  } else if (a === 'publish') {
    const t = $('#np-t').value.trim(),
      ex = npEx.map(exLine),
      g = $('#np-g').value.trim();
    if (!t || !ex.length) {
      toast('Add a workout name and at least one exercise');
      return;
    }
    const avoid = [...document.querySelectorAll('#np-a [aria-pressed="true"]')].map(
      (x) => x.textContent,
    );
    b.disabled = true;
    DB.createPost({ author: author(), title: t, ex, good: g || 'No description yet.', avoid })
      .then((d) => {
        const np = toPost(d);
        np.c = [];
        posts.unshift(np);
        if (myPosts) myPosts.unshift(np);
        closeSheet();
        tab = 'feed';
        render();
        $('#main').scrollTop = 0;
        toast(d.pending ? 'Saved on your phone. It goes live when you’re back online' : 'Workout posted for everyone');
      })
      .catch((x) => {
        toast(x.message);
        b.disabled = false;
      });
  } else if (a === 'react') {
    const before = [...p.mine],
      i = p.mine.indexOf(b.dataset.e);
    i > -1 ? p.mine.splice(i, 1) : p.mine.push(b.dataset.e);
    render();
    DB.react(id, p.mine).catch((x) => {
      p.mine = before;
      render();
      toast(x.message);
    });
  } else if (a === 'thread') {
    open.has(id) ? open.delete(id) : open.add(id);
    render();
    if (open.has(id))
      DB.comments(id)
        .then((l) => {
          p.c = l;
          p.cc = l.length;
          render();
        })
        .catch((x) => toast(x.message));
  } else if (a === 'comment') {
    const i = $('#ci-' + id),
      v = i.value.trim();
    if (!v) return;
    i.value = '';
    DB.addComment(id, { n: author().n, t: v })
      .then((c) => {
        (p.c = p.c || []).push(c);
        p.cc++;
        render();
        $('#ci-' + id) && $('#ci-' + id).focus();
      })
      .catch((x) => {
        i.value = v;
        toast(x.message);
      });
  } else if (a === 'send') {
    sheet(`<h3>Send your workout to ${esc(p.u.n)}</h3><p class="hint">They’ll see it in the comments on this post.</p>
    <label for="sw">Your workout</label><textarea id="sw" rows="6" placeholder="Name it, then list your exercises and sets"></textarea>
    <button class="btn" style="width:100%;margin-top:14px" data-a="dosend" data-id="${id}">Send workout</button>`);
  } else if (a === 'dosend') {
    const v = $('#sw').value.trim();
    if (!v) {
      toast('Write your workout first');
      return;
    }
    b.disabled = true;
    DB.addComment(id, { n: author().n, t: v, k: 1 })
      .then((c) => {
        (p.c = p.c || []).push(c);
        p.cc++;
        open.add(id);
        closeSheet();
        render();
        toast('Workout sent to ' + p.u.n + (c.pending ? ' (it syncs when you’re back online)' : ''));
      })
      .catch((x) => {
        toast(x.message);
        b.disabled = false;
      });
  } else if (BUD_ACTIONS.has(a)) budAction(a, b);
  else if (a === 'newpr') prSheet();
  else if (a === 'savepr') savePR();
  else if (a === 'rmpr') {
    me.pr.splice(+b.dataset.i, 1);
    save();
    render();
  } else if (a === 'ex') guide(b.dataset.n);
  else if (a === 'close') closeSheet();
  else if (a === 'seg') {
    ft = b.dataset.s;
    fd();
  } else if (a === 'follow') {
    const n = b.dataset.n,
      i = me.fol.indexOf(n);
    i > -1 ? me.fol.splice(i, 1) : me.fol.push(n);
    save();
    tab === 'feed' ? fd() : render();
    if (i < 0) toast('Following @' + n);
  } else if (a === 'morefeed') {
    b.disabled = true;
    b.textContent = 'Loading…';
    loadFeed(true);
  } else if (a === 'delpost') {
    sheet(`<h3>Delete this workout?</h3><p class="hint" style="margin-top:0">It disappears from everyone’s feed, together with its comments.</p>
    <button class="btn danger" style="width:100%" data-a="dodelpost" data-id="${id}">Delete workout</button>
    <button class="pill" style="width:100%;margin-top:10px" data-a="close">Keep it</button>`);
  } else if (a === 'dodelpost') {
    b.disabled = true;
    DB.deletePost(id)
      .then(() => {
        posts = posts.filter((x) => x.id !== id);
        if (myPosts) myPosts = myPosts.filter((x) => x.id !== id);
        closeSheet();
        render();
        toast('Workout deleted');
      })
      .catch((x) => {
        toast(x.message);
        b.disabled = false;
      });
  } else if (a === 'addsup') addSup();
  else if (a === 'rmsup') {
    me.sup.splice(+b.dataset.i, 1);
    save();
    $('#sups').innerHTML = supHTML();
  }
});
// ---- Supplements and keyboard / input listeners ----
function addSup() {
  const i = $('#supin'),
    v = i.value.trim();
  if (!v) return;
  if (!me.sup.some((s) => s.toLowerCase() === v.toLowerCase())) me.sup.push(v);
  i.value = '';
  save();
  $('#sups').innerHTML = supHTML();
  i.focus();
}
document.addEventListener('keydown', (e) => {
  if (e.key === 'Enter' && e.target.id === 'supin') addSup();
  if (e.key === 'Enter' && e.target.id && e.target.id.startsWith('ci-'))
    document.querySelector(`[data-a="comment"][data-id="${e.target.id.slice(3)}"]`).click();
  if (e.key === 'Escape') closeSheet();
});
document.addEventListener('input', (e) => {
  const t = e.target;
  if (t.id === 'q') {
    qv = t.value;
    fd();
    return;
  }
  if (t.dataset.f) {
    me[t.dataset.f] = t.value;
    save();
    if (t.dataset.f === 'yrs' || t.dataset.f === 'mo') $('#gs').textContent = gymSum();
  } else if (t.dataset.m) {
    me.m[t.dataset.m] = t.value;
    save();
  }
});
// =====================================================================
// EXERCISE LIBRARY (tap an exercise to see its animation and form tips)
// Each exercise has: k = words to match, n = name, t = form tips.
// Animations live in the "exercises" folder (see exercises/README.md).
// =====================================================================

const G = [
  {
    k: ['incline dumbbell press'],
    n: 'Incline dumbbell press',
    t: [
      'Set the bench to about 30–45° with your back flat against the pad and feet planted.',
      'Start with the dumbbells over your shoulders, palms facing forward.',
      'Lower until your elbows are just below shoulder height, then press up and slightly together.',
      'Keep your wrists straight and your shoulders down, away from your ears.',
    ],
  },
  {
    k: ['bench press'],
    n: 'Bench press',
    t: [
      'Lie with your eyes under the bar, feet flat on the floor, shoulder blades pulled back and down.',
      'Grip slightly wider than your shoulders, with wrists stacked over your elbows.',
      'Lower the bar under control to mid-chest, elbows about 45° from your body.',
      'Press up until your arms are straight. Don’t bounce the bar off your chest.',
      'Use a spotter on heavy sets.',
    ],
  },
  {
    k: ['overhead press', 'shoulder press'],
    n: 'Overhead press',
    t: [
      'Stand tall, feet hip-width apart, glutes and abs tight.',
      'Start with the weight at your collarbone and forearms vertical.',
      'Press straight up until your arms are locked out over your shoulders.',
      'Don’t lean back or arch your lower back. Lower the weight if you start to.',
    ],
  },
  {
    k: ['lateral raise'],
    n: 'Lateral raise',
    t: [
      'Use light weights and keep a soft bend in your elbows.',
      'Lift out to the sides until your arms reach shoulder height, no higher.',
      'Lead with your elbows, not your hands, and don’t shrug.',
      'Lower slowly over about three seconds.',
    ],
  },
  {
    k: ['triceps pushdown', 'tricep pushdown'],
    n: 'Triceps pushdown',
    t: [
      'Pin your elbows to your sides. Only your forearms should move.',
      'Push down until your arms are straight, squeeze, then come back up to a 90° bend.',
      'Stand tall with a slight forward lean and don’t swing your body.',
    ],
  },
  {
    k: ['goblet squat'],
    n: 'Goblet squat',
    t: [
      'Hold one dumbbell against your chest with your elbows pointing down.',
      'Feet shoulder-width apart, toes slightly out, core braced.',
      'Sit down between your knees, keeping your chest up and heels flat.',
      'Go as deep as you can with a neutral spine, then drive up through your whole foot.',
    ],
  },
  {
    k: ['romanian deadlift'],
    n: 'Romanian deadlift',
    t: [
      'Keep a soft bend in your knees and the bar close to your legs the whole time.',
      'Push your hips back as if closing a door behind you, with a long, neutral spine.',
      'Lower until you feel a stretch in your hamstrings, then squeeze your glutes to stand.',
      'Don’t round your back. Stop the lowering when it starts to.',
    ],
  },
  {
    k: ['lunge'],
    n: 'Lunge',
    t: [
      'Take a long step so your front shin stays close to vertical.',
      'Drop straight down until your back knee almost touches the floor.',
      'Keep your torso tall and your front heel planted.',
      'Push through the front foot to bring your back leg forward.',
    ],
  },
  {
    k: ['leg press'],
    n: 'Leg press',
    t: [
      'Place your feet shoulder-width apart, with your hips and lower back pressed into the seat.',
      'Lower until your knees reach about 90° without letting your hips curl off the seat.',
      'Press through your whole foot and stop just short of locking your knees.',
      'Keep your knees tracking over your toes.',
    ],
  },
  {
    k: ['calf raise'],
    n: 'Calf raise',
    t: [
      'Stand with the balls of your feet on a step and your heels free.',
      'Rise as high as you can and pause for a moment at the top.',
      'Lower slowly until you feel a stretch, using the full range.',
      'Keep your knees nearly straight.',
    ],
  },
  {
    k: ['pull-up', 'pull up', 'chin-up'],
    n: 'Pull-up',
    t: [
      'Start from a full hang with your shoulders pulled down, away from your ears.',
      'Begin by pulling your shoulder blades down, then drive your elbows toward your ribs.',
      'Bring your chin over the bar without swinging.',
      'Lower slowly until your arms are straight again.',
    ],
  },
  {
    k: ['seated cable row', 'cable row'],
    n: 'Seated cable row',
    t: [
      'Sit tall with a slight bend in your knees and your chest proud.',
      'Pull the handle toward your lower ribs, leading with your elbows.',
      'Squeeze your shoulder blades together, pause, then return slowly.',
      'Don’t rock your torso back to move the weight.',
    ],
  },
  {
    k: ['face pull'],
    n: 'Face pull',
    t: [
      'Set the cable at about face height with a rope attachment.',
      'Pull toward your face, splitting the rope, with your elbows high and wide.',
      'Squeeze your upper back and keep your ribs down.',
      'Use a light weight and keep every rep controlled.',
    ],
  },
  {
    k: ['dead bug'],
    n: 'Dead bug',
    t: [
      'Lie on your back with your arms straight up and your knees bent at 90° over your hips.',
      'Press your lower back into the floor and keep it there.',
      'Slowly lower the opposite arm and leg, return, then switch sides.',
      'Only go as far as your back stays flat, and breathe out as you extend.',
    ],
  },
  {
    k: ['plank'],
    n: 'Plank',
    t: [
      'Place your forearms on the floor with your elbows right under your shoulders.',
      'Make one straight line from head to heels, squeezing your glutes and abs.',
      'Don’t let your hips sag or pike up.',
      'Breathe steadily and stop when your form breaks down.',
    ],
  },
];
const GEN = [
  'Warm up with a lighter set first.',
  'Control the weight on the way down and don’t drop it.',
  'Breathe out as you push or pull, and in as you return.',
  'Stop if you feel sharp pain, and ask a coach to check your form.',
];
const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
const clean = (s) => s.replace(/\s+\d+\s*[×x].*$/i, '').trim();
const find = (n) => {
  n = n.toLowerCase();
  return G.find((g) => g.k.some((k) => n.includes(k)));
};
// ---- The exercise guide sheet ----
// Exercise images / animations you add to the "exercises" folder, named after
// the exercise, e.g. exercises/bench-press.gif or exercises/plank.mp4.
// If there is no file for an exercise, the stick figure is shown instead.
let media = new Map();
fetch('exercises/list.json')
  .then((r) => (r.ok ? r.json() : []))
  .then((l) =>
    l.forEach((f) => {
      const k = f.replace(/\.[^.]+$/, '');
      if (!media.has(k) || /\.mp4$/i.test(f)) media.set(k, f);
    }),
  )
  .catch(() => {});
const slug = (n) => n.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
function mediaHTML(name) {
  const f = media.get(slug(name));
  if (!f) return '';
  const src = 'exercises/' + encodeURIComponent(f);
  return /.(mp4|webm)$/i.test(f)
    ? `<video class="exv" src="${src}" ${still ? 'controls' : 'autoplay loop'} muted playsinline aria-label="${esc(name)} demonstration"></video>`
    : `<img class="exv" src="${src}" alt="${esc(name)} demonstration">`;
}
function guide(raw) {
  const nm = clean(raw),
    g = find(nm),
    title = g ? g.n : nm,
    mv = mediaHTML(title);
  sheet(`<h3>${esc(title)}</h3>
  <div class="vis">${mv || '<div class="nogfx" role="img" aria-label="Unavailable graphic"><svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="16" rx="3"/><path d="M3 16l5-5 4 4 3-3 6 6M3 3l18 18"/></svg><span>Unavailable graphic</span></div>'}</div>
  <h2 style="margin-left:0">Tips for good form</h2><ul class="tips">${(g ? g.t : GEN).map((x) => `<li>${esc(x)}</li>`).join('')}</ul>
  <button class="btn" style="width:100%;margin-top:14px" data-a="close">Done</button>`);
}
// ---- Search and follow ----
const exNames = () => {
  const m = new Map();
  posts.forEach((p) =>
    p.ex.forEach((x) => {
      const c = clean(x);
      m.set(c.toLowerCase(), c);
    }),
  );
  G.forEach((g) => m.set(g.n.toLowerCase(), g.n));
  return [...m.values()];
};
// Real people who posted in the feed (for search)
const people = () => {
  const m = new Map();
  posts.forEach((p) => {
    if (!p.own) m.set(p.u.h, p.u);
  });
  return [...m.values()];
};
const fbtn = (n) =>
  `<button class="fbtn ${me.fol.includes(n) ? 'on' : ''}" data-a="follow" data-n="${esc(n)}">${me.fol.includes(n) ? 'Following' : 'Follow'}</button>`;
// ---- Feed filtering and search results ----
function fd() {
  const q = qv.trim().toLowerCase(),
    el = $('#fd');
  $('#seg').style.display = q ? 'none' : '';
  $('#top').style.display = q ? 'none' : '';
  document
    .querySelectorAll('#seg button')
    .forEach((b) => b.classList.toggle('on', b.dataset.s === ft));
  if (!q) {
    if (!feedAt) {
      el.innerHTML = '<div class="card post skel"></div><div class="card post skel"></div>';
      return;
    }
    const l = ft === 'fol' ? posts.filter((p) => p.own || me.fol.includes(p.u.h)) : posts;
    const none =
      ft === 'fol'
        ? '<p class="empty">Follow people to see their workouts here. Tap Follow on a post, or search for a name.</p>'
        : '<div class="card firstpost"><h3>No workouts yet</h3><p class="hint" style="margin-top:0">Be the first to share a session with everyone on Setmate.</p><button class="btn" data-a="new">Post a workout</button></div>';
    el.innerHTML =
      (l.length ? '' : none) +
      l.map((p, i) => postHTML(p) + (i % 3 === 1 && i < l.length - 1 ? quoteHTML('feed' + i) : '')).join('') +
      (feedMore && ft === 'all' ? '<button class="pill more" data-a="morefeed">Load more workouts</button>' : '');
    return;
  }
  const pe = people().filter((u) => (u.n + ' ' + u.h).toLowerCase().includes(q)),
    ex = exNames().filter((x) => x.toLowerCase().includes(q)),
    wk = posts.filter((p) => [p.title, p.good, ...p.ex].join(' ').toLowerCase().includes(q));
  el.innerHTML =
    (pe.length
      ? `<h2>People</h2>${pe.map((u) => `<div class="mini row" style="align-items:center">${avatar(u)}<div style="flex:1"><b>${esc(u.n)}</b><br><small>@${esc(u.h)}</small></div>${fbtn(u.h)}</div>`).join('')}`
      : '') +
      (ex.length
        ? `<h2>Exercises</h2><div class="chips">${ex.map((x) => `<button class="chip" data-a="ex" data-n="${esc(x)}">${esc(x)}</button>`).join('')}</div>`
        : '') +
      (wk.length ? `<h2>Workouts</h2>${wk.map(postHTML).join('')}` : '') ||
    `<p class="empty">Nothing found for “${esc(qv.trim())}”. Try an exercise like squat or a person’s name.</p>`;
}
// =====================================================================
// BUDDIES: gym calendar, real gym buddies, buddy feed and weekly challenges
// (Pro features are free for everyone for now)
// Buddies are mutual: "Add" sends a request, and you become buddies when the
// other person accepts. Buddies see each other's shared check-ins.
// =====================================================================

let bt = 'cal',
  cm = new Date(),
  pend = null;
// Everything loaded from Firebase for this tab
const bud = {
  loaded: false,
  busy: false,
  list: [], // buddies' public cards {uid, n, u, c, chW}
  inReq: [], // requests to you
  outReq: [], // requests you sent
  cks: [], // buddies' shared check-ins
  reps: {}, // replies per check-in, key "owner/day"
};
let bq = '', // what's typed in the friend search
  bres = null, // search results
  bqT = null;
const iso = (d) =>
  d.getFullYear() +
  '-' +
  String(d.getMonth() + 1).padStart(2, '0') +
  '-' +
  String(d.getDate()).padStart(2, '0');
const off = (n) => {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return iso(d);
};
const ago = (d) => Math.round((new Date(off(0) + 'T00:00') - new Date(d + 'T00:00')) / 864e5);
const dl = (d) =>
  new Date(d + 'T00:00').toLocaleDateString(undefined, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });
// Weekly challenges
const CH = [
  'Add one extra gym day this weekend.',
  'Do 50 push-ups before your next session.',
  'Hold a plank for two minutes.',
  'Try a workout you’ve never done before.',
  'Bring a buddy to your next session.',
  'Do 30 minutes of cardio.',
  'Add one extra set to every exercise.',
  'Finish with a 10-minute stretch.',
];
// Monday of this week, e.g. "2026-11-30": challenges change every Monday
const weekKey = () => {
  const d = new Date();
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
  return iso(d);
};
// Everyone in the group sees the same challenge for a person this week
const challengeFor = (id) =>
  CH[[...(id + weekKey())].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 11) % CH.length];
// Gym days in the last 7 days
const days7 = (dates) => new Set(dates.filter((d) => ago(d) >= 0 && ago(d) < 7)).size;
const myDays = () => days7(Object.keys(me.chk));
const budDays = (id) => days7(bud.cks.filter((c) => c.owner === id).map((c) => c.d));
const isBud = (id) => bud.list.some((b) => b.uid === id);
const sentTo = (id) => bud.outReq.some((r) => r.to === id);
const gotFrom = (id) => bud.inReq.some((r) => r.from === id);
const myCard = () => ({ n: author().n, u: user.username, c: colorFor(user.id) });
const cardName = (p) => (p.n || '').trim() || '@' + p.u;

// ---- Public card (what friends find when they search) ----
let pubSent = '';
function syncPublic() {
  if (!user) return;
  const card = JSON.stringify([user.username, (me.name || '').trim(), me.chDone || '']);
  if (card === pubSent) return;
  DB.savePublic(user.username, (me.name || '').trim(), me.chDone || '')
    .then(() => (pubSent = card))
    .catch(() => {});
}
// Red dot on the Buddies tab when someone wants to be your buddy
function badge() {
  $('#t-bud').classList.toggle('dot', bud.inReq.length > 0);
}
async function loadRequests() {
  try {
    const r = await DB.requests();
    bud.inReq = r.incoming;
    bud.outReq = r.outgoing;
  } catch (e) {}
  badge();
}
async function loadBuddies() {
  if (bud.busy) return;
  bud.busy = true;
  try {
    const [list] = await Promise.all([DB.buddies(), loadRequests()]);
    bud.list = list;
    const per = await Promise.all(
      list.map((b) =>
        DB.buddyCheckins(b.uid)
          .then((l) => l.map((c) => ({ ...c, owner: b.uid, n: cardName(b), c: b.c })))
          .catch(() => []),
      ),
    );
    bud.cks = per.flat().filter((c) => ago(c.d) >= 0 && ago(c.d) < 30);
    bud.loaded = true;
  } catch (e) {
    toast(e.message);
  } finally {
    bud.busy = false;
  }
  if (tab === 'bud') budView();
  loadReplies();
}
// Replies for the check-ins in the buddy feed (and your own)
async function loadReplies() {
  const list = feedList();
  await Promise.all(
    list.map((c) =>
      DB.ckReplies(c.owner, c.d)
        .then((r) => (bud.reps[c.owner + '/' + c.d] = r))
        .catch(() => {}),
    ),
  );
  if (tab === 'bud' && bt === 'bf') budView();
}
// Your shared check-ins + your buddies', newest first
const feedList = () =>
  [
    ...Object.entries(me.chk)
      .filter(([d, c]) => c.sh && ago(d) < 30)
      .map(([d, c]) => ({ ...c, d, owner: user.id, n: author().n, c: colorFor(user.id), mine: 1 })),
    ...bud.cks,
  ].sort((a, b) => b.d.localeCompare(a.d));

// ---- Photos: shrink to 640px so they stay small ----
const shrink = (f) =>
  new Promise((r) => {
    const fr = new FileReader();
    fr.onload = () => {
      const im = new Image();
      im.onload = () => {
        const s = Math.min(1, 640 / Math.max(im.width, im.height)),
          c = document.createElement('canvas');
        c.width = im.width * s;
        c.height = im.height * s;
        c.getContext('2d').drawImage(im, 0, 0, c.width, c.height);
        r(c.toDataURL('image/jpeg', 0.72));
      };
      im.onerror = () => r(null);
      im.src = fr.result;
    };
    fr.onerror = () => r(null);
    fr.readAsDataURL(f);
  });
document.addEventListener('change', async (e) => {
  if (e.target.id !== 'ph') return;
  const f = e.target.files[0];
  if (!f) return;
  pend = await shrink(f);
  if (!pend) {
    toast('Couldn’t read that photo');
    return;
  }
  const v = $('#pv');
  v.src = pend;
  v.hidden = false;
  $('#pt').hidden = true;
});
document.addEventListener('input', (e) => {
  if (e.target.id === 'gr') $('#grl').textContent = e.target.value + '/10';
  // friend search, a moment after typing stops
  if (e.target.id === 'bq') {
    bq = e.target.value;
    clearTimeout(bqT);
    if (bq.trim().replace(/^@/, '').length < 2) {
      bres = null;
      $('#bres').innerHTML = searchHTML();
      return;
    }
    bqT = setTimeout(() => {
      const q = bq;
      DB.searchPeople(q)
        .then((l) => {
          if (q !== bq) return;
          bres = l;
          if ($('#bres')) $('#bres').innerHTML = searchHTML();
        })
        .catch((x) => toast(x.message));
    }, 300);
  }
});
const gr = (g) => `<span class="grade">${g}/10</span>`;
const rep = (r) =>
  `<div class="cm"><b>${esc(r.n)}</b>${r.g ? `<span class="tag">Gym day ${r.g}/10</span>` : ''}${r.t ? `<p>${esc(r.t)}</p>` : ''}${r.photo ? `<img class="ph" src="${r.photo}" alt="Photo in reply">` : ''}</div>`;
const ckHTML = (c) => {
  const r = bud.reps[c.owner + '/' + c.d] || [];
  return `<article class="card"><div class="who">${avatar({ n: c.n, c: c.c })}<div><b>${esc(c.n)}</b><small>${dl(c.d)}</small></div>${gr(c.grade)}</div><img class="ph" src="${c.photo}" alt="Gym photo">${c.text ? `<p style="margin:10px 0 0">${esc(c.text)}</p>` : ''}${r.length ? `<div class="thread">${r.map(rep).join('')}</div>` : ''}${c.mine ? '' : `<div class="acts"><button class="pill" data-a="reply" data-o="${c.owner}" data-d="${c.d}">Reply</button></div>`}</article>`;
};

// ---- Screens ----
function calHTML() {
  const y = cm.getFullYear(),
    mo = cm.getMonth(),
    first = (new Date(y, mo, 1).getDay() + 6) % 7,
    n = new Date(y, mo + 1, 0).getDate(),
    t = off(0);
  let g = '';
  for (let i = 0; i < first; i++) g += '<span></span>';
  for (let d = 1; d <= n; d++) {
    const k = y + '-' + String(mo + 1).padStart(2, '0') + '-' + String(d).padStart(2, '0'),
      c = me.chk[k];
    g += `<button class="day ${c ? 'on' : ''} ${k === t ? 'td' : ''}" data-a="day" data-d="${k}" ${k > t ? 'disabled' : ''} aria-label="${dl(k)}${c ? ', went to the gym' : ''}">${d}</button>`;
  }
  return `<div class="card"><div class="row" style="align-items:center;margin-bottom:10px"><button class="pill" data-a="mo" data-s="-1" aria-label="Previous month">‹</button><b style="flex:1;text-align:center">${cm.toLocaleDateString(undefined, { month: 'long', year: 'numeric' })}</b><button class="pill" data-a="mo" data-s="1" aria-label="Next month">›</button></div><div class="cal">${['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((x) => `<small>${x}</small>`).join('')}${g}</div></div><p class="sum">${myDays()} of ${me.min} days in the last 7. Tap a day to check in with a gym photo.</p>${quoteHTML('buddies', 'gen', true)}`;
}
function bfHTML() {
  const l = feedList();
  return (
    `<p class="sum" style="margin-top:0">Only you and your buddies can see these.</p>` +
    (!bud.loaded
      ? '<div class="card post skel"></div>'
      : l.map(ckHTML).join('') ||
        `<div class="card firstpost"><h3>Nothing here yet</h3><p class="hint" style="margin-top:0">${bud.list.length ? 'When you or your buddies check in and share the day, it shows up here.' : 'Add your friends in the Group tab, then check in and share your day.'}</p><button class="btn" data-a="bt" data-s="${bud.list.length ? 'cal' : 'grp'}">${bud.list.length ? 'Check in' : 'Find friends'}</button></div>`)
  );
}
// One person in the search results, with the right button
function personRow(p) {
  const btn = isBud(p.uid)
    ? '<span class="chip">In your group</span>'
    : gotFrom(p.uid)
      ? `<button class="fbtn on" data-a="bacc" data-u="${p.uid}">Accept</button>`
      : sentTo(p.uid)
        ? `<button class="fbtn on" data-a="bcancel" data-u="${p.uid}">Requested</button>`
        : `<button class="fbtn" data-a="badd" data-u="${p.uid}">Add</button>`;
  return `<div class="mini row" style="align-items:center">${avatar({ n: cardName(p), c: p.c })}<div style="flex:1;min-width:0"><b>${esc(cardName(p))}</b><br><small>@${esc(p.u)}</small></div>${btn}</div>`;
}
function searchHTML() {
  if (!bres) return '';
  return bres.length
    ? bres.map(personRow).join('')
    : `<p class="empty">No one found for “${esc(bq.trim())}”. Check the spelling, or ask your friend for their username.</p>`;
}
function grpHTML() {
  const wk = weekKey();
  const memberRow = (id, name, c, x, done, mine) => {
    const low = x < me.min;
    return `<div class="mini"><div class="row" style="align-items:center">${avatar({ n: name, c })}<b style="flex:1;min-width:0">${esc(name)}${mine ? ' <span class="tag">You</span>' : ''}</b><span class="chip ${low ? 'low' : ''}">${x} of ${me.min} days</span>${mine ? '' : `<button class="x" data-a="rmbud" data-u="${id}" aria-label="Remove ${esc(name)} from your group">×</button>`}</div>${low ? `<div class="info ${done ? 'ok' : 'wr'}" style="margin:8px 0 0"><b>${done ? 'Challenge done' : 'This week’s challenge'}</b><p style="margin:0;color:var(--ink)">${esc(challengeFor(id))}</p>${mine && !done ? '<button class="pill" style="margin-top:8px" data-a="done">Mark as done</button>' : ''}</div>` : ''}</div>`;
  };
  return `${
    bud.inReq.length
      ? `<h2 style="margin-top:4px">Buddy requests</h2>${bud.inReq
          .map(
            (r) =>
              `<div class="mini row" style="align-items:center">${avatar({ n: r.fromN || r.fromU, c: r.fromC })}<div style="flex:1;min-width:0"><b>${esc(r.fromN || '@' + r.fromU)}</b><br><small>@${esc(r.fromU)} wants to be your gym buddy</small></div><button class="fbtn on" data-a="bacc" data-u="${r.from}">Accept</button><button class="x" data-a="bdecl" data-u="${r.from}" aria-label="Decline">×</button></div>`,
          )
          .join('')}`
      : ''
  }
  <h2 style="margin-top:${bud.inReq.length ? 22 : 4}px">Find your friends</h2>
  <div class="search">${ICON.search}<input id="bq" type="search" placeholder="Search by name or @username" aria-label="Search for friends" value="${esc(bq)}" autocomplete="off"></div>
  <div id="bres">${searchHTML()}</div>
  <h2>Your group</h2>
  ${!bud.loaded ? '<p class="empty">Loading…</p>' : ''}
  ${memberRow(user.id, author().n, colorFor(user.id), myDays(), me.chDone === wk, 1)}
  ${bud.list.map((b) => memberRow(b.uid, cardName(b), b.c, budDays(b.uid), b.chW === wk, 0)).join('')}
  ${bud.loaded && !bud.list.length ? '<p class="empty">Search for your friends above and add them. They become your buddies when they accept.</p>' : ''}
  <div class="card" style="margin-top:14px"><b>Minimum gym days per week</b><div class="row" style="align-items:center;margin-top:8px"><button class="pill" data-a="min" data-s="-1" aria-label="Fewer days">−</button><b style="font-size:22px;min-width:30px;text-align:center">${me.min}</b><button class="pill" data-a="min" data-s="1" aria-label="More days">+</button></div><p class="hint" style="margin-bottom:0">Anyone who goes fewer days than this gets the week’s challenge. Only check-ins shared with buddies count for them.</p></div>
  ${
    bud.outReq.length
      ? `<h2>Sent requests</h2>${bud.outReq
          .map(
            (r) =>
              `<div class="mini row" style="align-items:center">${avatar({ n: r.toN || r.toU, c: r.toC })}<div style="flex:1;min-width:0"><b>${esc(r.toN || '@' + r.toU)}</b><br><small>Waiting for @${esc(r.toU)} to accept</small></div><button class="fbtn" data-a="bcancel" data-u="${r.to}">Cancel</button></div>`,
          )
          .join('')}`
      : ''
  }`;
}
function budView() {
  const m = $('#main');
  if (!bud.loaded && !bud.busy) loadBuddies();
  const n = bud.inReq.length;
  m.innerHTML = `<div class="seg">${[
    ['cal', 'Calendar'],
    ['bf', 'Buddy feed'],
    ['grp', 'Group' + (n ? ` <span class="nbadge">${n}</span>` : '')],
  ]
    .map(([k, l]) => `<button class="${bt === k ? 'on' : ''}" data-a="bt" data-s="${k}">${l}</button>`)
    .join('')}</div>${bt === 'cal' ? calHTML() : bt === 'bf' ? bfHTML() : grpHTML()}`;
}

// ---- Actions ----
const BUD_ACTIONS = new Set(['bt', 'mo', 'day', 'savecheck', 'rmcheck', 'reply', 'dorep', 'badd', 'bcancel', 'bacc', 'bdecl', 'rmbud', 'min', 'done']);
function budAction(a, b) {
  const u = b.dataset.u;
  const fail = (x) => {
    toast(x.message);
    b.disabled = false;
  };
  if (a === 'bt') {
    bt = b.dataset.s;
    budView();
    if (bt === 'bf' && bud.loaded) loadReplies();
  } else if (a === 'mo') {
    cm = new Date(cm.getFullYear(), cm.getMonth() + +b.dataset.s, 1);
    budView();
  } else if (a === 'day') daySheet(b.dataset.d);
  else if (a === 'savecheck') {
    if (!pend) {
      toast('Add a gym photo to check in');
      return;
    }
    const d = b.dataset.d;
    me.chk[d] = { photo: pend, text: $('#wt').value.trim(), grade: +$('#gr').value, sh: $('#sh').checked };
    DB.saveCheckin(d, me.chk[d]).catch((e) => toast('Not saved: ' + e.message));
    pend = null;
    closeSheet();
    budView();
    toast('Checked in');
  } else if (a === 'rmcheck') {
    delete me.chk[b.dataset.d];
    DB.removeCheckin(b.dataset.d).catch((e) => toast(e.message));
    closeSheet();
    budView();
  } else if (a === 'reply') replySheet(b.dataset.o, b.dataset.d);
  else if (a === 'dorep') {
    const owner = b.dataset.o,
      d = b.dataset.d,
      t = $('#rt').value.trim(),
      on = $('#rd').checked,
      my = me.chk[d];
    if (!t && !pend && !on) {
      toast('Add a message, a photo or your gym day');
      return;
    }
    b.disabled = true;
    DB.addCkReply(owner, d, { n: author().n, t, photo: pend || (on ? my.photo : null), g: on ? my.grade : 0 })
      .then((r) => {
        (bud.reps[owner + '/' + d] = bud.reps[owner + '/' + d] || []).push(r);
        pend = null;
        closeSheet();
        budView();
        toast('Reply sent' + (r.pending ? ' (it syncs when you’re back online)' : ''));
      })
      .catch(fail);
  } else if (a === 'badd') {
    const p = (bres || []).find((x) => x.uid === u);
    if (!p) return;
    b.disabled = true;
    DB.sendRequest(p, myCard())
      .then(() => {
        bud.outReq.push({ from: user.id, to: p.uid, toN: p.n, toU: p.u, toC: p.c });
        budView();
        toast('Request sent to @' + p.u);
      })
      .catch(fail);
  } else if (a === 'bcancel') {
    b.disabled = true;
    DB.cancelRequest(u)
      .then(() => {
        bud.outReq = bud.outReq.filter((r) => r.to !== u);
        budView();
      })
      .catch(fail);
  } else if (a === 'bacc') {
    b.disabled = true;
    DB.acceptRequest(u, sentTo(u))
      .then(() => {
        const r = bud.inReq.find((x) => x.from === u);
        bud.inReq = bud.inReq.filter((x) => x.from !== u);
        bud.outReq = bud.outReq.filter((x) => x.to !== u);
        badge();
        toast((r ? r.fromN || '@' + r.fromU : 'They') + ' is now your gym buddy');
        bud.loaded = false;
        loadBuddies();
      })
      .catch(fail);
  } else if (a === 'bdecl') {
    b.disabled = true;
    DB.declineRequest(u)
      .then(() => {
        bud.inReq = bud.inReq.filter((x) => x.from !== u);
        badge();
        budView();
      })
      .catch(fail);
  } else if (a === 'rmbud') {
    const p = bud.list.find((x) => x.uid === u);
    sheet(`<h3>Remove ${esc(p ? cardName(p) : 'this buddy')}?</h3><p class="hint" style="margin-top:0">You’ll stop seeing each other’s shared check-ins. You can add each other again later.</p>
    <button class="btn danger" style="width:100%" data-a="dormbud" data-u="${u}">Remove buddy</button>
    <button class="pill" style="width:100%;margin-top:10px" data-a="close">Keep</button>`);
  } else if (a === 'min') {
    me.min = Math.min(7, Math.max(1, me.min + +b.dataset.s));
    save();
    budView();
  } else if (a === 'done') {
    me.chDone = weekKey();
    save();
    budView();
    toast('Challenge done. Nice work!');
  }
}
document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-a="dormbud"]');
  if (!b) return;
  b.disabled = true;
  DB.removeBuddy(b.dataset.u)
    .then(() => {
      bud.list = bud.list.filter((x) => x.uid !== b.dataset.u);
      bud.cks = bud.cks.filter((c) => c.owner !== b.dataset.u);
      closeSheet();
      budView();
    })
    .catch((x) => {
      toast(x.message);
      b.disabled = false;
    });
});

// ---- Sheets: check in, and reply ----
function daySheet(d) {
  const c = me.chk[d];
  pend = null;
  if (c) {
    const key = user.id + '/' + d;
    const draw = () => {
      const r = bud.reps[key] || [];
      return `<h3>${dl(d)}</h3><img class="ph" src="${c.photo}" alt="Your gym photo"><p>${c.text ? esc(c.text) : 'No workout notes.'}</p><p>${gr(c.grade)} <span class="hint">${c.sh ? 'Shared with your buddies' : 'Only you can see this'}</span></p>${r.length ? `<div class="thread">${r.map(rep).join('')}</div>` : ''}<button class="pill" style="margin-top:10px" data-a="rmcheck" data-d="${d}">Remove check-in</button>`;
    };
    sheet(draw());
    if (c.sh)
      DB.ckReplies(user.id, d)
        .then((r) => {
          bud.reps[key] = r;
          const s = document.querySelector('.sheet');
          if (s && r.length) s.innerHTML = draw();
        })
        .catch(() => {});
    return;
  }
  sheet(`<h3>Check in, ${dl(d)}</h3><label>Gym photo (required)</label><label class="drop"><input id="ph" type="file" accept="image/*" hidden><span id="pt">Take or choose a photo</span><img id="pv" class="ph" alt="" hidden></label>
  <label for="wt">What did you train?</label><textarea id="wt" rows="3" maxlength="300" placeholder="Exercises, how it felt"></textarea>
  <label for="gr">Grade your day: <b id="grl">7/10</b></label><input id="gr" type="range" min="1" max="10" value="7">
  <label class="chk"><input id="sh" type="checkbox" checked style="width:auto"> Share with my gym buddies</label>
  <button class="btn" style="width:100%;margin-top:10px" data-a="savecheck" data-d="${d}">Check in</button>`);
}
function replySheet(owner, d) {
  const c = feedList().find((x) => x.owner === owner && x.d === d),
    my = me.chk[d];
  if (!c) return;
  pend = null;
  sheet(`<h3>Reply to ${esc(c.n)}</h3><label for="rt">Message</label><textarea id="rt" rows="3" maxlength="300" placeholder="Say something motivating"></textarea>
  <label>Photo (optional)</label><label class="drop"><input id="ph" type="file" accept="image/*" hidden><span id="pt">Add a photo</span><img id="pv" class="ph" alt="" hidden></label>
  <label class="chk"><input id="rd" type="checkbox" style="width:auto" ${my ? '' : 'disabled'}> Reply with my gym day${my ? '' : ' (check in for ' + dl(d) + ' first)'}</label>
  <button class="btn" style="width:100%;margin-top:10px" data-a="dorep" data-o="${owner}" data-d="${d}">Send reply</button>`);
}
// =====================================================================
// PERSONAL RECORDS (profile)
// A record is { ex, kg, reps, sec, d, prev }. "prev" keeps the old best.
// =====================================================================

// Score used to compare two records of the same exercise:
// estimated one-rep max for weights, otherwise reps, otherwise time.
const prScore = (r) => (r.kg ? r.kg * (1 + (r.reps || 1) / 30) : r.reps ? r.reps : r.sec || 0);
const mmss = (s) => Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');
const prText = (r) =>
  r.kg ? r.kg + ' kg' + (r.reps ? ' × ' + r.reps : '') : r.reps ? r.reps + ' reps' : mmss(r.sec);

function prHTML() {
  if (!me.pr.length) {
    return '<p class="empty">Add your best lifts, reps and times to track your progress.</p>';
  }
  return me.pr
    .map(
      (r, i) => `<div class="mini row" style="align-items:center">
        <div style="flex:1">
          <button class="exb" data-a="ex" data-n="${esc(r.ex)}">${esc(r.ex)}</button>
          <small>${dl(r.d)}${r.prev ? ' · before: ' + prText(r.prev) : ''}</small>
        </div>
        <b class="prv">${prText(r)}</b>
        <button class="x" data-a="rmpr" data-i="${i}" aria-label="Remove ${esc(r.ex)} record">×</button>
      </div>`
    )
    .join('');
}

function prSheet() {
  sheet(`<h3>Add a personal record</h3>
  <label for="pe">Exercise</label>
  <input id="pe" list="exl" placeholder="e.g. Bench press" maxlength="40" autocomplete="off">
  <datalist id="exl">${exNames().map((n) => `<option value="${esc(n)}">`).join('')}</datalist>
  <div class="grid">
    <div><label for="pk">Weight (kg)</label><input id="pk" type="number" min="0" step="0.5" inputmode="decimal" placeholder="0"></div>
    <div><label for="pn">Reps</label><input id="pn" type="number" min="0" inputmode="numeric" placeholder="0"></div>
  </div>
  <label for="ps">Time in seconds (for holds like a plank)</label>
  <input id="ps" type="number" min="0" inputmode="numeric" placeholder="0">
  <label for="pd">Date</label>
  <input id="pd" type="date" value="${off(0)}" max="${off(0)}">
  <button class="btn" style="width:100%;margin-top:14px" data-a="savepr">Save record</button>`);
}

function savePR() {
  const ex = $('#pe').value.trim(),
    kg = +$('#pk').value || 0,
    reps = +$('#pn').value || 0,
    sec = +$('#ps').value || 0,
    d = $('#pd').value || off(0);
  if (!ex || !(kg || reps || sec)) {
    toast('Add an exercise and a weight, reps or time');
    return;
  }
  const r = { ex, kg, reps, sec, d },
    i = me.pr.findIndex((x) => x.ex.toLowerCase() === ex.toLowerCase());
  if (i > -1) {
    const old = me.pr[i];
    if (prScore(r) <= prScore(old)) {
      toast('Your record is still ' + prText(old));
      return;
    }
    r.ex = old.ex;
    r.prev = { kg: old.kg, reps: old.reps, sec: old.sec, d: old.d };
    me.pr[i] = r;
    toast('New personal best!');
  } else {
    me.pr.push(r);
    toast('Record saved');
  }
  me.pr.sort((a, b) => b.d.localeCompare(a.d));
  save();
  closeSheet();
  render();
}

// =====================================================================
// SETTINGS (gear icon on the profile): account, appearance, support,
// terms and conditions, delete account
// =====================================================================
let meView = 'profile';
const chev = '<span class="chev" aria-hidden="true">›</span>';
const setRow = (a, title, sub, extra = '') =>
  `<button class="set ${extra}" data-a="${a}"><span><b>${title}</b>${sub ? `<small>${sub}</small>` : ''}</span>${chev}</button>`;
function settingsView() {
  $('#main').innerHTML = `<div class="row topbar"><button class="pill" data-a="profile" aria-label="Back to profile">‹ Back</button><h3>Settings</h3></div>
  <h2>Account</h2>
  <div class="setg">
    <div class="set static"><span><b>@${esc(user.username)}</b><small>Signed in</small></span></div>
    ${setRow('emailsheet', 'Email', esc(user.email))}
    ${setRow('pwsheet', 'Password', 'Change your password')}
    ${setRow('logout', 'Log out', '')}
  </div>
  <h2>Appearance</h2>
  <div class="seg" id="themeseg">${[
    ['system', 'Same as device'],
    ['light', 'Light'],
    ['dark', 'Dark'],
  ]
    .map(([k, l]) => `<button class="${themePref() === k ? 'on' : ''}" data-a="themeset" data-s="${k}">${l}</button>`)
    .join('')}</div>
  <h2>Setmate</h2>
  <div class="setg">
    ${installEvt ? setRow('install', 'Install Setmate', 'Add it to your home screen like a normal app') : ''}
    ${setRow('supportsheet', 'Support the app', 'Share Setmate, send feedback or find buddies')}
    ${setRow('terms', 'Terms and conditions', 'How Setmate works and what we do with your data')}
  </div>
  <h2>Danger zone</h2>
  <div class="setg">${setRow('delsheet', 'Delete my account', 'Removes your account and all your data for good', 'danger')}</div>
  <p class="hint" style="text-align:center;margin-top:18px">Setmate · version 1.0</p>`;
}

// ---- Change email ----
function emailSheet() {
  sheet(`<h3>Change email</h3>
  <p class="hint" style="margin-top:0">Now: ${esc(user.email)}. We’ll send a link to the new address; the change happens when you tap it.</p>
  <label for="ne">New email</label><input id="ne" type="email" autocomplete="email" maxlength="120">
  <label for="nep">Your password</label><input id="nep" type="password" autocomplete="current-password">
  <p class="err" id="ne-err" role="alert"></p>
  <button class="btn" style="width:100%;margin-top:6px" data-a="saveemail">Save email</button>`);
}
async function saveEmail(b) {
  const err = $('#ne-err');
  b.disabled = true;
  try {
    await DB.changeEmail($('#ne').value, $('#nep').value);
    closeSheet();
    toast('Check your new inbox and tap the link to confirm the change');
  } catch (x) {
    err.textContent = x.message;
    b.disabled = false;
  }
}

// ---- Change password ----
function pwSheet() {
  sheet(`<h3>Change password</h3>
  <label for="pc">Current password</label><input id="pc" type="password" autocomplete="current-password">
  <label for="pn1">New password</label><input id="pn1" type="password" autocomplete="new-password" minlength="8">
  <label for="pn2">Repeat new password</label><input id="pn2" type="password" autocomplete="new-password" minlength="8">
  <p class="hint">At least 8 characters. You’ll stay logged in here; other devices will need to log in again.</p>
  <p class="err" id="pw-err" role="alert"></p>
  <button class="btn" style="width:100%;margin-top:6px" data-a="savepw">Change password</button>`);
}
async function savePw(b) {
  const err = $('#pw-err'),
    n1 = $('#pn1').value;
  if (n1 !== $('#pn2').value) {
    err.textContent = 'The new passwords don’t match';
    return;
  }
  b.disabled = true;
  try {
    await DB.changePassword($('#pc').value, n1);
    closeSheet();
    toast('Password changed');
  } catch (x) {
    err.textContent = x.message;
    b.disabled = false;
  }
}

// ---- Support the app ----
function supportSheet() {
  sheet(`<h3>Support Setmate</h3>
  <p class="hint" style="margin-top:0">Setmate is a small app. These help the most:</p>
  <div class="setg">
    ${setRow('share', 'Share Setmate with a friend', 'Training is better with buddies')}
    ${setRow('gopro', 'Find your gym buddies', 'Add friends, check in together and take on weekly challenges')}
  </div>
  <label for="fb">Send us feedback</label>
  <textarea id="fb" rows="4" maxlength="2000" placeholder="Ideas, bugs, or what you love about Setmate"></textarea>
  <button class="btn" style="width:100%;margin-top:10px" data-a="sendfb">Send feedback</button>`);
  // The textarea shouldn't grab focus and pop up the keyboard right away
  document.activeElement && document.activeElement.blur();
}
async function share() {
  const url = location.origin,
    text = 'I’m tracking my workouts and food on Setmate. Join me!';
  try {
    if (navigator.share) await navigator.share({ title: 'Setmate', text, url });
    else {
      await navigator.clipboard.writeText(text + ' ' + url);
      toast('Link copied');
    }
  } catch (e) {
    if (e.name !== 'AbortError') toast('Couldn’t share the link');
  }
}
async function sendFeedback(b) {
  const v = $('#fb').value.trim();
  if (!v) {
    toast('Write a message first');
    return;
  }
  b.disabled = true;
  try {
    await DB.feedback(v);
    closeSheet();
    toast('Thanks for your feedback!');
  } catch (x) {
    toast(x.message);
    b.disabled = false;
  }
}

// ---- Terms and conditions ----
// NOTE: a plain-language starting point. Have it checked by a lawyer
// before the app is public.
const TERMS = [
  [
    'About Setmate',
    'Setmate is an app for sharing workouts, tracking your training and logging what you eat. By creating an account or using the app you agree to these terms.',
  ],
  [
    'Your account',
    'You need to be at least 16 to use Setmate. Keep your password private and tell us if you think someone else has used your account. You are responsible for what happens on your account.',
  ],
  [
    'Health and safety',
    'Workouts, exercise tips, calorie targets and macros in Setmate are general information, not medical advice. Calorie targets are estimates based on a standard formula. Talk to a doctor before starting a new training or diet plan, especially if you have an injury, a health condition or are pregnant. Stop any exercise that causes pain. You train at your own risk.',
  ],
  [
    'What you post',
    'You own the workouts, photos, comments and other content you add. Workouts you post, and your comments and reactions on posts, are visible to everyone using Setmate, together with your name and username. Gym check-ins and their photos are only shared with your buddies. You give Setmate permission to store and show your content in this way. Don’t post anything illegal, hateful, sexual, or that belongs to someone else, and don’t harass other people. We can remove content or close accounts that break these rules.',
  ],
  [
    'Your data',
    'We store your email, username, profile, measurements, records, check-in photos, food log and any feedback you send. Your password is stored only as a secure hash, so nobody can read it. We use your data only to run the app, and we don’t sell it. You can change your email and password in Settings, and Delete my account removes your account and all of this data for good.',
  ],
  [
    'Setmate Pro',
    'Pro features (buddies, gym calendar and challenges) are free for everyone for now. If paid plans are added, the price and billing terms will be shown before you pay. Your name and username can be found by other users so they can add you as a buddy; you only become buddies when you accept.',
  ],
  [
    'Changes and availability',
    'We may update the app and these terms. If the changes are important we’ll tell you in the app. We try to keep Setmate running, but we can’t promise it will always be available or free of errors.',
  ],
  ['Contact', 'Questions about these terms? Send us a message from Settings › Support the app.'],
];
function termsSheet() {
  sheet(`<h3>Terms and conditions</h3>
  <p class="hint" style="margin-top:0">Last updated 30 November 2026</p>
  <div class="terms">${TERMS.map(([h, t], i) => `<h4>${i + 1}. ${esc(h)}</h4><p>${esc(t)}</p>`).join('')}</div>
  <button class="btn" style="width:100%;margin-top:14px" data-a="close">Close</button>`);
}

document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-a]');
  if (!b) return;
  const a = b.dataset.a;
  if (a === 'settings' || a === 'profile') {
    meView = a === 'settings' ? 'settings' : 'profile';
    render();
    $('#main').scrollTop = 0;
  } else if (a === 'emailsheet') emailSheet();
  else if (a === 'saveemail') saveEmail(b);
  else if (a === 'pwsheet') pwSheet();
  else if (a === 'savepw') savePw(b);
  else if (a === 'supportsheet') supportSheet();
  else if (a === 'share') share();
  else if (a === 'sendfb') sendFeedback(b);
  else if (a === 'gopro') {
    closeSheet();
    tab = 'bud';
    render();
  } else if (a === 'terms') termsSheet();
});

// =====================================================================
// FOOD: daily calorie log and targets for your training and goal
// Food values are per 100 g (or 100 ml). pc = grams in one piece / scoop.
// Entries are saved on the server (food_entries table).
// =====================================================================

// [name, kcal, protein, carbs, fat, piece grams, piece name, 'ml' for drinks]
const FOODS = [
  ['Chicken breast (cooked)', 165, 31, 0, 3.6],
  ['Salmon (cooked)', 208, 20, 0, 13, 125, 'fillet'],
  ['Lean beef mince 5% (cooked)', 176, 26, 0, 8],
  ['Tuna (canned in water)', 116, 26, 0, 1, 112, 'can'],
  ['Eggs', 143, 12.6, 0.7, 9.5, 50, 'egg'],
  ['Egg whites', 52, 11, 0.7, 0.2],
  ['Greek yogurt 0%', 59, 10, 3.6, 0.4, 170, 'pot'],
  ['Cottage cheese', 98, 11, 3.4, 4.3],
  ['Milk (semi-skimmed)', 46, 3.4, 4.8, 1.7, 250, 'glass', 'ml'],
  ['Whey protein', 400, 80, 8, 6, 30, 'scoop'],
  ['Protein bar', 350, 30, 35, 10, 60, 'bar'],
  ['Tofu (firm)', 144, 17, 3, 9],
  ['Lentils (cooked)', 116, 9, 20, 0.4],
  ['Chickpeas (cooked)', 164, 8.9, 27, 2.6],
  ['White rice (cooked)', 130, 2.7, 28, 0.3],
  ['Brown rice (cooked)', 123, 2.7, 26, 1],
  ['Pasta (cooked)', 158, 5.8, 31, 0.9],
  ['Quinoa (cooked)', 120, 4.4, 21, 1.9],
  ['Oats', 389, 17, 66, 7, 40, 'bowl'],
  ['Granola', 471, 10, 64, 20],
  ['Wholegrain bread', 247, 13, 41, 3.4, 35, 'slice'],
  ['Potatoes (boiled)', 87, 1.9, 20, 0.1],
  ['Sweet potato (baked)', 90, 2, 21, 0.2, 150, 'potato'],
  ['Banana', 89, 1.1, 23, 0.3, 120, 'banana'],
  ['Apple', 52, 0.3, 14, 0.2, 180, 'apple'],
  ['Orange', 47, 0.9, 12, 0.1, 150, 'orange'],
  ['Blueberries', 57, 0.7, 14, 0.3],
  ['Broccoli', 34, 2.8, 7, 0.4],
  ['Spinach', 23, 2.9, 3.6, 0.4],
  ['Mixed salad', 17, 1.2, 3, 0.2],
  ['Avocado', 160, 2, 9, 15, 150, 'avocado'],
  ['Hummus', 166, 8, 14, 10],
  ['Olive oil', 884, 0, 0, 100, 14, 'tbsp'],
  ['Peanut butter', 588, 25, 20, 50, 16, 'tbsp'],
  ['Almonds', 579, 21, 22, 50],
  ['Cheddar cheese', 403, 25, 1.3, 33],
  ['Dark chocolate 70%', 598, 7.8, 46, 43],
  ['Pizza', 266, 11, 33, 10, 107, 'slice'],
  ['French fries', 312, 3.4, 41, 15],
  ['Orange juice', 45, 0.7, 10, 0.2, 250, 'glass', 'ml'],
  ['Cola', 42, 0, 10.6, 0, 330, 'can', 'ml'],
  ['Beer', 43, 0.5, 3.6, 0, 500, 'pint', 'ml'],
].map(([n, kcal, p, c, f, pc, pn, ml]) => ({ n, kcal, p, c, f, pc, pn, u: ml || 'g' }));

const MEALS = [
  ['breakfast', 'Breakfast'],
  ['lunch', 'Lunch'],
  ['dinner', 'Dinner'],
  ['snack', 'Snacks'],
];
const WTYPES = [
  ['strength', 'Strength'],
  ['hiit', 'HIIT'],
  ['cardio', 'Cardio'],
  ['endurance', 'Endurance'],
  ['mixed', 'Mixed'],
];
const GOALS = [
  ['lose', 'Lose fat'],
  ['maintain', 'Maintain'],
  ['gain', 'Build muscle'],
  ['perf', 'Performance'],
];
const LIFE = [
  ['desk', 'Mostly sitting (desk job)'],
  ['feet', 'On my feet a lot'],
  ['active', 'Physical job'],
];
let fdayPicked = false; // true while you look at another day than today
let food = {}, // day -> list of entries
  fday = null,
  fsub = 'log',
  fsel = null;
const r0 = (n) => Math.round(n);
const r1 = (n) => Math.round(n * 10) / 10;
const calSet = () =>
  (me.cal = Object.assign(
    { sex: '', age: '', type: 'strength', days: 3, life: 'desk', goal: 'maintain' },
    me.cal,
  ));

// ---- Daily targets ----
// Mifflin-St Jeor for resting energy, times an activity factor built from
// your workout type, gym days per week and daily life, then adjusted for the goal.
function targets() {
  const c = calSet(),
    w = +me.m.weight,
    h = +me.m.height,
    a = +c.age;
  if (!(w > 0 && h > 0 && a > 0 && c.sex)) return null;
  const bmr = 10 * w + 6.25 * h - 5 * a + (c.sex === 'm' ? 5 : -161);
  const perDay = { strength: 0.045, hiit: 0.065, cardio: 0.06, endurance: 0.075, mixed: 0.055 }[c.type];
  const fac = Math.min(2.1, 1.2 + { desk: 0, feet: 0.1, active: 0.2 }[c.life] + c.days * perDay);
  const tdee = bmr * fac;
  let kcal = {
    lose: tdee - Math.min(750, tdee * 0.2),
    maintain: tdee,
    gain: tdee + Math.min(400, tdee * 0.1),
    perf: tdee * 1.05,
  }[c.goal];
  kcal = Math.max(kcal, c.sex === 'm' ? 1500 : 1200);
  kcal = Math.round(kcal / 10) * 10;
  const pk = { lose: 2.2, maintain: 1.6, gain: 1.8, perf: c.type === 'endurance' ? 1.4 : 1.6 }[c.goal];
  const p = r0(w * pk),
    f = r0(Math.max(w * 0.6, (kcal * (c.type === 'endurance' ? 0.22 : 0.27)) / 9)),
    carbs = r0(Math.max(0, (kcal - p * 4 - f * 9) / 4));
  return { bmr: r0(bmr), tdee: Math.round(tdee / 10) * 10, kcal, p, c: carbs, f };
}
const totals = (l) =>
  l.reduce(
    (t, e) => ({ kcal: t.kcal + e.kcal, p: t.p + e.protein, c: t.c + e.carbs, f: t.f + e.fat }),
    { kcal: 0, p: 0, c: 0, f: 0 },
  );
const dayLabel = (d) => (d === off(0) ? 'Today' : d === off(1) ? 'Yesterday' : dl(d));
const qtyText = (e) =>
  e.unit === 'g' || e.unit === 'ml' ? r1(e.qty) + ' ' + e.unit : r1(e.qty) + ' × ' + e.unit;

// ---- Food screen ----
function foodView() {
  if (!fday || !fdayPicked) fday = off(0); // keeps following today, also past midnight
  calSet();
  const m = $('#main');
  const seg = `<div class="seg">${[
    ['log', 'Food log'],
    ['goal', 'My targets'],
  ]
    .map(([k, l]) => `<button class="${fsub === k ? 'on' : ''}" data-a="f-sub" data-s="${k}">${l}</button>`)
    .join('')}</div>`;
  if (fsub === 'goal') {
    m.innerHTML = seg + goalHTML();
    return;
  }
  const d = fday,
    l = food[d];
  if (!l) {
    m.innerHTML = seg + dayNav() + '<p class="empty">Loading…</p>';
    DB.food(d)
      .then((x) => {
        food[d] = x;
        if (tab === 'food' && fsub === 'log' && fday === d) foodView();
      })
      .catch((e) => toast(e.message));
    return;
  }
  m.innerHTML = seg + dayNav() + summaryHTML(l) + quoteHTML('food', 'food') + MEALS.map(([k, n]) => mealHTML(k, n, l)).join('');
}
function dayNav() {
  return `<div class="row daynav"><button class="pill" data-a="f-day" data-s="-1" aria-label="Previous day">‹</button><b>${dayLabel(fday)}</b><button class="pill" data-a="f-day" data-s="1" aria-label="Next day" ${fday >= off(0) ? 'disabled' : ''}>›</button></div>`;
}
function summaryHTML(l) {
  const t = totals(l),
    g = targets();
  if (!g)
    return `<div class="card kc"><div class="kc-big"><b>${r0(t.kcal)}</b><small>kcal eaten</small></div><p class="hint" style="margin:8px 0 10px">Set your body stats, workouts and goal to get a daily calorie target.</p><button class="btn" data-a="f-sub" data-s="goal">Set my targets</button></div>`;
  const left = g.kcal - t.kcal,
    over = left < 0;
  // one ring per number, all around the same centre: kcal, protein, carbs, fat
  const rings = [
    ['kcal', t.kcal, g.kcal, 'Calories', 'kcal'],
    ['p', t.p, g.p, 'Protein', 'g'],
    ['c', t.c, g.c, 'Carbs', 'g'],
    ['f', t.f, g.f, 'Fat', 'g'],
  ];
  const svg = rings
    .map(([k, v, max], i) => {
      const R = 45 - i * 9.5,
        C = 2 * Math.PI * R,
        pct = max ? Math.min(1, v / max) : 0;
      return `<circle class="t" cx="50" cy="50" r="${R}"/><circle class="v ${k}${k === 'kcal' && over ? ' over' : ''}" cx="50" cy="50" r="${R}" stroke-dasharray="${C}" stroke-dashoffset="${C * (1 - pct)}"/>`;
    })
    .join('');
  return `<div class="card kc"><div class="row" style="align-items:center;gap:18px">
    <div class="rings4"><svg viewBox="0 0 100 100" role="img" aria-label="${r0(t.kcal)} of ${g.kcal} kcal, protein ${r0(t.p)} of ${g.p} g, carbs ${r0(t.c)} of ${g.c} g, fat ${r0(t.f)} of ${g.f} g">${svg}</svg><div class="mid"><b>${r0(Math.abs(left))}</b><small>${over ? 'kcal over' : 'kcal left'}</small></div></div>
    <div class="legend">${rings.map(([k, v, max, n, u]) => `<div class="lg"><i class="${k}"></i><span>${n}</span><b>${r0(v)}<small> / ${max} ${u}</small></b></div>`).join('')}</div></div>
    <p class="hint" style="margin:12px 2px 0">Goal: ${GOALS.find((x) => x[0] === me.cal.goal)[1]}</p></div>`;
}

function mealHTML(k, n, l) {
  const es = l.filter((e) => e.meal === k),
    kc = r0(totals(es).kcal);
  return `<div class="card meal"><div class="row" style="align-items:center"><h3 style="flex:1;margin:0;font-size:17px">${n}</h3>${es.length ? `<small class="mk">${kc} kcal</small>` : ''}<button class="fbtn" data-a="f-open" data-m="${k}">+ Add</button></div>
  ${es.map((e) => `<div class="fe"><div style="flex:1"><b>${esc(e.name)}</b><small>${esc(qtyText(e))} · P ${r0(e.protein)} · C ${r0(e.carbs)} · F ${r0(e.fat)}</small></div><span class="mk">${r0(e.kcal)}</span><button class="x" data-a="f-rm" data-id="${e.id}" aria-label="Remove ${esc(e.name)}">×</button></div>`).join('')}</div>`;
}

// ---- Targets screen ----
function goalHTML() {
  const c = me.cal,
    chips = (act, list, v) =>
      `<div class="chips">${list.map(([k, l]) => `<button class="chip ${v === k ? 'pick' : 'sel'}" data-a="${act}" data-s="${k}" aria-pressed="${v === k}">${l}</button>`).join('')}</div>`;
  return `<h2 style="margin-top:4px">About you</h2>
  ${chips('f-sex', [['f', 'Female'], ['m', 'Male']], c.sex)}
  <div class="grid3i" style="margin-top:8px">
    <div class="fld"><label for="c-age">Age</label><input id="c-age" type="number" min="14" max="100" inputmode="numeric" data-c="age" value="${esc(c.age)}" placeholder="0"></div>
    <div class="fld"><label for="c-h">Height</label><div class="row" style="align-items:baseline"><input id="c-h" type="number" min="0" inputmode="decimal" data-m="height" value="${esc(me.m.height || '')}" placeholder="0"><span>cm</span></div></div>
    <div class="fld"><label for="c-w">Weight</label><div class="row" style="align-items:baseline"><input id="c-w" type="number" min="0" inputmode="decimal" data-m="weight" value="${esc(me.m.weight || '')}" placeholder="0"><span>kg</span></div></div>
  </div>
  <h2>Your workouts</h2>
  ${chips('f-type', WTYPES, c.type)}
  <div class="card" style="margin-top:10px"><b>Workouts per week</b><div class="row" style="align-items:center;margin-top:8px"><button class="pill" data-a="f-days" data-s="-1" aria-label="Fewer days">−</button><b style="font-size:22px;min-width:30px;text-align:center">${c.days}</b><button class="pill" data-a="f-days" data-s="1" aria-label="More days">+</button></div>
  <label for="c-life" class="lbl">Outside the gym</label>
  <select id="c-life" data-c="life">${LIFE.map(([k, l]) => `<option value="${k}" ${c.life === k ? 'selected' : ''}>${l}</option>`).join('')}</select></div>
  <h2>Your goal</h2>
  ${chips('f-goal', GOALS, c.goal)}
  <div id="tres">${resHTML()}</div>`;
}
function resHTML() {
  const g = targets();
  if (!g)
    return '<p class="empty" style="margin-top:14px">Add your sex, age, height and weight to see your targets.</p>';
  const why = {
    lose: 'A moderate deficit so you lose fat while keeping your strength. Extra protein protects muscle.',
    maintain: 'Matches what you burn, so your weight stays steady while you train.',
    gain: 'A small surplus for lean muscle gain without too much fat.',
    perf: 'A little above maintenance with plenty of carbs to fuel hard sessions.',
  }[me.cal.goal];
  return `<div class="card kc" style="margin-top:14px"><div class="kc-big"><b>${g.kcal}</b><small>kcal per day</small></div>
  <div class="grid3"><div><b>${g.p} g</b><small>Protein</small></div><div><b>${g.c} g</b><small>Carbs</small></div><div><b>${g.f} g</b><small>Fat</small></div></div>
  <p class="hint" style="margin-bottom:0">${why} You burn about ${g.tdee} kcal a day (${g.bmr} at rest).</p></div>
  <p class="hint">This is an estimate, not medical advice. Check your weight weekly and adjust by 100–200 kcal if it isn’t moving the way you want.</p>`;
}

// ---- Add food sheet ----
const nowMeal = () => {
  const h = new Date().getHours();
  return h < 11 ? 'breakfast' : h < 15 ? 'lunch' : h >= 17 && h < 22 ? 'dinner' : 'snack';
};
function addSheet(meal) {
  fsel = null;
  const rec = (me.fr || []).map((n) => FOODS.findIndex((f) => f.n === n)).filter((i) => i > -1);
  sheet(`<h3>Add food</h3>
  <input id="fq" type="search" placeholder="Search foods" aria-label="Search foods" autocomplete="off">
  ${rec.length ? `<p class="hint" style="margin:10px 2px 6px">Recent</p><div class="chips">${rec.map((i) => `<button class="chip" data-a="f-pick" data-i="${i}">${esc(FOODS[i].n)}</button>`).join('')}</div>` : ''}
  <div id="fr" class="flist">${foodList('')}</div>
  <div id="fdet"></div>
  <input type="hidden" id="fmeal0" value="${meal || nowMeal()}">`);
}
function foodList(q) {
  q = q.trim().toLowerCase();
  const l = FOODS.map((f, i) => [f, i]).filter(([f]) => f.n.toLowerCase().includes(q));
  return (
    l
      .map(
        ([f, i]) =>
          `<button class="fo" data-a="f-pick" data-i="${i}"><span>${esc(f.n)}</span><small>${f.kcal} kcal / 100 ${f.u}</small></button>`,
      )
      .join('') +
    `<button class="fo cu" data-a="f-custom"><span>${l.length ? 'Not here? ' : 'Nothing found. '}Add a custom food</span><small>›</small></button>`
  );
}
function detailHTML() {
  const meal = $('#fmeal0').value,
    addBtn = `<button class="btn" style="width:100%;margin-top:14px" data-a="f-add">Add to ${esc(dayLabel(fday).toLowerCase())}</button>`;
  const mealSel = `<label for="fmeal">Meal</label><select id="fmeal">${MEALS.map(([k, n]) => `<option value="${k}" ${k === meal ? 'selected' : ''}>${n}</option>`).join('')}</select>`;
  if (fsel.custom)
    return `<h2 style="margin-left:0">Custom food</h2>
    <label for="cn">Name</label><input id="cn" maxlength="60" placeholder="e.g. Homemade lasagne">
    <div class="grid"><div><label for="cq">Amount eaten</label><input id="cq" type="number" min="0" step="any" inputmode="decimal" value="1"></div>
    <div><label for="cu">Unit</label><input id="cu" maxlength="12" value="portion"></div></div>
    <label for="ck">Calories for that amount</label><input id="ck" type="number" min="0" inputmode="numeric" placeholder="kcal">
    <div class="grid3i"><div><label for="cp">Protein g</label><input id="cp" type="number" min="0" step="any" inputmode="decimal" placeholder="0"></div><div><label for="cc">Carbs g</label><input id="cc" type="number" min="0" step="any" inputmode="decimal" placeholder="0"></div><div><label for="cf">Fat g</label><input id="cf" type="number" min="0" step="any" inputmode="decimal" placeholder="0"></div></div>
    ${mealSel}${addBtn}`;
  const f = fsel;
  return `<h2 style="margin-left:0">${esc(f.n)}</h2>
  <div class="grid"><div><label for="fqty">Quantity</label><input id="fqty" type="number" min="0" step="any" inputmode="decimal" value="${f.pc ? 1 : 100}"></div>
  <div><label for="funit">Unit</label><select id="funit">${f.pc ? `<option value="pc">${esc(f.pn)} (${f.pc} ${f.u})</option>` : ''}<option value="g">${f.u === 'ml' ? 'ml' : 'grams'}</option></select></div></div>
  ${mealSel}
  <div class="prev" id="fprev"></div>${addBtn}`;
}
// Works out kcal and macros for the chosen food and amount
function portion() {
  const f = fsel,
    q = +$('#fqty').value || 0,
    pc = $('#funit').value === 'pc',
    k = (pc ? q * f.pc : q) / 100;
  return {
    name: f.n,
    qty: q,
    unit: pc ? f.pn : f.u,
    kcal: r1(f.kcal * k),
    protein: r1(f.p * k),
    carbs: r1(f.c * k),
    fat: r1(f.f * k),
  };
}
function prevHTML() {
  const p = portion();
  return `<b>${r0(p.kcal)} kcal</b><span>P ${r0(p.protein)} g · C ${r0(p.carbs)} g · F ${r0(p.fat)} g</span>`;
}
async function addFood(b) {
  let e;
  if (fsel.custom) {
    e = {
      name: $('#cn').value.trim(),
      qty: +$('#cq').value || 0,
      unit: $('#cu').value.trim() || 'portion',
      kcal: +$('#ck').value,
      protein: +$('#cp').value || 0,
      carbs: +$('#cc').value || 0,
      fat: +$('#cf').value || 0,
    };
    if (!e.name || !e.qty || $('#ck').value === '') {
      toast('Add a name, amount and calories');
      return;
    }
  } else {
    e = portion();
    if (!e.qty) {
      toast('Enter how much you ate');
      return;
    }
    me.fr = [e.name, ...(me.fr || []).filter((n) => n !== e.name)].slice(0, 6);
    save();
  }
  e.day = fday;
  e.meal = $('#fmeal').value;
  b.disabled = true;
  try {
    const saved = await DB.addFood(e);
    (food[fday] = food[fday] || []).push(saved);
    closeSheet();
    foodView();
    toast(`Added ${r0(saved.kcal)} kcal` + (saved.pending ? ' (it syncs when you’re back online)' : ''));
  } catch (x) {
    toast(x.message);
    b.disabled = false;
  }
}
function foodAction(a, b) {
  const s = b.dataset.s;
  if (a === 'f-sub') {
    fsub = s;
    foodView();
  } else if (a === 'f-day') {
    const d = new Date(fday + 'T00:00');
    d.setDate(d.getDate() + +s);
    fday = iso(d) > off(0) ? off(0) : iso(d);
    fdayPicked = fday !== off(0);
    foodView();
  } else if (a === 'f-open') addSheet(b.dataset.m);
  else if (a === 'f-pick' || a === 'f-custom') {
    fsel = a === 'f-custom' ? { custom: 1 } : FOODS[+b.dataset.i];
    $('#fdet').innerHTML = detailHTML();
    if (!fsel.custom) $('#fprev').innerHTML = prevHTML();
    $('#fdet').scrollIntoView({ behavior: still ? 'auto' : 'smooth', block: 'start' });
    const i = $(fsel.custom ? '#cn' : '#fqty');
    i.focus({ preventScroll: true });
    if (!fsel.custom) i.select();
  } else if (a === 'f-add') addFood(b);
  else if (a === 'f-rm') {
    const id = b.dataset.id;
    DB.removeFood(id)
      .then(() => {
        food[fday] = food[fday].filter((e) => e.id !== id);
        foodView();
      })
      .catch((e) => toast(e.message));
  } else if (a === 'f-sex' || a === 'f-type' || a === 'f-goal') {
    me.cal[{ 'f-sex': 'sex', 'f-type': 'type', 'f-goal': 'goal' }[a]] = s;
    save();
    foodView();
  } else if (a === 'f-days') {
    me.cal.days = Math.min(7, Math.max(0, me.cal.days + +s));
    save();
    foodView();
  }
}
document.addEventListener('input', (e) => {
  const t = e.target;
  if (t.id === 'fq') $('#fr').innerHTML = foodList(t.value);
  else if ((t.id === 'fqty' || t.id === 'funit') && fsel && !fsel.custom)
    $('#fprev').innerHTML = prevHTML();
  else if (t.dataset.c) {
    me.cal[t.dataset.c] = t.value;
    save();
  }
  if ((t.dataset.c || t.dataset.m) && $('#tres')) $('#tres').innerHTML = resHTML();
});

// ---- Installable app (Android / desktop Chrome) ----
let installEvt = null;
addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  installEvt = e;
  if (tab === 'me' && meView === 'settings') settingsView();
});
addEventListener('appinstalled', () => {
  installEvt = null;
  toast('Setmate is on your home screen');
});
document.addEventListener('click', async (e) => {
  if (!e.target.closest('[data-a="install"]') || !installEvt) return;
  installEvt.prompt();
  await installEvt.userChoice;
  installEvt = null;
  if (meView === 'settings') settingsView();
});
if ('serviceWorker' in navigator && (location.protocol === 'https:' || ['localhost', '127.0.0.1'].includes(location.hostname)))
  navigator.serviceWorker.register('/sw.js').catch(() => {});
// Home-screen shortcuts open a tab (?tab=food) or the workout form (?new=1)
function openShortcut() {
  const q = new URLSearchParams(location.search);
  if (q.has('tab') || q.has('new')) history.replaceState(null, '', '/');
  if (['feed', 'bud', 'food', 'me'].includes(q.get('tab'))) {
    tab = q.get('tab');
    render();
  }
  if (q.has('new')) newPost();
}

// ---- Coming back to the app after a while ----
// Checks the login is still valid, moves the food log to the new day,
// refreshes the feed and buddy requests, and redraws dates and greetings.
let lastSeen = Date.now(),
  lastDay = off(0);
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState !== 'visible' || !user) return;
  const away = Date.now() - lastSeen;
  lastSeen = Date.now();
  if (away < 30000 && off(0) === lastDay) return;
  if (off(0) !== lastDay) {
    lastDay = off(0);
    if (!fdayPicked) fday = off(0);
  }
  DB.checkSession();
  loadRequests();
  if (tab === 'bud') {
    bud.loaded = false; // reload buddies' check-ins
  }
  if (!document.querySelector('.scrim')) render();
});
addEventListener('pagehide', () => (lastSeen = Date.now()));
// Signed out somewhere else: show the log in screen with a note
addEventListener('db-auth-changed', (e) => {
  if (e.detail.signedIn || !user || leaving) return;
  sessionStorage.setItem('setmate-signed-out', '1');
  location.reload();
});
// A save that waited for the connection was refused later
addEventListener('db-write-failed', (e) => {
  toast('Couldn’t save your ' + e.detail.what + ': ' + e.detail.message);
  feedAt = 0;
  food = {};
  if (!document.querySelector('.scrim')) render();
});

// ---- Start: open the saved session, or show the log in screen ----
// firebase.js is a module, so it may finish loading after this file
async function start() {
  const u = await DB.currentUser();
  if (u) {
    try {
      await loadAccount();
      openShortcut();
      DB.checkSession();
      return;
    } catch (e) {
      toast(e.message);
    }
  }
  render();
}
if (window.DB) start();
else addEventListener('db-ready', start, { once: true });
