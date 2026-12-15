package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiQuestionGenerator
import com.example.data.FileQuestionParser
import com.example.data.PaperGenerationRequest
import com.example.data.PaperRepository
import com.example.data.PreferencesRepository
import com.example.data.QuestionBankRepository
import com.example.model.AppThemeKey
import com.example.model.BanglaFontOption
import com.example.model.BankQuestion
import com.example.model.DarkModePreference
import com.example.model.DifficultyLevel
import com.example.model.ExamMode
import com.example.model.OptionLabelStyle
import com.example.model.PageOrientation
import com.example.model.PaperQuestionItem
import com.example.model.PaperSection
import com.example.model.PaperSize
import com.example.model.PdfExportConfig
import com.example.model.QuestionPaper
import com.example.model.QuestionSource
import com.example.model.QuestionType
import com.example.model.SectionBlueprint
import com.example.model.UserPreferences
import com.example.model.formatMarksBn
import com.example.model.toBanglaDigits
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val chunkCount: Int) : GenerationState
    data object Success : GenerationState
    data class Error(val message: String) : GenerationState
}

class MainViewModel(
    private val bankRepository: QuestionBankRepository,
    private val paperRepository: PaperRepository,
    private val prefsRepository: PreferencesRepository,
    private val aiGenerator: AiQuestionGenerator,
    private val currentUserId: String
) : ViewModel() {

    val preferencesState: StateFlow<UserPreferences> = prefsRepository.observePreferences(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Failed to observe preferences", firestoreError ?: error)
            emit(UserPreferences(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserPreferences(userId = currentUserId)
        )

    val questionBankState: StateFlow<UiState<List<BankQuestion>>> = bankRepository.observeQuestions(currentUserId)
        .map<List<BankQuestion>, UiState<List<BankQuestion>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing question bank", rootError)
            emit(UiState.Error(rootError.message ?: "প্রশ্ন ব্যাংক লোড করা যায়নি।"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val papersState: StateFlow<UiState<List<QuestionPaper>>> = paperRepository.observePapers(currentUserId)
        .map<List<QuestionPaper>, UiState<List<QuestionPaper>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved papers", rootError)
            emit(UiState.Error(rootError.message ?: "সংরক্ষিত প্রশ্নপত্র লোড করা যায়নি।"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _activePaper = MutableStateFlow<QuestionPaper?>(null)
    val activePaper: StateFlow<QuestionPaper?> = _activePaper.asStateFlow()

    private val _pdfConfig = MutableStateFlow(PdfExportConfig())
    val pdfConfig: StateFlow<PdfExportConfig> = _pdfConfig.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _poolQuestions = MutableStateFlow<List<PaperQuestionItem>>(emptyList())
    val poolQuestions: StateFlow<List<PaperQuestionItem>> = _poolQuestions.asStateFlow()

    private val _selectedPoolIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedPoolIds: StateFlow<Set<String>> = _selectedPoolIds.asStateFlow()

    private val _selectedBankIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedBankIds: StateFlow<Set<String>> = _selectedBankIds.asStateFlow()

    private val _importPreviewQuestions = MutableStateFlow<List<BankQuestion>>(emptyList())
    val importPreviewQuestions: StateFlow<List<BankQuestion>> = _importPreviewQuestions.asStateFlow()

    private val _isParsingFile = MutableStateFlow(false)
    val isParsingFile: StateFlow<Boolean> = _isParsingFile.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesState.collect { prefs ->
                _pdfConfig.update { current ->
                    current.copy(
                        fontOption = prefs.fontOption(),
                        institutionName = prefs.institutionName,
                        institutionSubtitle = prefs.institutionSubtitle,
                        logoLocalPath = prefs.logoLocalPath,
                        watermarkEnabled = prefs.watermarkEnabled,
                        watermarkText = prefs.watermarkText,
                        watermarkOpacity = prefs.watermarkOpacity.toFloat(),
                        includeAnswerKey = prefs.includeAnswerKey,
                        includeExplanations = prefs.includeExplanations
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun resetGenerationState() {
        _generationState.value = GenerationState.Idle
    }

    fun generateOneClickPaper(
        request: PaperGenerationRequest,
        onCompleted: () -> Unit
    ) {
        viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val paper = aiGenerator.generateFullPaper(request) { chunks ->
                    _generationState.value = GenerationState.Streaming(chunks)
                }
                setActivePaper(paper)
                _generationState.value = GenerationState.Success
                onCompleted()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI paper generation timed out", e)
                _generationState.value = GenerationState.Error("সময়সীমা অতিক্রম করেছে। অনুগ্রহ করে আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI paper generation failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "প্রশ্নপত্র তৈরি করতে সমস্যা হয়েছে।"
                )
            }
        }
    }

    fun generatePoolForManualPick(
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        topic: String,
        questionType: QuestionType,
        count: Int,
        mcqOptionCount: Int,
        marksPerQuestion: Double,
        difficulty: DifficultyLevel
    ) {
        viewModelScope.launch {
            _generationState.value = GenerationState.Loading
            try {
                val items = aiGenerator.generateQuestionPool(
                    examMode = examMode,
                    classOrExam = classOrExam,
                    subject = subject,
                    topic = topic,
                    questionType = questionType,
                    count = count,
                    mcqOptionCount = mcqOptionCount,
                    marksPerQuestion = marksPerQuestion,
                    difficulty = difficulty
                )
                _poolQuestions.update { existing -> items + existing }
                _selectedPoolIds.update { existing -> existing + items.map { it.localId } }
                _generationState.value = GenerationState.Success
                _snackbarMessage.value = "${toBanglaDigits(items.size.toString())}টি নতুন প্রশ্ন বাছাইয়ের জন্য যুক্ত হয়েছে।"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Pool generation timed out", e)
                _generationState.value = GenerationState.Error("সময়সীমা অতিক্রম করেছে। আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Pool generation failed", e)
                _generationState.value = GenerationState.Error(
                    e.localizedMessage ?: "প্রশ্ন তৈরি করা যায়নি।"
                )
            }
        }
    }

    fun togglePoolSelection(localId: String) {
        _selectedPoolIds.update { set ->
            if (localId in set) set - localId else set + localId
        }
    }

    fun toggleBankSelection(questionId: String) {
        _selectedBankIds.update { set ->
            if (questionId in set) set - questionId else set + questionId
        }
    }

    fun buildPaperFromPickedQuestions(
        title: String,
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        topicSummary: String,
        examDuration: String,
        mcqOptionCount: Int,
        optionLabelStyle: OptionLabelStyle,
        onBuilt: () -> Unit
    ) {
        val poolPicked = _poolQuestions.value.filter { it.localId in _selectedPoolIds.value }
        val bankList = (questionBankState.value as? UiState.Success)?.data.orEmpty()
        val bankPicked = bankList.filter { it.id in _selectedBankIds.value }.map { it.toPaperQuestionItem() }
        val combined = poolPicked + bankPicked

        if (combined.isEmpty()) {
            _snackbarMessage.value = "প্রশ্নপত্র তৈরি করতে অন্তত ১টি প্রশ্ন বাছাই করুন।"
            return
        }

        val grouped = combined.groupBy { it.questionTypeEnum() }
        val orderedTypes = listOf(QuestionType.MCQ, QuestionType.SHORT, QuestionType.CREATIVE, QuestionType.BROAD)
        val sections = mutableListOf<PaperSection>()
        var secIdx = 0
        orderedTypes.forEach { qType ->
            val items = grouped[qType].orEmpty()
            if (items.isNotEmpty()) {
                val secPrefix = when (secIdx) {
                    0 -> "ক-বিভাগ"
                    1 -> "খ-বিভাগ"
                    2 -> "গ-বিভাগ"
                    else -> "ঘ-বিভাগ"
                }
                val secTotal = items.sumOf { it.marks }
                val avgMarks = items.first().marks
                sections.add(
                    PaperSection(
                        localId = UUID.randomUUID().toString(),
                        sectionTitle = "$secPrefix: ${qType.labelBn}",
                        questionType = qType.name,
                        marksPerQuestion = avgMarks,
                        instructions = "মোট প্রশ্ন: ${toBanglaDigits(items.size.toString())}টি | মোট মান: ${formatMarksBn(secTotal)}",
                        pageBreakBefore = examMode == ExamMode.JOB && secIdx > 0 || (secIdx > 0 && qType == QuestionType.CREATIVE),
                        questions = items
                    )
                )
                secIdx++
            }
        }

        val paper = QuestionPaper(
            title = title.ifBlank { "$classOrExam — $subject প্রশ্নপত্র" },
            examMode = examMode.name,
            classOrExam = classOrExam,
            subject = subject,
            topicSummary = topicSummary,
            examDuration = examDuration,
            mcqOptionCount = mcqOptionCount,
            optionLabelStyle = optionLabelStyle.name,
            sections = sections
        ).recalculated()

        setActivePaper(paper)
        onBuilt()
    }

    fun setActivePaper(paper: QuestionPaper) {
        val recalculated = paper.recalculated()
        _activePaper.value = recalculated
        val prefs = preferencesState.value
        val isJobMcq = recalculated.examModeEnum() == ExamMode.JOB
        _pdfConfig.update { current ->
            current.copy(
                paperSize = if (isJobMcq) PaperSize.A4 else prefs.paperSizeOption(),
                orientation = if (isJobMcq) PageOrientation.PORTRAIT else prefs.orientationOption(),
                columns = if (isJobMcq) 2 else prefs.defaultColumns.coerceIn(1, 3)
            )
        }
    }

    fun updateActivePaperTitle(newTitle: String, newDuration: String) {
        _activePaper.update { paper ->
            paper?.copy(title = newTitle, examDuration = newDuration)?.recalculated()
        }
    }

    fun removeQuestionFromActivePaper(sectionLocalId: String, questionLocalId: String) {
        _activePaper.update { paper ->
            paper?.copy(
                sections = paper.sections.mapNotNull { sec ->
                    if (sec.localId != sectionLocalId) sec
                    else {
                        val remaining = sec.questions.filterNot { it.localId == questionLocalId }
                        if (remaining.isEmpty()) null else sec.copy(questions = remaining)
                    }
                }
            )?.recalculated()
        }
    }

    fun saveActivePaperToCloud() {
        val current = _activePaper.value ?: return
        viewModelScope.launch {
            val result = paperRepository.savePaper(current)
            result.onSuccess { newId ->
                _activePaper.update { it?.copy(id = newId) }
                _snackbarMessage.value = "প্রশ্নপত্র ক্লাউডে সংরক্ষিত হয়েছে।"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "সংরক্ষণ করতে সমস্যা হয়েছে।"
            }
        }
    }

    fun deleteSavedPaper(paperId: String) {
        viewModelScope.launch {
            paperRepository.deletePaper(paperId)
                .onSuccess { _snackbarMessage.value = "প্রশ্নপত্র মুছে ফেলা হয়েছে।" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "মুছে ফেলা যায়নি।" }
        }
    }

    fun saveQuestionToBank(question: BankQuestion) {
        viewModelScope.launch {
            val res = if (question.id.isBlank()) {
                bankRepository.addQuestion(question).map { Unit }
            } else {
                bankRepository.updateQuestion(question)
            }
            res.onSuccess {
                _snackbarMessage.value = "প্রশ্নটি প্রশ্ন ব্যাংকে সংরক্ষিত হয়েছে।"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "প্রশ্ন সংরক্ষণ করা যায়নি।"
            }
        }
    }

    fun savePaperQuestionToBank(item: PaperQuestionItem, paper: QuestionPaper) {
        val bankQ = BankQuestion(
            examMode = paper.examMode,
            classOrExam = paper.classOrExam,
            subject = paper.subject,
            topic = paper.topicSummary,
            questionType = item.questionType,
            questionText = item.questionText,
            options = item.options,
            correctIndex = item.correctIndex,
            answerText = item.answerText,
            explanation = item.explanation,
            marks = item.marks,
            difficulty = DifficultyLevel.MEDIUM.name,
            source = QuestionSource.AI_SAVED.name
        )
        saveQuestionToBank(bankQ)
    }

    fun deleteBankQuestion(questionId: String) {
        viewModelScope.launch {
            bankRepository.deleteQuestion(questionId)
                .onSuccess { _snackbarMessage.value = "প্রশ্ন মুছে ফেলা হয়েছে।" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "মুছে ফেলা যায়নি।" }
        }
    }

    fun parseUploadedFile(
        context: Context,
        uri: Uri,
        fileName: String?,
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        useAiSmartParse: Boolean
    ) {
        viewModelScope.launch {
            _isParsingFile.value = true
            try {
                val rawText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                if (rawText.isBlank()) {
                    _snackbarMessage.value = "ফাইলটি খালি অথবা পড়া যায়নি।"
                    return@launch
                }
                val parsed = if (useAiSmartParse) {
                    aiGenerator.parseUnstructuredTextWithAi(
                        rawText = rawText,
                        defaultExamMode = examMode,
                        defaultClassOrExam = classOrExam,
                        defaultSubject = subject
                    )
                } else {
                    val direct = FileQuestionParser.parseStructuredContent(
                        rawContent = rawText,
                        fileName = fileName,
                        defaultExamMode = examMode,
                        defaultClassOrExam = classOrExam,
                        defaultSubject = subject
                    )
                    if (direct.isEmpty()) {
                        aiGenerator.parseUnstructuredTextWithAi(
                            rawText = rawText,
                            defaultExamMode = examMode,
                            defaultClassOrExam = classOrExam,
                            defaultSubject = subject
                        )
                    } else direct
                }

                if (parsed.isEmpty()) {
                    _snackbarMessage.value = "ফাইল থেকে কোনো প্রশ্ন শনাক্ত করা যায়নি।"
                } else {
                    _importPreviewQuestions.value = parsed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File import parse failed", e)
                _snackbarMessage.value = e.localizedMessage ?: "ফাইল প্রসেস করতে সমস্যা হয়েছে।"
            } finally {
                _isParsingFile.value = false
            }
        }
    }

    fun confirmImportToBank() {
        val list = _importPreviewQuestions.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            bankRepository.addQuestionsBatch(list)
                .onSuccess { count ->
                    _importPreviewQuestions.value = emptyList()
                    _snackbarMessage.value = "${toBanglaDigits(count.toString())}টি প্রশ্ন আপনার প্রশ্ন ব্যাংকে যুক্ত হয়েছে।"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "ইমপোর্ট সংরক্ষণ ব্যর্থ হয়েছে।"
                }
        }
    }

    fun clearImportPreview() {
        _importPreviewQuestions.value = emptyList()
    }

    fun updatePdfConfig(transform: (PdfExportConfig) -> PdfExportConfig) {
        _pdfConfig.update(transform)
    }

    fun applyJobPortrait2ColPreset() {
        _pdfConfig.update {
            it.copy(
                paperSize = PaperSize.A4,
                orientation = PageOrientation.PORTRAIT,
                columns = 2
            )
        }
    }

    fun applyA4LandscapePreset() {
        _pdfConfig.update {
            it.copy(
                paperSize = PaperSize.A4,
                orientation = PageOrientation.LANDSCAPE,
                columns = 2
            )
        }
    }

    fun savePreferences(updated: UserPreferences) {
        viewModelScope.launch {
            prefsRepository.savePreferences(updated)
                .onSuccess { _snackbarMessage.value = "ডিজাইন ও প্রতিষ্ঠান সেটিংস সংরক্ষিত হয়েছে।" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "সেটিংস সংরক্ষণ করা যায়নি।" }
        }
    }

    fun updateFontQuick(font: BanglaFontOption) {
        _pdfConfig.update { it.copy(fontOption = font) }
        val updated = preferencesState.value.copy(selectedFontKey = font.name)
        viewModelScope.launch { prefsRepository.savePreferences(updated) }
    }

    fun updateThemeQuick(theme: AppThemeKey, darkMode: DarkModePreference) {
        val updated = preferencesState.value.copy(
            themeKey = theme.name,
            darkModePreference = darkMode.name
        )
        viewModelScope.launch { prefsRepository.savePreferences(updated) }
    }

    fun saveInstitutionLogoFromPicker(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val savedPath = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "logos").apply { mkdirs() }
                    val outFile = File(dir, "institution_logo_${currentUserId}.png")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    } ?: throw IllegalStateException("লোগো পড়া যায়নি")
                    outFile.absolutePath
                }
                val updated = preferencesState.value.copy(logoLocalPath = savedPath)
                prefsRepository.savePreferences(updated)
                    .onSuccess { _snackbarMessage.value = "প্রতিষ্ঠানের লোগো আপডেট হয়েছে।" }
                    .onFailure { _snackbarMessage.value = it.localizedMessage ?: "লোগো সেভ করা যায়নি।" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "লোগো সেভ করতে সমস্যা হয়েছে।"
            }
        }
    }

    fun removeInstitutionLogo() {
        val updated = preferencesState.value.copy(logoLocalPath = "")
        savePreferences(updated)
    }

    private companion object {
        const val TAG = "MainVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
