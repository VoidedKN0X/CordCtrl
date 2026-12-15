package com.vknxworks.cordctrl.data

import com.vknxworks.cordctrl.data.crypto.DataKeyStore
import com.vknxworks.cordctrl.data.crypto.SealedFile
import java.io.File

/**
 * Your Discord sign-in: the token, sealed at rest with the app's data key (AES-256-GCM, the key wrapped by the Android
 * Keystore; CordCtrl for Linux keeps it in the keyring), read once per start. Nothing else about the account is
 * stored: everything else comes from Discord each time. A file that can't be opened is moved aside, never overwritten.
 */
class Account(dir: File, private val keys: DataKeyStore) {
    private val file = File(dir, "account.bin")
    private val tmp = File(dir, "account.bin.tmp")

    @Volatile
    private var cached: String? = null

    @Volatile
    private var read = false

    /** The token, if you're signed in. */
    @Synchronized
    fun token(): String? {
        if (read) return cached
        read = true
        if (!file.exists()) return null
        val key = keys.get(create = false) ?: return null
        cached = try {
            String(SealedFile.open(key, file.readBytes()), Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            // Can't be opened (the Keystore key is gone): kept aside rather than overwritten, and you sign in again.
            file.renameTo(File(file.parentFile, "account.bin.unreadable"))
            null
        }
        return cached
    }

    val signedIn: Boolean get() = token() != null

    /** Keeps a new token (after sign-in). False when it couldn't be sealed. */
    @Synchronized
    fun save(token: String): Boolean {
        val key = keys.get(create = true) ?: return false
        val sealed = SealedFile.sealChecked(key, token.toByteArray(Charsets.UTF_8)) ?: return false
        return try {
            SealedFile.writeAtomic(file, tmp, sealed)
            cached = token
            read = true
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Forgets the token here (Discord revokes it separately, see Session.signOut). */
    @Synchronized
    fun forget() {
        file.delete()
        tmp.delete()
        File(file.parentFile, "account.bin.unreadable").delete()
        cached = null
        read = true
    }
}
