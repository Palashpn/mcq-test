package com.example.data

import android.util.Log
import com.example.model.BankQuestion
import com.example.model.DifficultyLevel
import com.example.model.ExamMode
import com.example.model.OptionLabelStyle
import com.example.model.PaperQuestionItem
import com.example.model.PaperSection
import com.example.model.QuestionPaper
import com.example.model.QuestionSource
import com.example.model.QuestionType
import com.example.model.SectionBlueprint
import com.example.model.formatMarksBn
import com.example.model.safeEnum
import com.example.model.toBanglaDigits
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiQuestionGen"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class PaperGenerationRequest(
    val examMode: ExamMode,
    val classOrExam: String,
    val subject: String,
    val topicSummary: String,
    val difficulty: DifficultyLevel,
    val mcqOptionCount: Int,
    val optionLabelStyle: OptionLabelStyle,
    val sections: List<SectionBlueprint>,
    val examDuration: String
)

class AiQuestionGenerator {

    private val paperSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "paperTitle" to Schema.string("Formal exam paper title in Bengali or English matching subject"),
                "suggestedDuration" to Schema.string("Suggested exam duration in Bengali, e.g. ১ ঘণ্টা ৩০ মিনিট"),
                "sections" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sectionTitle" to Schema.string("Section heading, e.g. ক-বিভাগ: বহুনির্বাচনি প্রশ্ন"),
                            "questionType" to Schema.enumeration(
                                values = listOf("MCQ", "SHORT", "CREATIVE", "BROAD"),
                                description = "Question type for this section"
                            ),
                            "instructions" to Schema.string("Short instruction line for students"),
                            "marksPerQuestion" to Schema.double("Marks per question in this section"),
                            "questions" to Schema.array(
                                items = Schema.obj(
                                    properties = mapOf(
                                        "questionText" to Schema.string("Question prompt or Creative stem (উদ্দীপক)"),
                                        "options" to Schema.array(
                                            items = Schema.string(),
                                            description = "MCQ options list matching exact requested option count; empty for non-MCQ"
                                        ),
                                        "correctIndex" to Schema.integer("Zero-based index of correct option for MCQ, or -1 for written"),
                                        "subQuestions" to Schema.array(
                                            items = Schema.string(),
                                            description = "For CREATIVE (CQ) only: 4 sub-questions (ক, খ, গ, ঘ) without prefix labels; empty otherwise"
                                        ),
                                        "answerText" to Schema.string("Concise model answer or key answer"),
                                        "explanation" to Schema.string("Clear pedagogical explanation in Bengali (or English if English subject)"),
                                        "marks" to Schema.double("Marks for this question")
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )
    }

    private val poolSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "questionText" to Schema.string("Question text or stem"),
                            "questionType" to Schema.enumeration(listOf("MCQ", "SHORT", "CREATIVE", "BROAD")),
                            "options" to Schema.array(items = Schema.string()),
                            "correctIndex" to Schema.integer(),
                            "subQuestions" to Schema.array(items = Schema.string()),
                            "answerText" to Schema.string(),
                            "explanation" to Schema.string(),
                            "marks" to Schema.double(),
                            "topic" to Schema.string()
                        )
                    )
                )
            )
        )
    }

    private fun buildPaperConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = paperSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildPoolConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = poolSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPaperModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildPaperConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPaperModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildPaperConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryPoolModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildPoolConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPoolModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildPoolConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateFullPaper(
        request: PaperGenerationRequest,
        onPartialProgress: (Int) -> Unit = {}
    ): QuestionPaper {
        val isEnglishSubject = request.subject.contains("English", ignoreCase = true) ||
            request.subject.contains("ইংরেজি")

        val sectionPlanText = request.sections.mapIndexed { idx, sec ->
            val label = when (idx) {
                0 -> "ক-বিভাগ"
                1 -> "খ-বিভাগ"
                2 -> "গ-বিভাগ"
                else -> "ঘ-বিভাগ"
            }
            "- Section ${idx + 1} ($label): type=${sec.questionType.name} (${sec.questionType.labelBn}), count=${sec.questionCount}, marksPerQuestion=${sec.marksPerQuestion}"
        }.joinToString("\n")

        val prompt = buildString {
            appendLine("You are an expert Bangladeshi academic and competitive job exam question-setter.")
            appendLine("Generate a complete, authentic, syllabus-accurate exam question paper in JSON matching the responseSchema.")
            appendLine()
            appendLine("Exam Context:")
            appendLine("- Mode: ${if (request.examMode == ExamMode.CLASS) "School Class Exam (NCTB Bangladesh curriculum)" else "Competitive Job Exam (Bangladesh)"}")
            appendLine("- Target Class/Exam: ${request.classOrExam}")
            appendLine("- Subject: ${request.subject}")
            appendLine("- Syllabus / Topics: ${request.topicSummary.ifBlank { "Full standard syllabus" }}")
            appendLine("- Difficulty: ${request.difficulty.labelBn}")
            appendLine("- Language: ${if (isEnglishSubject) "Questions and options in natural English; explanations clear (Bengali or English)." else "Everything in standard, grammatically flawless Bengali (বাংলা)."}")
            appendLine("- MCQ Option Count: EXACTLY ${request.mcqOptionCount} options per MCQ question (do NOT include prefixes like ক), খ), A., 1. inside the option strings — return clean option text only).")
            appendLine()
            appendLine("Requested Sections (follow counts and types accurately):")
            appendLine(sectionPlanText)
            appendLine()
            appendLine("Formatting Rules:")
            appendLine("1. For MCQ: populate `options` with exact ${request.mcqOptionCount} items, set valid `correctIndex` (0..${request.mcqOptionCount - 1}), provide concise `answerText` matching the correct option, and a clear `explanation`.")
            appendLine("2. For CREATIVE (সৃজনশীল): `questionText` must be a rich realistic উদ্দীপক (stem/scenario), `subQuestions` MUST have 4 progressive sub-questions (জ্ঞানমূলক ১, অনুধাবনমূলক ২, প্রয়োগমূলক ৩, উচ্চতর দক্ষতা ৪) without (ক)/(খ) prefix, `marks` = 10.0, `options` = [].")
            appendLine("3. For SHORT / BROAD: `options` = [], `correctIndex` = -1, `subQuestions` = [], provide clear `answerText` and `explanation`.")
            appendLine("4. If Mode is JOB and subject is 'সমন্বিত (সকল বিষয়)', distribute the requested MCQ questions cleanly across 2-4 subject-wise sections (বাংলা, English, গণিত, সাধারণ জ্ঞান) so each section has clean breaks.")
        }

        val jsonText = runWithFallback(primaryPaperModel, fallbackPaperModel) { model ->
            val buffer = StringBuilder()
            var chunks = 0
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    chunks++
                    onPartialProgress(chunks)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("এআই মডেল থেকে কোনো প্রশ্ন পাওয়া যায়নি। আবার চেষ্টা করুন।")
        }

        return parsePaperJson(jsonText, request)
    }

    suspend fun generateQuestionPool(
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        topic: String,
        questionType: QuestionType,
        count: Int,
        mcqOptionCount: Int,
        marksPerQuestion: Double,
        difficulty: DifficultyLevel
    ): List<PaperQuestionItem> {
        val isEnglishSubject = subject.contains("English", ignoreCase = true) ||
            subject.contains("ইংরেজি")

        val prompt = buildString {
            appendLine("Generate $count high-quality exam questions for 'এক এক করে বাছাই' (pick one-by-one) question bank.")
            appendLine("- Exam Category: $classOrExam (${examMode.labelBn})")
            appendLine("- Subject: $subject")
            appendLine("- Topic: ${topic.ifBlank { "মূল সিলেবাস" }}")
            appendLine("- Question Type: ${questionType.name} (${questionType.labelBn})")
            appendLine("- Difficulty: ${difficulty.labelBn}")
            appendLine("- Marks per question: $marksPerQuestion")
            appendLine("- Language: ${if (isEnglishSubject) "English questions & options; clear explanations." else "Standard Bengali (বাংলা)."}")
            if (questionType == QuestionType.MCQ) {
                appendLine("- Provide EXACTLY $mcqOptionCount clean options per question (without ক/খ/A/B prefixes) and valid correctIndex (0..${mcqOptionCount - 1}).")
            } else if (questionType == QuestionType.CREATIVE) {
                appendLine("- Put the উদ্দীপক in questionText and 4 sub-questions in subQuestions (without ক/খ/গ/ঘ prefixes). Leave options empty.")
            } else {
                appendLine("- Leave options and subQuestions empty, set correctIndex = -1, and provide concise answerText & explanation.")
            }
        }

        val jsonText = runWithFallback(primaryPoolModel, fallbackPoolModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("প্রশ্ন তৈরি করা যায়নি। আবার চেষ্টা করুন।")
        }

        return parsePoolJson(jsonText, questionType, mcqOptionCount, marksPerQuestion)
    }

    suspend fun parseUnstructuredTextWithAi(
        rawText: String,
        defaultExamMode: ExamMode,
        defaultClassOrExam: String,
        defaultSubject: String
    ): List<BankQuestion> {
        val clipped = rawText.trim().take(12000)
        val prompt = buildString {
            appendLine("Extract all exam questions from the following raw text and convert them into structured JSON.")
            appendLine("Preserve the original language (Bengali or English). If answers or explanations are missing, infer accurate answers and brief explanations.")
            appendLine("Default context if unspecified: $defaultClassOrExam, Subject: $defaultSubject.")
            appendLine()
            appendLine("RAW CONTENT:")
            appendLine(clipped)
        }

        val jsonText = runWithFallback(primaryPoolModel, fallbackPoolModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) return emptyList()

        val obj = JSONObject(jsonText)
        val arr = obj.optJSONArray("questions") ?: return emptyList()
        val result = mutableListOf<BankQuestion>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val qText = item.optString("questionText").trim()
            if (qText.isBlank()) continue
            val qType = safeEnum(item.optString("questionType"), QuestionType.MCQ)
            val optsArr = item.optJSONArray("options")
            val opts = mutableListOf<String>()
            if (optsArr != null) {
                for (j in 0 until minOf(optsArr.length(), 5)) {
                    val opt = optsArr.optString(j).trim()
                    if (opt.isNotBlank()) opts.add(opt)
                }
            }
            val correctIdx = if (qType == QuestionType.MCQ && opts.isNotEmpty()) {
                item.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
            } else -1

            result.add(
                BankQuestion(
                    examMode = defaultExamMode.name,
                    classOrExam = defaultClassOrExam,
                    subject = defaultSubject,
                    topic = item.optString("topic").trim(),
                    questionType = qType.name,
                    questionText = qText,
                    options = opts,
                    correctIndex = correctIdx,
                    answerText = item.optString("answerText").trim(),
                    explanation = item.optString("explanation").trim(),
                    marks = item.optDouble("marks", 1.0).coerceIn(0.5, 100.0),
                    difficulty = DifficultyLevel.MEDIUM.name,
                    source = QuestionSource.FILE_IMPORT.name
                )
            )
        }
        return result
    }

    private fun parsePaperJson(
        jsonString: String,
        request: PaperGenerationRequest
    ): QuestionPaper {
        val root = JSONObject(jsonString)
        val paperTitle = root.optString("paperTitle").ifBlank {
            "${request.classOrExam} — ${request.subject} পরীক্ষা"
        }
        val duration = root.optString("suggestedDuration").ifBlank { request.examDuration }
        val sectionsArr = root.optJSONArray("sections")
            ?: throw IllegalStateException("প্রশ্নপত্রের সেকশন ডাটা পাওয়া যায়নি।")

        val parsedSections = mutableListOf<PaperSection>()
        for (sIdx in 0 until sectionsArr.length()) {
            val secObj = sectionsArr.optJSONObject(sIdx) ?: continue
            val qType = safeEnum(secObj.optString("questionType"), QuestionType.MCQ)
            val defaultMarks = request.sections.getOrNull(sIdx)?.marksPerQuestion
                ?: secObj.optDouble("marksPerQuestion", 1.0)
            val secMarksPerQ = secObj.optDouble("marksPerQuestion", defaultMarks)
                .takeIf { !it.isNaN() && it > 0.0 } ?: defaultMarks

            val qArr = secObj.optJSONArray("questions") ?: continue
            val parsedQuestions = mutableListOf<PaperQuestionItem>()
            for (qIdx in 0 until qArr.length()) {
                val qObj = qArr.optJSONObject(qIdx) ?: continue
                val text = qObj.optString("questionText").trim()
                if (text.isBlank()) continue

                val rawOpts = qObj.optJSONArray("options")
                val opts = mutableListOf<String>()
                if (rawOpts != null && qType == QuestionType.MCQ) {
                    for (oIdx in 0 until minOf(rawOpts.length(), request.mcqOptionCount)) {
                        opts.add(rawOpts.optString(oIdx).trim())
                    }
                }

                val subQArr = qObj.optJSONArray("subQuestions")
                val subQuestions = mutableListOf<String>()
                if (subQArr != null && qType == QuestionType.CREATIVE) {
                    for (subIdx in 0 until minOf(subQArr.length(), 4)) {
                        val sub = subQArr.optString(subIdx).trim()
                        if (sub.isNotBlank()) subQuestions.add(sub)
                    }
                }

                val qMarks = qObj.optDouble("marks", secMarksPerQ)
                    .takeIf { !it.isNaN() && it > 0.0 } ?: secMarksPerQ

                val correctIdx = if (qType == QuestionType.MCQ && opts.isNotEmpty()) {
                    qObj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
                } else -1

                val fallbackAnswer = if (qType == QuestionType.MCQ && correctIdx in opts.indices) {
                    opts[correctIdx]
                } else ""

                parsedQuestions.add(
                    PaperQuestionItem(
                        localId = UUID.randomUUID().toString(),
                        questionType = qType.name,
                        questionText = text,
                        options = opts,
                        correctIndex = correctIdx,
                        subQuestions = subQuestions,
                        subMarks = if (qType == QuestionType.CREATIVE && subQuestions.size == 4) {
                            listOf(1.0, 2.0, 3.0, 4.0)
                        } else emptyList(),
                        answerText = qObj.optString("answerText").trim().ifBlank { fallbackAnswer },
                        explanation = qObj.optString("explanation").trim(),
                        marks = qMarks
                    )
                )
            }

            if (parsedQuestions.isNotEmpty()) {
                val sectionLabelPrefix = when (sIdx) {
                    0 -> "ক-বিভাগ"
                    1 -> "খ-বিভাগ"
                    2 -> "গ-বিভাগ"
                    3 -> "ঘ-বিভাগ"
                    else -> "বিভাগ-${toBanglaDigits((sIdx + 1).toString())}"
                }
                val rawTitle = secObj.optString("sectionTitle").trim()
                    .ifBlank { "$sectionLabelPrefix: ${qType.labelBn}" }
                val totalSecMarks = parsedQuestions.sumOf { it.marks }
                val formattedMarksNote = "মান: ${toBanglaDigits(parsedQuestions.size.toString())} × ${formatMarksBn(secMarksPerQ)} = ${formatMarksBn(totalSecMarks)}"

                val pageBreak = when {
                    request.examMode == ExamMode.JOB -> sIdx > 0
                    else -> request.sections.getOrNull(sIdx)?.pageBreakBefore ?: (sIdx > 0 && qType == QuestionType.CREATIVE)
                }

                parsedSections.add(
                    PaperSection(
                        localId = UUID.randomUUID().toString(),
                        sectionTitle = rawTitle,
                        questionType = qType.name,
                        marksPerQuestion = secMarksPerQ,
                        instructions = secObj.optString("instructions").trim().ifBlank { formattedMarksNote },
                        pageBreakBefore = pageBreak,
                        questions = parsedQuestions
                    )
                )
            }
        }

        return QuestionPaper(
            title = paperTitle,
            examMode = request.examMode.name,
            classOrExam = request.classOrExam,
            subject = request.subject,
            topicSummary = request.topicSummary,
            examDuration = duration,
            mcqOptionCount = request.mcqOptionCount,
            optionLabelStyle = request.optionLabelStyle.name,
            sections = parsedSections
        ).recalculated()
    }

    private fun parsePoolJson(
        jsonString: String,
        fallbackType: QuestionType,
        mcqOptionCount: Int,
        defaultMarks: Double
    ): List<PaperQuestionItem> {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val list = mutableListOf<PaperQuestionItem>()
        for (i in 0 until arr.length()) {
            val qObj = arr.optJSONObject(i) ?: continue
            val text = qObj.optString("questionText").trim()
            if (text.isBlank()) continue
            val qType = safeEnum(qObj.optString("questionType"), fallbackType)

            val rawOpts = qObj.optJSONArray("options")
            val opts = mutableListOf<String>()
            if (rawOpts != null && qType == QuestionType.MCQ) {
                for (oIdx in 0 until minOf(rawOpts.length(), mcqOptionCount)) {
                    opts.add(rawOpts.optString(oIdx).trim())
                }
            }

            val subQArr = qObj.optJSONArray("subQuestions")
            val subQuestions = mutableListOf<String>()
            if (subQArr != null && qType == QuestionType.CREATIVE) {
                for (subIdx in 0 until minOf(subQArr.length(), 4)) {
                    val sub = subQArr.optString(subIdx).trim()
                    if (sub.isNotBlank()) subQuestions.add(sub)
                }
            }

            val correctIdx = if (qType == QuestionType.MCQ && opts.isNotEmpty()) {
                qObj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
            } else -1

            val marks = qObj.optDouble("marks", defaultMarks)
                .takeIf { !it.isNaN() && it > 0.0 } ?: defaultMarks

            val fallbackAnswer = if (qType == QuestionType.MCQ && correctIdx in opts.indices) {
                opts[correctIdx]
            } else ""

            list.add(
                PaperQuestionItem(
                    localId = UUID.randomUUID().toString(),
                    questionType = qType.name,
                    questionText = text,
                    options = opts,
                    correctIndex = correctIdx,
                    subQuestions = subQuestions,
                    subMarks = if (qType == QuestionType.CREATIVE && subQuestions.size == 4) {
                        listOf(1.0, 2.0, 3.0, 4.0)
                    } else emptyList(),
                    answerText = qObj.optString("answerText").trim().ifBlank { fallbackAnswer },
                    explanation = qObj.optString("explanation").trim(),
                    marks = marks
                )
            )
        }
        return list
    }
}
