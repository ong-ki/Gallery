package com.example.gallery.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Outline "photo with pencil" glyph used by the select/edit button (matches the design). */
val SelectEditIcon: ImageVector by lazy {
    ImageVector.Builder("SelectEdit", 24.dp, 24.dp, 24f, 24f).apply {
        val stroke = SolidColor(Color.Black)
        // Photo frame, open at the top-right where the pencil sits.
        path(stroke = stroke, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 4f)
            horizontalLineTo(6f)
            arcTo(2f, 2f, 0f, false, false, 4f, 6f)
            verticalLineTo(18f)
            arcTo(2f, 2f, 0f, false, false, 6f, 20f)
            horizontalLineTo(18f)
            arcTo(2f, 2f, 0f, false, false, 20f, 18f)
            verticalLineTo(13f)
        }
        // Landscape.
        path(stroke = stroke, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(7f, 17f)
            lineTo(10f, 13.5f)
            lineTo(12.2f, 15.8f)
            lineTo(13.8f, 14.2f)
            lineTo(16.5f, 17f)
        }
        // Pencil.
        path(stroke = stroke, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(18.2f, 3.3f)
            lineTo(20.7f, 5.8f)
            lineTo(14.2f, 12.3f)
            lineTo(11.2f, 12.8f)
            lineTo(11.7f, 9.8f)
            close()
        }
    }.build()
}
