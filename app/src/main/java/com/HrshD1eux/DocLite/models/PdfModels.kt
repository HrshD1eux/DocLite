package com.HrshD1eux.DocLite.models

import androidx.compose.ui.graphics.Color

enum class AnnotationType {
    HIGHLIGHT, UNDERLINE, FREE_DRAW, STICKY_NOTE, SIGNATURE, FORM_FIELD
}

data class DrawingPoint(
    val xRatio: Float,
    val yRatio: Float
) {
    companion object {
        fun serializeList(points: List<DrawingPoint>): String {
            if (points.isEmpty()) return ""
            return points.joinToString(";") { "${it.xRatio},${it.yRatio}" }
        }

        fun deserializeList(data: String): List<DrawingPoint> {
            if (data.isBlank()) return emptyList()
            return data.split(";").mapNotNull { token ->
                val coords = token.split(",")
                if (coords.size == 2) {
                    val x = coords[0].toFloatOrNull()
                    val y = coords[1].toFloatOrNull()
                    if (x != null && y != null) DrawingPoint(x, y) else null
                } else null
            }
        }
    }
}

data class PdfAnnotation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val fileUri: String,
    val pageIndex: Int,
    val type: AnnotationType,
    val colorHex: String = "#FFEB3B",
    val strokeWidthDp: Float = 3f,
    val points: List<DrawingPoint> = emptyList(), // For FREE_DRAW
    val noteText: String = "",                    // For STICKY_NOTE / FORM_FIELD
    val signatureBitmapPath: String? = null,      // For SIGNATURE
    val boundsLeftRatio: Float = 0f,
    val boundsTopRatio: Float = 0f,
    val boundsWidthRatio: Float = 0.2f,
    val boundsHeightRatio: Float = 0.1f,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun getComposeColor(): Color = try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (e: Exception) { Color.Yellow }
}

data class PdfSearchResult(
    val pageIndex: Int,
    val snippet: String,
    val matchIndex: Int
)

data class PdfFormField(
    val id: String,
    val label: String,
    val value: String = "",
    val pageIndex: Int,
    val isRequired: Boolean = false
)

data class PdfNormalizedRect(
    val leftRatio: Float,
    val topRatio: Float,
    val rightRatio: Float,
    val bottomRatio: Float
)

data class PdfTextSelection(
    val pageIndex: Int,
    val anchorCharIndex: Int,
    val endCharIndex: Int,
    val selectedText: String,
    val rects: List<PdfNormalizedRect>
)

data class PdfRenderedTile(
    val pageIndex: Int,
    val leftRatio: Float,
    val topRatio: Float,
    val rightRatio: Float,
    val bottomRatio: Float,
    val effectiveWidthPx: Int,
    val bitmap: android.graphics.Bitmap
)

