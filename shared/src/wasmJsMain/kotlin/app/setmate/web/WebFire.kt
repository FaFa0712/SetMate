package app.setmate.web

import app.setmate.platform.Auth
import app.setmate.platform.DOC_ID
import app.setmate.platform.DeleteField
import app.setmate.platform.Doc
import app.setmate.platform.FireException
import app.setmate.platform.Increment
import app.setmate.platform.Op
import app.setmate.platform.Problem
import app.setmate.platform.Query
import app.setmate.platform.ServerTime
import app.setmate.platform.Store
import app.setmate.platform.Write
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

// ---- Firestore (JS SDK) ----
private fun fsInit(m: JsAny, app: JsAny): JsAny = js(
    """m.initializeFirestore(app, {
        localCache: m.persistentLocalCache({ tabManager: m.persistentMultipleTabManager() }),
        ignoreUndefinedProperties: true,
        experimentalForceLongPolling: true
    })""",
)
private fun fsEmulator(m: JsAny, db: JsAny, host: String, port: Int): Unit = js("m.connectFirestoreEmulator(db, host, port)")
private fun fsDoc(m: JsAny, db: JsAny, path: String): JsAny = js("m.doc(db, path)")
private fun fsCol(m: JsAny, db: JsAny, path: String): JsAny = js("m.collection(db, path)")
private fun fsGroup(m: JsAny, db: JsAny, id: String): JsAny = js("m.collectionGroup(db, id)")
private fun fsGetDoc(m: JsAny, ref: JsAny): JsAny = js("m.getDoc(ref)")
private fun fsGetDocs(m: JsAny, q: JsAny): JsAny = js("m.getDocs(q)")
private fun fsDocId(m: JsAny): JsAny = js("m.documentId()")
private fun fsWhere(m: JsAny, field: JsAny, op: String, v: JsAny?): JsAny = js("m.where(field, op, v)")
private fun fsOrderBy(m: JsAny, field: JsAny, dir: String): JsAny = js("m.orderBy(field, dir)")
private fun fsLimit(m: JsAny, n: Int): JsAny = js("m.limit(n)")
private fun fsStartAfter(m: JsAny, snap: JsAny): JsAny = js("m.startAfter(snap)")
private fun fsQuery(m: JsAny, base: JsAny, parts: JsAny): JsAny = js("m.query(base, ...parts)")
private fun fsOnSnapshot(m: JsAny, q: JsAny, next: (JsAny) -> Unit, err: (JsAny) -> Unit): JsAny = js("m.onSnapshot(q, next, err)")
private fun fsDocs(snap: JsAny): JsAny = js("snap.docs")
private fun fsSnapId(d: JsAny): String = js("d.id")
private fun fsSnapPath(d: JsAny): String = js("d.ref.path")
private fun fsSnapExists(d: JsAny): Boolean = js("d.exists()")
private fun fsSnapData(d: JsAny): JsAny? = js("d.data()")
private fun fsNewId(m: JsAny, db: JsAny, col: String): String = js("m.doc(m.collection(db, col)).id")
private fun fsBatch(m: JsAny, db: JsAny): JsAny = js("m.writeBatch(db)")
private fun fsBatchSet(b: JsAny, ref: JsAny, data: JsAny): Unit = js("void b.set(ref, data)")
private fun fsBatchUpdate(b: JsAny, ref: JsAny, data: JsAny): Unit = js("void b.update(ref, data)")
private fun fsBatchDelete(b: JsAny, ref: JsAny): Unit = js("void b.delete(ref)")
private fun fsCommit(b: JsAny): JsAny = js("b.commit()")
private fun fsServerTime(m: JsAny): JsAny = js("m.serverTimestamp()")
private fun fsIncrement(m: JsAny, n: Double): JsAny = js("m.increment(n)")
private fun fsDeleteField(m: JsAny): JsAny = js("m.deleteField()")
private fun fsCreateIfAbsent(m: JsAny, db: JsAny, guard: JsAny, refs: JsAny, datas: JsAny): JsAny = js(
    """m.runTransaction(db, async (tx) => {
        const s = await tx.get(guard);
        if (s.exists()) { const e = new Error('Already exists'); e.code = 'already-exists'; throw e; }
        refs.forEach((r, i) => tx.set(r, datas[i]));
    })""",
)

class WebStore(app: JsAny, emulatorHost: String?) : Store {
    private val m: JsAny = FbStore
    private val db: JsAny = fsInit(m, app).also { if (emulatorHost != null) fsEmulator(m, it, emulatorHost, 8080) }

    /** Kotlin values -> Firestore values, including server timestamps and increments. */
    private fun toJs(v: Any?): JsAny? = when (v) {
        ServerTime -> fsServerTime(m)
        DeleteField -> fsDeleteField(m)
        is Increment -> fsIncrement(m, v.by.toDouble())
        is Map<*, *> -> jsObj().also { o -> v.forEach { (k, x) -> jsSet(o, k.toString(), toJs(x)) } }
        is List<*> -> jsArr().also { a -> v.forEach { jsPush(a, toJs(it)) } }
        else -> plainToJs(v)
    }

    private fun toDoc(snap: JsAny): Doc {
        val data = if (fsSnapExists(snap)) (jsToPlain(fsSnapData(snap)) as? Map<String, Any?>) ?: emptyMap() else null
        return Doc(fsSnapId(snap), fsSnapPath(snap), data, snap)
    }

    private fun docsOf(snap: JsAny): List<Doc> {
        val docs = fsDocs(snap)
        return List(jsLen(docs)) { toDoc(jsAt(docs, it)!!) }
    }

    private fun field(f: String): JsAny = if (f == DOC_ID) fsDocId(m) else f.toJsString()

    private fun build(q: Query): JsAny {
        val base = if (q.collectionGroup) fsGroup(m, db, q.path) else fsCol(m, db, q.path)
        val parts = jsArr()
        for (w in q.where) {
            val op = when (w.op) {
                Op.Eq -> "=="; Op.Ne -> "!="; Op.Lt -> "<"; Op.Lte -> "<="; Op.Gt -> ">"; Op.Gte -> ">="
                Op.ArrayContains -> "array-contains"; Op.ArrayContainsAny -> "array-contains-any"
            }
            jsPush(parts, fsWhere(m, field(w.field), op, toJs(w.value)))
        }
        for ((f, desc) in q.orderBy) jsPush(parts, fsOrderBy(m, field(f), if (desc) "desc" else "asc"))
        q.limit?.let { jsPush(parts, fsLimit(m, it)) }
        q.startAfter?.let { jsPush(parts, fsStartAfter(m, it.native as JsAny)) }
        return fsQuery(m, base, parts)
    }

    override suspend fun get(path: String): Doc {
        val p = jsTry { fsGetDoc(m, fsDoc(m, db, path)) }
        return toDoc(p.await()!!)
    }

    override suspend fun query(q: Query): List<Doc> {
        val p = jsTry { fsGetDocs(m, build(q)) }
        return docsOf(p.await()!!)
    }

    override fun listen(q: Query, onChange: (List<Doc>) -> Unit, onError: (FireException) -> Unit): () -> Unit {
        val stop = try {
            fsOnSnapshot(m, build(q), { snap -> onChange(docsOf(snap)) }, { e -> onError(webProblem(e)) })
        } catch (e: Throwable) {
            onError(FireException(Problem.Other, e.message, e))
            return {}
        }
        return { jsCall(stop) }
    }

    override fun newId(collection: String): String = fsNewId(m, db, collection)

    override fun write(writes: List<Write>): Deferred<Unit> {
        val done = CompletableDeferred<Unit>()
        try {
            val b = fsBatch(m, db)
            for (w in writes) {
                val ref = fsDoc(m, db, w.path)
                when (w) {
                    is Write.Set -> fsBatchSet(b, ref, toJs(w.data)!!)
                    is Write.Update -> fsBatchUpdate(b, ref, toJs(w.fields)!!)
                    is Write.Delete -> fsBatchDelete(b, ref)
                }
            }
            jsThen(fsCommit(b), { done.complete(Unit) }, { e -> done.completeExceptionally(webProblem(e)) })
        } catch (e: Throwable) {
            done.completeExceptionally(e as? FireException ?: FireException(Problem.Other, e.message, e))
        }
        return done
    }

    override suspend fun createIfAbsent(guard: String, writes: List<Write.Set>) {
        val p = jsTry {
            val refs = jsArr()
            val datas = jsArr()
            for (w in writes) {
                jsPush(refs, fsDoc(m, db, w.path))
                jsPush(datas, toJs(w.data))
            }
            fsCreateIfAbsent(m, db, fsDoc(m, db, guard), refs, datas)
        }
        p.await()
    }
}

// ---- Authentication (JS SDK) ----
private fun auGet(m: JsAny, app: JsAny): JsAny = js("m.getAuth(app)")
private fun auEmulator(m: JsAny, auth: JsAny, url: String): Unit = js("m.connectAuthEmulator(auth, url, { disableWarnings: true })")
private fun auOnChange(m: JsAny, auth: JsAny, cb: (JsAny?) -> Unit): Unit = js("void m.onAuthStateChanged(auth, (u) => cb(u ? u.uid : null))")
private fun auUid(auth: JsAny): JsAny? = js("auth.currentUser ? auth.currentUser.uid : null")
private fun auEmail(auth: JsAny): JsAny? = js("auth.currentUser ? auth.currentUser.email : null")
private fun auCreate(m: JsAny, auth: JsAny, e: String, p: String): JsAny = js("m.createUserWithEmailAndPassword(auth, e, p)")
private fun auSignIn(m: JsAny, auth: JsAny, e: String, p: String): JsAny = js("m.signInWithEmailAndPassword(auth, e, p)")
private fun auSignOut(m: JsAny, auth: JsAny): JsAny = js("m.signOut(auth)")
private fun auReset(m: JsAny, auth: JsAny, e: String, url: String): JsAny = js("m.sendPasswordResetEmail(auth, e, { url: url })")
private fun auReauth(m: JsAny, auth: JsAny, p: String): JsAny =
    js("m.reauthenticateWithCredential(auth.currentUser, m.EmailAuthProvider.credential(auth.currentUser.email, p))")
private fun auUpdatePassword(m: JsAny, auth: JsAny, p: String): JsAny = js("m.updatePassword(auth.currentUser, p)")
private fun auChangeEmail(m: JsAny, auth: JsAny, e: String, url: String): JsAny = js("m.verifyBeforeUpdateEmail(auth.currentUser, e, { url: url })")
private fun auDelete(m: JsAny, auth: JsAny): JsAny = js("m.deleteUser(auth.currentUser)")
private fun auRefresh(auth: JsAny): JsAny = js("auth.currentUser ? auth.currentUser.getIdToken(true) : Promise.resolve(null)")

class WebAuth(app: JsAny, emulatorHost: String?) : Auth {
    private val m: JsAny = FbAuth
    private val auth: JsAny = auGet(m, app).also { if (emulatorHost != null) auEmulator(m, it, "http://$emulatorHost:9099") }

    override val uid: String? get() = auUid(auth).str()
    override val email: String? get() = auEmail(auth).str()

    override fun onChange(listener: (String?) -> Unit) = auOnChange(m, auth) { listener(it.str()) }

    private fun signedIn() {
        if (uid == null) throw FireException(Problem.SessionEnded, "Please log in")
    }

    override suspend fun register(email: String, password: String) {
        jsTry { auCreate(m, auth, email, password) }.await()
    }

    override suspend fun signIn(email: String, password: String) {
        jsTry { auSignIn(m, auth, email, password) }.await()
    }

    override suspend fun signOut() {
        jsTry { auSignOut(m, auth) }.await()
    }

    override suspend fun sendPasswordReset(email: String, continueUrl: String) {
        jsTry { auReset(m, auth, email, continueUrl) }.await()
    }

    override suspend fun reauthenticate(password: String) {
        signedIn()
        jsTry { auReauth(m, auth, password) }.await()
    }

    override suspend fun changePassword(password: String) {
        signedIn()
        jsTry { auUpdatePassword(m, auth, password) }.await()
    }

    override suspend fun changeEmail(email: String, continueUrl: String) {
        signedIn()
        jsTry { auChangeEmail(m, auth, email, continueUrl) }.await()
    }

    override suspend fun deleteAccount() {
        signedIn()
        jsTry { auDelete(m, auth) }.await()
    }

    override suspend fun refresh() {
        try {
            jsTry { auRefresh(auth) }.await()
        } catch (e: FireException) {
            // A deleted account reports "user-not-found" here: the session is over
            throw if (e.message?.startsWith("auth/user-not-found") == true) FireException(Problem.SessionEnded, e.message, e) else e
        }
    }
}

private fun appInit(m: JsAny, cfg: JsAny): JsAny = js("m.initializeApp(cfg)")

/** Starts Firebase for the web app. [emulatorHost] switches to the local emulators. */
fun startFirebase(config: Map<String, String>, emulatorHost: String?): Pair<WebAuth, WebStore> {
    val app = appInit(FbApp, config.toJsObject { (it as String).toJsString() })
    return WebAuth(app, emulatorHost) to WebStore(app, emulatorHost)
}
