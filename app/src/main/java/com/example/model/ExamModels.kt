package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.text.font.FontFamily
import com.example.R
import com.example.ui.theme.BalooDa2Family
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.NotoSansBengaliFamily
import com.example.ui.theme.NotoSerifBengaliFamily
import com.example.ui.theme.TiroBanglaFamily
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class ExamMode(val labelBn: String) {
    CLASS("শ্রেণি পরীক্ষা (১ম–১০ম)"),
    JOB("চাকরির পরীক্ষা")
}

enum class QuestionType(val labelBn: String, val shortLabelBn: String) {
    MCQ("বহুনির্বাচনি (MCQ)", "MCQ"),
    SHORT("সংক্ষিপ্ত উত্তর প্রশ্ন", "সংক্ষিপ্ত"),
    CREATIVE("সৃজনশীল প্রশ্ন (CQ)", "সৃজনশীল"),
    BROAD("রচনামূলক / বর্ণনামূলক", "রচনামূলক")
}

enum class DifficultyLevel(val labelBn: String) {
    EASY("সহজ"),
    MEDIUM("মাঝারি"),
    HARD("কঠিন")
}

enum class QuestionSource(val labelBn: String) {
    MANUAL("নিজস্ব টাইপ"),
    FILE_IMPORT("ফাইল ইমপোর্ট"),
    AI_SAVED("এআই সংরক্ষিত")
}

enum class OptionLabelStyle(val labelBn: String) {
    BANGLA("ক, খ, গ, ঘ"),
    ENGLISH("A, B, C, D"),
    NUMBER("১, ২, ৩, ৪");

    fun labelFor(index: Int): String = when (this) {
        BANGLA -> listOf("ক", "খ", "গ", "ঘ", "ঙ").getOrElse(index) { "${index + 1}" }
        ENGLISH -> listOf("A", "B", "C", "D", "E").getOrElse(index) { "${index + 1}" }
        NUMBER -> listOf("১", "২", "৩", "৪", "৫").getOrElse(index) { "${index + 1}" }
    }
}

enum class PaperSize(val labelBn: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 (আন্তর্জাতিক মান)", 595, 842),
    LETTER("Letter (লেটার)", 612, 792),
    LEGAL("Legal (লিগ্যাল)", 612, 1008)
}

enum class PageOrientation(val labelBn: String) {
    PORTRAIT("লম্বালম্বি (Portrait)"),
    LANDSCAPE("আড়াআড়ি (Landscape)")
}

enum class BanglaFontOption(
    val displayNameBn: String,
    val descriptionBn: String,
    val fontResId: Int
) {
    HIND_SILIGURI(
        displayNameBn = "হিন্দ শিলিগুড়ি (Hind Siliguri)",
        descriptionBn = "আধুনিক, স্পষ্ট ও সহজপাঠ্য",
        fontResId = R.font.hind_siliguri
    ),
    NOTO_SANS_BENGALI(
        displayNameBn = "নোটো স্যান্স বাংলা",
        descriptionBn = "পরিচ্ছন্ন ও পেশাদার লেআউট",
        fontResId = R.font.noto_sans_bengali
    ),
    NOTO_SERIF_BENGALI(
        displayNameBn = "নোটো সেরিফ বাংলা",
        descriptionBn = "ঐতিহ্যবাহী বোর্ড পরীক্ষার ফন্ট",
        fontResId = R.font.noto_serif_bengali
    ),
    TIRO_BANGLA(
        displayNameBn = "তিরো বাংলা (Tiro Bangla)",
        descriptionBn = "ছাপা বই ও সৃজনশীল প্রশ্নের উপযোগী",
        fontResId = R.font.tiro_bangla
    ),
    BALOO_DA_2(
        displayNameBn = "বালু দা ২ (Baloo Da 2)",
        descriptionBn = "প্রাথমিক শ্রেণির কোমল ও সুন্দর ফন্ট",
        fontResId = R.font.baloo_da_2
    );

    fun composeFamily(): FontFamily = when (this) {
        HIND_SILIGURI -> HindSiliguriFamily
        NOTO_SANS_BENGALI -> NotoSansBengaliFamily
        NOTO_SERIF_BENGALI -> NotoSerifBengaliFamily
        TIRO_BANGLA -> TiroBanglaFamily
        BALOO_DA_2 -> BalooDa2Family
    }
}

enum class AppThemeKey(val displayNameBn: String, val accentHex: Long) {
    EMERALD("একাডেমিক পান্না", 0xFF0F4C45),
    INDIGO("রয়্যাল নীলাম্বরি", 0xFF1A3A6E),
    TERRACOTTA("ট্যারাকোটা ক্লাসিক", 0xFF8B2635),
    VIOLET("স্কলার ভায়োলেট", 0xFF4C1D95)
}

enum class DarkModePreference(val labelBn: String) {
    SYSTEM("সিস্টেম অনুযায়ী"),
    LIGHT("লাইট মোড"),
    DARK("ডার্ক মোড")
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

fun toBanglaDigits(input: String): String {
    val eng = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
    val ban = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    val sb = StringBuilder(input.length)
    for (ch in input) {
        val idx = eng.indexOf(ch)
        sb.append(if (idx >= 0) ban[idx] else ch)
    }
    return sb.toString()
}

fun formatMarksBn(marks: Double): String {
    val clean = if (marks % 1.0 == 0.0) marks.toInt().toString() else String.format("%.1f", marks)
    return toBanglaDigits(clean)
}

@Keep
@IgnoreExtraProperties
data class BankQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examMode: String = ExamMode.CLASS.name,
    val classOrExam: String = "৮ম শ্রেণি",
    val subject: String = "বাংলা",
    val topic: String = "",
    val questionType: String = QuestionType.MCQ.name,
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = -1,
    val answerText: String = "",
    val explanation: String = "",
    val marks: Double = 1.0,
    val difficulty: String = DifficultyLevel.MEDIUM.name,
    val source: String = QuestionSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun examModeEnum(): ExamMode = safeEnum(examMode, ExamMode.CLASS)
    fun questionTypeEnum(): QuestionType = safeEnum(questionType, QuestionType.MCQ)
    fun difficultyEnum(): DifficultyLevel = safeEnum(difficulty, DifficultyLevel.MEDIUM)
    fun sourceEnum(): QuestionSource = safeEnum(source, QuestionSource.MANUAL)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "examMode" to examModeEnum().name,
        "classOrExam" to classOrExam.trim().take(80).ifEmpty { "সাধারণ" },
        "subject" to subject.trim().take(80).ifEmpty { "সাধারণ" },
        "topic" to topic.trim().take(160),
        "questionType" to questionTypeEnum().name,
        "questionText" to questionText.trim().take(2000),
        "options" to options.take(5).map { it.trim().take(300) },
        "correctIndex" to correctIndex.coerceIn(-1, 4),
        "answerText" to answerText.trim().take(3000),
        "explanation" to explanation.trim().take(3000),
        "marks" to marks.coerceIn(0.0, 100.0),
        "difficulty" to difficultyEnum().name,
        "source" to sourceEnum().name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "examMode" to examModeEnum().name,
        "classOrExam" to classOrExam.trim().take(80).ifEmpty { "সাধারণ" },
        "subject" to subject.trim().take(80).ifEmpty { "সাধারণ" },
        "topic" to topic.trim().take(160),
        "questionType" to questionTypeEnum().name,
        "questionText" to questionText.trim().take(2000),
        "options" to options.take(5).map { it.trim().take(300) },
        "correctIndex" to correctIndex.coerceIn(-1, 4),
        "answerText" to answerText.trim().take(3000),
        "explanation" to explanation.trim().take(3000),
        "marks" to marks.coerceIn(0.0, 100.0),
        "difficulty" to difficultyEnum().name,
        "source" to sourceEnum().name,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toPaperQuestionItem(): PaperQuestionItem = PaperQuestionItem(
        localId = id.ifBlank { UUID.randomUUID().toString() },
        questionType = questionType,
        questionText = questionText,
        options = options,
        correctIndex = correctIndex,
        answerText = answerText,
        explanation = explanation,
        marks = marks
    )
}

@Keep
@IgnoreExtraProperties
data class PaperQuestionItem(
    val localId: String = UUID.randomUUID().toString(),
    val questionType: String = QuestionType.MCQ.name,
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = -1,
    val subQuestions: List<String> = emptyList(),
    val subMarks: List<Double> = emptyList(),
    val answerText: String = "",
    val explanation: String = "",
    val marks: Double = 1.0
) {
    fun questionTypeEnum(): QuestionType = safeEnum(questionType, QuestionType.MCQ)

    fun toMap(): Map<String, Any> = mapOf(
        "localId" to localId,
        "questionType" to questionTypeEnum().name,
        "questionText" to questionText,
        "options" to options,
        "correctIndex" to correctIndex,
        "subQuestions" to subQuestions,
        "subMarks" to subMarks,
        "answerText" to answerText,
        "explanation" to explanation,
        "marks" to marks
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): PaperQuestionItem = PaperQuestionItem(
            localId = (map["localId"] as? String).orEmpty().ifBlank { UUID.randomUUID().toString() },
            questionType = (map["questionType"] as? String) ?: QuestionType.MCQ.name,
            questionText = (map["questionText"] as? String).orEmpty(),
            options = (map["options"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            correctIndex = (map["correctIndex"] as? Number)?.toInt() ?: -1,
            subQuestions = (map["subQuestions"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            subMarks = (map["subMarks"] as? List<*>)?.mapNotNull { (it as? Number)?.toDouble() } ?: emptyList(),
            answerText = (map["answerText"] as? String).orEmpty(),
            explanation = (map["explanation"] as? String).orEmpty(),
            marks = (map["marks"] as? Number)?.toDouble() ?: 1.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PaperSection(
    val localId: String = UUID.randomUUID().toString(),
    val sectionTitle: String = "",
    val questionType: String = QuestionType.MCQ.name,
    val marksPerQuestion: Double = 1.0,
    val instructions: String = "",
    val pageBreakBefore: Boolean = false,
    val questions: List<PaperQuestionItem> = emptyList()
) {
    fun questionTypeEnum(): QuestionType = safeEnum(questionType, QuestionType.MCQ)
    fun sectionTotalMarks(): Double = questions.sumOf { it.marks }

    fun toMap(): Map<String, Any> = mapOf(
        "localId" to localId,
        "sectionTitle" to sectionTitle,
        "questionType" to questionTypeEnum().name,
        "marksPerQuestion" to marksPerQuestion,
        "instructions" to instructions,
        "pageBreakBefore" to pageBreakBefore,
        "questions" to questions.map { it.toMap() }
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): PaperSection {
            val rawQuestions = (map["questions"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
            return PaperSection(
                localId = (map["localId"] as? String).orEmpty().ifBlank { UUID.randomUUID().toString() },
                sectionTitle = (map["sectionTitle"] as? String).orEmpty(),
                questionType = (map["questionType"] as? String) ?: QuestionType.MCQ.name,
                marksPerQuestion = (map["marksPerQuestion"] as? Number)?.toDouble() ?: 1.0,
                instructions = (map["instructions"] as? String).orEmpty(),
                pageBreakBefore = (map["pageBreakBefore"] as? Boolean) ?: false,
                questions = rawQuestions.map { PaperQuestionItem.fromMap(it) }
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class QuestionPaper(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val examMode: String = ExamMode.CLASS.name,
    val classOrExam: String = "৮ম শ্রেণি",
    val subject: String = "বাংলা",
    val topicSummary: String = "",
    val examDuration: String = "১ ঘণ্টা ৩০ মিনিট",
    val totalMarks: Double = 0.0,
    val mcqOptionCount: Int = 4,
    val optionLabelStyle: String = OptionLabelStyle.BANGLA.name,
    val sections: List<PaperSection> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun examModeEnum(): ExamMode = safeEnum(examMode, ExamMode.CLASS)
    fun optionLabelStyleEnum(): OptionLabelStyle = safeEnum(optionLabelStyle, OptionLabelStyle.BANGLA)

    fun totalQuestionCount(): Int = sections.sumOf { it.questions.size }

    fun recalculated(): QuestionPaper {
        val total = sections.sumOf { section -> section.questions.sumOf { it.marks } }
        return copy(totalMarks = total)
    }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(200).ifEmpty { "নতুন প্রশ্নপত্র" },
        "examMode" to examModeEnum().name,
        "classOrExam" to classOrExam.trim().take(80).ifEmpty { "সাধারণ" },
        "subject" to subject.trim().take(80).ifEmpty { "সাধারণ" },
        "topicSummary" to topicSummary.trim().take(300),
        "examDuration" to examDuration.trim().take(60),
        "totalMarks" to totalMarks.coerceIn(0.0, 1000.0),
        "mcqOptionCount" to mcqOptionCount.coerceIn(2, 5),
        "optionLabelStyle" to optionLabelStyleEnum().name,
        "sections" to sections.take(10).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(200).ifEmpty { "নতুন প্রশ্নপত্র" },
        "examMode" to examModeEnum().name,
        "classOrExam" to classOrExam.trim().take(80).ifEmpty { "সাধারণ" },
        "subject" to subject.trim().take(80).ifEmpty { "সাধারণ" },
        "topicSummary" to topicSummary.trim().take(300),
        "examDuration" to examDuration.trim().take(60),
        "totalMarks" to totalMarks.coerceIn(0.0, 1000.0),
        "mcqOptionCount" to mcqOptionCount.coerceIn(2, 5),
        "optionLabelStyle" to optionLabelStyleEnum().name,
        "sections" to sections.take(10).map { it.toMap() },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val institutionName: String = "আদর্শ বিদ্যাপীঠ ও কোচিং সেন্টার",
    val institutionSubtitle: String = "ঢাকা, বাংলাদেশ",
    val logoLocalPath: String = "",
    val watermarkEnabled: Boolean = true,
    val watermarkText: String = "আদর্শ বিদ্যাপীঠ",
    val watermarkOpacity: Double = 0.08,
    val selectedFontKey: String = BanglaFontOption.HIND_SILIGURI.name,
    val themeKey: String = AppThemeKey.EMERALD.name,
    val darkModePreference: String = DarkModePreference.SYSTEM.name,
    val defaultPaperSize: String = PaperSize.A4.name,
    val defaultOrientation: String = PageOrientation.PORTRAIT.name,
    val defaultColumns: Int = 2,
    val includeAnswerKey: Boolean = true,
    val includeExplanations: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun fontOption(): BanglaFontOption = safeEnum(selectedFontKey, BanglaFontOption.HIND_SILIGURI)
    fun themeOption(): AppThemeKey = safeEnum(themeKey, AppThemeKey.EMERALD)
    fun darkModeOption(): DarkModePreference = safeEnum(darkModePreference, DarkModePreference.SYSTEM)
    fun paperSizeOption(): PaperSize = safeEnum(defaultPaperSize, PaperSize.A4)
    fun orientationOption(): PageOrientation = safeEnum(defaultOrientation, PageOrientation.PORTRAIT)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "institutionName" to institutionName.trim().take(150),
        "institutionSubtitle" to institutionSubtitle.trim().take(200),
        "logoLocalPath" to logoLocalPath.trim().take(500),
        "watermarkEnabled" to watermarkEnabled,
        "watermarkText" to watermarkText.trim().take(100),
        "watermarkOpacity" to watermarkOpacity.coerceIn(0.02, 0.50),
        "selectedFontKey" to fontOption().name,
        "themeKey" to themeOption().name,
        "darkModePreference" to darkModeOption().name,
        "defaultPaperSize" to paperSizeOption().name,
        "defaultOrientation" to orientationOption().name,
        "defaultColumns" to defaultColumns.coerceIn(1, 3),
        "includeAnswerKey" to includeAnswerKey,
        "includeExplanations" to includeExplanations,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "institutionName" to institutionName.trim().take(150),
        "institutionSubtitle" to institutionSubtitle.trim().take(200),
        "logoLocalPath" to logoLocalPath.trim().take(500),
        "watermarkEnabled" to watermarkEnabled,
        "watermarkText" to watermarkText.trim().take(100),
        "watermarkOpacity" to watermarkOpacity.coerceIn(0.02, 0.50),
        "selectedFontKey" to fontOption().name,
        "themeKey" to themeOption().name,
        "darkModePreference" to darkModeOption().name,
        "defaultPaperSize" to paperSizeOption().name,
        "defaultOrientation" to orientationOption().name,
        "defaultColumns" to defaultColumns.coerceIn(1, 3),
        "includeAnswerKey" to includeAnswerKey,
        "includeExplanations" to includeExplanations,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class SectionBlueprint(
    val id: String = UUID.randomUUID().toString(),
    val questionType: QuestionType = QuestionType.MCQ,
    val questionCount: Int = 10,
    val marksPerQuestion: Double = 1.0,
    val pageBreakBefore: Boolean = false
)

data class PdfExportConfig(
    val paperSize: PaperSize = PaperSize.A4,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val columns: Int = 2,
    val fontOption: BanglaFontOption = BanglaFontOption.HIND_SILIGURI,
    val fontSizePt: Float = 10f,
    val includeAnswerKey: Boolean = true,
    val includeExplanations: Boolean = true,
    val institutionName: String = "",
    val institutionSubtitle: String = "",
    val logoLocalPath: String = "",
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "",
    val watermarkOpacity: Float = 0.08f
)
