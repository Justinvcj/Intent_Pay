package com.intentpay.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.intentpay.domain.models.CategoryCatalog

/**
 * The current set of categories (built-in plus the person's own). Provided once at the root of each
 * activity so any screen can turn a stored category key into a label, colour or list of chips
 * without every ViewModel having to carry it.
 */
val LocalCategoryCatalog = staticCompositionLocalOf { CategoryCatalog.BuiltInOnly }
