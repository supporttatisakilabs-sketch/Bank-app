package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.BankTrackerDao
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.maskedLast4
import com.example.data.preferences.AppPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BankSyncEngine(
    private val context: Context,
    private val dao: BankTrackerDao,
    private val preferences: AppPreferences,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private var accountsListener: ListenerRegistration? = null
    private var txListener: ListenerRegistration? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            stopRemoteListeners()
        } else {
            startRemoteListeners(uid)
            scope.launch { syncNow() }
        }
    }

    fun startMonitoring() {
        auth.addAuthStateListener(authListener)
        registerNetworkCallback()
        val uid = auth.currentUser?.uid
        if (!uid.isNullOrBlank()) {
            startRemoteListeners(uid)
            scope.launch { syncNow() }
        }
    }

    fun stopRemoteListeners() {
        accountsListener?.remove()
        accountsListener = null
        txListener?.remove()
        txListener = null
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!auth.currentUser?.uid.isNullOrBlank()) {
                    scope.launch { syncNow() }
                }
            }
        }
        networkCallback = callback
        runCatching { cm.registerNetworkCallback(request, callback) }
    }

    private fun startRemoteListeners(uid: String) {
        stopRemoteListeners()
        val accountsRef = db.collection("users").document(uid).collection("accounts")
        val txRef = db.collection("users").document(uid).collection("transactions")

        accountsListener = accountsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, accountsRef.path)
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val remoteAccounts = snapshot.toObjects(
                    FirestoreAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                scope.launch { mergeRemoteAccounts(remoteAccounts) }
            }
        }

        txListener = txRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, txRef.path)
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val remoteTxs = snapshot.toObjects(
                    FirestoreTransaction::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                scope.launch { mergeRemoteTransactions(remoteTxs) }
            }
        }
    }

    suspend fun syncNow(): Result<Unit> = syncMutex.withLock {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return@withLock Result.success(Unit)
        if (!isOnline()) return@withLock Result.success(Unit)

        _isSyncing.value = true
        _lastSyncError.value = null
        try {
            // 0. Ensure multi-account isolation if another user previously signed in on this device
            dao.deleteAccountsForOtherUsers(uid)
            dao.deleteTransactionsForOtherUsers(uid)

            // 1. Upload pending accounts
            val pendingAccounts = dao.getPendingAccounts()
            for (acc in pendingAccounts) {
                val docRef = db.collection("users").document(uid).collection("accounts").document(acc.id)
                val path = docRef.path
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    val remoteAcc = existingSnap.toObject(
                        FirestoreAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (remoteAcc != null &&
                        acc.lastSyncedAt > 0L &&
                        remoteAcc.clientUpdatedAt > acc.lastSyncedAt &&
                        remoteAcc.clientUpdatedAt != acc.updatedAt
                    ) {
                        recordAccountConflict(acc, remoteAcc)
                        dao.upsertAccount(acc.copy(syncStatus = SyncStatus.CONFLICT))
                        continue
                    }
                    docRef.update(FirestoreAccount.fromEntityUpdateMap(acc)).await()
                } else {
                    docRef.set(FirestoreAccount.fromEntityCreateMap(acc, uid)).await()
                }
                dao.upsertAccount(
                    acc.copy(
                        userId = uid,
                        syncStatus = SyncStatus.SYNCED,
                        lastSyncedAt = acc.updatedAt
                    )
                )
            }

            // 2. Upload pending transactions
            val pendingTxs = dao.getPendingTransactions()
            for (tx in pendingTxs) {
                val docRef = db.collection("users").document(uid).collection("transactions").document(tx.id)
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    val remoteTx = existingSnap.toObject(
                        FirestoreTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (remoteTx != null &&
                        tx.lastSyncedAt > 0L &&
                        remoteTx.clientUpdatedAt > tx.lastSyncedAt &&
                        remoteTx.clientUpdatedAt != tx.updatedAt
                    ) {
                        recordTransactionConflict(tx, remoteTx)
                        dao.upsertTransaction(tx.copy(syncStatus = SyncStatus.CONFLICT))
                        continue
                    }
                    docRef.update(FirestoreTransaction.fromEntityUpdateMap(tx)).await()
                } else {
                    docRef.set(FirestoreTransaction.fromEntityCreateMap(tx, uid)).await()
                }
                dao.upsertTransaction(
                    tx.copy(
                        userId = uid,
                        syncStatus = SyncStatus.SYNCED,
                        lastSyncedAt = tx.updatedAt
                    )
                )
            }

            // 3. Pull remote accounts & transactions
            val remoteAccountsSnap = db.collection("users").document(uid).collection("accounts").get().await()
            val remoteAccounts = remoteAccountsSnap.toObjects(
                FirestoreAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            mergeRemoteAccounts(remoteAccounts)

            val remoteTxSnap = db.collection("users").document(uid).collection("transactions").get().await()
            val remoteTxs = remoteTxSnap.toObjects(
                FirestoreTransaction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            mergeRemoteTransactions(remoteTxs)

            preferences.updateLastSyncMillis(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            _lastSyncError.value = e.localizedMessage
            Result.failure(e)
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun mergeRemoteAccounts(remoteAccounts: List<FirestoreAccount>) {
        val now = System.currentTimeMillis()
        for (remote in remoteAccounts) {
            if (remote.id.isBlank()) continue
            val isDemo = remote.sampleAccount || remote.id.startsWith("sample-")
            if (isDemo) {
                if (!remote.deleted) {
                    dao.upsertAccount(
                        remote.toEntity(SyncStatus.PENDING_UPLOAD).copy(
                            deleted = true,
                            updatedAt = maxOf(now, remote.clientUpdatedAt + 1L)
                        )
                    )
                }
                continue
            }
            val local = dao.getAccountById(remote.id)
            if (local == null) {
                dao.upsertAccount(remote.toEntity(SyncStatus.SYNCED))
            } else if (local.syncStatus == SyncStatus.SYNCED) {
                if (remote.clientUpdatedAt != local.updatedAt || remote.deleted != local.deleted) {
                    dao.upsertAccount(remote.toEntity(SyncStatus.SYNCED))
                }
            } else if (local.syncStatus == SyncStatus.PENDING_UPLOAD &&
                local.lastSyncedAt > 0L &&
                remote.clientUpdatedAt > local.lastSyncedAt &&
                remote.clientUpdatedAt != local.updatedAt
            ) {
                recordAccountConflict(local, remote)
                dao.upsertAccount(local.copy(syncStatus = SyncStatus.CONFLICT))
            }
        }
    }

    private suspend fun mergeRemoteTransactions(remoteTxs: List<FirestoreTransaction>) {
        val now = System.currentTimeMillis()
        for (remote in remoteTxs) {
            if (remote.id.isBlank()) continue
            val isDemo = remote.id.startsWith("sample-") || remote.accountId.startsWith("sample-")
            if (isDemo) {
                if (!remote.deleted) {
                    dao.upsertTransaction(
                        remote.toEntity(SyncStatus.PENDING_UPLOAD).copy(
                            deleted = true,
                            updatedAt = maxOf(now, remote.clientUpdatedAt + 1L)
                        )
                    )
                }
                continue
            }
            val local = dao.getTransactionById(remote.id)
            if (local == null) {
                dao.upsertTransaction(remote.toEntity(SyncStatus.SYNCED))
            } else if (local.syncStatus == SyncStatus.SYNCED) {
                if (remote.clientUpdatedAt != local.updatedAt || remote.deleted != local.deleted) {
                    dao.upsertTransaction(
                        remote.toEntity(
                            syncStatus = SyncStatus.SYNCED,
                            existingAttachmentPath = local.attachmentPath
                        )
                    )
                }
            } else if (local.syncStatus == SyncStatus.PENDING_UPLOAD &&
                local.lastSyncedAt > 0L &&
                remote.clientUpdatedAt > local.lastSyncedAt &&
                remote.clientUpdatedAt != local.updatedAt
            ) {
                recordTransactionConflict(local, remote)
                dao.upsertTransaction(local.copy(syncStatus = SyncStatus.CONFLICT))
            }
        }
    }

    private suspend fun recordAccountConflict(local: AccountEntity, remote: FirestoreAccount) {
        val cloudEntity = remote.toEntity(SyncStatus.SYNCED)
        val conflict = SyncConflictEntity(
            entityId = local.id,
            entityType = "ACCOUNT",
            title = "${local.bankName} — ${local.nickname} (•••• ${local.maskedLast4()})",
            localSummary = "${local.accountType.name} | Rate: ${local.interestRate}% | Deleted: ${local.deleted}",
            cloudSummary = "${cloudEntity.accountType.name} | Rate: ${cloudEntity.interestRate}% | Deleted: ${cloudEntity.deleted}",
            localJson = json.encodeToString(local),
            cloudJson = json.encodeToString(cloudEntity),
            localUpdatedAt = local.updatedAt,
            cloudUpdatedAt = cloudEntity.updatedAt
        )
        dao.upsertConflict(conflict)
    }

    private suspend fun recordTransactionConflict(local: TransactionEntity, remote: FirestoreTransaction) {
        val cloudEntity = remote.toEntity(SyncStatus.SYNCED, local.attachmentPath)
        val conflict = SyncConflictEntity(
            entityId = local.id,
            entityType = "TRANSACTION",
            title = "${local.txType.name} — ৳${local.amount}",
            localSummary = "${local.txType.name} ৳${local.amount} | ${local.notes} | Deleted: ${local.deleted}",
            cloudSummary = "${cloudEntity.txType.name} ৳${cloudEntity.amount} | ${cloudEntity.notes} | Deleted: ${cloudEntity.deleted}",
            localJson = json.encodeToString(local),
            cloudJson = json.encodeToString(cloudEntity),
            localUpdatedAt = local.updatedAt,
            cloudUpdatedAt = cloudEntity.updatedAt
        )
        dao.upsertConflict(conflict)
    }

    suspend fun resolveConflictKeepLocal(conflict: SyncConflictEntity) {
        val now = System.currentTimeMillis()
        if (conflict.entityType == "ACCOUNT") {
            val local = json.decodeFromString<AccountEntity>(conflict.localJson)
            dao.upsertAccount(local.copy(syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = now))
            val uid = auth.currentUser?.uid
            if (!uid.isNullOrBlank() && isOnline()) {
                runCatching {
                    val docRef = db.collection("users").document(uid).collection("accounts").document(local.id)
                    val snap = docRef.get().await()
                    val updatedLocal = local.copy(userId = uid, updatedAt = now)
                    if (snap.exists()) {
                        docRef.update(FirestoreAccount.fromEntityUpdateMap(updatedLocal)).await()
                    } else {
                        docRef.set(FirestoreAccount.fromEntityCreateMap(updatedLocal, uid)).await()
                    }
                    dao.upsertAccount(updatedLocal.copy(syncStatus = SyncStatus.SYNCED, lastSyncedAt = now))
                }.onFailure { err ->
                    handleFirestoreError(err, OperationType.UPDATE, "users/$uid/accounts/${local.id}")
                    _lastSyncError.value = err.localizedMessage
                }
            }
        } else {
            val local = json.decodeFromString<TransactionEntity>(conflict.localJson)
            dao.upsertTransaction(local.copy(syncStatus = SyncStatus.PENDING_UPLOAD, updatedAt = now))
            val uid = auth.currentUser?.uid
            if (!uid.isNullOrBlank() && isOnline()) {
                runCatching {
                    val docRef = db.collection("users").document(uid).collection("transactions").document(local.id)
                    val snap = docRef.get().await()
                    val updatedLocal = local.copy(userId = uid, updatedAt = now)
                    if (snap.exists()) {
                        docRef.update(FirestoreTransaction.fromEntityUpdateMap(updatedLocal)).await()
                    } else {
                        docRef.set(FirestoreTransaction.fromEntityCreateMap(updatedLocal, uid)).await()
                    }
                    dao.upsertTransaction(updatedLocal.copy(syncStatus = SyncStatus.SYNCED, lastSyncedAt = now))
                }.onFailure { err ->
                    handleFirestoreError(err, OperationType.UPDATE, "users/$uid/transactions/${local.id}")
                    _lastSyncError.value = err.localizedMessage
                }
            }
        }
        dao.deleteConflict(conflict.entityId)
    }

    suspend fun resolveConflictKeepCloud(conflict: SyncConflictEntity) {
        if (conflict.entityType == "ACCOUNT") {
            val cloud = json.decodeFromString<AccountEntity>(conflict.cloudJson)
            dao.upsertAccount(cloud.copy(syncStatus = SyncStatus.SYNCED, lastSyncedAt = cloud.updatedAt))
        } else {
            val cloud = json.decodeFromString<TransactionEntity>(conflict.cloudJson)
            dao.upsertTransaction(cloud.copy(syncStatus = SyncStatus.SYNCED, lastSyncedAt = cloud.updatedAt))
        }
        dao.deleteConflict(conflict.entityId)
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
