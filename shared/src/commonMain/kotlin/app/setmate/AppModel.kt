package app.setmate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.setmate.data.Author
import app.setmate.data.BuddyRequest
import app.setmate.data.Checkin
import app.setmate.data.Comment
import app.setmate.data.FeedCheckin
import app.setmate.data.FoodEntry
import app.setmate.data.Me
import app.setmate.data.Person
import app.setmate.data.Post
import app.setmate.data.Prev
import app.setmate.data.Record
import app.setmate.data.Reply
import app.setmate.data.Repo
import app.setmate.data.User
import app.setmate.data.UserError
import app.setmate.data.Workout
import app.setmate.platform.Doc
import app.setmate.platform.FireException
import app.setmate.platform.Problem
import app.setmate.platform.platform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab { Feed, Buddies, Food, Profile }
enum class Phase { Starting, LoadFailed, SignedOut, Setup, Ready }
enum class BudView { Calendar, Feed, Group }

/** The popup sheets. Only one is open at a time. */
sealed interface Sheet {
    data object NewPost : Sheet
    data class SendWorkout(val post: Post) : Sheet
    data class DeletePost(val id: String) : Sheet
    data class DeleteWorkout(val id: String) : Sheet
    data class Progress(val key: String) : Sheet
    data class Guide(val name: String) : Sheet
    data class CheckIn(val day: String) : Sheet
    data class ViewCheckIn(val day: String) : Sheet
    data class ReplyTo(val item: FeedCheckin) : Sheet
    data class RemoveBuddy(val person: Person) : Sheet
    data object NewRecord : Sheet
    data class AddFood(val meal: String) : Sheet
    data object ChangeEmail : Sheet
    data object ChangePassword : Sheet
    data object Support : Sheet
    data object Terms : Sheet
    data object DeleteAccount : Sheet
}

/** A short message; [action] (such as Undo) runs [onAction] when tapped. */
class Toast(val id: Long, val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

/** Turns any failure into a sentence for the person. */
fun explain(e: Throwable): String = when (e) {
    is UserError -> e.message ?: "Something went wrong"
    is FireException -> when (e.problem) {
        Problem.WrongLogin -> "Wrong email or password"
        Problem.EmailTaken -> "That email already has an account"
        Problem.BadEmail -> "Enter a valid email"
        Problem.WeakPassword -> "Password needs at least 8 characters"
        Problem.TooManyTries -> "Too many attempts, try again later"
        Problem.Offline -> "No connection. Check your internet and try again"
        Problem.NeedsRecentLogin -> "Please log out and in again, then retry"
        Problem.NotAllowed -> "You don’t have permission to do that"
        Problem.SessionEnded -> "Your session ended. Please log in again"
        Problem.NotFound -> "That no longer exists"
        Problem.AlreadyExists -> "That already exists"
        Problem.Other -> "Something went wrong. Please try again"
    }
    else -> "Something went wrong. Please try again"
}

/** How long to wait before listening again to a buddy the server refused (just paired). */
private val RETRY_WAITS = listOf(700L, 1500L, 3000L, 6000L, 12000L)

class AppModel(private val scope: CoroutineScope) {
    val repo = Repo(scope) { what, e ->
        toast("Couldn’t save your $what: ${explain(e)}")
        feedLoadedAt = 0
        food.clear()
        scope.launch { reloadMine() }
    }

    // ---- Session ----
    var phase by mutableStateOf(Phase.Starting)
    var loadError by mutableStateOf("")
    var user by mutableStateOf<User?>(null)
    var me by mutableStateOf(Me())
        private set

    /** Shown on the log-in screen after being signed out from another device. */
    var signedOutNote by mutableStateOf(false)
    private var leaving = false
    private var started = false

    // ---- Navigation ----
    var tab by mutableStateOf(Tab.Feed)
    var settingsOpen by mutableStateOf(false)
    var sheet by mutableStateOf<Sheet?>(null)
    val toasts = mutableStateListOf<Toast>()
    private var toastId = 0L

    /** "system", "light" or "dark". */
    var themePref by mutableStateOf(platform.getPref("setmate-theme") ?: platform.getPref("gimmy-theme") ?: "system")
        private set

    // ---- Feed ----
    val posts = mutableStateListOf<Post>()
    private var feedLast: Doc? = null
    var feedMore by mutableStateOf(false)
    var feedLoadedAt by mutableStateOf(0L)
    var feedBusy by mutableStateOf(false)
    var feedFilter by mutableStateOf("all")
    var feedQuery by mutableStateOf("")
    var myPosts by mutableStateOf<List<Post>?>(null)

    /** Your private workouts (only you can see them). */
    var myWorkouts by mutableStateOf<List<Workout>?>(null)

    /** The choice in "Add a workout", remembered for next time. */
    var postPrivate by mutableStateOf(platform.getPref("setmate-private") == "1")
        private set

    /** The private workout just saved: the profile scrolls to it and opens it. */
    var justSaved by mutableStateOf<String?>(null)
    val openThreads = mutableStateListOf<String>()
    val comments = mutableStateMapOf<String, List<Comment>>()

    // ---- Buddies ----
    var budView by mutableStateOf(BudView.Calendar)
    var incoming by mutableStateOf<List<BuddyRequest>>(emptyList())
    var outgoing by mutableStateOf<List<BuddyRequest>>(emptyList())
    var buddyIds by mutableStateOf<List<String>?>(null)
    val cards = mutableStateMapOf<String, Person>()
    var buddyCks by mutableStateOf<List<FeedCheckin>>(emptyList())
    var budLoaded by mutableStateOf(false)
    var budError by mutableStateOf("")
    val replies = mutableStateMapOf<String, List<Reply>>()
    private val stopListening = mutableListOf<() -> Unit>()
    private var budJob: Job? = null

    /** Your check-ins by day (loaded month by month). */
    val checkins = mutableStateMapOf<String, Checkin>()
    private val loadedMonths = mutableSetOf<String>()
    var calMonth by mutableStateOf(today().take(7))

    // ---- Food ----
    var foodView by mutableStateOf("log")
    var foodDay by mutableStateOf(today())
    private var foodDayPicked = false
    val food = mutableStateMapOf<String, List<FoodEntry>>()

    // ---- Exercise animations: slug -> file name ----
    var media by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    // ---- Quotes: each spot keeps its quote until "Another one" ----
    private val decks = mapOf("gen" to QUOTES.shuffled(), "food" to FOOD_QUOTES.shuffled())
    private val nextQuote = mutableMapOf("gen" to 0, "food" to 0)
    private val quoteSlots = mutableStateMapOf<String, String>()

    fun quote(slot: String, pool: String = "gen"): String = quoteSlots[slot] ?: run {
        val d = decks.getValue(pool)
        d[nextQuote.getValue(pool) % d.size].also { nextQuote[pool] = nextQuote.getValue(pool) + 1; quoteSlots[slot] = it }
    }

    fun anotherQuote(slot: String, pool: String = "gen") {
        val d = decks.getValue(pool)
        val n = nextQuote.getValue(pool)
        quoteSlots[slot] = d[n % d.size]
        nextQuote[pool] = n + 1
    }

    // =================================================================
    // START
    // =================================================================
    private var lastSeen = platform.now()
    private var lastDay = today()

    fun start() {
        if (started) return
        started = true
        platform.auth.onChange { uid -> scope.launch { onAuthChanged(uid) } }
        platform.onForeground { onForeground() }
        platform.onBackground {
            lastSeen = platform.now()
            flush()
        }
        scope.launch { loadMedia() }
    }

    private suspend fun onAuthChanged(uid: String?) {
        when {
            phase == Phase.Starting -> if (uid == null) phase = Phase.SignedOut else openAccount()
            uid == null && user != null && !leaving -> {
                // signed out somewhere else (password changed, account deleted...)
                reset()
                signedOutNote = true
                phase = Phase.SignedOut
            }
        }
    }

    /** Opens the signed-in account: profile, feed, buddies. */
    suspend fun openAccount() {
        try {
            loadAccount()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            loadError = explain(e)
            phase = Phase.LoadFailed
        }
    }

    fun retryLoad() {
        phase = Phase.Starting
        scope.launch { openAccount() }
    }

    private suspend fun loadAccount() {
        val d = repo.load()
        if (d.username.isEmpty()) {
            phase = Phase.Setup
            return
        }
        reset()
        val u = User(repo.uid, d.email, d.username)
        user = u
        me = d.me
        tab = Tab.Feed
        phase = Phase.Ready
        leaving = false
        lastDay = today()
        foodDay = today()
        // Your card is how friends find you: rewrite it on every log in
        scope.launch { syncPublic(force = true) }
        if (d.oldPosts.isNotEmpty()) scope.launch {
            try {
                repo.movePosts(d.oldPosts, author())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                toast("Couldn’t move your old posts yet: ${explain(e)}")
            }
        }
        startBuddyListeners()
        scope.launch { loadFeed() }
        scope.launch { ensureRecentCheckins() }
        scope.launch { quietly { repo.checkSession() } }
        when (val a = platform.takeLaunchAction()) {
            "new" -> sheet = Sheet.NewPost
            "food" -> tab = Tab.Food
            "bud" -> tab = Tab.Buddies
            "me" -> tab = Tab.Profile
            else -> if (a != null) tab = Tab.Feed
        }
    }

    private fun reset() {
        stopAllListeners()
        ckFrom = ""; cardsLoaded = false; cardsAt = 0
        budJob?.cancel()
        saveJob?.cancel()
        pending.clear()
        publicSent = ""; publicFailed = ""
        user = null
        me = Me()
        sheet = null
        settingsOpen = false
        posts.clear(); feedLast = null; feedMore = false; feedLoadedAt = 0; feedBusy = false
        feedQuery = ""; feedFilter = "all"; myPosts = null; myWorkouts = null; justSaved = null; openThreads.clear(); comments.clear()
        incoming = emptyList(); outgoing = emptyList(); buddyIds = null; cards.clear(); buddyCks = emptyList()
        budLoaded = false; budError = ""; replies.clear(); budView = BudView.Calendar
        checkins.clear(); loadedMonths.clear(); calMonth = today().take(7)
        food.clear(); foodDay = today(); foodDayPicked = false; foodView = "log"
    }

    private fun onForeground() {
        val u = user ?: return
        val away = platform.now() - lastSeen
        lastSeen = platform.now()
        val day = today()
        if (away < 30_000 && day == lastDay) return
        if (day != lastDay) {
            lastDay = day
            if (!foodDayPicked) foodDay = day
            calMonth = day.take(7)
            scope.launch { ensureRecentCheckins() }
        }
        scope.launch { quietly { repo.checkSession() } }
        if (u == user && tab == Tab.Buddies) refreshBuddies()
        if (tab == Tab.Feed) refreshFeedIfStale()
        platform.takeLaunchAction()?.let {
            when (it) {
                "new" -> sheet = Sheet.NewPost
                "food" -> tab = Tab.Food
            }
        }
    }

    fun toast(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
        val t = Toast(++toastId, text, action, onAction)
        toasts += t
        while (toasts.size > 2) toasts.removeAt(0)
        scope.launch {
            delay(if (action != null) 6000 else 2600)
            toasts.remove(t)
        }
    }

    // =================================================================
    // ACCOUNT
    // =================================================================
    suspend fun signIn(email: String, password: String) {
        repo.signIn(email, password)
        signedOutNote = false
        loadAccount()
        toast("Logged in")
    }

    suspend fun register(email: String, username: String, password: String) {
        repo.register(email, username, password)
        signedOutNote = false
        loadAccount()
        toast("Account created")
    }

    suspend fun finishSetup(username: String) {
        repo.finishSetup(username)
        loadAccount()
        toast("You’re all set")
    }

    fun logout() {
        scope.launch {
            flush()
            leaving = true
            reset()
            quietly { repo.signOut() }
            phase = Phase.SignedOut
        }
    }

    suspend fun deleteAccount(password: String) {
        saveJob?.cancel()
        pending.clear()
        leaving = true
        try {
            stopAllListeners()
            repo.deleteAccount(password)
        } catch (e: Throwable) {
            leaving = false
            if (user != null) startBuddyListeners()
            throw e
        }
        reset()
        phase = Phase.SignedOut
        toast("Your account was deleted")
    }

    fun setTheme(p: String) {
        platform.setPref("gimmy-theme", null)
        platform.setPref("setmate-theme", if (p == "system") null else p)
        themePref = p
    }

    fun author(): Author {
        val u = user ?: return Author("", "", "")
        return Author(me.name.trim().ifEmpty { "@${u.username}" }, u.username, colorFor(u.id))
    }

    // =================================================================
    // PROFILE SAVING: quick edits are bundled into one write after 600 ms
    // =================================================================
    private val pending = LinkedHashMap<String, Any?>()
    private var saveJob: Job? = null
    private var publicSent = ""
    private var publicFailed = ""

    private fun change(next: Me, fields: Map<String, Any?>) {
        me = next
        pending.putAll(fields)
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(600)
            flush()
        }
    }

    fun flush() {
        saveJob?.cancel()
        saveJob = null
        if (user == null || pending.isEmpty()) return
        val fields = pending.toMap()
        pending.clear()
        try {
            repo.saveMe(fields)
        } catch (e: Throwable) {
            toast("Not saved: ${explain(e)}")
        }
        scope.launch { syncPublic() }
    }

    /** Keeps your public card up to date (name, username, weekly challenge done). */
    private suspend fun syncPublic(force: Boolean = false) {
        val u = user ?: return
        val name = me.name.trim()
        val key = listOf(u.username, name, me.chDone).joinToString("\u0000")
        if (!force && key == publicSent) return
        try {
            repo.savePublic(u.username, name, me.chDone)
            publicSent = key
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // say it once per change, so friends not finding you never goes unnoticed
            if (force || key != publicFailed) toast("Couldn’t update your profile for friend search: ${explain(e)}")
            publicFailed = key
        }
    }

    fun setName(v: String) = change(me.copy(name = v), mapOf("me.name" to v))
    fun setBio(v: String) = change(me.copy(bio = v), mapOf("me.bio" to v))
    fun setYears(v: String) = change(me.copy(yrs = v), mapOf("me.yrs" to v))
    fun setMonths(v: String) = change(me.copy(mo = v), mapOf("me.mo" to v))
    fun setMeasure(k: String, v: String) = change(me.copy(m = me.m + (k to v)), mapOf("me.m.$k" to v))
    fun setCal(c: app.setmate.data.Cal) = change(me.copy(cal = c), mapOf("me.cal" to c.toMap()))
    fun setMin(n: Int) = n.coerceIn(1, 7).let { change(me.copy(min = it), mapOf("me.min" to it.toLong())) }

    fun addSupplement(v: String) {
        val s = v.trim().take(40)
        if (s.isEmpty() || me.sup.any { it.equals(s, ignoreCase = true) }) return
        val l = me.sup + s
        change(me.copy(sup = l), mapOf("me.sup" to l))
    }

    fun removeSupplement(i: Int) {
        val l = me.sup.toMutableList().apply { if (i in indices) removeAt(i) }
        change(me.copy(sup = l), mapOf("me.sup" to l))
    }

    fun isFollowing(username: String) = username in me.fol

    fun toggleFollow(username: String) {
        val on = username in me.fol
        val l = if (on) me.fol - username else me.fol + username
        change(me.copy(fol = l), mapOf("me.fol" to l))
        if (!on) toast("Following @$username")
    }

    fun challengeDone() {
        val wk = weekKey()
        change(me.copy(chDone = wk), mapOf("me.chDone" to wk))
        toast("Challenge done. Nice work!")
    }

    /** Saves a personal record. Returns false (with a message) if it isn't a new best. */
    fun saveRecord(ex: String, kg: Double, reps: Int, sec: Int, day: String): Boolean {
        val name = ex.trim().take(40)
        if (name.isEmpty() || !(kg > 0 || reps > 0 || sec > 0)) {
            toast("Add an exercise and a weight, reps or time")
            return false
        }
        val r = Record(name, kg, reps, sec, day)
        val list = me.pr.toMutableList()
        val i = list.indexOfFirst { it.ex.equals(name, ignoreCase = true) }
        if (i > -1) {
            val old = list[i]
            if (prScore(kg, reps, sec) <= prScore(old.kg, old.reps, old.sec)) {
                toast("Your record is still ${prText(old.kg, old.reps, old.sec)}")
                return false
            }
            list[i] = r.copy(ex = old.ex, prev = Prev(old.kg, old.reps, old.sec, old.d))
            toast("New personal best!")
        } else {
            list += r
            toast("Record saved")
        }
        val sorted = list.sortedByDescending { it.d }
        change(me.copy(pr = sorted), mapOf("me.pr" to sorted.map { it.toMap() }))
        return true
    }

    fun removeRecord(i: Int) {
        val r = me.pr.getOrNull(i) ?: return
        val l = me.pr.toMutableList().apply { removeAt(i) }
        change(me.copy(pr = l), mapOf("me.pr" to l.map { it.toMap() }))
        toast("Removed your ${r.ex} record", "Undo") {
            if (r !in me.pr) {
                val back = me.pr.toMutableList().apply { add(i.coerceAtMost(size), r) }
                change(me.copy(pr = back), mapOf("me.pr" to back.map { it.toMap() }))
            }
        }
    }

    private fun rememberFood(name: String) {
        val l = (listOf(name) + me.fr.filter { it != name }).take(6)
        change(me.copy(fr = l), mapOf("me.fr" to l))
    }

    // =================================================================
    // FEED
    // =================================================================
    fun refreshFeedIfStale() {
        if (!feedBusy && platform.now() - feedLoadedAt > 60_000) scope.launch { loadFeed() }
    }

    suspend fun loadFeed(more: Boolean = false) {
        if (feedBusy || user == null) return
        feedBusy = true
        try {
            val page = repo.feedPage(if (more) feedLast else null)
            if (more) {
                val have = posts.map { it.id }.toSet()
                posts.addAll(page.posts.filter { it.id !in have })
            } else {
                posts.clear()
                posts.addAll(page.posts)
            }
            feedLast = page.last
            feedMore = page.more
            feedLoadedAt = platform.now()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            if (feedLoadedAt == 0L) feedLoadedAt = -1 // stop the loading placeholders
        } finally {
            feedBusy = false
        }
    }

    /** Loads your shared posts and private workouts for the profile (once). */
    fun loadMine() {
        if (myPosts == null) scope.launch { quietly { myPosts = repo.myPosts() } }
        if (myWorkouts == null) scope.launch { loadWorkouts() }
    }

    private suspend fun loadWorkouts() {
        try {
            myWorkouts = repo.myWorkouts()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            myWorkouts = myWorkouts ?: emptyList()
            toast("Couldn’t load your private workouts: ${explain(e)}")
        }
    }

    /** After a save the server refused: read your workouts again, if they were loaded. */
    private suspend fun reloadMine() {
        if (user == null) return
        if (myPosts != null) quietly { myPosts = repo.myPosts() }
        if (myWorkouts != null) quietly { myWorkouts = repo.myWorkouts() }
    }

    /** All your workouts, shared and private, for progress. */
    fun history(): List<Logged> =
        myPosts.orEmpty().map { Logged(it.id, it.title, it.at, it.ex, private = false) } +
            myWorkouts.orEmpty().map { Logged(it.id, it.title, it.at, it.ex, private = true) }

    fun choosePrivate(on: Boolean) {
        postPrivate = on
        platform.setPref("setmate-private", if (on) "1" else null)
    }

    private fun replacePost(id: String, f: (Post) -> Post) {
        val i = posts.indexOfFirst { it.id == id }
        if (i > -1) posts[i] = f(posts[i])
        myPosts = myPosts?.map { if (it.id == id) f(it) else it }
    }

    fun findPost(id: String): Post? = posts.firstOrNull { it.id == id } ?: myPosts?.firstOrNull { it.id == id }

    fun react(post: Post, emoji: String) {
        val u = user ?: return
        val before = post.mine(u.id)
        val after = if (emoji in before) before - emoji else before + emoji
        fun withMine(l: List<String>): (Post) -> Post = { p -> p.copy(rx = if (l.isEmpty()) p.rx - u.id else p.rx + (u.id to l)) }
        replacePost(post.id, withMine(after))
        scope.launch {
            try {
                repo.react(post.id, after)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                replacePost(post.id, withMine(before))
                toast(explain(e))
            }
        }
    }

    fun toggleThread(id: String) {
        if (id in openThreads) {
            openThreads.remove(id)
            return
        }
        openThreads += id
        scope.launch {
            try {
                val l = repo.comments(id)
                comments[id] = l
                replacePost(id) { it.copy(cc = l.size) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                toast(explain(e))
            }
        }
    }

    /** Adds a comment (or a sent workout when [workout]). Returns true when saved. */
    suspend fun addComment(post: Post, text: String, workout: Boolean = false): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        return try {
            val c = repo.addComment(post.id, author().n, t, workout)
            comments[post.id] = comments[post.id].orEmpty() + c
            replacePost(post.id) { it.copy(cc = it.cc + 1) }
            if (workout) {
                if (post.id !in openThreads) openThreads += post.id
                toast("Workout sent to ${post.author.n}" + if (c.pending) " (it syncs when you’re back online)" else "")
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            false
        }
    }

    /** Saves a workout only you can see; [day] is the day you trained. */
    suspend fun savePrivate(title: String, ex: List<String>, notes: String, day: String): Boolean {
        if (title.isBlank() || ex.isEmpty()) {
            toast("Add a workout name and at least one exercise")
            return false
        }
        return try {
            // today: now; an earlier day: midday, so it sorts within that day
            val at = if (day == today()) platform.now() else dayStartMillis(day) + 12 * 3_600_000L
            val w = repo.saveWorkout(title.trim(), ex, notes.trim(), at)
            if (myWorkouts == null) loadWorkouts()
            myWorkouts = (myWorkouts.orEmpty().filter { it.id != w.id } + w).sortedByDescending { it.at }
            if (myPosts == null) quietly { myPosts = repo.myPosts() }
            tab = Tab.Profile
            settingsOpen = false
            justSaved = w.id
            toast(if (w.pending) "Saved on your phone. Only you can see it" else "Saved to your profile. Only you can see it")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            false
        }
    }

    suspend fun deleteWorkout(id: String): Boolean = try {
        repo.deleteWorkout(id)
        myWorkouts = myWorkouts?.filter { it.id != id }
        toast("Workout deleted")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        toast(explain(e))
        false
    }

    suspend fun publish(title: String, ex: List<String>, good: String, avoid: List<String>): Boolean {
        if (title.isBlank() || ex.isEmpty()) {
            toast("Add a workout name and at least one exercise")
            return false
        }
        return try {
            val p = repo.createPost(author(), title.trim(), ex, good.trim().ifEmpty { "No description yet." }, avoid)
            posts.add(0, p)
            comments[p.id] = emptyList()
            myPosts = myPosts?.let { listOf(p) + it }
            tab = Tab.Feed
            feedQuery = ""
            toast(if (p.pending) "Saved on your phone. It goes live when you’re back online" else "Workout posted for everyone")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            false
        }
    }

    suspend fun deletePost(id: String): Boolean = try {
        repo.deletePost(id)
        posts.removeAll { it.id == id }
        myPosts = myPosts?.filter { it.id != id }
        toast("Workout deleted")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        toast(explain(e))
        false
    }

    /** Exercise names for suggestions: your own workouts first, then the feed and the guide. */
    fun exerciseNames(): List<String> {
        val m = LinkedHashMap<String, String>()
        history().sortedByDescending { it.at }.forEach { w -> w.ex.forEach { x -> cleanExercise(x).let { if (it.isNotEmpty() && it.lowercase() !in m) m[it.lowercase()] = it } } }
        posts.forEach { p -> p.ex.forEach { x -> cleanExercise(x).let { if (it.isNotEmpty() && it.lowercase() !in m) m[it.lowercase()] = it } } }
        GUIDES.forEach { m[it.name.lowercase()] = it.name }
        return m.values.toList()
    }

    // ---- Exercise animations ----
    private suspend fun loadMedia() {
        val text = platform.fetchText(platform.siteUrl + "exercises/list.json") ?: return
        val m = LinkedHashMap<String, String>()
        Regex("\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.forEach { f ->
            val k = f.substringBeforeLast('.')
            if (k !in m || f.endsWith(".mp4", ignoreCase = true)) m[k] = f
        }
        media = m
    }

    fun mediaUrl(exercise: String): String? {
        val g = guideFor(exercise)
        val f = media[slug(g?.name ?: exercise)] ?: return null
        return platform.siteUrl + "exercises/" + f
    }

    // =================================================================
    // BUDDIES
    // =================================================================
    private fun startBuddyListeners() {
        stopAllListeners()
        val fail: (FireException) -> Unit = { e ->
            budError = "Couldn’t load your buddies: ${explain(e)}"
        }
        stopListening += repo.listenIncoming({ incoming = it.sortedByDescending { r -> r.at }; budError = "" }, fail)
        stopListening += repo.listenOutgoing({ outgoing = it.sortedByDescending { r -> r.at } }, fail)
        stopListening += repo.listenPairs({ ids ->
            val changed = ids.toSet() != buddyIds?.toSet()
            buddyIds = ids
            if (changed) reloadBuddies() else syncCheckinListeners()
        }, fail)
    }

    // Buddy check-ins arrive live: one listener per buddy, started and stopped as the
    // group changes. Cards (names, colours) are read once and refreshed now and then.
    private val ckStops = mutableMapOf<String, () -> Unit>()
    private val ckByOwner = mutableMapOf<String, List<Checkin>>()
    private val ckFailed = mutableSetOf<String>()
    private var ckProblem = ""
    /** Listeners refused by the server, waiting to try again (see syncCheckinListeners). */
    private val ckRetries = mutableMapOf<String, Int>()
    private val ckRetryJobs = mutableMapOf<String, Job>()
    private var ckFrom = ""
    private var cardsLoaded = false
    private var cardsAt = 0L

    private fun stopAllListeners() {
        stopListening.forEach { quietly { it() } }
        stopListening.clear()
        stopCheckinListeners()
    }

    private fun stopCheckinListeners() {
        ckStops.values.forEach { quietly { it() } }
        ckStops.clear()
        ckByOwner.clear()
        ckFailed.clear()
        ckRetryJobs.values.forEach { it.cancel() }
        ckRetryJobs.clear()
        ckRetries.clear()
    }

    /** Opening Buddies or switching views: retry failed listeners, refresh names if old. */
    fun refreshBuddies() {
        if (buddyIds == null) return
        if (ckFailed.isNotEmpty() || ckFrom != dayOffset(today(), -29)) syncCheckinListeners()
        if (platform.now() - cardsAt > 60_000) reloadBuddies()
    }

    /** Reloads buddies' cards and makes sure every buddy has a check-in listener. */
    fun reloadBuddies() {
        val ids = buddyIds ?: return
        syncCheckinListeners()
        budJob?.cancel()
        cardsAt = platform.now()
        budJob = scope.launch {
            try {
                val found = repo.cards(ids)
                cards.keys.retainAll(ids.toSet())
                cards.putAll(found)
                cardsLoaded = true
                rebuildBuddyCheckins()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                cardsAt = 0
                cardsLoaded = true
                budError = "Couldn’t load your buddies: ${explain(e)}"
                rebuildBuddyCheckins()
            }
        }
    }

    private fun syncCheckinListeners() {
        val ids = buddyIds.orEmpty().toSet()
        val from = dayOffset(today(), -29)
        if (from != ckFrom) {
            stopCheckinListeners()
            ckFrom = from
        }
        // gone from the group, or failed earlier and worth another try
        (ckStops.keys - ids + ckFailed + (ckRetryJobs.keys - ids)).toList().forEach { id ->
            ckStops.remove(id)?.let { quietly { it() } }
            ckByOwner.remove(id)
            ckFailed.remove(id)
            ckRetries.remove(id)
            ckRetryJobs.remove(id)?.cancel()
        }
        for (id in ids) {
            if (id in ckStops || id in ckRetryJobs) continue
            ckStops[id] = {} // placeholder: a snapshot may arrive before listen() returns
            val stop = repo.listenBuddyCheckins(id, from, { list ->
                if (ckStops.containsKey(id)) {
                    ckByOwner[id] = list
                    ckFailed.remove(id)
                    ckRetries.remove(id)
                    rebuildBuddyCheckins()
                }
            }) { e ->
                if (!ckStops.containsKey(id)) return@listenBuddyCheckins
                val tries = ckRetries[id] ?: 0
                if (e.problem == Problem.NotAllowed && tries < RETRY_WAITS.size) {
                    // Just became buddies on this device: the pair shows up here before the
                    // server has saved it, and until then the server refuses. Listen again shortly.
                    ckRetries[id] = tries + 1
                    ckStops.remove(id)?.let { quietly { it() } }
                    ckRetryJobs[id] = scope.launch {
                        delay(RETRY_WAITS[tries])
                        ckRetryJobs.remove(id)
                        syncCheckinListeners()
                    }
                    return@listenBuddyCheckins
                }
                ckProblem = if (e.problem == Problem.NotAllowed) "Try again in a moment" else explain(e)
                ckFailed += id
                rebuildBuddyCheckins()
            }
            if (ckStops.containsKey(id)) ckStops[id] = stop else stop()
        }
        rebuildBuddyCheckins()
    }

    private fun rebuildBuddyCheckins() {
        val ids = buddyIds.orEmpty()
        buddyCks = ids.flatMap { id ->
            val p = cards[id]
            ckByOwner[id].orEmpty().filter { daysAgo(it.day) in 0..29 }
                .map { FeedCheckin(id, p?.name ?: "Buddy", p?.c ?: colorFor(id), false, it) }
        }
        val settled = ids.all { it in ckByOwner || it in ckFailed }
        budLoaded = cardsLoaded && settled
        if (settled) {
            val allFailed = ids.isNotEmpty() && ids.all { it in ckFailed }
            if (allFailed) budError = "Couldn’t load your buddies’ check-ins. $ckProblem."
            else if (budError.startsWith("Couldn’t load your buddies’ check-ins")) budError = ""
        }
    }

    fun buddies(): List<Person> = buddyIds.orEmpty().map { cards[it] ?: Person(it, "", "", colorFor(it)) }.sortedBy { it.name.lowercase() }
    fun isBuddy(id: String) = buddyIds.orEmpty().contains(id)
    fun sentTo(id: String) = outgoing.any { it.to == id }
    fun gotFrom(id: String) = incoming.any { it.from == id }
    fun myDays() = gymDays7(checkins.keys)
    fun buddyDays(id: String) = gymDays7(buddyCks.filter { it.owner == id }.map { it.ck.day })

    /** Your shared check-ins of the last 30 days and your buddies', newest first. */
    fun buddyFeed(): List<FeedCheckin> {
        val u = user ?: return emptyList()
        val a = author()
        val mine = checkins.values.filter { it.sh && daysAgo(it.day) in 0..29 }.map { FeedCheckin(u.id, a.n, a.c, true, it) }
        return (mine + buddyCks).sortedByDescending { it.ck.day }
    }

    fun loadReplies(item: FeedCheckin, force: Boolean = false) {
        if (!force && replies.containsKey(item.key)) return
        scope.launch { quietly { replies[item.key] = repo.checkinReplies(item.owner, item.ck.day) } }
    }

    suspend fun search(q: String): List<Person> = repo.searchPeople(q)

    private suspend fun budAction(what: suspend () -> Unit): Boolean = try {
        what()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        toast(explain(e))
        false
    }

    suspend fun addBuddy(p: Person): Boolean {
        if (gotFrom(p.uid)) return accept(p.uid)
        return budAction {
            val pending = repo.sendRequest(p, author())
            if (!sentTo(p.uid)) {
                val a = author()
                outgoing = listOf(BuddyRequest(user!!.id, p.uid, a.n, a.u, a.c, p.n, p.u, p.c, platform.now())) + outgoing
            }
            toast("Request sent to ${if (p.u.isNotEmpty()) "@" + p.u else p.name}" + if (pending) " (it sends when you’re back online)" else "")
        }
    }

    suspend fun cancelRequest(to: String) = budAction {
        repo.cancelRequest(to)
        outgoing = outgoing.filter { it.to != to }
    }

    suspend fun decline(from: String) = budAction {
        repo.declineRequest(from)
        incoming = incoming.filter { it.from != from }
    }

    suspend fun accept(from: String): Boolean {
        val r = incoming.firstOrNull { it.from == from }
        return budAction {
            repo.acceptRequest(from)
            incoming = incoming.filter { it.from != from }
            outgoing = outgoing.filter { it.to != from }
            if (buddyIds?.contains(from) != true) {
                buddyIds = buddyIds.orEmpty() + from
                reloadBuddies()
            }
            toast("${r?.fromName ?: "They"} ${if (r != null) "is" else "are"} now your gym buddy")
        }
    }

    suspend fun removeBuddy(id: String) = budAction {
        repo.removeBuddy(id)
        buddyIds = buddyIds?.filter { it != id }
        cards.remove(id)
        syncCheckinListeners()
    }

    // ---- Check-ins ----
    private suspend fun ensureRecentCheckins() {
        val t = today()
        quietly { checkins.putAll(repo.myCheckins(dayOffset(t, -31), t)) }
    }

    /** Loads the check-ins of a month ("2026-12") for the calendar. */
    fun ensureMonth(month: String) {
        if (month in loadedMonths || user == null) return
        loadedMonths += month
        scope.launch {
            try {
                val got = repo.myCheckins("$month-01", "$month-31")
                checkins.keys.filter { it.startsWith(month) && it !in got }.forEach { checkins.remove(it) }
                checkins.putAll(got)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                loadedMonths -= month
            }
        }
    }

    fun moveMonth(by: Int) {
        val y = calMonth.take(4).toInt()
        val m = calMonth.drop(5).toInt() - 1 + by
        val ny = y + floorDiv(m, 12)
        val nm = floorMod(m, 12) + 1
        calMonth = "$ny-${nm.toString().padStart(2, '0')}"
    }

    suspend fun checkIn(ck: Checkin): Boolean = try {
        checkins[ck.day] = ck
        val pending = repo.saveCheckin(ck)
        toast(if (pending) "Checked in. It syncs when you’re back online" else "Checked in")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        checkins.remove(ck.day)
        toast("Not saved: ${explain(e)}")
        false
    }

    suspend fun removeCheckin(day: String): Boolean {
        val old = checkins.remove(day) ?: return true
        return try {
            repo.removeCheckin(day)
            user?.let { replies.remove("${it.id}/$day") }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            checkins[day] = old
            toast(explain(e))
            false
        }
    }

    suspend fun sendReply(item: FeedCheckin, text: String, photo: String?, withDay: Boolean): Boolean {
        val my = checkins[item.ck.day]
        if (text.isBlank() && photo == null && !withDay) {
            toast("Add a message, a photo or your gym day")
            return false
        }
        return try {
            val r = repo.addReply(
                item.owner, item.ck.day, author().n, text.trim(),
                photo ?: if (withDay) my?.photo else null,
                if (withDay) my?.grade ?: 0 else 0,
            )
            replies[item.key] = replies[item.key].orEmpty() + r
            toast("Reply sent" + if (r.pending) " (it syncs when you’re back online)" else "")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            false
        }
    }

    // =================================================================
    // FOOD
    // =================================================================
    fun foodToday() {
        if (!foodDayPicked) foodDay = today()
    }

    fun moveFoodDay(by: Int) {
        val d = dayOffset(foodDay, by)
        foodDay = if (d > today()) today() else d
        foodDayPicked = foodDay != today()
    }

    fun ensureFood(day: String) {
        if (food.containsKey(day) || user == null) return
        scope.launch {
            try {
                food[day] = repo.food(day)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                toast(explain(e))
            }
        }
    }

    suspend fun addFood(e: FoodEntry, fromList: Boolean): Boolean {
        return try {
            if (fromList) rememberFood(e.name)
            val saved = repo.addFood(e)
            food[saved.day] = food[saved.day].orEmpty() + saved
            toast("Added ${jsRound(saved.kcal)} kcal" + if (saved.pending) " (it syncs when you’re back online)" else "")
            true
        } catch (x: CancellationException) {
            throw x
        } catch (x: Throwable) {
            toast(explain(x))
            false
        }
    }

    fun removeFood(e: FoodEntry) {
        scope.launch {
            try {
                repo.removeFood(e.id)
                food[e.day] = food[e.day].orEmpty().filter { it.id != e.id }
                toast("Removed ${e.name}", "Undo") { restoreFood(e) }
            } catch (x: CancellationException) {
                throw x
            } catch (x: Throwable) {
                toast(explain(x))
            }
        }
    }

    private fun restoreFood(e: FoodEntry) {
        scope.launch {
            try {
                val back = repo.restoreFood(e)
                food[e.day] = (food[e.day].orEmpty().filter { it.id != e.id } + back).sortedBy { it.at }
            } catch (x: CancellationException) {
                throw x
            } catch (x: Throwable) {
                toast(explain(x))
            }
        }
    }

    fun targets(): Targets? = targets(me.cal.sex, num(me.cal.age), num(me.m["height"]), num(me.m["weight"]), me.cal.type, me.cal.days, me.cal.life, me.cal.goal)

    // =================================================================
    // SETTINGS
    // =================================================================
    fun share() {
        scope.launch {
            platform.share("Setmate", "I’m tracking my workouts and food on Setmate. Join me!", platform.siteUrl)?.let { toast(it) }
        }
    }

    /** Shares your username so a friend can add you as a buddy. */
    fun shareUsername() {
        val u = user ?: return
        scope.launch {
            platform.share("Setmate", "Add me as your gym buddy on Setmate: @${u.username}", platform.siteUrl)?.let { toast(it) }
        }
    }

    suspend fun sendFeedback(text: String): Boolean {
        if (text.isBlank()) {
            toast("Write a message first")
            return false
        }
        return try {
            repo.sendFeedback(text.trim())
            toast("Thanks for your feedback!")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            toast(explain(e))
            false
        }
    }
}

private fun floorDiv(a: Int, b: Int) = kotlin.math.floor(a.toDouble() / b).toInt()
private fun floorMod(a: Int, b: Int) = ((a % b) + b) % b
