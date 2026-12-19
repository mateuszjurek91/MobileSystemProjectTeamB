package com.example.focushydrate.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import java.util.Locale

/** Account implementation for the Firebase Authentication rollout. Call from an IO dispatcher. */
class FirebaseAccounts(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : Accounts {
    override fun current(): AccountProfile? = auth.currentUser
        ?.takeUnless { it.isAnonymous }
        ?.toProfile()

    @Synchronized
    override fun register(email: String, username: String, password: String, consent: Boolean): AccountResult {
        val name = username.trim()
        if (name.length !in 2..30) return AccountResult.Failure(AccountIssue.USERNAME)
        if (password.length <= 8) return AccountResult.Failure(AccountIssue.PASSWORD)
        return request(AccountIssue.EMAIL) {
            val user = checkNotNull(auth.createUserWithEmailAndPassword(cleanEmail(email), password).await().user)
            user.updateProfile(profileName(name)).await()
            AccountResult.Success(user.toProfile())
        }
    }

    @Synchronized
    override fun login(email: String, password: String): AccountResult = request(AccountIssue.CREDENTIALS) {
        val user = checkNotNull(auth.signInWithEmailAndPassword(cleanEmail(email), password).await().user)
        AccountResult.Success(user.toProfile())
    }

    @Synchronized
    override fun update(
        id: String,
        username: String?,
        email: String?,
        newPassword: String?,
        currentPassword: String,
        consent: Boolean?
    ): AccountResult {
        val user = owner(id) ?: return AccountResult.Failure(AccountIssue.CREDENTIALS)
        val name = username?.trim()
        if (name != null && name.length !in 2..30) return AccountResult.Failure(AccountIssue.USERNAME)
        if (newPassword != null && newPassword.length <= 8) return AccountResult.Failure(AccountIssue.PASSWORD)
        return request(if (email != null) AccountIssue.EMAIL else AccountIssue.CURRENT_PASSWORD) {
            if (email != null || newPassword != null) {
                val failure = reauthenticate(user, currentPassword)
                if (failure != null) return@request failure
            }
            if (name != null) user.updateProfile(profileName(name)).await()
            if (newPassword != null) user.updatePassword(newPassword).await()
            val pendingEmail = email?.let(::cleanEmail)?.takeUnless { it == user.email }
            if (pendingEmail != null) user.verifyBeforeUpdateEmail(pendingEmail).await()
            AccountResult.Success(user.toProfile(), pendingEmail = pendingEmail)
        }
    }

    @Synchronized
    override fun verifyPassword(id: String, password: String): Boolean {
        val user = owner(id) ?: return false
        return runBlocking { reauthenticate(user, password) == null }
    }

    @Synchronized
    override fun delete(id: String, password: String): AccountResult {
        val user = owner(id) ?: return AccountResult.Failure(AccountIssue.CREDENTIALS)
        return request(AccountIssue.CURRENT_PASSWORD) {
            val failure = reauthenticate(user, password)
            if (failure != null) return@request failure
            HydrationBackup(id, auth, firestore).delete()
            user.delete().await()
            AccountResult.Success(null)
        }
    }

    @Synchronized
    override fun logout(): AccountResult {
        auth.signOut()
        return AccountResult.Success(null)
    }

    private fun owner(id: String): FirebaseUser? = auth.currentUser?.takeIf { !it.isAnonymous && it.uid == id }

    private suspend fun reauthenticate(user: FirebaseUser, password: String): AccountResult.Failure? =
        try {
            user.reauthenticate(EmailAuthProvider.getCredential(checkNotNull(user.email), password)).await()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            AccountResult.Failure(AccountIssue.CURRENT_PASSWORD)
        } catch (_: IllegalArgumentException) {
            AccountResult.Failure(AccountIssue.CURRENT_PASSWORD)
        } catch (_: Exception) {
            AccountResult.Failure(AccountIssue.STORAGE)
        }

    private fun request(credentialsIssue: AccountIssue, operation: suspend () -> AccountResult): AccountResult =
        runBlocking {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthWeakPasswordException) {
                AccountResult.Failure(AccountIssue.PASSWORD)
            } catch (_: FirebaseAuthUserCollisionException) {
                AccountResult.Failure(AccountIssue.EXISTS)
            } catch (_: FirebaseAuthInvalidUserException) {
                AccountResult.Failure(AccountIssue.CREDENTIALS)
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                AccountResult.Failure(credentialsIssue)
            } catch (_: FirebaseNetworkException) {
                AccountResult.Failure(AccountIssue.STORAGE)
            } catch (_: Exception) {
                AccountResult.Failure(AccountIssue.STORAGE)
            }
        }

    private fun FirebaseUser.toProfile(): AccountProfile =
        AccountProfile(uid, email.orEmpty(), displayName.orEmpty(), false)

    private fun profileName(name: String): UserProfileChangeRequest =
        UserProfileChangeRequest.Builder().setDisplayName(name).build()

    private fun cleanEmail(email: String): String = email.trim().lowercase(Locale.ROOT)
}
