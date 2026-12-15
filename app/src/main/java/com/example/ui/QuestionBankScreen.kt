package com.example.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BankQuestion
import com.example.model.DifficultyLevel
import com.example.model.ExamMode
import com.example.model.OptionLabelStyle
import com.example.model.QuestionSource
import com.example.model.QuestionType
import com.example.model.SyllabusCatalog
import com.example.model.formatMarksBn
import com.example.model.toBanglaDigits
import com.example.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionBankScreen(
    bankState: UiState<List<BankQuestion>>,
    importPreviewQuestions: List<BankQuestion>,
    isParsingFile: Boolean,
    onSaveQuestion: (BankQuestion) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onParseUploadedFile: (
        uri: Uri,
        fileName: String?,
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        useAiSmartParse: Boolean
    ) -> Unit,
    onConfirmImport: () -> Unit,
    onClearImportPreview: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<QuestionType?>(null) }
    var editingQuestion by remember { mutableStateOf<BankQuestion?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showUploadOptionsDialog by remember { mutableStateOf(false) }

    var importMode by remember { mutableStateOf(ExamMode.CLASS) }
    var importClassOrExam by remember { mutableStateOf("৮ম শ্রেণি") }
    var importSubject by remember { mutableStateOf("বাংলা") }
    var useAiSmartParse by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveDisplayName(context, uri)
            onParseUploadedFile(uri, fileName, importMode, importClassOrExam, importSubject, useAiSmartParse)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Action Row: Direct Typing + File Upload
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        editingQuestion = null
                        showAddDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_manual_question_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "সরাসরি টাইপ", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সরাসরি টাইপ", maxLines = 1)
                }

                FilledTonalButton(
                    onClick = { showUploadOptionsDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_file_question_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "ফাইল আপলোড", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ফাইল আপলোড", maxLines = 1)
                }
            }

            if (isParsingFile) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("ফাইল থেকে প্রশ্ন প্রসেস করা হচ্ছে...", style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("প্রশ্ন, বিষয় বা টপিক খুঁজুন") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "খুঁজুন") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { typeFilter = null },
                    label = { Text("সব ধরণ") }
                )
                QuestionType.entries.forEach { t ->
                    FilterChip(
                        selected = typeFilter == t,
                        onClick = { typeFilter = if (typeFilter == t) null else t },
                        label = { Text(t.shortLabelBn) }
                    )
                }
            }

            when (bankState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = bankState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is UiState.Success -> {
                    val filtered = remember(bankState.data, searchQuery, typeFilter) {
                        bankState.data.filter { q ->
                            val matchesType = typeFilter == null || q.questionTypeEnum() == typeFilter
                            val query = searchQuery.trim()
                            val matchesSearch = query.isBlank() ||
                                q.questionText.contains(query, ignoreCase = true) ||
                                q.subject.contains(query, ignoreCase = true) ||
                                q.topic.contains(query, ignoreCase = true) ||
                                q.classOrExam.contains(query, ignoreCase = true)
                            matchesType && matchesSearch
                        }
                    }

                    if (filtered.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryBooks,
                                    contentDescription = "খালি প্রশ্ন ব্যাংক",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("প্রশ্ন ব্যাংকে কোনো প্রশ্ন পাওয়া যায়নি", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "'সরাসরি টাইপ' অথবা 'ফাইল আপলোড' (.txt / .csv / .json) করে আপনার নিজস্ব প্রশ্ন সংগ্রহ তৈরি করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { q ->
                                BankQuestionCard(
                                    question = q,
                                    onEdit = {
                                        editingQuestion = q
                                        showAddDialog = true
                                    },
                                    onDelete = { onDeleteQuestion(q.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ManualQuestionEditorDialog(
            initial = editingQuestion,
            onDismiss = { showAddDialog = false },
            onSave = { q ->
                onSaveQuestion(q)
                showAddDialog = false
            }
        )
    }

    if (showUploadOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showUploadOptionsDialog = false },
            title = { Text("ফাইল থেকে প্রশ্ন আপলোড") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = ".txt, .csv অথবা .json ফাইল নির্বাচন করুন। ফাইলটি অগোছালো হলে AI স্মার্ট ফরম্যাটিং চালু রাখতে পারেন।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExamMode.entries.forEach { m ->
                            FilterChip(
                                selected = importMode == m,
                                onClick = {
                                    importMode = m
                                    importClassOrExam = if (m == ExamMode.CLASS) "৮ম শ্রেণি" else SyllabusCatalog.jobExamsList.first()
                                    importSubject = SyllabusCatalog.subjectsFor(m, importClassOrExam).first()
                                },
                                label = { Text(m.labelBn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = importClassOrExam,
                        onValueChange = { importClassOrExam = it },
                        label = { Text("শ্রেণি বা চাকরি পরীক্ষার নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importSubject,
                        onValueChange = { importSubject = it },
                        label = { Text("বিষয়") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI স্মার্ট ফরম্যাটিং ব্যবহার করুন", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = useAiSmartParse, onCheckedChange = { useAiSmartParse = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUploadOptionsDialog = false
                        openDocLauncher.launch(arrayOf("text/*", "application/json", "text/csv", "*/*"))
                    },
                    modifier = Modifier.testTag("choose_file_confirm_btn")
                ) {
                    Text("ফাইল বাছাই করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUploadOptionsDialog = false }) { Text("বাতিল") }
            }
        )
    }

    if (importPreviewQuestions.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onClearImportPreview,
            title = {
                Text("ইমপোর্ট প্রিভিউ (${toBanglaDigits(importPreviewQuestions.size.toString())}টি প্রশ্ন)")
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(importPreviewQuestions) { q ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(q.questionText, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                if (q.options.isNotEmpty()) {
                                    Text(
                                        q.options.joinToString(" | "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (q.answerText.isNotBlank()) {
                                    Text("উত্তর: ${q.answerText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmImport,
                    modifier = Modifier.testTag("confirm_import_bank_btn")
                ) {
                    Text("সবগুলো ব্যাংকে সেভ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = onClearImportPreview) { Text("বাতিল") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankQuestionCard(
    question: BankQuestion,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    AssistChip(onClick = { expanded = !expanded }, label = { Text(question.questionTypeEnum().shortLabelBn) })
                    AssistChip(onClick = { expanded = !expanded }, label = { Text(question.subject) })
                    AssistChip(onClick = { expanded = !expanded }, label = { Text("মান: ${formatMarksBn(question.marks)}") })
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Text(
                text = question.questionText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (question.options.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    question.options.forEachIndexed { idx, opt ->
                        val isCorrect = idx == question.correctIndex
                        Text(
                            text = "(${OptionLabelStyle.BANGLA.labelFor(idx)}) $opt",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (expanded) "উত্তর ও ব্যাখ্যা লুকান" else "উত্তর ও ব্যাখ্যা দেখুন")
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HorizontalDivider()
                    Text(
                        text = "উত্তর: ${question.answerText.ifBlank { "নির্ধারিত নেই" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (question.explanation.isNotBlank()) {
                        Text(
                            text = "ব্যাখ্যা: ${question.explanation}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = "উৎস: ${question.sourceEnum().labelBn} • ${question.classOrExam}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualQuestionEditorDialog(
    initial: BankQuestion?,
    onDismiss: () -> Unit,
    onSave: (BankQuestion) -> Unit
) {
    var examMode by remember { mutableStateOf(initial?.examModeEnum() ?: ExamMode.CLASS) }
    var classOrExam by remember { mutableStateOf(initial?.classOrExam ?: "৮ম শ্রেণি") }
    var subject by remember { mutableStateOf(initial?.subject ?: "বাংলা") }
    var topic by remember { mutableStateOf(initial?.topic ?: "") }
    var questionType by remember { mutableStateOf(initial?.questionTypeEnum() ?: QuestionType.MCQ) }
    var questionText by remember { mutableStateOf(initial?.questionText ?: "") }
    var optionCount by remember { mutableIntStateOf(initial?.options?.size?.coerceIn(2, 5) ?: 4) }
    val optionTexts = remember {
        mutableStateListOf<String>().apply {
            val existing = initial?.options.orEmpty()
            for (i in 0 until 5) {
                add(existing.getOrElse(i) { "" })
            }
        }
    }
    var correctIndex by remember { mutableIntStateOf(initial?.correctIndex?.coerceIn(0, 4) ?: 0) }
    var answerText by remember { mutableStateOf(initial?.answerText ?: "") }
    var explanation by remember { mutableStateOf(initial?.explanation ?: "") }
    var marksText by remember { mutableStateOf((initial?.marks ?: 1.0).toString()) }
    var difficulty by remember { mutableStateOf(initial?.difficultyEnum() ?: DifficultyLevel.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "নতুন প্রশ্ন যুক্ত করুন" else "প্রশ্ন সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExamMode.entries.forEach { m ->
                        FilterChip(
                            selected = examMode == m,
                            onClick = { examMode = m },
                            label = { Text(m.labelBn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = classOrExam,
                    onValueChange = { classOrExam = it },
                    label = { Text("শ্রেণি বা চাকরি পরীক্ষার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("বিষয়") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = marksText,
                        onValueChange = { marksText = it },
                        label = { Text("মান") },
                        singleLine = true,
                        modifier = Modifier.width(86.dp)
                    )
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("টপিক / অধ্যায়") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestionType.entries.forEach { t ->
                        FilterChip(
                            selected = questionType == t,
                            onClick = { questionType = t },
                            label = { Text(t.shortLabelBn) }
                        )
                    }
                }

                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    label = { Text("প্রশ্ন *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (questionType == QuestionType.MCQ) {
                    Text("বিকল্প সংখ্যা ও সঠিক উত্তর নির্বাচন", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 3, 4, 5).forEach { cnt ->
                            FilterChip(
                                selected = optionCount == cnt,
                                onClick = {
                                    optionCount = cnt
                                    if (correctIndex >= cnt) correctIndex = 0
                                },
                                label = { Text("${toBanglaDigits(cnt.toString())}টি") }
                            )
                        }
                    }

                    for (i in 0 until optionCount) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = correctIndex == i,
                                onClick = { correctIndex = i }
                            )
                            OutlinedTextField(
                                value = optionTexts[i],
                                onValueChange = { optionTexts[i] = it },
                                label = { Text("বিকল্প (${OptionLabelStyle.BANGLA.labelFor(i)})") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = answerText,
                        onValueChange = { answerText = it },
                        label = { Text("সঠিক উত্তর") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("ব্যাখ্যা (ঐচ্ছিক)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val activeOpts = if (questionType == QuestionType.MCQ) {
                        optionTexts.take(optionCount).map { it.trim() }.filter { it.isNotBlank() }
                    } else emptyList()
                    val safeCorrectIdx = if (questionType == QuestionType.MCQ && activeOpts.isNotEmpty()) {
                        correctIndex.coerceIn(0, activeOpts.lastIndex)
                    } else -1
                    val resolvedAns = if (questionType == QuestionType.MCQ && safeCorrectIdx in activeOpts.indices) {
                        activeOpts[safeCorrectIdx]
                    } else answerText.trim()

                    val saved = (initial ?: BankQuestion()).copy(
                        examMode = examMode.name,
                        classOrExam = classOrExam.trim().ifBlank { "সাধারণ" },
                        subject = subject.trim().ifBlank { "সাধারণ" },
                        topic = topic.trim(),
                        questionType = questionType.name,
                        questionText = questionText.trim(),
                        options = activeOpts,
                        correctIndex = safeCorrectIdx,
                        answerText = resolvedAns,
                        explanation = explanation.trim(),
                        marks = marksText.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: 1.0,
                        difficulty = difficulty.name,
                        source = initial?.source ?: QuestionSource.MANUAL.name
                    )
                    onSave(saved)
                },
                enabled = questionText.isNotBlank(),
                modifier = Modifier.testTag("save_manual_question_btn")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    } catch (_: Exception) {
        null
    }
}
