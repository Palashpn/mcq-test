package com.example.data

import com.example.model.BankQuestion
import com.example.model.DifficultyLevel
import com.example.model.ExamMode
import com.example.model.QuestionSource
import com.example.model.QuestionType
import com.example.model.safeEnum
import org.json.JSONArray
import org.json.JSONObject

object FileQuestionParser {

    fun parseStructuredContent(
        rawContent: String,
        fileName: String?,
        defaultExamMode: ExamMode,
        defaultClassOrExam: String,
        defaultSubject: String
    ): List<BankQuestion> {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        val lowerName = fileName.orEmpty().lowercase()
        return when {
            lowerName.endsWith(".json") || trimmed.startsWith("[") || trimmed.startsWith("{") -> {
                parseJson(trimmed, defaultExamMode, defaultClassOrExam, defaultSubject)
            }
            lowerName.endsWith(".csv") -> {
                parseCsv(trimmed, defaultExamMode, defaultClassOrExam, defaultSubject)
            }
            else -> {
                parsePlainText(trimmed, defaultExamMode, defaultClassOrExam, defaultSubject)
            }
        }
    }

    private fun parseJson(
        content: String,
        defaultMode: ExamMode,
        defaultClass: String,
        defaultSubject: String
    ): List<BankQuestion> {
        return try {
            val array = if (content.startsWith("[")) {
                JSONArray(content)
            } else {
                val obj = JSONObject(content)
                obj.optJSONArray("questions") ?: JSONArray()
            }
            val result = mutableListOf<BankQuestion>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val qText = obj.optString("questionText").ifBlank { obj.optString("question") }.trim()
                if (qText.isBlank()) continue
                val optsArr = obj.optJSONArray("options")
                val opts = mutableListOf<String>()
                if (optsArr != null) {
                    for (j in 0 until minOf(optsArr.length(), 5)) {
                        val opt = optsArr.optString(j).trim()
                        if (opt.isNotBlank()) opts.add(opt)
                    }
                }
                val qType = safeEnum(
                    obj.optString("questionType"),
                    if (opts.size >= 2) QuestionType.MCQ else QuestionType.SHORT
                )
                val correctIdx = if (qType == QuestionType.MCQ && opts.isNotEmpty()) {
                    obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
                } else -1

                result.add(
                    BankQuestion(
                        examMode = safeEnum(obj.optString("examMode"), defaultMode).name,
                        classOrExam = obj.optString("classOrExam").ifBlank { defaultClass },
                        subject = obj.optString("subject").ifBlank { defaultSubject },
                        topic = obj.optString("topic"),
                        questionType = qType.name,
                        questionText = qText,
                        options = opts,
                        correctIndex = correctIdx,
                        answerText = obj.optString("answerText").ifBlank { obj.optString("answer") },
                        explanation = obj.optString("explanation"),
                        marks = obj.optDouble("marks", 1.0).coerceIn(0.5, 100.0),
                        difficulty = safeEnum(obj.optString("difficulty"), DifficultyLevel.MEDIUM).name,
                        source = QuestionSource.FILE_IMPORT.name
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseCsv(
        content: String,
        defaultMode: ExamMode,
        defaultClass: String,
        defaultSubject: String
    ): List<BankQuestion> {
        val lines = content.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<BankQuestion>()
        val startIndex = if (lines.first().lowercase().contains("question")) 1 else 0

        for (i in startIndex until lines.size) {
            val cols = splitCsvLine(lines[i])
            if (cols.isEmpty() || cols[0].isBlank()) continue
            val qText = cols[0].trim()
            val opts = cols.subList(1, minOf(6, cols.size)).map { it.trim() }.filter { it.isNotBlank() }
            val correctIdx = cols.getOrNull(6)?.trim()?.toIntOrNull()?.let {
                if (opts.isNotEmpty()) it.coerceIn(0, opts.lastIndex) else -1
            } ?: if (opts.size >= 2) 0 else -1
            val answer = cols.getOrNull(7)?.trim().orEmpty()
            val explanation = cols.getOrNull(8)?.trim().orEmpty()
            val subject = cols.getOrNull(9)?.trim().orEmpty().ifBlank { defaultSubject }
            val topic = cols.getOrNull(10)?.trim().orEmpty()
            val marks = cols.getOrNull(11)?.trim()?.toDoubleOrNull() ?: 1.0

            result.add(
                BankQuestion(
                    examMode = defaultMode.name,
                    classOrExam = defaultClass,
                    subject = subject,
                    topic = topic,
                    questionType = if (opts.size >= 2) QuestionType.MCQ.name else QuestionType.SHORT.name,
                    questionText = qText,
                    options = opts,
                    correctIndex = correctIdx,
                    answerText = answer.ifBlank { opts.getOrNull(correctIdx).orEmpty() },
                    explanation = explanation,
                    marks = marks.coerceIn(0.5, 100.0),
                    difficulty = DifficultyLevel.MEDIUM.name,
                    source = QuestionSource.FILE_IMPORT.name
                )
            )
        }
        return result
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString())
        return out
    }

    private fun parsePlainText(
        content: String,
        defaultMode: ExamMode,
        defaultClass: String,
        defaultSubject: String
    ): List<BankQuestion> {
        // Supports blocks separated by blank lines or numbered questions like "1. ...", "১. ..."
        val blocks = content.split(Regex("\\n\\s*\\n+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val parsed = mutableListOf<BankQuestion>()
        val questionPrefixRegex = Regex("^(?:[0-9০-৯]+[.)]|প্রশ্ন[:：]?|Q[:.]?)\\s*")
        val optionPrefixRegex = Regex("^(?:[কখগঘঙa-eA-E১-৫1-5][.)])\\s*")
        val answerPrefixRegex = Regex("^(?:উত্তর|Answer|Ans)[:：]?\\s*", RegexOption.IGNORE_CASE)
        val explanationPrefixRegex = Regex("^(?:ব্যাখ্যা|Explanation|Exp)[:：]?\\s*", RegexOption.IGNORE_CASE)

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val qText = lines.first().replaceFirst(questionPrefixRegex, "").trim()
            if (qText.isBlank()) continue

            val options = mutableListOf<String>()
            var answerText = ""
            var explanation = ""

            for (line in lines.drop(1)) {
                when {
                    answerPrefixRegex.containsMatchIn(line) -> {
                        answerText = line.replaceFirst(answerPrefixRegex, "").trim()
                    }
                    explanationPrefixRegex.containsMatchIn(line) -> {
                        explanation = line.replaceFirst(explanationPrefixRegex, "").trim()
                    }
                    optionPrefixRegex.containsMatchIn(line) -> {
                        options.add(line.replaceFirst(optionPrefixRegex, "").trim())
                    }
                }
            }

            val isMcq = options.size >= 2
            val correctIdx = if (isMcq) {
                val matchIdx = when {
                    answerText.startsWith("ক") || answerText.equals("A", true) || answerText == "1" || answerText == "১" -> 0
                    answerText.startsWith("খ") || answerText.equals("B", true) || answerText == "2" || answerText == "২" -> 1
                    answerText.startsWith("গ") || answerText.equals("C", true) || answerText == "3" || answerText == "৩" -> 2
                    answerText.startsWith("ঘ") || answerText.equals("D", true) || answerText == "4" || answerText == "৪" -> 3
                    answerText.startsWith("ঙ") || answerText.equals("E", true) || answerText == "5" || answerText == "৫" -> 4
                    else -> options.indexOfFirst { it.equals(answerText, ignoreCase = true) }.takeIf { it >= 0 } ?: 0
                }
                matchIdx.coerceIn(0, options.lastIndex)
            } else -1

            parsed.add(
                BankQuestion(
                    examMode = defaultMode.name,
                    classOrExam = defaultClass,
                    subject = defaultSubject,
                    topic = "",
                    questionType = if (isMcq) QuestionType.MCQ.name else QuestionType.SHORT.name,
                    questionText = qText,
                    options = options.take(5),
                    correctIndex = correctIdx,
                    answerText = answerText.ifBlank { if (correctIdx in options.indices) options[correctIdx] else "" },
                    explanation = explanation,
                    marks = 1.0,
                    difficulty = DifficultyLevel.MEDIUM.name,
                    source = QuestionSource.FILE_IMPORT.name
                )
            )
        }
        return parsed
    }
}
