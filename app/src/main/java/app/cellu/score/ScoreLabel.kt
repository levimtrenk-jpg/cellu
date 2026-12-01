package app.cellu.score

import app.cellu.R

fun scoreLabelRes(score: Int): Int = when {
    score >= 80 -> R.string.score_good
    score >= 55 -> R.string.score_ok
    else -> R.string.score_bad
}
