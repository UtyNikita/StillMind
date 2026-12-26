package com.stillmind.app.ui.challenge

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stillmind.app.R
import com.stillmind.app.domain.AlternativeCategory
import com.stillmind.app.domain.DurationBucket
import com.stillmind.app.domain.OfflineAlternative
import com.stillmind.app.util.AppLocale

@StringRes
fun presetTitleRes(presetKey: String?): Int? = when (presetKey) {
    "read_5_pages" -> R.string.offline_alt_read_5_pages
    "review_flashcards" -> R.string.offline_alt_review_flashcards
    "quick_stretch" -> R.string.offline_alt_quick_stretch
    "water_and_window" -> R.string.offline_alt_water_and_window
    "chess_puzzles" -> R.string.offline_alt_chess_puzzles
    "short_walk" -> R.string.offline_alt_short_walk
    "write_three_thoughts" -> R.string.offline_alt_write_three_thoughts
    "deep_reading" -> R.string.offline_alt_deep_reading
    "call_someone_close" -> R.string.offline_alt_call_someone_close
    "cook_or_tidy" -> R.string.offline_alt_cook_or_tidy
    else -> null
}

@Composable
fun alternativeTitle(item: OfflineAlternative): String {
    val res = presetTitleRes(item.presetKey)
    return if (res != null) stringResource(res) else item.customTitle
}

fun alternativeTitle(context: Context, item: OfflineAlternative): String {
    val res = presetTitleRes(item.presetKey)
    return if (res != null) AppLocale.wrap(context).getString(res) else item.customTitle
}

@StringRes
fun durationLabelRes(bucket: DurationBucket): Int = when (bucket) {
    DurationBucket.QUICK_5_MIN -> R.string.offline_duration_5
    DurationBucket.MEDIUM_15_MIN -> R.string.offline_duration_15
    DurationBucket.LONG_30_PLUS -> R.string.offline_duration_30
}

@StringRes
fun categoryLabelRes(category: AlternativeCategory): Int = when (category) {
    AlternativeCategory.MIND -> R.string.offline_category_mind
    AlternativeCategory.BODY -> R.string.offline_category_body
    AlternativeCategory.SOCIAL -> R.string.offline_category_social
    AlternativeCategory.CREATIVE -> R.string.offline_category_creative
}
