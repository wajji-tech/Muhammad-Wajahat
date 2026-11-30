package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.ProgressReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ProgressReportPdfGenerator {

  fun exportAndShareReport(context: Context, report: ProgressReport): Result<File> {
    return runCatching {
      val pdfFile = generateReportPdfFile(context, report)
      val uri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          pdfFile,
        )
      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, "Formevia Progress Report — ${report.clientName}")
          putExtra(Intent.EXTRA_TEXT, report.summaryText)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser =
        Intent.createChooser(shareIntent, "Share or Save Progress Report PDF").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(chooser)
      pdfFile
    }
  }

  private fun generateReportPdfFile(context: Context, report: ProgressReport): File {
    val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
    val safeId =
      report.id.ifBlank { System.currentTimeMillis().toString() }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    val outFile = File(reportsDir, "formevia_progress_$safeId.pdf")

    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas

    val headerPaint = Paint().apply { color = Color.parseColor("#111827") }
    val accentPaint = Paint().apply { color = Color.parseColor("#84CC16") }
    val cardBgPaint = Paint().apply { color = Color.parseColor("#F3F4F6") }
    val borderPaint =
      Paint().apply {
        color = Color.parseColor("#D1D5DB")
        style = Paint.Style.STROKE
        strokeWidth = 1f
      }
    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subtitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D1D5DB")
        textSize = 11f
      }
    val sectionPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111827")
        textSize = 14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val bodyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#374151")
        textSize = 11.5f
      }
    val metricValuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111827")
        textSize = 18f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val metricLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = 9.5f
      }

    // Header band
    canvas.drawRect(0f, 0f, 595f, 118f, headerPaint)
    canvas.drawRect(0f, 114f, 595f, 118f, accentPaint)
    canvas.drawText("FORMEVIA PERFORMANCE REPORT", 36f, 44f, titlePaint)
    canvas.drawText(report.title.ifBlank { "Client Progress Summary" }, 36f, 68f, subtitlePaint)
    val dateLabel =
      SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .format(report.createdAt?.toDate() ?: Date())
    canvas.drawText(
      "Client: ${report.clientName}   •   Coach: ${report.coachName}   •   Date: $dateLabel",
      36f,
      92f,
      subtitlePaint,
    )

    var y = 148f

    // 4 KPI Boxes
    val kpis =
      listOf(
        "Workouts Logged" to report.workoutsLoggedCount.toString(),
        "Minutes Trained" to "${report.totalMinutesTrained}m",
        "Active Plans" to report.activePlansCount.toString(),
        "Completed Plans" to report.completedPlansCount.toString(),
      )
    val boxWidth = 123f
    val gap = 10f
    kpis.forEachIndexed { idx, (label, value) ->
      val left = 36f + idx * (boxWidth + gap)
      val rect = RectF(left, y, left + boxWidth, y + 66f)
      canvas.drawRoundRect(rect, 10f, 10f, cardBgPaint)
      canvas.drawRoundRect(rect, 10f, 10f, borderPaint)
      canvas.drawText(value, left + 12f, y + 32f, metricValuePaint)
      canvas.drawText(label, left + 12f, y + 52f, metricLabelPaint)
    }

    y += 96f

    // Executive Summary
    canvas.drawText("Executive Summary", 36f, y, sectionPaint)
    y += 18f
    y = drawWrappedText(canvas, report.summaryText, 36f, y, 523f, bodyPaint, 16f)
    y += 18f

    // Coach Recommendation
    if (report.coachRecommendation.isNotBlank()) {
      canvas.drawText("Coach Recommendation & Next Focus", 36f, y, sectionPaint)
      y += 18f
      y = drawWrappedText(canvas, report.coachRecommendation, 36f, y, 523f, bodyPaint, 16f)
      y += 18f
    }

    // Milestone Highlights
    canvas.drawText("Tracked Milestone Highlights", 36f, y, sectionPaint)
    y += 18f
    if (report.milestoneHighlights.isEmpty()) {
      canvas.drawText(
        "No milestone metrics logged yet. Record Strength PR, Weight, Pace, or Volume in Formevia.",
        36f,
        y,
        bodyPaint,
      )
      y += 20f
    } else {
      report.milestoneHighlights.forEach { line ->
        if (y < 780f) {
          y = drawWrappedText(canvas, "• $line", 42f, y, 515f, bodyPaint, 16f)
          y += 4f
        }
      }
    }

    // Footer
    canvas.drawLine(36f, 800f, 559f, 800f, borderPaint)
    canvas.drawText(
      "Generated by Formevia Coaching Studio • Confidential Client Performance Record",
      36f,
      820f,
      metricLabelPaint,
    )

    doc.finishPage(page)
    FileOutputStream(outFile).use { stream -> doc.writeTo(stream) }
    doc.close()
    return outFile
  }

  private fun drawWrappedText(
    canvas: android.graphics.Canvas,
    text: String,
    x: Float,
    startY: Float,
    maxWidth: Float,
    paint: Paint,
    lineHeight: Float,
  ): Float {
    var y = startY
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    var currentLine = StringBuilder()
    for (word in words) {
      val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
      if (paint.measureText(candidate) > maxWidth && currentLine.isNotEmpty()) {
        canvas.drawText(currentLine.toString(), x, y, paint)
        y += lineHeight
        currentLine = StringBuilder(word)
      } else {
        currentLine = StringBuilder(candidate)
      }
    }
    if (currentLine.isNotEmpty()) {
      canvas.drawText(currentLine.toString(), x, y, paint)
      y += lineHeight
    }
    return y
  }
}
