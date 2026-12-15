package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import com.example.firebase.findActivity
import com.example.model.ExamMode
import com.example.model.PageOrientation
import com.example.model.PaperQuestionItem
import com.example.model.PaperSize
import com.example.model.PdfExportConfig
import com.example.model.QuestionPaper
import com.example.model.QuestionType
import com.example.model.formatMarksBn
import com.example.model.toBanglaDigits
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PdfPaperRenderer {

    private const val MARGIN_H = 34f
    private const val MARGIN_TOP = 32f
    private const val MARGIN_BOTTOM = 34f
    private const val COLUMN_GAP = 18f

    fun buildPdfDocument(
        context: Context,
        paper: QuestionPaper,
        config: PdfExportConfig
    ): PdfDocument {
        val pdf = PdfDocument()
        val (pageWidth, pageHeight) = resolveDimensions(config)

        val baseTypeface = try {
            ResourcesCompat.getFont(context, config.fontOption.fontResId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val logoBitmap = loadLogoBitmap(config.logoLocalPath)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = config.fontSizePt
            color = Color.rgb(24, 28, 32)
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = config.fontSizePt
            color = Color.rgb(15, 23, 30)
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            textSize = (config.fontSizePt - 1.2f).coerceAtLeast(7.5f)
            color = Color.rgb(65, 72, 80)
        }
        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = (config.fontSizePt + 5f).coerceAtLeast(14f)
            color = Color.rgb(15, 64, 56)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = (config.fontSizePt + 1.4f).coerceAtLeast(11f)
            color = Color.rgb(15, 64, 56)
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 196, 202)
            strokeWidth = 0.8f
        }
        val sectionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(238, 244, 242)
            style = Paint.Style.FILL
        }
        val watermarkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = 44f
            color = Color.argb((config.watermarkOpacity.coerceIn(0.03f, 0.45f) * 255).roundToInt(), 15, 76, 69)
            textAlign = Paint.Align.CENTER
        }

        val cols = config.columns.coerceIn(1, 3)
        val contentWidth = pageWidth - (MARGIN_H * 2f)
        val colWidth = (contentWidth - (COLUMN_GAP * (cols - 1))) / cols
        val contentBottom = pageHeight - MARGIN_BOTTOM

        var pageNumber = 0
        var currentPage: PdfDocument.Page? = null
        var currentCanvas: Canvas? = null
        var currentCol = 0
        var colTopY = MARGIN_TOP
        var currentY = MARGIN_TOP
        var hasDrawnInCurrentSectionOrPage = false

        fun drawWatermarkAndFooter(canvas: Canvas, pageNum: Int) {
            if (config.watermarkEnabled && config.watermarkText.isNotBlank()) {
                canvas.withRotation(-38f, pageWidth / 2f, pageHeight / 2f) {
                    drawText(config.watermarkText, pageWidth / 2f, pageHeight / 2f, watermarkPaint)
                }
            }
            val footerY = pageHeight - 16f
            canvas.drawLine(MARGIN_H, footerY - 12f, pageWidth - MARGIN_H, footerY - 12f, dividerPaint)
            val leftNote = config.institutionName.ifBlank { paper.classOrExam }
            canvas.drawText(leftNote, MARGIN_H, footerY, smallPaint)
            val pageStr = "পৃষ্ঠা ${toBanglaDigits(pageNum.toString())}"
            val pageStrWidth = smallPaint.measureText(pageStr)
            canvas.drawText(pageStr, pageWidth - MARGIN_H - pageStrWidth, footerY, smallPaint)
        }

        fun drawColumnDividers(canvas: Canvas, topY: Float) {
            if (cols <= 1) return
            for (c in 1 until cols) {
                val x = MARGIN_H + c * colWidth + (c - 0.5f) * COLUMN_GAP
                canvas.drawLine(x, topY, x, contentBottom, dividerPaint)
            }
        }

        fun startNewPage(drawPaperHeader: Boolean) {
            currentPage?.let {
                drawColumnDividers(it.canvas, colTopY)
                drawWatermarkAndFooter(it.canvas, pageNumber)
                pdf.finishPage(it)
            }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdf.startPage(info)
            currentPage = page
            currentCanvas = page.canvas
            currentCol = 0
            hasDrawnInCurrentSectionOrPage = false

            var y = MARGIN_TOP
            if (drawPaperHeader) {
                y = drawFullPaperHeader(
                    canvas = page.canvas,
                    paper = paper,
                    config = config,
                    logo = logoBitmap,
                    pageWidth = pageWidth,
                    headerTitlePaint = headerTitlePaint,
                    boldPaint = boldPaint,
                    smallPaint = smallPaint,
                    dividerPaint = dividerPaint
                )
            }
            colTopY = y
            currentY = y
        }

        fun finishFinalPage() {
            currentPage?.let {
                drawColumnDividers(it.canvas, colTopY)
                drawWatermarkAndFooter(it.canvas, pageNumber)
                pdf.finishPage(it)
            }
            currentPage = null
            currentCanvas = null
        }

        fun moveToNextColumnOrPage(requiredHeight: Float) {
            if (currentY + requiredHeight <= contentBottom) return
            if (currentCol + 1 < cols) {
                currentCol++
                currentY = colTopY
            } else {
                startNewPage(drawPaperHeader = false)
            }
        }

        fun colStartX(): Float = MARGIN_H + currentCol * (colWidth + COLUMN_GAP)

        startNewPage(drawPaperHeader = true)

        var globalQuestionNumber = 1
        val normalizedPaper = paper.recalculated()

        normalizedPaper.sections.forEachIndexed { sIdx, section ->
            val shouldBreak = sIdx > 0 && (
                section.pageBreakBefore ||
                    normalizedPaper.examModeEnum() == ExamMode.JOB
                )
            if (shouldBreak && hasDrawnInCurrentSectionOrPage) {
                startNewPage(drawPaperHeader = false)
            }

            // Section header layout
            val secTitleLayout = makeLayout(section.sectionTitle, sectionTitlePaint, (colWidth - 12f).toInt())
            val secNote = section.instructions.ifBlank {
                "মান: ${toBanglaDigits(section.questions.size.toString())} × ${formatMarksBn(section.marksPerQuestion)} = ${formatMarksBn(section.sectionTotalMarks())}"
            }
            val secNoteLayout = makeLayout(secNote, smallPaint, (colWidth - 12f).toInt())
            val sectionHeaderHeight = secTitleLayout.height + secNoteLayout.height + 14f

            moveToNextColumnOrPage(sectionHeaderHeight + 28f)
            val canvas = currentCanvas!!
            val sx = colStartX()
            val bgRect = RectF(sx, currentY, sx + colWidth, currentY + sectionHeaderHeight)
            canvas.drawRoundRect(bgRect, 5f, 5f, sectionBgPaint)
            canvas.withSave {
                translate(sx + 6f, currentY + 5f)
                secTitleLayout.draw(this)
                translate(0f, secTitleLayout.height + 2f)
                secNoteLayout.draw(this)
            }
            currentY += sectionHeaderHeight + 8f
            hasDrawnInCurrentSectionOrPage = true

            val qType = section.questionTypeEnum()

            section.questions.forEach { qItem ->
                val qHeight = measureQuestionBlockHeight(
                    qNumber = globalQuestionNumber,
                    item = qItem,
                    paper = normalizedPaper,
                    colWidth = colWidth,
                    bodyPaint = bodyPaint,
                    boldPaint = boldPaint,
                    smallPaint = smallPaint
                )

                moveToNextColumnOrPage(qHeight.coerceAtMost(contentBottom - colTopY))
                val qCanvas = currentCanvas!!
                val qx = colStartX()

                currentY = drawQuestionBlock(
                    canvas = qCanvas,
                    x = qx,
                    startY = currentY,
                    colWidth = colWidth,
                    qNumber = globalQuestionNumber,
                    item = qItem,
                    paper = normalizedPaper,
                    qTypeDefault = qType,
                    bodyPaint = bodyPaint,
                    boldPaint = boldPaint,
                    smallPaint = smallPaint
                )
                currentY += 7f
                hasDrawnInCurrentSectionOrPage = true
                globalQuestionNumber++
            }
            currentY += 6f
        }

        // Answer Key & Explanations Section on clean new page
        if (config.includeAnswerKey && normalizedPaper.totalQuestionCount() > 0) {
            startNewPage(drawPaperHeader = false)
            val ansHeader = if (config.includeExplanations) {
                "উত্তরমালা ও বিস্তারিত ব্যাখ্যা"
            } else {
                "উত্তরমালা (Answer Key)"
            }
            val ansTitleLayout = makeLayout(ansHeader, headerTitlePaint, contentWidth.toInt())
            val c = currentCanvas!!
            c.withSave {
                translate(MARGIN_H, currentY)
                ansTitleLayout.draw(this)
            }
            currentY += ansTitleLayout.height + 6f
            c.drawLine(MARGIN_H, currentY, pageWidth - MARGIN_H, currentY, dividerPaint)
            currentY += 10f
            colTopY = currentY

            var ansNum = 1
            val labelStyle = normalizedPaper.optionLabelStyleEnum()
            normalizedPaper.sections.forEach { section ->
                val secBanner = makeLayout(section.sectionTitle, sectionTitlePaint, colWidth.toInt())
                moveToNextColumnOrPage(secBanner.height + 24f)
                currentCanvas!!.withSave {
                    translate(colStartX(), currentY)
                    secBanner.draw(this)
                }
                currentY += secBanner.height + 5f

                section.questions.forEach { item ->
                    val ansLabel = if (item.questionTypeEnum() == QuestionType.MCQ && item.correctIndex in item.options.indices) {
                        val optChar = labelStyle.labelFor(item.correctIndex)
                        "($optChar) ${item.options[item.correctIndex]}"
                    } else {
                        item.answerText.ifBlank { "উত্তর সংযুক্ত নেই" }
                    }

                    val line1 = "${toBanglaDigits(ansNum.toString())}. উত্তর: $ansLabel"
                    val l1Layout = makeLayout(line1, boldPaint, colWidth.toInt())
                    val expLayout = if (config.includeExplanations && item.explanation.isNotBlank()) {
                        makeLayout("ব্যাখ্যা: ${item.explanation}", smallPaint, colWidth.toInt())
                    } else null

                    val blockH = l1Layout.height + (expLayout?.height ?: 0) + 8f
                    moveToNextColumnOrPage(blockH.coerceAtMost(contentBottom - colTopY))

                    currentCanvas!!.withSave {
                        translate(colStartX(), currentY)
                        l1Layout.draw(this)
                        if (expLayout != null) {
                            translate(0f, l1Layout.height + 2f)
                            expLayout.draw(this)
                        }
                    }
                    currentY += blockH
                    ansNum++
                }
                currentY += 6f
            }
        }

        finishFinalPage()
        logoBitmap?.recycle()
        return pdf
    }

    private fun resolveDimensions(config: PdfExportConfig): Pair<Int, Int> {
        val w = config.paperSize.widthPt
        val h = config.paperSize.heightPt
        return if (config.orientation == PageOrientation.LANDSCAPE) {
            max(w, h) to minOf(w, h)
        } else {
            minOf(w, h) to max(w, h)
        }
    }

    private fun drawFullPaperHeader(
        canvas: Canvas,
        paper: QuestionPaper,
        config: PdfExportConfig,
        logo: Bitmap?,
        pageWidth: Int,
        headerTitlePaint: TextPaint,
        boldPaint: TextPaint,
        smallPaint: TextPaint,
        dividerPaint: Paint
    ): Float {
        var y = MARGIN_TOP
        val logoSize = 44f
        val hasLogo = logo != null
        val textStartX = if (hasLogo) MARGIN_H + logoSize + 10f else MARGIN_H
        val availableTextW = (pageWidth - MARGIN_H - textStartX).toInt().coerceAtLeast(100)

        if (hasLogo && logo != null) {
            val dest = RectF(MARGIN_H, y, MARGIN_H + logoSize, y + logoSize)
            canvas.drawBitmap(logo, Rect(0, 0, logo.width, logo.height), dest, null)
        }

        val instName = config.institutionName.ifBlank { paper.title }
        val instLayout = makeLayout(
            instName,
            headerTitlePaint,
            availableTextW,
            if (hasLogo) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
        )
        canvas.withSave {
            translate(textStartX, y)
            instLayout.draw(this)
        }
        var textY = y + instLayout.height + 2f

        if (config.institutionSubtitle.isNotBlank()) {
            val subLayout = makeLayout(
                config.institutionSubtitle,
                smallPaint,
                availableTextW,
                if (hasLogo) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
            )
            canvas.withSave {
                translate(textStartX, textY)
                subLayout.draw(this)
            }
            textY += subLayout.height + 2f
        }

        val examTitle = paper.title
        val titleLayout = makeLayout(
            examTitle,
            boldPaint,
            availableTextW,
            if (hasLogo) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
        )
        canvas.withSave {
            translate(textStartX, textY)
            titleLayout.draw(this)
        }
        textY += titleLayout.height + 4f

        y = max(y + (if (hasLogo) logoSize else 0f), textY) + 4f

        val leftMeta = "শ্রেণি/পরীক্ষা: ${paper.classOrExam}  |  বিষয়: ${paper.subject}"
        val rightMeta = "সময়: ${paper.examDuration}  |  পূর্ণমান: ${formatMarksBn(paper.totalMarks)}"
        canvas.drawText(leftMeta, MARGIN_H, y + 10f, smallPaint)
        val rightW = smallPaint.measureText(rightMeta)
        canvas.drawText(rightMeta, pageWidth - MARGIN_H - rightW, y + 10f, smallPaint)
        y += 16f

        canvas.drawLine(MARGIN_H, y, pageWidth - MARGIN_H, y, dividerPaint)
        return y + 10f
    }

    private fun measureQuestionBlockHeight(
        qNumber: Int,
        item: PaperQuestionItem,
        paper: QuestionPaper,
        colWidth: Float,
        bodyPaint: TextPaint,
        boldPaint: TextPaint,
        smallPaint: TextPaint
    ): Float {
        val qPrefix = "${toBanglaDigits(qNumber.toString())}। "
        val marksStr = "[${formatMarksBn(item.marks)}]"
        val marksWidth = smallPaint.measureText(marksStr) + 8f
        val qLayout = makeLayout(qPrefix + item.questionText, bodyPaint, (colWidth - marksWidth).toInt().coerceAtLeast(80))
        var total = qLayout.height.toFloat()

        if (item.questionTypeEnum() == QuestionType.MCQ && item.options.isNotEmpty()) {
            val labelStyle = paper.optionLabelStyleEnum()
            val twoPerRow = shouldUseTwoColumnOptions(item.options, colWidth, bodyPaint)
            if (twoPerRow) {
                val halfW = ((colWidth - 16f) / 2f).toInt().coerceAtLeast(60)
                var i = 0
                while (i < item.options.size) {
                    val leftText = "(${labelStyle.labelFor(i)}) ${item.options[i]}"
                    val lH = makeLayout(leftText, bodyPaint, halfW).height
                    val rH = if (i + 1 < item.options.size) {
                        val rightText = "(${labelStyle.labelFor(i + 1)}) ${item.options[i + 1]}"
                        makeLayout(rightText, bodyPaint, halfW).height
                    } else 0
                    total += max(lH, rH) + 3f
                    i += 2
                }
            } else {
                val optW = (colWidth - 14f).toInt().coerceAtLeast(60)
                item.options.forEachIndexed { idx, opt ->
                    val text = "(${labelStyle.labelFor(idx)}) $opt"
                    total += makeLayout(text, bodyPaint, optW).height + 2.5f
                }
            }
        } else if (item.questionTypeEnum() == QuestionType.CREATIVE && item.subQuestions.isNotEmpty()) {
            val subLabels = listOf("ক", "খ", "গ", "ঘ")
            val defaultSubMarks = listOf(1.0, 2.0, 3.0, 4.0)
            val subW = (colWidth - 36f).toInt().coerceAtLeast(60)
            item.subQuestions.forEachIndexed { idx, sub ->
                val lbl = subLabels.getOrElse(idx) { "${idx + 1}" }
                total += makeLayout("$lbl) $sub", bodyPaint, subW).height + 3f
            }
        }
        return total + 4f
    }

    private fun drawQuestionBlock(
        canvas: Canvas,
        x: Float,
        startY: Float,
        colWidth: Float,
        qNumber: Int,
        item: PaperQuestionItem,
        paper: QuestionPaper,
        qTypeDefault: QuestionType,
        bodyPaint: TextPaint,
        boldPaint: TextPaint,
        smallPaint: TextPaint
    ): Float {
        var y = startY
        val qType = item.questionTypeEnum()
        val qPrefix = "${toBanglaDigits(qNumber.toString())}। "
        val marksStr = if (qType == QuestionType.CREATIVE) "" else "[${formatMarksBn(item.marks)}]"
        val marksWidth = if (marksStr.isNotEmpty()) smallPaint.measureText(marksStr) + 8f else 0f
        val textW = (colWidth - marksWidth).toInt().coerceAtLeast(80)

        val qLayout = makeLayout(qPrefix + item.questionText, bodyPaint, textW)
        canvas.withSave {
            translate(x, y)
            qLayout.draw(this)
        }
        if (marksStr.isNotEmpty()) {
            canvas.drawText(marksStr, x + colWidth - smallPaint.measureText(marksStr), y + bodyPaint.textSize, smallPaint)
        }
        y += qLayout.height + 3f

        if (qType == QuestionType.MCQ && item.options.isNotEmpty()) {
            val labelStyle = paper.optionLabelStyleEnum()
            val twoPerRow = shouldUseTwoColumnOptions(item.options, colWidth, bodyPaint)
            if (twoPerRow) {
                val halfW = ((colWidth - 16f) / 2f).toInt().coerceAtLeast(60)
                var i = 0
                while (i < item.options.size) {
                    val leftText = "(${labelStyle.labelFor(i)}) ${item.options[i]}"
                    val lLayout = makeLayout(leftText, bodyPaint, halfW)
                    canvas.withSave {
                        translate(x + 10f, y)
                        lLayout.draw(this)
                    }
                    var rowH = lLayout.height
                    if (i + 1 < item.options.size) {
                        val rightText = "(${labelStyle.labelFor(i + 1)}) ${item.options[i + 1]}"
                        val rLayout = makeLayout(rightText, bodyPaint, halfW)
                        canvas.withSave {
                            translate(x + 14f + halfW, y)
                            rLayout.draw(this)
                        }
                        rowH = max(rowH, rLayout.height)
                    }
                    y += rowH + 2.5f
                    i += 2
                }
            } else {
                val optW = (colWidth - 14f).toInt().coerceAtLeast(60)
                item.options.forEachIndexed { idx, opt ->
                    val text = "(${labelStyle.labelFor(idx)}) $opt"
                    val optLayout = makeLayout(text, bodyPaint, optW)
                    canvas.withSave {
                        translate(x + 10f, y)
                        optLayout.draw(this)
                    }
                    y += optLayout.height + 2f
                }
            }
        } else if ((qType == QuestionType.CREATIVE || qTypeDefault == QuestionType.CREATIVE) && item.subQuestions.isNotEmpty()) {
            val subLabels = listOf("ক", "খ", "গ", "ঘ")
            val defaultSubMarks = listOf(1.0, 2.0, 3.0, 4.0)
            val subW = (colWidth - 36f).toInt().coerceAtLeast(60)
            item.subQuestions.forEachIndexed { idx, sub ->
                val lbl = subLabels.getOrElse(idx) { "${idx + 1}" }
                val m = item.subMarks.getOrElse(idx) { defaultSubMarks.getOrElse(idx) { 1.0 } }
                val subLayout = makeLayout("$lbl) $sub", bodyPaint, subW)
                canvas.withSave {
                    translate(x + 10f, y)
                    subLayout.draw(this)
                }
                val mText = formatMarksBn(m)
                canvas.drawText(mText, x + colWidth - smallPaint.measureText(mText), y + bodyPaint.textSize, smallPaint)
                y += subLayout.height + 3f
            }
        }

        return y
    }

    private fun shouldUseTwoColumnOptions(
        options: List<String>,
        colWidth: Float,
        paint: TextPaint
    ): Boolean {
        val half = (colWidth - 20f) / 2f
        return options.all { paint.measureText("(ক) $it") < half }
    }

    private fun makeLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
        .setAlignment(alignment)
        .setLineSpacing(1.5f, 1.08f)
        .setIncludePad(false)
        .build()

    private fun loadLogoBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            val maxDim = 256
            var sample = 1
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) {
            null
        }
    }

    fun exportPdfToCacheFile(
        context: Context,
        paper: QuestionPaper,
        config: PdfExportConfig
    ): File {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = "question_paper_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, safeName)
        val doc = buildPdfDocument(context, paper, config)
        try {
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
        return outFile
    }

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        paper: QuestionPaper,
        config: PdfExportConfig
    ) {
        val doc = buildPdfDocument(context, paper, config)
        try {
            context.contentResolver.openOutputStream(uri)?.use { os ->
                doc.writeTo(os)
            } ?: throw IllegalStateException("ফাইল সংরক্ষণ করা যায়নি।")
        } finally {
            doc.close()
        }
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "প্রশ্নপত্র শেয়ার করুন").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdf(context: Context, paper: QuestionPaper, config: PdfExportConfig) {
        val activity = context.findActivity() ?: return
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = paper.title.ifBlank { "প্রশ্নপত্র" }

        val mediaSize = when (config.paperSize) {
            PaperSize.A4 -> PrintAttributes.MediaSize.ISO_A4
            PaperSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
            PaperSize.LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
        }
        val orientedSize = if (config.orientation == PageOrientation.LANDSCAPE) {
            mediaSize.asLandscape()
        } else {
            mediaSize.asPortrait()
        }

        val attributes = PrintAttributes.Builder()
            .setMediaSize(orientedSize)
            .build()

        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                private var renderedFile: File? = null

                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val tempFile = exportPdfToCacheFile(activity, paper, config)
                    renderedFile = tempFile
                    val docInfo = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(docInfo, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    val src = renderedFile
                    if (src == null || !src.exists()) {
                        callback.onWriteFailed("PDF প্রস্তুত করা যায়নি")
                        return
                    }
                    try {
                        src.inputStream().use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    }
                }
            },
            attributes
        )
    }
}
