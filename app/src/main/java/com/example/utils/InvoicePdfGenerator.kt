package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.components.BengaliFormatters
import com.example.ui.voice.CashMemoReport
import java.io.File
import java.io.FileOutputStream

data class GeneratedPdfResult(
    val fileUri: Uri,
    val displayPath: String,
    val fileName: String
)

object InvoicePdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    fun generateAndSave(context: Context, report: CashMemoReport): Result<GeneratedPdfResult> {
        return runCatching {
            val baseTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.noto_sans_bengali)
            }.getOrNull() ?: Typeface.DEFAULT
            val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

            val pdf = PdfDocument()
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = 0f

            fun newPageIfNeeded(requiredSpace: Float) {
                if (y + requiredSpace > PAGE_HEIGHT - 54f) {
                    drawFooter(canvas, baseTypeface, pageNumber)
                    pdf.finishPage(page)
                    pageNumber += 1
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = 38f
                }
            }

            // Header Banner
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8B0000")
            }
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 108f, headerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = Color.WHITE
                textSize = 20f
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseTypeface
                color = Color.parseColor("#FFE4E4")
                textSize = 11.5f
            }
            val rightMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseTypeface
                color = Color.WHITE
                textSize = 10.5f
                textAlign = Paint.Align.RIGHT
            }

            canvas.drawText("ট্রাক্টর বন্ধু — ক্যাশ মেমো / ইনভয়েস", MARGIN_X, 42f, titlePaint)
            canvas.drawText(report.title, MARGIN_X, 66f, subHeaderPaint)
            canvas.drawText("ড্রাইভার: ${report.driverName} (${report.driverCode})", MARGIN_X, 86f, subHeaderPaint)

            canvas.drawText("মেমো নং: ${report.invoiceNumber}", PAGE_WIDTH - MARGIN_X, 42f, rightMetaPaint)
            canvas.drawText("তৈরি: ${report.generatedAtLabel}", PAGE_WIDTH - MARGIN_X, 64f, rightMetaPaint)
            canvas.drawText("রেট/বিঘা: ${BengaliFormatters.formatTaka(report.ratePerBigha)}", PAGE_WIDTH - MARGIN_X, 86f, rightMetaPaint)

            y = 128f

            // Customer & Summary Strip
            val metaBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFF7F7")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6CACA")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val metaRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f)
            canvas.drawRoundRect(metaRect, 10f, 10f, metaBoxPaint)
            canvas.drawRoundRect(metaRect, 10f, 10f, borderPaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseTypeface
                color = Color.parseColor("#5F6368")
                textSize = 10.5f
            }
            val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = Color.parseColor("#1A1C1E")
                textSize = 12f
            }

            canvas.drawText("গ্রাহক / মালিক: ${report.customerFilter ?: "সকল গ্রাহক"}", MARGIN_X + 14f, y + 24f, valueBoldPaint)
            canvas.drawText("সময়সীমা: ${report.dateRangeLabel}", MARGIN_X + 14f, y + 46f, labelPaint)
            canvas.drawText(
                "মোট এন্ট্রি: ${report.totalEntryCount}টি • মোট জমি: ${BengaliFormatters.formatBighaKatha(report.totalKatha)}",
                PAGE_WIDTH - MARGIN_X - 14f,
                y + 24f,
                Paint(valueBoldPaint).apply { textAlign = Paint.Align.RIGHT }
            )
            canvas.drawText(
                "মোট: ${BengaliFormatters.formatTaka(report.grandTotalAmount)} | নগদ: ${BengaliFormatters.formatTaka(report.totalPaidAmount)} | বাকি: ${BengaliFormatters.formatTaka(report.totalDueAmount)}",
                PAGE_WIDTH - MARGIN_X - 14f,
                y + 46f,
                Paint(labelPaint).apply {
                    textAlign = Paint.Align.RIGHT
                    color = Color.parseColor("#C62828")
                    typeface = boldTypeface
                }
            )
            y += 84f

            // Date-wise breakdown
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = Color.parseColor("#8B0000")
                textSize = 12.5f
            }
            val tableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F4F6")
            }
            val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseTypeface
                color = Color.parseColor("#1A1C1E")
                textSize = 10f
            }
            val rowBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = Color.parseColor("#1A1C1E")
                textSize = 10f
            }

            if (report.dayGroups.isEmpty()) {
                canvas.drawText("কোনো জমি চাষের এন্ট্রি পাওয়া যায়নি।", MARGIN_X, y + 16f, rowTextPaint)
                y += 32f
            } else {
                for (group in report.dayGroups) {
                    newPageIfNeeded(68f)

                    // Day Group Banner
                    canvas.drawText(
                        "তারিখ: ${group.date} (${group.entryCount}টি এন্ট্রি • ${BengaliFormatters.formatBighaKatha(group.totalKatha)})",
                        MARGIN_X,
                        y + 14f,
                        sectionPaint
                    )
                    val daySummaryRight = "মোট ${BengaliFormatters.formatTaka(group.totalAmount)} | নগদ ${BengaliFormatters.formatTaka(group.paidAmount)} | বাকি ${BengaliFormatters.formatTaka(group.dueAmount)}"
                    canvas.drawText(
                        daySummaryRight,
                        PAGE_WIDTH - MARGIN_X,
                        y + 14f,
                        Paint(rowBoldPaint).apply {
                            textAlign = Paint.Align.RIGHT
                            color = Color.parseColor("#2E7D32")
                        }
                    )
                    y += 22f

                    // Column headers
                    canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f, tableHeaderBg)
                    val colOwner = MARGIN_X + 8f
                    val colLand = MARGIN_X + 150f
                    val colRate = MARGIN_X + 255f
                    val colTotal = MARGIN_X + 335f
                    val colPaid = MARGIN_X + 415f
                    val colDue = PAGE_WIDTH - MARGIN_X - 8f

                    canvas.drawText("গ্রাহক", colOwner, y + 15f, rowBoldPaint)
                    canvas.drawText("জমি", colLand, y + 15f, rowBoldPaint)
                    canvas.drawText("দর", colRate, y + 15f, rowBoldPaint)
                    canvas.drawText("মোট", colTotal, y + 15f, rowBoldPaint)
                    canvas.drawText("নগদ", colPaid, y + 15f, rowBoldPaint)
                    canvas.drawText("বাকি", colDue, y + 15f, Paint(rowBoldPaint).apply { textAlign = Paint.Align.RIGHT })
                    y += 24f

                    for (entry in group.entries) {
                        newPageIfNeeded(26f)
                        val ownerDisplay = entry.ownerName.take(20)
                        val landDisplay = BengaliFormatters.formatBighaKatha(entry.kathaEquivalent)
                        canvas.drawText(ownerDisplay, colOwner, y + 14f, rowTextPaint)
                        canvas.drawText(landDisplay, colLand, y + 14f, rowTextPaint)
                        canvas.drawText(BengaliFormatters.formatTaka(entry.ratePerBigha), colRate, y + 14f, rowTextPaint)
                        canvas.drawText(BengaliFormatters.formatTaka(entry.totalAmount), colTotal, y + 14f, rowBoldPaint)
                        canvas.drawText(
                            BengaliFormatters.formatTaka(entry.paidAmount),
                            colPaid,
                            y + 14f,
                            Paint(rowTextPaint).apply { color = Color.parseColor("#1B8E3E") }
                        )
                        canvas.drawText(
                            BengaliFormatters.formatTaka(entry.dueAmount),
                            colDue,
                            y + 14f,
                            Paint(rowBoldPaint).apply {
                                textAlign = Paint.Align.RIGHT
                                color = if (entry.dueAmount > 0.0) Color.parseColor("#C62828") else Color.parseColor("#1B8E3E")
                            }
                        )
                        y += 20f
                        canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, borderPaint)
                    }
                    y += 14f
                }
            }

            if (report.fuelEntries.isNotEmpty()) {
                newPageIfNeeded(60f)
                canvas.drawText(
                    "ট্রেড ও তেল এন্ট্রি (${report.fuelEntries.size}টি • মোট ${BengaliFormatters.formatTaka(report.totalTradeOrFuelAmount)})",
                    MARGIN_X,
                    y + 14f,
                    sectionPaint
                )
                y += 24f
                for (fuel in report.fuelEntries.take(15)) {
                    newPageIfNeeded(22f)
                    val desc = buildString {
                        append(fuel.effectiveDate)
                        if (fuel.liters > 0.0) append(" • ${BengaliFormatters.formatDecimal(fuel.liters)} লিটার")
                        if (!fuel.note.isNullOrBlank()) append(" • ${fuel.note}")
                    }
                    canvas.drawText(desc, MARGIN_X + 6f, y + 13f, rowTextPaint)
                    canvas.drawText(
                        BengaliFormatters.formatTaka(fuel.costAmount),
                        PAGE_WIDTH - MARGIN_X - 6f,
                        y + 13f,
                        Paint(rowBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                    )
                    y += 18f
                }
                y += 10f
            }

            // Grand Summary Box
            newPageIfNeeded(96f)
            val totalBoxRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 76f)
            val totalBoxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FDECEA")
            }
            canvas.drawRoundRect(totalBoxRect, 12f, 12f, totalBoxBg)
            canvas.drawRoundRect(totalBoxRect, 12f, 12f, borderPaint)

            val summaryTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = Color.parseColor("#8B0000")
                textSize = 13f
            }
            canvas.drawText("সর্বমোট সারসংক্ষেপ", MARGIN_X + 16f, y + 24f, summaryTitlePaint)
            canvas.drawText(
                "মোট বিল: ${BengaliFormatters.formatTaka(report.grandTotalAmount)}   |   মোট নগদ: ${BengaliFormatters.formatTaka(report.totalPaidAmount)}",
                MARGIN_X + 16f,
                y + 46f,
                valueBoldPaint
            )
            canvas.drawText(
                "মোট বাকি: ${BengaliFormatters.formatTaka(report.totalDueAmount)}",
                MARGIN_X + 16f,
                y + 64f,
                Paint(valueBoldPaint).apply { color = Color.parseColor("#C62828") }
            )

            drawFooter(canvas, baseTypeface, pageNumber)
            pdf.finishPage(page)

            val safeCustomer = (report.customerFilter ?: "all")
                .replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF_-]"), "_")
                .take(20)
            val fileName = "TractorBondhu_${safeCustomer}_${report.invoiceNumber}.pdf"

            val invoicesDir = File(context.cacheDir, "invoices").apply { mkdirs() }
            val cacheFile = File(invoicesDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                pdf.writeTo(out)
            }

            var savedDisplayPath = "Downloads/$fileName"
            var publicUri: Uri? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TractorBondhu")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val insertedUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (insertedUri != null) {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        cacheFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(insertedUri, values, null, null)
                    publicUri = insertedUri
                    savedDisplayPath = "Downloads/TractorBondhu/$fileName"
                }
            }
            pdf.close()

            val providerUri = publicUri ?: FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            GeneratedPdfResult(
                fileUri = providerUri,
                displayPath = savedDisplayPath,
                fileName = fileName
            )
        }
    }

    private fun drawFooter(canvas: Canvas, typeface: Typeface, pageNum: Int) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.parseColor("#757575")
            textSize = 9.5f
        }
        canvas.drawText(
            "ট্রাক্টর বন্ধু ডিজিটাল ক্যাশ মেমো • স্বয়ংক্রিয়ভাবে তৈরি",
            MARGIN_X,
            PAGE_HEIGHT - 22f,
            footerPaint
        )
        canvas.drawText(
            "পৃষ্ঠা $pageNum",
            PAGE_WIDTH - MARGIN_X,
            PAGE_HEIGHT - 22f,
            Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
        )
    }

    fun openPdf(context: Context, uri: Uri) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(viewIntent, "ক্যাশ মেমো PDF খুলুন"))
        }.onFailure {
            sharePdf(context, uri)
        }
    }

    fun sharePdf(context: Context, uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "ক্যাশ মেমো শেয়ার করুন"))
        }
    }
}
