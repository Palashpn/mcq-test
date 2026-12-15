package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.BanglaFontOption
import com.example.model.ExamMode
import com.example.model.PageOrientation
import com.example.model.PaperQuestionItem
import com.example.model.PaperSize
import com.example.model.PdfExportConfig
import com.example.model.QuestionPaper
import com.example.model.QuestionType
import com.example.model.formatMarksBn
import com.example.model.toBanglaDigits
import com.example.pdf.PdfPaperRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PaperPreviewScreen(
    paper: QuestionPaper?,
    pdfConfig: PdfExportConfig,
    onBack: () -> Unit,
    onUpdatePdfConfig: ((PdfExportConfig) -> PdfExportConfig) -> Unit,
    onApplyJob2ColPreset: () -> Unit,
    onApplyA4LandscapePreset: () -> Unit,
    onSelectFont: (BanglaFontOption) -> Unit,
    onUpdateTitleDuration: (String, String) -> Unit,
    onRemoveQuestion: (String, String) -> Unit,
    onSaveQuestionToBank: (PaperQuestionItem, QuestionPaper) -> Unit,
    onSavePaperToCloud: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLayoutSheet by remember { mutableStateOf(false) }
    var showEditHeaderDialog by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val active = paper ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        PdfPaperRenderer.writePdfToUri(context, uri, active, pdfConfig)
                    }
                    onShowMessage("পিডিএফ সফলভাবে ডাউনলোড হয়েছে!")
                } catch (e: Exception) {
                    onShowMessage(e.localizedMessage ?: "পিডিএফ সেভ করা যায়নি।")
                }
            }
        }
    }

    if (paper == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("এখনও কোনো প্রশ্নপত্র নির্বাচন বা তৈরি করা হয়নি।")
                Button(onClick = onBack) { Text("জেনারেটরে ফিরে যান") }
            }
        }
        return
    }

    val paperFontFamily = pdfConfig.fontOption.composeFamily()
    val labelStyle = paper.optionLabelStyleEnum()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("প্রশ্নপত্র প্রিভিউ ও পিডিএফ", maxLines = 1) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                }
            },
            actions = {
                IconButton(
                    onClick = { showEditHeaderDialog = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "শিরোনাম সম্পাদনা")
                }
                IconButton(
                    onClick = onSavePaperToCloud,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("save_paper_cloud_btn")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = "ক্লাউডে সংরক্ষণ")
                }
                IconButton(
                    onClick = { showLayoutSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_pdf_layout_btn")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "লেআউট ও ফন্ট")
                }
            }
        )

        // Quick Layout + Font Chips Bar
        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = pdfConfig.paperSize == PaperSize.A4 &&
                        pdfConfig.orientation == PageOrientation.PORTRAIT &&
                        pdfConfig.columns == 2,
                    onClick = onApplyJob2ColPreset,
                    label = { Text("A4 Portrait (২ কলাম)") }
                )
                FilterChip(
                    selected = pdfConfig.paperSize == PaperSize.A4 &&
                        pdfConfig.orientation == PageOrientation.LANDSCAPE,
                    onClick = onApplyA4LandscapePreset,
                    label = { Text("A4 Landscape") }
                )
                FilterChip(
                    selected = false,
                    onClick = { showLayoutSheet = true },
                    label = { Text("ফন্ট: ${pdfConfig.fontOption.displayNameBn.substringBefore(" (")}") }
                )
            }
        }

        // Paper Sheet Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            // Watermark overlay preview
                            if (pdfConfig.watermarkEnabled && pdfConfig.watermarkText.isNotBlank()) {
                                Text(
                                    text = pdfConfig.watermarkText,
                                    fontFamily = paperFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .rotate(-32f)
                                        .alpha(pdfConfig.watermarkOpacity.coerceIn(0.05f, 0.3f))
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Institution Header + Logo
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (pdfConfig.logoLocalPath.isNotBlank() && File(pdfConfig.logoLocalPath).exists()) {
                                        AsyncImage(
                                            model = File(pdfConfig.logoLocalPath),
                                            contentDescription = "প্রতিষ্ঠানের লোগো",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (pdfConfig.institutionName.isNotBlank()) {
                                            Text(
                                                text = pdfConfig.institutionName,
                                                fontFamily = paperFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        if (pdfConfig.institutionSubtitle.isNotBlank()) {
                                            Text(
                                                text = pdfConfig.institutionSubtitle,
                                                fontFamily = paperFontFamily,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        Text(
                                            text = paper.title,
                                            fontFamily = paperFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${paper.classOrExam} | ${paper.subject}",
                                        fontFamily = paperFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "সময়: ${paper.examDuration} | পূর্ণমান: ${formatMarksBn(paper.totalMarks)}",
                                        fontFamily = paperFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                HorizontalDivider(thickness = 1.2.dp)

                                // Sections
                                var qCounter = 1
                                paper.sections.forEachIndexed { sIdx, sec ->
                                    if (sIdx > 0 && (sec.pageBreakBefore || paper.examModeEnum() == ExamMode.JOB)) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "--- PDF পেজ ব্রেক (নতুন পৃষ্ঠা) ---",
                                                style = MaterialTheme.typography.labelSmall,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = sec.sectionTitle,
                                                fontFamily = paperFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            if (sec.instructions.isNotBlank()) {
                                                Text(
                                                    text = sec.instructions,
                                                    fontFamily = paperFontFamily,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }

                                    sec.questions.forEach { item ->
                                        val qNum = qCounter++
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = "${toBanglaDigits(qNum.toString())}। ${item.questionText}",
                                                    fontFamily = paperFontFamily,
                                                    fontSize = (pdfConfig.fontSizePt + 3f).sp,
                                                    lineHeight = (pdfConfig.fontSizePt + 8f).sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "[${formatMarksBn(item.marks)}]",
                                                    fontFamily = paperFontFamily,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                IconButton(
                                                    onClick = { onSaveQuestionToBank(item, paper) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.BookmarkAdd,
                                                        contentDescription = "ব্যাংকে সেভ",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onRemoveQuestion(sec.localId, item.localId) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "প্রশ্ন সরান",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            if (item.questionTypeEnum() == QuestionType.MCQ && item.options.isNotEmpty()) {
                                                Column(
                                                    modifier = Modifier.padding(start = 16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    item.options.forEachIndexed { oIdx, opt ->
                                                        Text(
                                                            text = "(${labelStyle.labelFor(oIdx)}) $opt",
                                                            fontFamily = paperFontFamily,
                                                            fontSize = (pdfConfig.fontSizePt + 2f).sp
                                                        )
                                                    }
                                                }
                                            } else if (item.questionTypeEnum() == QuestionType.CREATIVE && item.subQuestions.isNotEmpty()) {
                                                val subLabels = listOf("ক", "খ", "গ", "ঘ")
                                                val subMarks = listOf(1.0, 2.0, 3.0, 4.0)
                                                Column(
                                                    modifier = Modifier.padding(start = 16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    item.subQuestions.forEachIndexed { subIdx, sub ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = "${subLabels.getOrElse(subIdx) { "${subIdx + 1}" }}) $sub",
                                                                fontFamily = paperFontFamily,
                                                                fontSize = (pdfConfig.fontSizePt + 2f).sp,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Text(
                                                                text = formatMarksBn(item.subMarks.getOrElse(subIdx) { subMarks.getOrElse(subIdx) { 1.0 } }),
                                                                fontFamily = paperFontFamily,
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Answer Key & Explanations Preview
                                if (pdfConfig.includeAnswerKey) {
                                    HorizontalDivider(thickness = 1.5.dp)
                                    Text(
                                        text = if (pdfConfig.includeExplanations) "উত্তরমালা ও বিস্তারিত ব্যাখ্যা" else "উত্তরমালা",
                                        fontFamily = paperFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    var ansNum = 1
                                    paper.sections.forEach { sec ->
                                        sec.questions.forEach { item ->
                                            val num = ansNum++
                                            val ansDisplay = if (item.questionTypeEnum() == QuestionType.MCQ && item.correctIndex in item.options.indices) {
                                                "(${labelStyle.labelFor(item.correctIndex)}) ${item.options[item.correctIndex]}"
                                            } else item.answerText

                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "${toBanglaDigits(num.toString())}. উত্তর: $ansDisplay",
                                                    fontFamily = paperFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (pdfConfig.includeExplanations && item.explanation.isNotBlank()) {
                                                    Text(
                                                        text = "ব্যাখ্যা: ${item.explanation}",
                                                        fontFamily = paperFontFamily,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom PDF Export Bar
        Surface(
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val safeTitle = paper.title.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF_-]"), "_").take(32)
                        savePdfLauncher.launch("${safeTitle.ifBlank { "question_paper" }}.pdf")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("download_pdf_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "ডাউনলোড", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF সেভ", maxLines = 1)
                }

                FilledTonalButton(
                    onClick = { PdfPaperRenderer.printPdf(context, paper, pdfConfig) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("print_pdf_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = "প্রিন্ট", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("প্রিন্ট", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    PdfPaperRenderer.exportPdfToCacheFile(context, paper, pdfConfig)
                                }
                                PdfPaperRenderer.sharePdfFile(context, file, paper.title)
                            } catch (e: Exception) {
                                onShowMessage(e.localizedMessage ?: "শেয়ার করা যায়নি।")
                            }
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_pdf_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "শেয়ার", modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showLayoutSheet) {
        ModalBottomSheet(onDismissRequest = { showLayoutSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "পিডিএফ সাইজ, লেআউট ও ফন্ট কাস্টমাইজ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text("কাগজের সাইজ (PDF Size)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperSize.entries.forEach { size ->
                        FilterChip(
                            selected = pdfConfig.paperSize == size,
                            onClick = { onUpdatePdfConfig { it.copy(paperSize = size) } },
                            label = { Text(size.labelBn) }
                        )
                    }
                }

                Text("পৃষ্ঠার দিক (Orientation)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageOrientation.entries.forEach { ori ->
                        FilterChip(
                            selected = pdfConfig.orientation == ori,
                            onClick = { onUpdatePdfConfig { it.copy(orientation = ori) } },
                            label = { Text(ori.labelBn) }
                        )
                    }
                }

                Text("কলাম লেআউট (Columns)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { col ->
                        FilterChip(
                            selected = pdfConfig.columns == col,
                            onClick = { onUpdatePdfConfig { it.copy(columns = col) } },
                            label = { Text("${toBanglaDigits(col.toString())} কলাম") }
                        )
                    }
                }

                Text("সকল প্রশ্নের ফন্ট বাছাই", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BanglaFontOption.entries.forEach { font ->
                        FilterChip(
                            selected = pdfConfig.fontOption == font,
                            onClick = { onSelectFont(font) },
                            label = { Text(font.displayNameBn, fontFamily = font.composeFamily()) }
                        )
                    }
                }

                Text(
                    text = "ফন্টের আকার: ${toBanglaDigits(pdfConfig.fontSizePt.toInt().toString())} pt",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = pdfConfig.fontSizePt,
                    onValueChange = { sz -> onUpdatePdfConfig { it.copy(fontSizePt = sz) } },
                    valueRange = 8.5f..13.5f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("উত্তরমালা সংযুক্ত করুন")
                    Switch(
                        checked = pdfConfig.includeAnswerKey,
                        onCheckedChange = { checked -> onUpdatePdfConfig { it.copy(includeAnswerKey = checked) } }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("বিস্তারিত ব্যাখ্যা সংযুক্ত করুন")
                    Switch(
                        checked = pdfConfig.includeExplanations,
                        onCheckedChange = { checked -> onUpdatePdfConfig { it.copy(includeExplanations = checked) } }
                    )
                }

                Button(
                    onClick = { showLayoutSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("প্রিভিউতে ফিরুন")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showEditHeaderDialog) {
        var titleInput by remember { mutableStateOf(paper.title) }
        var durationInput by remember { mutableStateOf(paper.examDuration) }
        AlertDialog(
            onDismissRequest = { showEditHeaderDialog = false },
            title = { Text("প্রশ্নপত্রের তথ্য সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("পরীক্ষার শিরোনাম") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = { durationInput = it },
                        label = { Text("সময়") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateTitleDuration(titleInput, durationInput)
                    showEditHeaderDialog = false
                }) { Text("আপডেট") }
            },
            dismissButton = {
                TextButton(onClick = { showEditHeaderDialog = false }) { Text("বাতিল") }
            }
        )
    }
}
