package com.lyldz.yekun.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material-style 24dp vector icons (avoids pulling material-icons-extended).
 */
object YekunIcons {

    val Wallet: ImageVector by lazy {
        ImageVector.Builder(
            name = "Wallet",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 7.5f)
                curveTo(3.5f, 5.84f, 4.84f, 4.5f, 6.5f, 4.5f)
                lineTo(17.5f, 4.5f)
                curveTo(19.16f, 4.5f, 20.5f, 5.84f, 20.5f, 7.5f)
                lineTo(20.5f, 16.5f)
                curveTo(20.5f, 18.16f, 19.16f, 19.5f, 17.5f, 19.5f)
                lineTo(6.5f, 19.5f)
                curveTo(4.84f, 19.5f, 3.5f, 18.16f, 3.5f, 16.5f)
                close()
                moveTo(20.5f, 10.2f)
                lineTo(15.5f, 10.2f)
                curveTo(14.4f, 10.2f, 13.5f, 11.0f, 13.5f, 12.0f)
                curveTo(13.5f, 13.0f, 14.4f, 13.8f, 15.5f, 13.8f)
                lineTo(20.5f, 13.8f)
            }
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.6f, 12f)
                moveToRelative(-1f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, 2f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, -2f, 0f)
            }
        }.build()
    }

    val Backspace: ImageVector by lazy {
        ImageVector.Builder(
            name = "Backspace",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 6f)
                lineTo(9.2f, 6f)
                curveTo(8.5f, 6f, 7.85f, 6.35f, 7.45f, 6.9f)
                lineTo(3.5f, 12f)
                lineTo(7.45f, 17.1f)
                curveTo(7.85f, 17.65f, 8.5f, 18f, 9.2f, 18f)
                lineTo(20f, 18f)
                curveTo(21.1f, 18f, 22f, 17.1f, 22f, 16f)
                lineTo(22f, 8f)
                curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
                close()
                moveTo(16.5f, 9.5f)
                lineTo(11.5f, 14.5f)
                moveTo(11.5f, 9.5f)
                lineTo(16.5f, 14.5f)
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder(
            name = "Download",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                lineTo(12f, 14.5f)
                moveTo(7.5f, 10.5f)
                lineTo(12f, 15f)
                lineTo(16.5f, 10.5f)
                moveTo(5f, 19f)
                lineTo(19f, 19f)
            }
        }.build()
    }

    val Upload: ImageVector by lazy {
        ImageVector.Builder(
            name = "Upload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 15f)
                lineTo(12f, 4.5f)
                moveTo(7.5f, 8.5f)
                lineTo(12f, 4f)
                lineTo(16.5f, 8.5f)
                moveTo(5f, 19f)
                lineTo(19f, 19f)
            }
        }.build()
    }

    val Sparkle: ImageVector by lazy {
        ImageVector.Builder(
            name = "Sparkle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(13.9f, 9.1f)
                lineTo(20f, 11f)
                lineTo(13.9f, 12.9f)
                lineTo(12f, 19f)
                lineTo(10.1f, 12.9f)
                lineTo(4f, 11f)
                lineTo(10.1f, 9.1f)
                close()
            }
        }.build()
    }

    val Summary: ImageVector by lazy {
        ImageVector.Builder(
            name = "Summary",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 4f)
                lineTo(18f, 4f)
                curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f)
                lineTo(20f, 18f)
                curveTo(20f, 19.1f, 19.1f, 20f, 18f, 20f)
                lineTo(6f, 20f)
                curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f)
                lineTo(4f, 6f)
                curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f)
                close()
                moveTo(8f, 9f)
                lineTo(16f, 9f)
                moveTo(8f, 13f)
                lineTo(16f, 13f)
                moveTo(8f, 17f)
                lineTo(12.5f, 17f)
            }
        }.build()
    }

    val Chart: ImageVector by lazy {
        ImageVector.Builder(
            name = "Chart",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 19f)
                lineTo(20f, 19f)
                moveTo(7f, 15f)
                lineTo(7f, 11f)
                moveTo(12f, 15f)
                lineTo(12f, 6f)
                moveTo(17f, 15f)
                lineTo(17f, 9f)
            }
        }.build()
    }

    val Calendar: ImageVector by lazy {
        ImageVector.Builder(
            name = "Calendar",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6.5f)
                curveTo(4f, 5.67f, 4.67f, 5f, 5.5f, 5f)
                lineTo(18.5f, 5f)
                curveTo(19.33f, 5f, 20f, 5.67f, 20f, 6.5f)
                lineTo(20f, 18.5f)
                curveTo(20f, 19.33f, 19.33f, 20f, 18.5f, 20f)
                lineTo(5.5f, 20f)
                curveTo(4.67f, 20f, 4f, 19.33f, 4f, 18.5f)
                close()
                moveTo(8f, 3f)
                lineTo(8f, 6.5f)
                moveTo(16f, 3f)
                lineTo(16f, 6.5f)
                moveTo(4f, 10f)
                lineTo(20f, 10f)
            }
        }.build()
    }

    val Exchange: ImageVector by lazy {
        ImageVector.Builder(
            name = "Exchange",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f)
                lineTo(19f, 8f)
                moveTo(15.5f, 4.5f)
                lineTo(19f, 8f)
                lineTo(15.5f, 11.5f)
                moveTo(20f, 16f)
                lineTo(5f, 16f)
                moveTo(8.5f, 12.5f)
                lineTo(5f, 16f)
                lineTo(8.5f, 19.5f)
            }
        }.build()
    }
}
