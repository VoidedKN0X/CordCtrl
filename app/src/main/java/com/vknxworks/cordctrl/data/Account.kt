package com.vknxworks.cordctrl.data

import com.vknxworks.cordctrl.data.crypto.DataKeyStore
import com.vknxworks.cordctrl.data.crypto.Kept
import com.vknxworks.cordctrl.data.crypto.KeptFile
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Your Discord sign-in: the token, sealed at rest with the app's data key (AES-256-GCM, the key wrapped by the
 * Android Keystore; CordCtrl for Linux keeps it in the keyring), read once per start. Nothing else about the account is
 * stored: everything else comes from Discord each time.
 *
 * A sign-in that can't be opened is not the same as being signed out: the file stays as it is ([unreadable]), it is tried
 * again, and only you can choose to sign in again without it ([startNew]).
 */
class Account(dir: File, keys: DataKeyStore, scope: CoroutineScope, onNotSaved: () -> Unit = {}, retries: List<Long>? = null) {
    @Volatile
    private var cached: String = ""
    private val kept = file(dir, keys).let { f ->
        if (retries == null) Kept(f, "", keys, scope, onChange = { cached = it }, onNotSaved = onNotSaved)
        else Kept(f, "", keys, scope, onChange = { cached = it }, onNotSaved = onNotSaved, retries = retries)
    }

    /** The file has been read, or can't be opened ([unreadable]). */
    val ready: StateFlow<Boolean> = kept.ready

    /** You were signed in and the sign-in can't be opened now. */
    val unreadable: StateFlow<Boolean> = kept.unreadable
    val mayStartNew: StateFlow<Boolean> = kept.mayStartEmpty

    init {
        kept.start()
    }

    /** The token, or null when signed out or when it can't be opened. Waits for the first read. */
    fun token(): String? {
        if (!ready.value) runBlocking { ready.first { it } }
        return cached.ifEmpty { null }
    }

    val signedIn: Boolean get() = token() != null

    /** Keeps a new sign-in (it counts at once and is written in the background). False while the old one can't be opened. */
    fun save(token: String): Boolean {
        if (!ready.value) runBlocking { ready.first { it } }
        if (unreadable.value) return false
        kept.post { token.trim() }
        return true
    }

    /** "Try again". */
    fun retry() = kept.retry()

    /** Your choice: keeps what can't be opened aside, to sign in again. False: that didn't work, nothing changed. */
    suspend fun startNew(): Boolean = kept.startEmpty()

    /** Forgets the sign-in here, with every copy (Discord revokes it separately, see Session.signOut). False when a file stays. */
    suspend fun forget(): Boolean {
        if (runCatching { kept.wipe() }.isFailure) return false
        cached = ""
        return true
    }

    companion object {
        internal fun file(dir: File, keys: DataKeyStore) = KeptFile(
            dir, "account.bin", keys, "",
            decode = { it.trim() },
            encode = { it },
            // Signed in again meanwhile: that one counts.
            merge = { now, older -> now.ifEmpty { older } },
        )
    }
}
