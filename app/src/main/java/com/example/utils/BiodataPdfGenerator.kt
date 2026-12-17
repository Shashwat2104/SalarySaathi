package com.example.utils

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.currentDateIso
import com.example.domain.DocumentBranding
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.screens.legacyBusinessTypes
import java.io.FileOutputStream

/** One filled staff detail: label resource and the text to show. */
typealias ProfileRow = Pair<Int, String>

object BiodataPdfGenerator {

  fun personalRows(employee: Employee): List<ProfileRow> = filled(
    R.string.profile_date_of_birth to employee.dateOfBirth.asDate(),
    R.string.profile_gender to employee.gender,
    R.string.profile_marital_status to employee.maritalStatus,
    R.string.profile_blood_group to employee.bloodGroup,
  )

  fun emergencyRows(employee: Employee): List<ProfileRow> = filled(
    R.string.profile_name to employee.emergencyContactName,
    R.string.profile_relation to employee.emergencyContactRelation,
    R.string.profile_phone to employee.emergencyContactPhone,
  )

  /** Sections of the PDF. Pay, bank and UPI details stay out, because this paper goes to other people. */
  fun sections(employee: Employee): List<Pair<Int, List<ProfileRow>>> = listOf(
    R.string.profile_contact_title to filled(
      R.string.profile_name to employee.name,
      R.string.profile_mobile to employee.mobile,
      R.string.profile_whatsapp to employee.whatsappNumber,
    ),
    R.string.profile_personal_title to personalRows(employee),
    R.string.profile_work_title to filled(
      R.string.profile_staff_id to employee.employeeCode,
      R.string.profile_designation to employee.designation,
      R.string.profile_department to employee.department,
      R.string.profile_branch to employee.branchName,
      R.string.profile_joining_date to employee.joiningDate.asDate(),
      R.string.profile_leaving_date to employee.leavingDate.asDate(),
    ),
    R.string.profile_emergency_title to emergencyRows(employee),
  ).filter { it.second.isNotEmpty() }

  private fun filled(vararg rows: Pair<Int, String?>): List<ProfileRow> =
    rows.mapNotNull { (label, value) -> value?.trim()?.takeIf { it.isNotEmpty() }?.let { label to it } }

  private fun String?.asDate(): String? = this?.takeIf { it.isNotBlank() }?.let(::formatIsoDateForDisplay)

  /** Writes the PDF to the cache folder and returns a Uri that other apps can read. */
  fun generate(context: Context, company: Company, employee: Employee): Uri {
    val indigo = Color.parseColor("#16335B")
    val slate = Color.parseColor("#475569")
    val borderPaint = Paint().apply {
      color = Color.parseColor("#CBD5E1")
      strokeWidth = 1f
    }
    fun text(textColor: Int, size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = textColor
      textSize = size
      if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titlePaint = text(Color.WHITE, 20f, bold = true)
    val subtitlePaint = text(Color.parseColor("#DCE6F7"), 10.5f)
    val sectionPaint = text(indigo, 12f, bold = true)
    val labelPaint = text(slate, 10.5f)
    val valuePaint = text(Color.parseColor("#0F172A"), 10.5f, bold = true)

    val document = PdfDocument()
    try {
      var pageNumber = 1
      var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
      var canvas: Canvas = page.canvas

      val branding = DocumentBranding.forCompany(company)
      canvas.drawRect(0f, 0f, 595f, 108f, Paint().apply { color = indigo })
      var textX = 36f
      branding.logoBase64?.let { b64 ->
        runCatching {
          val bytes = Base64.decode(b64, Base64.DEFAULT)
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()?.let { logo ->
          val w = (logo.width * 64f / logo.height).coerceAtMost(120f)
          canvas.drawBitmap(logo, null, RectF(36f, 22f, 36f + w, 86f), Paint(Paint.FILTER_BITMAP_FLAG))
          textX = 48f + w
        }
      }
      // Ends before the right-hand title, so long business names do not print over it.
      fun headerLine(value: String, y: Float, paint: TextPaint) =
        canvas.drawText(TextUtils.ellipsize(value, paint, 440f - textX, TextUtils.TruncateAt.END).toString(), textX, y, paint)
      headerLine(branding.headerTitle, 40f, titlePaint)
      headerLine(legacyBusinessTypes[company.businessType] ?: company.businessType, 60f, subtitlePaint)
      headerLine(branding.headerSubtitle, 78f, subtitlePaint)
      canvas.drawText(
        context.getString(R.string.profile_biodata_title),
        559f,
        40f,
        TextPaint(titlePaint).apply {
          textSize = 14f
          textAlign = Paint.Align.RIGHT
        },
      )

      fun drawFooter() {
        canvas.drawLine(36f, 788f, 559f, 788f, borderPaint)
        // The default footer says "salary statement", so only the business's own footer prints here.
        val footer = branding.footer.takeIf { it != DocumentBranding.DEFAULT_FOOTER }
          ?: context.getString(R.string.profile_made_on, formatIsoDateForDisplay(currentDateIso()))
        canvas.drawText(TextUtils.ellipsize(footer, labelPaint, 523f, TextUtils.TruncateAt.END).toString(), 36f, 804f, labelPaint)
        canvas.drawText(context.getString(R.string.payslip_generated_with), 36f, 820f, labelPaint)
      }

      var y = 136f
      fun startPageIfFull(needed: Float) {
        if (y + needed <= 776f) return
        drawFooter()
        document.finishPage(page)
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        canvas = page.canvas
        y = 48f
      }

      sections(employee).forEach { (title, rows) ->
        startPageIfFull(60f)
        canvas.drawText(context.getString(title), 36f, y, sectionPaint)
        y += 8f
        canvas.drawLine(36f, y, 559f, y, borderPaint)
        y += 10f
        rows.forEach { (label, value) ->
          val layout = StaticLayout.Builder.obtain(value, 0, value.length, valuePaint, 379).build()
          startPageIfFull(layout.height.toFloat())
          canvas.drawText(context.getString(label), 36f, y - labelPaint.ascent(), labelPaint)
          canvas.save()
          canvas.translate(180f, y)
          layout.draw(canvas)
          canvas.restore()
          y += layout.height + 8f
        }
        y += 18f
      }
      drawFooter()
      document.finishPage(page)

      // Employee codes can repeat, so the ID keeps one person's file from replacing another's.
      val file = freshCacheFile(context, "biodata", "Biodata_${employee.employeeCode}_${employee.id}.pdf")
      FileOutputStream(file).use { document.writeTo(it) }
      return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
      document.close()
    }
  }
}
