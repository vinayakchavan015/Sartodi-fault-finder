package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SartodiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Google ने साइन इन आवश्यक आहे.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("खाते बदलले आहे; अनधिकृत डेटा बदल नाकारला.")
        }
        return uid
    }

    fun observeFeeders(userId: String): Flow<List<FeederConfig>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/feeders"
        emitAll(
            db.collection("users").document(uid).collection("feeders")
                .snapshots()
                .map { snapshot ->
                    val order = SartodiSubstationMetadata.bayOrder
                    snapshot.toObjects(
                        FeederConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { feeder ->
                        val idx = order.indexOf(feeder.code)
                        if (idx >= 0) idx else 100 + feeder.code.hashCode()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDiscussions(userId: String): Flow<List<DiscussionNote>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/discussions"
        emitAll(
            db.collection("users").document(uid).collection("discussions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DiscussionNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFaultLogs(userId: String): Flow<List<FaultLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/faultLogs"
        emitAll(
            db.collection("users").document(uid).collection("faultLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FaultLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun seedInitialDataIfNeeded(userId: String): Result<Unit> {
        val feedersPath = "users/$userId/feeders"
        return try {
            val uid = requireUserId(userId)
            val existingFeeders = db.collection("users").document(uid)
                .collection("feeders").get().await()

            val hasLegacyPlaceholder = existingFeeders.documents.isNotEmpty() &&
                existingFeeders.documents.all { it.id in setOf("feeder_1", "feeder_2", "feeder_3", "feeder_4") }

            if (existingFeeders.isEmpty || hasLegacyPlaceholder) {
                val batch = db.batch()
                if (hasLegacyPlaceholder) {
                    existingFeeders.documents.forEach { oldDoc ->
                        batch.delete(oldDoc.reference)
                    }
                }
                SartodiSeedData.defaultFeeders(uid).forEach { (docId, feeder) ->
                    val docRef = db.collection("users").document(uid)
                        .collection("feeders").document(docId)
                    batch.set(docRef, feederCreateMap(uid, feeder))
                }
                val existingDiscussions = db.collection("users").document(uid)
                    .collection("discussions").get().await()
                if (existingDiscussions.isEmpty) {
                    SartodiSeedData.defaultDiscussions(uid).forEach { (docId, note) ->
                        val docRef = db.collection("users").document(uid)
                            .collection("discussions").document(docId)
                        batch.set(docRef, discussionCreateMap(uid, note))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, feedersPath)
            Result.failure(e)
        }
    }

    suspend fun updateFeederSwitching(
        userId: String,
        feederId: String,
        vcbClosed: Boolean,
        relayFlag: RelayFlag,
        faultSectionIndex: Long,
        sections: List<FeederSection>,
        loadAmps: Long
    ): Result<Unit> {
        val path = "users/$userId/feeders/$feederId"
        return try {
            val uid = requireUserId(userId)
            require(feederId.isNotBlank()) { "Feeder ID blank" }
            require(sections.size in 1..6) { "Sections must be 1..6" }
            val clampedLoad = loadAmps.coerceIn(0L, 400L)
            val clampedFault = faultSectionIndex.coerceIn(-1L, 5L)
            db.collection("users").document(uid)
                .collection("feeders").document(feederId)
                .update(
                    mapOf(
                        "vcbClosed" to vcbClosed,
                        "relayFlag" to relayFlag.name,
                        "faultSectionIndex" to clampedFault,
                        "sections" to sections.map { it.toMap() },
                        "loadAmps" to clampedLoad,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFeederTopology(
        userId: String,
        feederId: String,
        name: String,
        feederType: FeederType,
        conductor: String,
        lengthKm: Double,
        loadAmps: Long,
        sections: List<FeederSection>
    ): Result<Unit> {
        val path = "users/$userId/feeders/$feederId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(80)
            val cleanConductor = conductor.trim().take(40)
            require(cleanName.isNotEmpty()) { "फिडरचे नाव आवश्यक आहे." }
            require(cleanConductor.isNotEmpty()) { "कंडक्टर प्रकार आवश्यक आहे." }
            require(sections.size in 1..6) { "किमान १ ते कमाल ६ विभाग आवश्यक आहेत." }
            val clampedLength = lengthKm.coerceIn(0.1, 50.0)
            val clampedLoad = loadAmps.coerceIn(0L, 400L)

            db.collection("users").document(uid)
                .collection("feeders").document(feederId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "feederType" to feederType.name,
                        "conductor" to cleanConductor,
                        "lengthKm" to clampedLength,
                        "loadAmps" to clampedLoad,
                        "sections" to sections.map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addDiscussionNote(
        userId: String,
        feederCode: String,
        category: DiscussionCategory,
        title: String,
        body: String,
        authorLabel: String
    ): Result<Unit> {
        var path = "users/$userId/discussions"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(1000)
            val cleanAuthor = authorLabel.trim().ifEmpty { "उपकेंद्र अभियंता" }.take(60)
            require(cleanTitle.length >= 2) { "शीर्षक किमान २ अक्षरांचे असावे." }
            require(cleanBody.length >= 2) { "तपशील किमान २ अक्षरांचा असावा." }
            val validFeeder = if (feederCode in setOf("ALL", "205", "204", "203", "201", "F1", "F2", "F3", "F4")) feederCode else "ALL"

            val docRef = db.collection("users").document(uid)
                .collection("discussions").document()
            path = docRef.path
            val note = DiscussionNote(
                userId = uid,
                feederCode = validFeeder,
                category = category.name,
                title = cleanTitle,
                body = cleanBody,
                authorLabel = cleanAuthor,
                resolved = false,
                upvotes = 1L
            )
            docRef.set(discussionCreateMap(uid, note)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNoteResolved(userId: String, noteId: String, resolved: Boolean): Result<Unit> {
        val path = "users/$userId/discussions/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID blank" }
            db.collection("users").document(uid)
                .collection("discussions").document(noteId)
                .update(
                    mapOf(
                        "resolved" to resolved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upvoteNote(userId: String, noteId: String, currentUpvotes: Long): Result<Unit> {
        val path = "users/$userId/discussions/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID blank" }
            val nextCount = (currentUpvotes + 1L).coerceAtMost(10000L)
            db.collection("users").document(uid)
                .collection("discussions").document(noteId)
                .update(
                    mapOf(
                        "upvotes" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDiscussionNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/discussions/$noteId"
        return try {
            val uid = requireUserId(userId)
            require(noteId.isNotBlank()) { "Note ID blank" }
            db.collection("users").document(uid)
                .collection("discussions").document(noteId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addFaultLog(
        userId: String,
        feederCode: String,
        feederName: String,
        relayType: RelayFlag,
        isolatedSection: String,
        faultCause: String,
        stepsTaken: Long,
        status: FaultStatus,
        notes: String?
    ): Result<Unit> {
        var path = "users/$userId/faultLogs"
        return try {
            val uid = requireUserId(userId)
            val validFeeder = if (feederCode in setOf("205", "204", "203", "201", "F1", "F2", "F3", "F4")) feederCode else "205"
            val validRelay = if (relayType == RelayFlag.NORMAL) RelayFlag.EF else relayType
            val docRef = db.collection("users").document(uid)
                .collection("faultLogs").document()
            path = docRef.path
            val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val rawMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "feederCode" to validFeeder,
                "feederName" to feederName.trim().ifEmpty { validFeeder }.take(80),
                "relayType" to validRelay.name,
                "isolatedSection" to isolatedSection.trim().ifEmpty { "अज्ञात विभाग" }.take(100),
                "faultCause" to faultCause.trim().ifEmpty { "तपास सुरू" }.take(120),
                "stepsTaken" to stepsTaken.coerceIn(0L, 20L),
                "status" to status.name,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val payload = rawMap.filterValues { it != null }.mapValues { it.value!! }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markFaultLogRestored(
        userId: String,
        logId: String,
        closingNotes: String?
    ): Result<Unit> {
        val path = "users/$userId/faultLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "Log ID blank" }
            val cleanNotes = closingNotes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val updateMap = mutableMapOf<String, Any>(
                "status" to FaultStatus.RESTORED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) {
                updateMap["notes"] = cleanNotes
            }
            db.collection("users").document(uid)
                .collection("faultLogs").document(logId)
                .update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFaultLog(userId: String, logId: String): Result<Unit> {
        val path = "users/$userId/faultLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "Log ID blank" }
            db.collection("users").document(uid)
                .collection("faultLogs").document(logId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun feederCreateMap(uid: String, feeder: FeederConfig): Map<String, Any> = mapOf(
        "userId" to uid,
        "code" to feeder.code,
        "name" to feeder.name,
        "feederType" to feeder.feederType,
        "conductor" to feeder.conductor,
        "lengthKm" to feeder.lengthKm,
        "loadAmps" to feeder.loadAmps,
        "vcbClosed" to feeder.vcbClosed,
        "relayFlag" to feeder.relayFlag,
        "faultSectionIndex" to feeder.faultSectionIndex,
        "sections" to feeder.sections.map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun discussionCreateMap(uid: String, note: DiscussionNote): Map<String, Any> = mapOf(
        "userId" to uid,
        "feederCode" to note.feederCode,
        "category" to note.category,
        "title" to note.title,
        "body" to note.body,
        "authorLabel" to note.authorLabel,
        "resolved" to note.resolved,
        "upvotes" to note.upvotes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
