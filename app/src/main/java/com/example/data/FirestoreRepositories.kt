package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BankQuestion
import com.example.model.PaperSection
import com.example.model.QuestionPaper
import com.example.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class QuestionBankRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Firestore ব্যবহার করতে অনুগ্রহ করে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।")

    fun observeQuestions(userId: String): Flow<List<BankQuestion>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "অন্য ব্যবহারকারীর তথ্য অ্যাক্সেস করা যাবে না।" }
        val path = "users/$userId/questions"
        emitAll(
            db.collection("users").document(userId).collection("questions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BankQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addQuestion(question: BankQuestion): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions"
        return try {
            val uid = requireUserId()
            require(question.questionText.isNotBlank()) { "প্রশ্নের টেক্সট খালি রাখা যাবে না।" }
            val docRef = db.collection("users").document(uid).collection("questions").document()
            docPath = docRef.path
            docRef.set(question.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addQuestionsBatch(questions: List<BankQuestion>): Result<Int> {
        var colPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions"
        return try {
            val uid = requireUserId()
            val valid = questions.filter { it.questionText.isNotBlank() }
            if (valid.isEmpty()) return Result.success(0)
            val collection = db.collection("users").document(uid).collection("questions")
            colPath = collection.path
            valid.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { q ->
                    val ref = collection.document()
                    batch.set(ref, q.toCreateMap(uid))
                }
                batch.commit().await()
            }
            Result.success(valid.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun updateQuestion(question: BankQuestion): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions/${question.id}"
        return try {
            val uid = requireUserId()
            require(question.id.isNotBlank()) { "আপডেট করার জন্য প্রশ্ন আইডি প্রয়োজন।" }
            require(question.questionText.isNotBlank()) { "প্রশ্নের টেক্সট খালি রাখা যাবে না।" }
            val docRef = db.collection("users").document(uid).collection("questions").document(question.id)
            docPath = docRef.path
            docRef.update(question.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questions/$questionId"
        return try {
            val uid = requireUserId()
            require(questionId.isNotBlank()) { "প্রশ্ন আইডি খালি হতে পারে না।" }
            val docRef = db.collection("users").document(uid).collection("questions").document(questionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

class PaperRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Firestore ব্যবহার করতে অনুগ্রহ করে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।")

    @Suppress("UNCHECKED_CAST")
    private fun parsePaperSnapshot(doc: DocumentSnapshot): QuestionPaper? {
        val data = doc.data ?: return null
        val rawSections = (data["sections"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?: emptyList()
        return QuestionPaper(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            title = (data["title"] as? String).orEmpty(),
            examMode = (data["examMode"] as? String) ?: "CLASS",
            classOrExam = (data["classOrExam"] as? String).orEmpty(),
            subject = (data["subject"] as? String).orEmpty(),
            topicSummary = (data["topicSummary"] as? String).orEmpty(),
            examDuration = (data["examDuration"] as? String).orEmpty(),
            totalMarks = (data["totalMarks"] as? Number)?.toDouble() ?: 0.0,
            mcqOptionCount = (data["mcqOptionCount"] as? Number)?.toInt() ?: 4,
            optionLabelStyle = (data["optionLabelStyle"] as? String) ?: "BANGLA",
            sections = rawSections.map { PaperSection.fromMap(it) },
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    fun observePapers(userId: String): Flow<List<QuestionPaper>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "অন্য ব্যবহারকারীর প্রশ্নপত্র অ্যাক্সেস করা যাবে না।" }
        val path = "users/$userId/papers"
        emitAll(
            db.collection("users").document(userId).collection("papers")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { parsePaperSnapshot(it) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePaper(paper: QuestionPaper): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/papers"
        return try {
            val uid = requireUserId()
            val normalized = paper.recalculated()
            val collection = db.collection("users").document(uid).collection("papers")
            if (normalized.id.isBlank()) {
                val docRef = collection.document()
                docPath = docRef.path
                docRef.set(normalized.toCreateMap(uid)).await()
                Result.success(docRef.id)
            } else {
                val docRef = collection.document(normalized.id)
                docPath = docRef.path
                val exists = docRef.get().await().exists()
                if (exists) {
                    docRef.update(normalized.toUpdateMap()).await()
                } else {
                    docRef.set(normalized.toCreateMap(uid)).await()
                }
                Result.success(normalized.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePaper(paperId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/papers/$paperId"
        return try {
            val uid = requireUserId()
            require(paperId.isNotBlank()) { "প্রশ্নপত্রের আইডি খালি হতে পারে না।" }
            val docRef = db.collection("users").document(uid).collection("papers").document(paperId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

class PreferencesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("সেটিংস সংরক্ষণ করতে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন।")

    fun observePreferences(userId: String): Flow<UserPreferences> = flow {
        val uid = requireUserId()
        check(uid == userId) { "অন্য ব্যবহারকারীর সেটিংস অ্যাক্সেস করা যাবে না।" }
        val docRef = db.collection("users").document(userId).collection("settings").document("preferences")
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserPreferences(userId = userId)
                    } else {
                        UserPreferences(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePreferences(prefs: UserPreferences): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(prefs.toUpdateMap()).await()
            } else {
                docRef.set(prefs.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
