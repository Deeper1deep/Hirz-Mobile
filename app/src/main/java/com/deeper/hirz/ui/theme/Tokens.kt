package com.deeper.hirz.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** The spacing grid: everything sits on multiples of four. */
object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Three corners and no more: cards, the things inside them, and pills. */
object Corner {
    val card = RoundedCornerShape(24.dp)
    val tile = RoundedCornerShape(14.dp)
    val pill = CircleShape
}
