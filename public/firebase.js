// =====================================================================
// SETMATE DATA LAYER: accounts (Firebase Authentication) and data (Firestore)
// app.js only talks to window.DB, defined here.
//
// Firestore layout
//   users/{uid}                 username, email, me (profile), posts
//   users/{uid}/checkins/{day}  gym check-ins with their photo
//   users/{uid}/replies/{id}    your replies on buddies' check-ins
//   users/{uid}/food/{id}       food log entries
//   usernames/{name}            { uid }  keeps usernames unique
//   feedback/{id}               messages from Settings > Support the app
//   profiles/{uid}              public card: name, username, colour (searchable)
//   buddyRequests/{from_to}     a pending "be my gym buddy" request
//   buddies/{uidA_uidB}         two people who are buddies (ids sorted)
//   users/{uid}/checkins/{day}/replies/{id}  buddies' replies on a check-in
//   posts/{id}                  shared workout posts (everyone signed in sees them)
//                               rx = reactions per person, cc = comment count
//   posts/{id}/comments/{id}    comments and sent workouts
// =====================================================================
import { initializeApp } from 'https://www.gstatic.com/firebasejs/13.4.0/firebase-app.js';
import {
  getAuth,
  connectAuthEmulator,
  onAuthStateChanged,
  createUserWithEmailAndPassword,
  signInWithEmailAndPassword,
  signOut,
  sendPasswordResetEmail,
  EmailAuthProvider,
  reauthenticateWithCredential,
  updatePassword,
  verifyBeforeUpdateEmail,
  deleteUser,
} from 'https://www.gstatic.com/firebasejs/13.4.0/firebase-auth.js';
import {
  initializeFirestore,
  connectFirestoreEmulator,
  persistentLocalCache,
  persistentMultipleTabManager,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  addDoc,
  collection,
  getDocs,
  query,
  where,
  runTransaction,
  writeBatch,
  serverTimestamp,
  orderBy,
  limit,
  startAfter,
  deleteField,
  increment,
  collectionGroup,
} from 'https://www.gstatic.com/firebasejs/13.4.0/firebase-firestore.js';
import { firebaseConfig } from './firebase-config.js';

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
// Local cache: the app keeps working offline and syncs when back online
const db = initializeFirestore(app, {
  localCache: persistentLocalCache({ tabManager: persistentMultipleTabManager() }),
  ignoreUndefinedProperties: true,
  // Plain requests instead of a streaming connection: some mobile networks,
  // office Wi-Fi and antivirus proxies break streaming, and Setmate only loads
  // and saves (it doesn't listen for live updates), so this costs nothing.
  experimentalForceLongPolling: true,
});
const EMULATOR = firebaseConfig.projectId.startsWith('demo-');
if (EMULATOR) {
  const host = location.hostname || 'localhost';
  connectAuthEmulator(auth, `http://${host}:9099`, { disableWarnings: true });
  connectFirestoreEmulator(db, host, 8080);
}

// Friendly messages for Firebase error codes
const MSG = {
  'auth/email-already-in-use': 'That email already has an account',
  'auth/invalid-email': 'Enter a valid email',
  'auth/weak-password': 'Password needs at least 8 characters',
  'auth/invalid-credential': 'Wrong email or password',
  'auth/wrong-password': 'That password isn’t right',
  'auth/user-not-found': 'Wrong email or password',
  'auth/too-many-requests': 'Too many attempts, try again later',
  'auth/network-request-failed': 'No connection. Check your internet and try again',
  'auth/requires-recent-login': 'Please log out and in again, then retry',
  'permission-denied': 'You don’t have permission to do that',
  unavailable: 'No connection. Check your internet and try again',
};
const nice = (e) => new Error(MSG[e && e.code] || (e && e.message) || 'Something went wrong');
const wrap =
  (fn) =>
  async (...a) => {
    try {
      return await fn(...a);
    } catch (e) {
      throw e instanceof Error && !e.code ? e : nice(e);
    }
  };

const uid = () => {
  if (!auth.currentUser) throw new Error('Please log in');
  return auth.currentUser.uid;
};
const userRef = () => doc(db, 'users', uid());
const sub = (name) => collection(db, 'users', uid(), name);
const USER = /^[a-zA-Z0-9_.]{3,24}$/;
const PAGE = 25; // posts per feed page
// The public, searchable card for a person (no email or other private data)
const COLORS = ['#8B5CF6', '#2F855A', '#E0527A', '#3B82C4', '#E08A1E', '#1F9D8A', '#7C3AED'];
const colorFor = (id) => COLORS[[...String(id)].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 7) % COLORS.length];
// kw = the start (2+ letters) of every word in the name and username, so a
// search for "pop" finds "Ana Pop" and "lifts" finds "@ana_lifts"
function searchWords(username, name) {
  const words = `${name} ${username} ${username.replace(/[._]/g, ' ')}`.toLowerCase().split(/\s+/).filter(Boolean);
  const kw = new Set();
  words.forEach((w) => {
    for (let i = 2; i <= Math.min(w.length, 15); i++) kw.add(w.slice(0, i));
  });
  return [...kw].slice(0, 120);
}
const publicCard = (username, name, id, chW = '') => ({
  u: username,
  ul: username.toLowerCase(),
  n: String(name || '').slice(0, 40),
  nl: String(name || '').slice(0, 40).toLowerCase(),
  kw: searchWords(username, String(name || '').slice(0, 40)),
  c: colorFor(id),
  chW,
});
const pairId = (a, b) => (a < b ? a + '_' + b : b + '_' + a);
const fromProfile = (d) => ({ uid: d.id, ...d.data() });
// Check-ins and replies live in their own documents (photos are big),
// so they are kept out of the main profile document.
const strip = (me) => {
  const { chk, rp, ...rest } = me;
  return rest;
};
async function reauth(password) {
  const u = auth.currentUser;
  await reauthenticateWithCredential(u, EmailAuthProvider.credential(u.email, String(password || '')));
}
async function deleteAll(name) {
  const snap = await getDocs(sub(name));
  for (let i = 0; i < snap.docs.length; i += 400) {
    const b = writeBatch(db);
    snap.docs.slice(i, i + 400).forEach((d) => b.delete(d.ref));
    await b.commit();
  }
}

// ---- Saving when the connection is slow or gone ----
// Firestore keeps every write on the device and sends it when it can. We wait
// up to 2 s for the server (so mistakes like a rule rejection still show up),
// then carry on. `true` = still waiting to sync. A later failure is reported
// with the "db-write-failed" event, so the app can tell the person.
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function commit(p, what) {
  let done = false,
    err = null;
  p.then(
    () => (done = true),
    (e) => {
      err = e;
      done = true;
    },
  );
  const wait = navigator.onLine ? 20 : 2; // x 100 ms
  for (let i = 0; i < wait && !done; i++) await sleep(100);
  if (err) throw err;
  if (done) return false;
  p.catch((e) =>
    window.dispatchEvent(new CustomEvent('db-write-failed', { detail: { what, message: nice(e).message } })),
  );
  return true;
}

// Creates a new account's username, profile and public card in one go
function createAccountDocs(user, username) {
  const nameRef = doc(db, 'usernames', username.toLowerCase());
  return runTransaction(db, async (tx) => {
    if ((await tx.get(nameRef)).exists()) throw new Error('That username is taken');
    tx.set(nameRef, { uid: user.uid });
    tx.set(doc(db, 'users', user.uid), {
      username,
      email: user.email,
      createdAt: serverTimestamp(),
      me: { name: '', handle: '@' + username },
      posts: [],
    });
    tx.set(doc(db, 'profiles', user.uid), publicCard(username, '', user.uid));
  });
}
const checkUsername = (username) => {
  username = String(username || '').trim().replace(/^@/, '');
  if (!USER.test(username)) throw new Error('Username needs 3–24 letters, numbers, dots or underscores');
  return username;
};
// Links in password-reset and email-change emails bring people back here
const backHere = () => ({ url: location.origin + '/' });

let firstAuth;
const authReady = new Promise((r) => (firstAuth = r));
let authSeen = false;
onAuthStateChanged(auth, (u) => {
  if (!authSeen) {
    authSeen = true;
    firstAuth(u);
    return;
  }
  // later changes, e.g. logged out because the password changed on another device
  window.dispatchEvent(new CustomEvent('db-auth-changed', { detail: { signedIn: !!u } }));
});

window.DB = {
  emulator: EMULATOR,
  // Resolves with the signed-in user (or null) once Firebase has checked
  currentUser: () => authReady,

  register: wrap(async (email, username, password) => {
    username = checkUsername(username);
    if (String(password).length < 8) throw new Error('Password needs at least 8 characters');
    if ((await getDoc(doc(db, 'usernames', username.toLowerCase()))).exists())
      throw new Error('That username is taken');
    const cred = await createUserWithEmailAndPassword(auth, String(email).trim(), password);
    try {
      await createAccountDocs(cred.user, username);
    } catch (e) {
      // undo the login so the email can be used again; if even that fails
      // (e.g. the connection dropped), "finish setup" picks it up next time
      await deleteUser(cred.user).catch(() => {});
      throw e;
    }
  }),
  // For an account whose sign-up was interrupted: choose the username now
  finishSetup: wrap(async (username) => {
    username = checkUsername(username);
    await createAccountDocs(auth.currentUser, username);
  }),
  // Checks with Google that this login is still valid (password not changed
  // elsewhere, account not deleted). If not, logs out here too.
  checkSession: wrap(async () => {
    if (!auth.currentUser) return;
    try {
      await auth.currentUser.getIdToken(true);
    } catch (e) {
      if (/user-token-expired|user-token-revoked|invalid-refresh-token|user-disabled|user-not-found|invalid-user-token/.test(e.code || ''))
        await signOut(auth);
    }
  }),

  login: wrap(async (email, password) => {
    try {
      await signInWithEmailAndPassword(auth, String(email).trim(), password);
    } catch (e) {
      // Same message either way, so nobody can find out which emails have accounts
      if (['auth/wrong-password', 'auth/user-not-found', 'auth/invalid-credential'].includes(e.code))
        throw new Error('Wrong email or password');
      throw e;
    }
  }),
  logout: wrap(() => signOut(auth)),
  resetPassword: wrap((email) => sendPasswordResetEmail(auth, String(email).trim(), backHere())),

  // Everything the app needs after logging in
  load: wrap(async () => {
    const u = auth.currentUser;
    const [snap, chk] = await Promise.all([getDoc(userRef()), getDocs(sub('checkins'))]);
    const d = snap.exists() ? snap.data() : {};
    const me = d.me || {};
    me.chk = Object.fromEntries(chk.docs.map((x) => [x.id, x.data()]));
    me.rp = {};
    return {
      user: { id: u.uid, email: u.email, username: d.username || '' },
      state: { me, posts: d.posts || [] },
    };
  }),
  saveProfile: wrap((me, posts) => updateDoc(userRef(), { me: strip(me), posts, updatedAt: serverTimestamp() })),
  saveCheckin: wrap((day, c) => setDoc(doc(sub('checkins'), day), c)),
  removeCheckin: wrap((day) => deleteDoc(doc(sub('checkins'), day))),
  saveReplies: wrap((id, list) => setDoc(doc(sub('replies'), id), { list })),

  // Food log
  food: wrap(async (day) => {
    const snap = await getDocs(query(sub('food'), where('day', '==', day)));
    return snap.docs
      .map((x) => ({ id: x.id, ...x.data() }))
      .sort((a, b) => (a.at || 0) - (b.at || 0));
  }),
  addFood: wrap(async (e) => {
    const entry = {
      day: e.day,
      meal: e.meal,
      name: String(e.name).slice(0, 60),
      qty: +e.qty,
      unit: String(e.unit).slice(0, 12),
      kcal: +e.kcal,
      protein: +e.protein || 0,
      carbs: +e.carbs || 0,
      fat: +e.fat || 0,
      at: Date.now(),
    };
    const ref = doc(sub('food'));
    const pending = await commit(setDoc(ref, entry), 'food entry');
    return { id: ref.id, ...entry, pending };
  }),
  removeFood: wrap((id) => commit(deleteDoc(doc(sub('food'), id)), 'food removal')),

  // ---- Buddies ----
  // Keep your public card up to date (name, username, weekly challenge done)
  savePublic: wrap((username, name, chW) => setDoc(doc(db, 'profiles', uid()), publicCard(username, name, uid(), chW))),
  // Find people by the start of their username or name
  searchPeople: wrap(async (q) => {
    q = String(q).trim().toLowerCase().replace(/^@/, '');
    if (q.length < 2) return [];
    const col = collection(db, 'profiles');
    // one word: match the start of any word; several words: the start of the full name
    const snap = /\s/.test(q)
      ? await getDocs(query(col, where('nl', '>=', q), where('nl', '<=', q + ''), limit(15)))
      : await getDocs(query(col, where('kw', 'array-contains', q.slice(0, 15)), limit(15)));
    return snap.docs.filter((d) => d.id !== uid()).map(fromProfile);
  }),
  requests: wrap(async () => {
    const col = collection(db, 'buddyRequests');
    const [inc, out] = await Promise.all([
      getDocs(query(col, where('to', '==', uid()))),
      getDocs(query(col, where('from', '==', uid()))),
    ]);
    return { incoming: inc.docs.map((d) => d.data()), outgoing: out.docs.map((d) => d.data()) };
  }),
  // p = their public card; me = your own card (shown to them)
  sendRequest: wrap((p, me) =>
    commit(setDoc(doc(db, 'buddyRequests', uid() + '_' + p.uid), {
      from: uid(),
      to: p.uid,
      fromN: me.n,
      fromU: me.u,
      fromC: me.c,
      toN: p.n || '',
      toU: p.u,
      toC: p.c,
      at: Date.now(),
    }), 'buddy request'),
  ),
  cancelRequest: wrap((to) => deleteDoc(doc(db, 'buddyRequests', uid() + '_' + to))),
  declineRequest: wrap((from) => deleteDoc(doc(db, 'buddyRequests', from + '_' + uid()))),
  // Accepting creates the buddy pair and removes the request(s)
  acceptRequest: wrap(async (from, alsoSent) => {
    const me = uid(),
      members = [from, me].sort();
    const b = writeBatch(db);
    b.set(doc(db, 'buddies', pairId(from, me)), { members, since: Date.now() });
    b.delete(doc(db, 'buddyRequests', from + '_' + me));
    if (alsoSent) b.delete(doc(db, 'buddyRequests', me + '_' + from));
    await commit(b.commit(), 'buddy');
  }),
  removeBuddy: wrap((other) => deleteDoc(doc(db, 'buddies', pairId(other, uid())))),
  // Your buddies' public cards
  buddies: wrap(async () => {
    const snap = await getDocs(query(collection(db, 'buddies'), where('members', 'array-contains', uid())));
    const ids = snap.docs.map((d) => d.data().members.find((m) => m !== uid()));
    const cards = await Promise.all(ids.map((id) => getDoc(doc(db, 'profiles', id))));
    return cards.filter((d) => d.exists()).map(fromProfile);
  }),
  // A buddy's check-ins that they chose to share
  buddyCheckins: wrap(async (owner) => {
    const snap = await getDocs(query(collection(db, 'users', owner, 'checkins'), where('sh', '==', true)));
    return snap.docs.map((d) => ({ d: d.id, ...d.data() }));
  }),
  ckReplies: wrap(async (owner, day) => {
    const snap = await getDocs(query(collection(db, 'users', owner, 'checkins', day, 'replies'), orderBy('at')));
    return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
  }),
  addCkReply: wrap(async (owner, day, r) => {
    const data = {
      uid: uid(),
      n: String(r.n).slice(0, 40),
      t: String(r.t || '').slice(0, 300),
      photo: r.photo || null,
      g: +r.g || 0,
      at: Date.now(),
    };
    const ref = doc(collection(db, 'users', owner, 'checkins', day, 'replies'));
    const pending = await commit(setDoc(ref, data), 'reply');
    return { id: ref.id, ...data, pending };
  }),

  // ---- Shared feed ----
  // One page of the newest posts. Pass the previous page's `last` for more.
  feed: wrap(async (after) => {
    const parts = [collection(db, 'posts'), orderBy('at', 'desc'), limit(PAGE)];
    if (after) parts.push(startAfter(after));
    const snap = await getDocs(query(...parts));
    return {
      list: snap.docs.map((d) => ({ id: d.id, ...d.data() })),
      last: snap.docs[snap.docs.length - 1] || null,
      more: snap.size === PAGE,
    };
  }),
  myPosts: wrap(async () => {
    const snap = await getDocs(query(collection(db, 'posts'), where('uid', '==', uid())));
    return snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => b.at - a.at);
  }),
  createPost: wrap(async (p) => {
    const data = {
      uid: uid(),
      author: p.author,
      title: String(p.title).slice(0, 60),
      ex: p.ex.slice(0, 30).map((x) => String(x).slice(0, 80)),
      good: String(p.good).slice(0, 300),
      avoid: p.avoid.slice(0, 8),
      at: p.at || Date.now(),
      createdAt: serverTimestamp(),
      rx: {},
      cc: 0,
    };
    const ref = doc(collection(db, 'posts'));
    const pending = await commit(setDoc(ref, data), 'workout post');
    return { id: ref.id, ...data, pending };
  }),
  deletePost: wrap(async (id) => {
    const cs = await getDocs(collection(db, 'posts', id, 'comments'));
    await Promise.all(cs.docs.map((d) => deleteDoc(d.ref)));
    await deleteDoc(doc(db, 'posts', id));
  }),
  // Your reactions on a post, e.g. ['💪', '🔥'] (empty list removes them)
  react: wrap((id, list) =>
    updateDoc(doc(db, 'posts', id), { [`rx.${uid()}`]: list.length ? list : deleteField() }),
  ),
  comments: wrap(async (id) => {
    const snap = await getDocs(query(collection(db, 'posts', id, 'comments'), orderBy('at')));
    return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
  }),
  addComment: wrap(async (id, c) => {
    const ref = doc(collection(db, 'posts', id, 'comments'));
    const data = { uid: uid(), n: String(c.n).slice(0, 40), t: String(c.t).slice(0, 2000), k: !!c.k, at: Date.now() };
    const b = writeBatch(db);
    b.set(ref, data);
    b.update(doc(db, 'posts', id), { cc: increment(1) });
    const pending = await commit(b.commit(), 'comment');
    return { id: ref.id, ...data, pending };
  }),
  // Posts saved inside the profile by older versions move to the shared feed
  movePosts: wrap(async (old, author) => {
    const now = Date.now();
    for (let i = 0; i < old.length; i++) {
      const p = old[i];
      const made = await window.DB.createPost({ ...p, author, at: now - i * 1000 });
      for (const c of p.c || []) await window.DB.addComment(made.id, { n: c.u || author.n, t: c.t, k: c.k });
    }
    await updateDoc(userRef(), { posts: [] });
  }),

  feedback: wrap((message) =>
    commit(addDoc(collection(db, 'feedback'), { uid: uid(), message: String(message).slice(0, 2000), at: serverTimestamp() }), 'feedback'),
  ),

  // Account settings
  changeEmail: wrap(async (email, password) => {
    await reauth(password);
    await verifyBeforeUpdateEmail(auth.currentUser, String(email).trim(), backHere());
  }),
  changePassword: wrap(async (current, next) => {
    if (String(next).length < 8) throw new Error('New password needs at least 8 characters');
    await reauth(current);
    await updatePassword(auth.currentUser, next);
  }),
  deleteAccount: wrap(async (password) => {
    await reauth(password);
    const snap = await getDoc(userRef());
    const me = uid();
    // buddies: replies on your check-ins, your replies on theirs, requests, pairs, public card
    const myCks = await getDocs(sub('checkins'));
    for (const ck of myCks.docs) {
      const rs = await getDocs(collection(ck.ref, 'replies'));
      await Promise.all(rs.docs.map((d) => deleteDoc(d.ref)));
    }
    const myReps = await getDocs(query(collectionGroup(db, 'replies'), where('uid', '==', me)));
    await Promise.all(myReps.docs.map((d) => deleteDoc(d.ref)));
    const reqCol = collection(db, 'buddyRequests');
    const [ri, ro, pairs] = await Promise.all([
      getDocs(query(reqCol, where('to', '==', me))),
      getDocs(query(reqCol, where('from', '==', me))),
      getDocs(query(collection(db, 'buddies'), where('members', 'array-contains', me))),
    ]);
    await Promise.all([...ri.docs, ...ro.docs, ...pairs.docs].map((d) => deleteDoc(d.ref)));
    await deleteDoc(doc(db, 'profiles', me)).catch(() => {});
    await Promise.all(['food', 'checkins', 'replies'].map(deleteAll));
    // shared feed: own posts (with their comments), own comments elsewhere, own reactions
    const mine = await getDocs(query(collection(db, 'posts'), where('uid', '==', me)));
    for (const p of mine.docs) await window.DB.deletePost(p.id);
    const cs = await getDocs(query(collectionGroup(db, 'comments'), where('uid', '==', me)));
    for (const c of cs.docs) {
      const b = writeBatch(db);
      b.delete(c.ref);
      b.update(c.ref.parent.parent, { cc: increment(-1) });
      await b.commit();
    }
    const rx = await getDocs(query(collection(db, 'posts'), where(`rx.${me}`, '!=', null)));
    await Promise.all(rx.docs.map((d) => updateDoc(d.ref, { [`rx.${me}`]: deleteField() })));
    const fb = await getDocs(query(collection(db, 'feedback'), where('uid', '==', uid())));
    await Promise.all(fb.docs.map((d) => deleteDoc(d.ref)));
    if (snap.exists() && snap.data().username)
      await deleteDoc(doc(db, 'usernames', snap.data().username.toLowerCase())).catch(() => {});
    await deleteDoc(userRef());
    await deleteUser(auth.currentUser);
  }),
};
window.dispatchEvent(new Event('db-ready'));
