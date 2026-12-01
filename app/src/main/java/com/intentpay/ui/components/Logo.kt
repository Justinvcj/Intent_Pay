package com.intentpay.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val BowlAndStem = "M7 5h15a12 12 0 0 1 0 24h-5v7H7zm10 9v6h5a3 3 0 0 0 0-6z"
private const val StemFoot = "M17 29h5v7h-5z"

/** The IntentPay mark: a P whose stem ends in a lighter foot. Drawn on a 40 by 40 grid. */
@Composable
fun IntentPayMark(color: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val paths = remember {
        Pair(
            PathParser().parsePathString(BowlAndStem).toPath(),
            PathParser().parsePathString(StemFoot).toPath()
        )
    }
    Canvas(modifier = modifier.size(size).semantics { contentDescription = "IntentPay" }) {
        val scale = this.size.minDimension / 40f
        drawContext.transform.scale(scale, scale, androidx.compose.ui.geometry.Offset.Zero)
        drawPath(paths.first as Path, color)
        drawPath(paths.second as Path, color.copy(alpha = 0.35f))
    }
}
