package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.model.ComputedMatch
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object ShareExportHelper {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    fun shareMatchSummaryImage(context: Context, computed: ComputedMatch) {
        val width = 1080
        val height = 1350
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint().apply { color = Color.parseColor("#0E1116") }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardPaint = Paint().apply {
            color = Color.parseColor("#171C24")
            isAntiAlias = true
        }
        canvas.drawRoundRect(60f, 80f, width - 60f, height - 80f, 44f, 44f, cardPaint)

        val accentPaint = Paint().apply {
            color = Color.parseColor("#22C55E")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#F2F5F9")
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val scorePaint = Paint().apply {
            color = Color.parseColor("#F2F5F9")
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#8B95A5")
            textSize = 36f
            isAntiAlias = true
        }

        canvas.drawText("BOX CRICKET MATCH SUMMARY", 110f, 180f, accentPaint)
        canvas.drawText(
            computed.resultText ?: "${computed.match.teamA.name} vs ${computed.match.teamB.name}",
            110f,
            265f,
            titlePaint
        )

        var y = 400f
        computed.inningsList.forEach { inn ->
            canvas.drawText(inn.battingTeam.name, 110f, y, bodyPaint)
            y += 72f
            canvas.drawText(
                "${inn.totalRuns}/${inn.wickets} (${inn.oversDisplay} ov)",
                110f,
                y,
                scorePaint
            )
            y += 96f
        }

        y += 40f
        computed.topBatter?.let { b ->
            canvas.drawText("TOP BATTER", 110f, y, accentPaint)
            y += 56f
            canvas.drawText("${b.name}: ${b.runs} (${b.ballsFaced}) • ${b.fours}x4 ${b.sixes}x6", 110f, y, titlePaint.apply { textSize = 42f })
            y += 96f
        }

        computed.bestBowler?.let { bw ->
            canvas.drawText("BEST BOWLER", 110f, y, accentPaint)
            y += 56f
            canvas.drawText("${bw.name}: ${bw.wickets}-${bw.runsConceded} (${bw.oversDisplay} ov)", 110f, y, titlePaint.apply { textSize = 42f })
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "match_${computed.match.id}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        shareFile(context, file, "image/png", "Share Match Summary")
    }

    fun exportMatchPdf(context: Context, computed: ComputedMatch) {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#166534")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
        }

        var y = 48f
        canvas.drawText("${computed.match.teamA.name} vs ${computed.match.teamB.name}", 40f, y, titlePaint)
        y += 24f
        canvas.drawText(computed.resultText ?: "Match Scorecard", 40f, y, sectionPaint)
        y += 28f

        computed.inningsList.forEach { inn ->
            if (y > 760f) return@forEach
            canvas.drawText(
                "${inn.battingTeam.name}: ${inn.totalRuns}/${inn.wickets} (${inn.oversDisplay} ov) • Extras: ${inn.extras.total}",
                40f,
                y,
                sectionPaint
            )
            y += 18f
            canvas.drawText("Batter                    R   B   4s  6s  SR", 40f, y, textPaint)
            y += 15f
            inn.batterStats.take(8).forEach { b ->
                val line = String.format(
                    "%-22s %3d %3d %3d %3d %5.1f  %s",
                    b.name.take(20), b.runs, b.ballsFaced, b.fours, b.sixes, b.strikeRate, b.dismissalText
                )
                canvas.drawText(line, 40f, y, textPaint)
                y += 14f
            }
            y += 8f
            canvas.drawText("Bowler                    O   R   W   Econ", 40f, y, textPaint)
            y += 15f
            inn.bowlerStats.take(6).forEach { bw ->
                val line = String.format(
                    "%-22s %4s %3d %3d %5.1f",
                    bw.name.take(20), bw.oversDisplay, bw.runsConceded, bw.wickets, bw.economy
                )
                canvas.drawText(line, 40f, y, textPaint)
                y += 14f
            }
            y += 20f
        }

        pdf.finishPage(page)
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "scorecard_${computed.match.id}.pdf")
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        shareFile(context, file, "application/pdf", "Export Scorecard PDF")
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
