package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.EveningState
import com.example.data.model.computeTourForecastStats
import com.example.data.model.getCandidateById
import com.example.data.model.getCandidateCumulativeScore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {

    fun generateAndSharePalmaresPdf(context: Context, state: EveningState): Boolean {
        return try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val bgPaint = Paint().apply { color = Color.rgb(6, 9, 20) }
            canvas.drawRect(0f, 0f, 595f, 125f, bgPaint)

            val titlePaint = Paint().apply {
                color = Color.rgb(212, 175, 55)
                textSize = 24f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText(state.editionTitle.uppercase(Locale.FRANCE), 297.5f, 56f, titlePaint)

            val subtitlePaint = Paint().apply {
                color = Color.rgb(243, 229, 171)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("PALMARÈS OFFICIEL DU JURY FAMILIAL", 297.5f, 88f, subtitlePaint)

            val sectionPaint = Paint().apply {
                color = Color.rgb(20, 20, 30)
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(35, 35, 50)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }
            val boldBodyPaint = Paint().apply {
                color = Color.rgb(20, 20, 30)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            var y = 165f
            canvas.drawText("Le Podium Sacré", 42f, y, sectionPaint)
            y += 26f

            val rankedAll = state.candidates.sortedByDescending { state.getCandidateCumulativeScore(it.id) }
            val podiumTitles = listOf("Miss France", "1ère Dauphine", "2ème Dauphine", "3ème Dauphine", "4ème Dauphine")
            val podiumIds = listOf(
                state.podium.missFrance ?: rankedAll.getOrNull(0)?.id,
                state.podium.dauphine1 ?: rankedAll.getOrNull(1)?.id,
                state.podium.dauphine2 ?: rankedAll.getOrNull(2)?.id,
                state.podium.dauphine3 ?: rankedAll.getOrNull(3)?.id,
                state.podium.dauphine4 ?: rankedAll.getOrNull(4)?.id
            )

            podiumIds.forEachIndexed { idx, id ->
                val c = state.getCandidateById(id) ?: return@forEachIndexed
                val sc = String.format(Locale.FRANCE, "%.1f", state.getCandidateCumulativeScore(c.id))
                val namePart = if (c.name.isNotBlank()) " (${c.name})" else ""
                val paint = if (idx == 0) boldBodyPaint else bodyPaint
                canvas.drawText("${podiumTitles[idx]} : ${c.region}$namePart — $sc pts", 50f, y, paint)
                y += 22f
            }

            y += 22f
            canvas.drawText("Classement Général des Pronostiqueurs (Jury)", 42f, y, sectionPaint)
            y += 26f

            val t1Stats = state.computeTourForecastStats("tour1")
            val t2Stats = state.computeTourForecastStats("tour2")
            val t3Stats = state.computeTourForecastStats("tour3")

            state.voters.forEach { v ->
                if (y > 760f) return@forEach
                val s1 = t1Stats?.results?.firstOrNull { it.voter == v }
                val s2 = t2Stats?.results?.firstOrNull { it.voter == v }
                val s3 = t3Stats?.results?.firstOrNull { it.voter == v }
                val totalPts = (s1?.totalPoints ?: 0) + (s2?.totalPoints ?: 0) + (s3?.totalPoints ?: 0)
                val line = "• $v : $totalPts pts (Top 12 : ${s1?.hitsCount ?: 0}/12 | Top 5 : ${s2?.hitsCount ?: 0}/5 | Finale : ${s3?.exactCount ?: 0}/5)"
                canvas.drawText(line, 50f, y, bodyPaint)
                y += 22f
            }

            val footerPaint = Paint().apply {
                color = Color.rgb(120, 120, 130)
                textSize = 10f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date())
            canvas.drawText("Généré le $dateStr • Soirée Miss France en Famille", 297.5f, 805f, footerPaint)

            doc.finishPage(page)

            val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val safeName = state.editionTitle.ifBlank { "Miss-France" }.replace(Regex("\\s+"), "-")
            val outFile = File(pdfDir, "$safeName-Palmares.pdf")
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Palmarès ${state.editionTitle}")
                putExtra(Intent.EXTRA_TEXT, "Voici le palmarès officiel de notre jury pour ${state.editionTitle} !")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Partager le Bilan PDF"))
            true
        } catch (_: Exception) {
            false
        }
    }
}
