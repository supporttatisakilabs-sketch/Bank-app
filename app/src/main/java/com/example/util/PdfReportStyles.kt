package com.example.util

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint

internal class PdfReportStyles(typeface: Typeface) {
    val boldTypeface: Typeface = Typeface.create(typeface, Typeface.BOLD)
    val headerTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.WHITE
        textSize = 15.5f
    }
    val headerSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = Color.parseColor("#FFF1C7")
        textSize = 9.5f
    }
    val sectionTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.parseColor("#0B6E4F")
        textSize = 11.5f
    }
    val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = Color.parseColor("#1A1F1D")
        textSize = 10f
    }
    val smallBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = Color.parseColor("#1A1F1D")
        textSize = 8.7f
    }
    val smallBoldBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.parseColor("#074D37")
        textSize = 8.7f
    }
    val warnBody = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.parseColor("#B71C1C")
        textSize = 8.7f
    }
    val tableHeaderText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.WHITE
        textSize = 8.8f
    }
    val kpiLabel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = Color.parseColor("#3E5249")
        textSize = 8f
    }
    val kpiValue = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = boldTypeface
        color = Color.parseColor("#074D37")
        textSize = 10.8f
    }
    val kpiHint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = Color.parseColor("#5C6F66")
        textSize = 7.8f
    }
    val emeraldHeaderPaint = Paint().apply { color = Color.parseColor("#0B6E4F") }
    val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#074D37") }
    val goldAccentLinePaint = Paint().apply {
        color = Color.parseColor("#C99700")
        strokeWidth = 2.5f
    }
    val kpiBoxBgPaint = Paint().apply { color = Color.parseColor("#F4FAF7") }
    val goldBoxBgPaint = Paint().apply { color = Color.parseColor("#FFF8E1") }
    val kpiBorderPaint = Paint().apply {
        color = Color.parseColor("#B8DACB")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    val goldBorderPaint = Paint().apply {
        color = Color.parseColor("#C99700")
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
    }
    val barTrackPaint = Paint().apply { color = Color.parseColor("#E4EFEA") }
    val zebraBgPaint = Paint().apply { color = Color.parseColor("#F8FCFA") }
    val dividerPaint = Paint().apply {
        color = Color.parseColor("#D5E3DC")
        strokeWidth = 0.8f
    }
}
