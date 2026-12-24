package com.deeper.hirz.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.deeper.hirz.R

/**
 * IBM Plex Sans Arabic, bundled rather than left to the device, so the Arabic
 * reads the same on every phone. SIL Open Font License 1.1 (see LICENSES/).
 */
val HirzFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_light, FontWeight.Light),
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
)
