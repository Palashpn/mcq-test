package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkOutline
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaperGenerationRequest
import com.example.model.BankQuestion
import com.example.model.DifficultyLevel
import com.example.model.ExamMode
import com.example.model.OptionLabelStyle
import com.example.model.PaperQuestionItem
import com.example.model.QuestionType
import com.example.model.SectionBlueprint
import com.example.model.SyllabusCatalog
import com.example.model.formatMarksBn
import com.example.model.toBanglaDigits
import com.example.viewmodel.GenerationState
import com.example.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(
    initialMode: ExamMode,
    initialClassOrExam: String,
    initialPickMode: Boolean,
    generationState: GenerationState,
    poolQuestions: List<PaperQuestionItem>,
    selectedPoolIds: Set<String>,
    bankState: UiState<List<BankQuestion>>,
    selectedBankIds: Set<String>,
    onGenerateOneClick: (PaperGenerationRequest) -> Unit,
    onGeneratePool: (
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        topic: String,
        questionType: QuestionType,
        count: Int,
        mcqOptionCount: Int,
        marksPerQuestion: Double,
        difficulty: DifficultyLevel
    ) -> Unit,
    onTogglePoolId: (String) -> Unit,
    onToggleBankId: (String) -> Unit,
    onBuildFromPicked: (
        title: String,
        examMode: ExamMode,
        classOrExam: String,
        subject: String,
        topicSummary: String,
        examDuration: String,
        mcqOptionCount: Int,
        optionLabelStyle: OptionLabelStyle
    ) -> Unit,
    onResetGenerationState: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(if (initialPickMode) 1 else 0) }
    var examMode by remember { mutableStateOf(initialMode) }
    var classOrExam by remember { mutableStateOf(initialClassOrExam) }
    var subject by remember { mutableStateOf(SyllabusCatalog.subjectsFor(initialMode, initialClassOrExam).first()) }
    var customTopic by remember { mutableStateOf("") }
    var selectedTopics by remember { mutableStateOf<Set<String>>(emptySet()) }
    var mcqOptionCount by remember { mutableIntStateOf(4) }
    var optionLabelStyle by remember { mutableStateOf(OptionLabelStyle.BANGLA) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.MEDIUM) }
    var examDuration by remember { mutableStateOf(if (initialMode == ExamMode.JOB) "১ ঘণ্টা" else "১ ঘণ্টা ৩০ মিনিট") }
    var sectionBlueprints by remember {
        mutableStateOf(SyllabusCatalog.defaultSectionsFor(initialMode, initialClassOrExam))
    }

    LaunchedEffect(initialMode, initialClassOrExam, initialPickMode) {
        selectedTab = if (initialPickMode) 1 else 0
        examMode = initialMode
        classOrExam = initialClassOrExam
        subject = SyllabusCatalog.subjectsFor(initialMode, initialClassOrExam).first()
        selectedTopics = emptySet()
        sectionBlueprints = SyllabusCatalog.defaultSectionsFor(initialMode, initialClassOrExam)
        examDuration = if (initialMode == ExamMode.JOB) "১ ঘণ্টা" else "১ ঘণ্টা ৩০ মিনিট"
    }

    val availableClassesOrJobs = if (examMode == ExamMode.CLASS) SyllabusCatalog.classesList else SyllabusCatalog.jobExamsList
    val availableSubjects = remember(examMode, classOrExam) { SyllabusCatalog.subjectsFor(examMode, classOrExam) }
    val availableTopics = remember(examMode, classOrExam, subject) { SyllabusCatalog.topicsFor(examMode, classOrExam, subject) }

    val combinedTopicSummary = remember(selectedTopics, customTopic) {
        (selectedTopics.toList() + listOfNotNull(customTopic.trim().takeIf { it.isNotBlank() }))
            .distinct()
            .joinToString(", ")
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.widthIn(max = 720.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("১-ক্লিক পূর্ণাঙ্গ প্রশ্ন") },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("এক এক করে বাছাই") },
                icon = { Icon(Icons.Rounded.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Mode + Class/Job Exam
                item {
                    ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("১. পরীক্ষার ধরণ ও সিলেবাস নির্বাচন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                ExamMode.entries.forEachIndexed { idx, mode ->
                                    SegmentedButton(
                                        selected = examMode == mode,
                                        onClick = {
                                            examMode = mode
                                            val firstTarget = if (mode == ExamMode.CLASS) {
                                                SyllabusCatalog.classesList[7]
                                            } else {
                                                SyllabusCatalog.jobExamsList.first()
                                            }
                                            classOrExam = firstTarget
                                            subject = SyllabusCatalog.subjectsFor(mode, firstTarget).first()
                                            selectedTopics = emptySet()
                                            sectionBlueprints = SyllabusCatalog.defaultSectionsFor(mode, firstTarget)
                                            examDuration = if (mode == ExamMode.JOB) "১ ঘণ্টা" else "১ ঘণ্টা ৩০ মিনিট"
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, ExamMode.entries.size),
                                        icon = {
                                            Icon(
                                                imageVector = if (mode == ExamMode.CLASS) Icons.Rounded.School else Icons.Rounded.WorkOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    ) {
                                        Text(mode.labelBn, maxLines = 1)
                                    }
                                }
                            }

                            Text(
                                text = if (examMode == ExamMode.CLASS) "শ্রেণি বাছাই (১ম–১০ম)" else "চাকরির পরীক্ষা বাছাই",
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableClassesOrJobs.forEach { item ->
                                    FilterChip(
                                        selected = classOrExam == item,
                                        onClick = {
                                            classOrExam = item
                                            subject = SyllabusCatalog.subjectsFor(examMode, item).first()
                                            selectedTopics = emptySet()
                                            sectionBlueprints = SyllabusCatalog.defaultSectionsFor(examMode, item)
                                        },
                                        label = { Text(item) }
                                    )
                                }
                            }

                            Text("বিষয় নির্বাচন", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableSubjects.forEach { sub ->
                                    FilterChip(
                                        selected = subject == sub,
                                        onClick = {
                                            subject = sub
                                            selectedTopics = emptySet()
                                        },
                                        label = { Text(sub) }
                                    )
                                }
                            }

                            Text("টপিক / অধ্যায় বাছাই (একাধিক বাছাইযোগ্য)", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableTopics.forEach { topic ->
                                    val picked = topic in selectedTopics
                                    FilterChip(
                                        selected = picked,
                                        onClick = {
                                            selectedTopics = if (picked) selectedTopics - topic else selectedTopics + topic
                                        },
                                        label = { Text(topic) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customTopic,
                                onValueChange = { customTopic = it },
                                label = { Text("নিজস্ব সিলেবাস বা নির্দিষ্ট অধ্যায় লিখুন (ঐচ্ছিক)") },
                                placeholder = { Text("যেমন: মুক্তিযুদ্ধের ইতিহাস, ত্রিকোণমিতি অনুশীলনী ৯.১") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // MCQ Options & Marks Config
                item {
                    ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("২. MCQ বিকল্প ও পরীক্ষার মান", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                            Text("MCQ বিকল্প সংখ্যা (Options)", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4, 5).forEach { optCount ->
                                    FilterChip(
                                        selected = mcqOptionCount == optCount,
                                        onClick = { mcqOptionCount = optCount },
                                        label = { Text("${toBanglaDigits(optCount.toString())}টি বিকল্প") }
                                    )
                                }
                            }

                            Text("বিকল্প লেবেল ফরম্যাট", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OptionLabelStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = optionLabelStyle == style,
                                        onClick = { optionLabelStyle = style },
                                        label = { Text(style.labelBn) }
                                    )
                                }
                            }

                            Text("প্রশ্নের কঠিন্য (Difficulty)", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DifficultyLevel.entries.forEach { diff ->
                                    FilterChip(
                                        selected = difficulty == diff,
                                        onClick = { difficulty = diff },
                                        label = { Text(diff.labelBn) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = examDuration,
                                onValueChange = { examDuration = it },
                                label = { Text("পরীক্ষার সময়") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Section & Marks Distribution Builder
                item {
                    val totalQ = sectionBlueprints.sumOf { it.questionCount }
                    val totalMarks = sectionBlueprints.sumOf { it.questionCount * it.marksPerQuestion }

                    ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("৩. বিভাগ ও মার্কস ডিস্ট্রিবিউশন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "মোট: ${toBanglaDigits(totalQ.toString())}টি • মান ${formatMarksBn(totalMarks)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (examMode == ExamMode.JOB) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "চাকরির MCQ পরীক্ষার জন্য পিডিএফ এক্সপোর্টে A4 Portrait ২-কলাম লেআউট এবং সেকশনগুলোর মাঝে পরিচ্ছন্ন Page Break স্বয়ংক্রিয়ভাবে ব্যবহৃত হবে।",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "শ্রেণি পরীক্ষার প্রতিটি বিভাগ প্রশ্নের ধরণ ও মার্কস অনুযায়ী স্বয়ংক্রিয়ভাবে ফরম্যাট হবে।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            sectionBlueprints.forEachIndexed { index, sec ->
                                val secTitle = when (index) {
                                    0 -> "ক-বিভাগ"
                                    1 -> "খ-বিভাগ"
                                    2 -> "গ-বিভাগ"
                                    else -> "ঘ-বিভাগ"
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "$secTitle — ${sec.questionType.shortLabelBn} (${toBanglaDigits(sec.questionCount.toString())} × ${formatMarksBn(sec.marksPerQuestion)} = ${formatMarksBn(sec.questionCount * sec.marksPerQuestion)})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (sectionBlueprints.size > 1) {
                                                IconButton(
                                                    onClick = {
                                                        sectionBlueprints = sectionBlueprints.filterNot { it.id == sec.id }
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "বিভাগ সরান")
                                                }
                                            }
                                        }

                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val allowedTypes = if (examMode == ExamMode.JOB) {
                                                listOf(QuestionType.MCQ, QuestionType.SHORT, QuestionType.BROAD)
                                            } else {
                                                QuestionType.entries
                                            }
                                            allowedTypes.forEach { t ->
                                                FilterChip(
                                                    selected = sec.questionType == t,
                                                    onClick = {
                                                        val defaultMark = when (t) {
                                                            QuestionType.MCQ -> 1.0
                                                            QuestionType.SHORT -> 2.0
                                                            QuestionType.CREATIVE -> 10.0
                                                            QuestionType.BROAD -> 10.0
                                                        }
                                                        val defaultCount = when (t) {
                                                            QuestionType.MCQ -> 10
                                                            QuestionType.SHORT -> 5
                                                            QuestionType.CREATIVE -> 2
                                                            QuestionType.BROAD -> 2
                                                        }
                                                        sectionBlueprints = sectionBlueprints.map {
                                                            if (it.id == sec.id) {
                                                                it.copy(
                                                                    questionType = t,
                                                                    marksPerQuestion = defaultMark,
                                                                    questionCount = defaultCount
                                                                )
                                                            } else it
                                                        }
                                                    },
                                                    label = { Text(t.shortLabelBn) }
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("সংখ্যা:", style = MaterialTheme.typography.labelMedium)
                                                IconButton(
                                                    onClick = {
                                                        if (sec.questionCount > 1) {
                                                            sectionBlueprints = sectionBlueprints.map {
                                                                if (it.id == sec.id) it.copy(questionCount = it.questionCount - 1) else it
                                                            }
                                                        }
                                                    }
                                                ) { Icon(Icons.Rounded.Remove, contentDescription = "কমান") }
                                                Text(
                                                    text = toBanglaDigits(sec.questionCount.toString()),
                                                    fontWeight = FontWeight.Bold
                                                )
                                                IconButton(
                                                    onClick = {
                                                        if (sec.questionCount < 50) {
                                                            sectionBlueprints = sectionBlueprints.map {
                                                                if (it.id == sec.id) it.copy(questionCount = it.questionCount + 1) else it
                                                            }
                                                        }
                                                    }
                                                ) { Icon(Icons.Rounded.Add, contentDescription = "বাড়ান") }
                                            }

                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                listOf(0.5, 1.0, 2.0, 5.0, 10.0).forEach { m ->
                                                    FilterChip(
                                                        selected = sec.marksPerQuestion == m,
                                                        onClick = {
                                                            sectionBlueprints = sectionBlueprints.map {
                                                                if (it.id == sec.id) it.copy(marksPerQuestion = m) else it
                                                            }
                                                        },
                                                        label = { Text(formatMarksBn(m)) }
                                                    )
                                                }
                                            }
                                        }

                                        if (index > 0) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("এই বিভাগটি নতুন পৃষ্ঠা থেকে শুরু হবে (Page Break)", style = MaterialTheme.typography.bodySmall)
                                                Switch(
                                                    checked = sec.pageBreakBefore || examMode == ExamMode.JOB,
                                                    onCheckedChange = { checked ->
                                                        sectionBlueprints = sectionBlueprints.map {
                                                            if (it.id == sec.id) it.copy(pageBreakBefore = checked) else it
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (sectionBlueprints.size < 4) {
                                OutlinedButton(
                                    onClick = {
                                        sectionBlueprints = sectionBlueprints + SectionBlueprint(
                                            questionType = QuestionType.SHORT,
                                            questionCount = 5,
                                            marksPerQuestion = 2.0,
                                            pageBreakBefore = false
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("নতুন বিভাগ (Section) যুক্ত করুন")
                                }
                            }
                        }
                    }
                }

                // Error Display + Generate Button
                item {
                    AnimatedVisibility(visible = generationState is GenerationState.Error) {
                        val errMsg = (generationState as? GenerationState.Error)?.message.orEmpty()
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = errMsg,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(onClick = onResetGenerationState) {
                                    Text("বন্ধ করুন")
                                }
                            }
                        }
                    }

                    val isLoading = generationState is GenerationState.Loading || generationState is GenerationState.Streaming
                    Button(
                        onClick = {
                            onGenerateOneClick(
                                PaperGenerationRequest(
                                    examMode = examMode,
                                    classOrExam = classOrExam,
                                    subject = subject,
                                    topicSummary = combinedTopicSummary,
                                    difficulty = difficulty,
                                    mcqOptionCount = mcqOptionCount,
                                    optionLabelStyle = optionLabelStyle,
                                    sections = sectionBlueprints,
                                    examDuration = examDuration
                                )
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("generate_one_click_submit")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            val streamChunks = (generationState as? GenerationState.Streaming)?.chunkCount ?: 0
                            Text(
                                if (streamChunks > 0) "প্রশ্ন ও উত্তরমালা তৈরি হচ্ছে..." else "এআই প্রশ্নপত্র সাজাচ্ছে..."
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("এক ক্লিকেই প্রশ্নপত্র তৈরি করুন", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            // TAB 1: Pick One-by-One Mode
            PickOneByOneTab(
                examMode = examMode,
                classOrExam = classOrExam,
                subject = subject,
                topicSummary = combinedTopicSummary,
                mcqOptionCount = mcqOptionCount,
                optionLabelStyle = optionLabelStyle,
                difficulty = difficulty,
                examDuration = examDuration,
                generationState = generationState,
                poolQuestions = poolQuestions,
                selectedPoolIds = selectedPoolIds,
                bankState = bankState,
                selectedBankIds = selectedBankIds,
                onExamModeChange = { mode ->
                    examMode = mode
                    val firstTarget = if (mode == ExamMode.CLASS) SyllabusCatalog.classesList[7] else SyllabusCatalog.jobExamsList.first()
                    classOrExam = firstTarget
                    subject = SyllabusCatalog.subjectsFor(mode, firstTarget).first()
                },
                onClassOrExamChange = { target ->
                    classOrExam = target
                    subject = SyllabusCatalog.subjectsFor(examMode, target).first()
                },
                onSubjectChange = { subject = it },
                onCustomTopicChange = { customTopic = it },
                customTopic = customTopic,
                onGeneratePool = onGeneratePool,
                onTogglePoolId = onTogglePoolId,
                onToggleBankId = onToggleBankId,
                onBuildFromPicked = onBuildFromPicked
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickOneByOneTab(
    examMode: ExamMode,
    classOrExam: String,
    subject: String,
    topicSummary: String,
    mcqOptionCount: Int,
    optionLabelStyle: OptionLabelStyle,
    difficulty: DifficultyLevel,
    examDuration: String,
    generationState: GenerationState,
    poolQuestions: List<PaperQuestionItem>,
    selectedPoolIds: Set<String>,
    bankState: UiState<List<BankQuestion>>,
    selectedBankIds: Set<String>,
    onExamModeChange: (ExamMode) -> Unit,
    onClassOrExamChange: (String) -> Unit,
    onSubjectChange: (String) -> Unit,
    onCustomTopicChange: (String) -> Unit,
    customTopic: String,
    onGeneratePool: (ExamMode, String, String, String, QuestionType, Int, Int, Double, DifficultyLevel) -> Unit,
    onTogglePoolId: (String) -> Unit,
    onToggleBankId: (String) -> Unit,
    onBuildFromPicked: (String, ExamMode, String, String, String, String, Int, OptionLabelStyle) -> Unit
) {
    var poolType by remember { mutableStateOf(QuestionType.MCQ) }
    var poolCount by remember { mutableIntStateOf(5) }
    var poolMarks by remember { mutableDoubleStateOf(1.0) }
    var paperTitle by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = AI Pool, 2 = My Bank

    val bankQuestions = (bankState as? UiState.Success)?.data.orEmpty()
    val selectedCount = selectedPoolIds.size + selectedBankIds.size
    val selectedTotalMarks = poolQuestions.filter { it.localId in selectedPoolIds }.sumOf { it.marks } +
        bankQuestions.filter { it.id in selectedBankIds }.sumOf { it.marks }

    val availableClassesOrJobs = if (examMode == ExamMode.CLASS) SyllabusCatalog.classesList else SyllabusCatalog.jobExamsList
    val availableSubjects = SyllabusCatalog.subjectsFor(examMode, classOrExam)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "এক এক করে বাছাইয়ের জন্য প্রশ্ন তৈরি / ফিল্টার করুন",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExamMode.entries.forEach { m ->
                                FilterChip(
                                    selected = examMode == m,
                                    onClick = { onExamModeChange(m) },
                                    label = { Text(m.labelBn) }
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableClassesOrJobs.take(6).forEach { target ->
                                FilterChip(
                                    selected = classOrExam == target,
                                    onClick = { onClassOrExamChange(target) },
                                    label = { Text(target) }
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableSubjects.take(6).forEach { sub ->
                                FilterChip(
                                    selected = subject == sub,
                                    onClick = { onSubjectChange(sub) },
                                    label = { Text(sub) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customTopic,
                            onValueChange = onCustomTopicChange,
                            label = { Text("টপিক লিখুন (যেমন: কারক, Tense)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuestionType.entries.forEach { t ->
                                FilterChip(
                                    selected = poolType == t,
                                    onClick = {
                                        poolType = t
                                        poolMarks = when (t) {
                                            QuestionType.MCQ -> 1.0
                                            QuestionType.SHORT -> 2.0
                                            QuestionType.CREATIVE, QuestionType.BROAD -> 10.0
                                        }
                                    },
                                    label = { Text(t.shortLabelBn) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(3, 5, 10).forEach { cnt ->
                                FilterChip(
                                    selected = poolCount == cnt,
                                    onClick = { poolCount = cnt },
                                    label = { Text("${toBanglaDigits(cnt.toString())}টি") }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            val isBusy = generationState is GenerationState.Loading || generationState is GenerationState.Streaming
                            FilledTonalButton(
                                onClick = {
                                    onGeneratePool(
                                        examMode,
                                        classOrExam,
                                        subject,
                                        topicSummary,
                                        poolType,
                                        poolCount,
                                        mcqOptionCount,
                                        poolMarks,
                                        difficulty
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("generate_pool_btn")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("প্রশ্ন আনুন")
                            }
                        }
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sourceFilter == 0,
                        onClick = { sourceFilter = 0 },
                        label = { Text("সব (${toBanglaDigits((poolQuestions.size + bankQuestions.size).toString())})") }
                    )
                    FilterChip(
                        selected = sourceFilter == 1,
                        onClick = { sourceFilter = 1 },
                        label = { Text("AI পুল (${toBanglaDigits(poolQuestions.size.toString())})") }
                    )
                    FilterChip(
                        selected = sourceFilter == 2,
                        onClick = { sourceFilter = 2 },
                        label = { Text("নিজস্ব ব্যাংক (${toBanglaDigits(bankQuestions.size.toString())})") }
                    )
                }
            }

            if (sourceFilter == 0 || sourceFilter == 1) {
                items(poolQuestions, key = { "pool_${it.localId}" }) { item ->
                    val checked = item.localId in selectedPoolIds
                    PickableQuestionCard(
                        questionText = item.questionText,
                        typeLabel = item.questionTypeEnum().shortLabelBn,
                        marks = item.marks,
                        options = item.options,
                        answerText = item.answerText,
                        explanation = item.explanation,
                        sourceBadge = "AI পুল",
                        checked = checked,
                        onToggle = { onTogglePoolId(item.localId) }
                    )
                }
            }

            if (sourceFilter == 0 || sourceFilter == 2) {
                items(bankQuestions, key = { "bank_${it.id}" }) { q ->
                    val checked = q.id in selectedBankIds
                    PickableQuestionCard(
                        questionText = q.questionText,
                        typeLabel = q.questionTypeEnum().shortLabelBn,
                        marks = q.marks,
                        options = q.options,
                        answerText = q.answerText,
                        explanation = q.explanation,
                        sourceBadge = "${q.subject} • ব্যাংক",
                        checked = checked,
                        onToggle = { onToggleBankId(q.id) }
                    )
                }
            }
        }

        // Bottom Sticky Selection Builder Bar
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = paperTitle,
                    onValueChange = { paperTitle = it },
                    label = { Text("প্রশ্নপত্রের শিরোনাম (ঐচ্ছিক)") },
                    placeholder = { Text("$classOrExam — $subject মডেল টেস্ট") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "নির্বাচিত: ${toBanglaDigits(selectedCount.toString())}টি প্রশ্ন",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "মোট মান: ${formatMarksBn(selectedTotalMarks)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            onBuildFromPicked(
                                paperTitle,
                                examMode,
                                classOrExam,
                                subject,
                                topicSummary,
                                examDuration,
                                mcqOptionCount,
                                optionLabelStyle
                            )
                        },
                        enabled = selectedCount > 0,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("build_picked_paper_btn")
                    ) {
                        Text("প্রশ্নপত্র তৈরি করুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun PickableQuestionCard(
    questionText: String,
    typeLabel: String,
    marks: Double,
    options: List<String>,
    answerText: String,
    explanation: String,
    sourceBadge: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = if (checked) "নির্বাচিত" else "নির্বাচন করুন",
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = onToggle, label = { Text(typeLabel) })
                    AssistChip(onClick = onToggle, label = { Text("মান: ${formatMarksBn(marks)}") })
                    AssistChip(onClick = onToggle, label = { Text(sourceBadge) })
                }
                Text(
                    text = questionText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (options.isNotEmpty()) {
                    Text(
                        text = options.mapIndexed { idx, s -> "(${OptionLabelStyle.BANGLA.labelFor(idx)}) $s" }.joinToString("   "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (answerText.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = "উত্তর: $answerText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (explanation.isNotBlank()) {
                        Text(
                            text = "ব্যাখ্যা: $explanation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
