package lu.fisch.canze.classes

import android.annotation.SuppressLint

/**
 * Trims every character up to and including the space, like Java's `String.trim()`: besides
 * whitespace this also strips control characters (e.g. NUL) that some ELM327 clones send, which
 * Kotlin's `trim()` keeps.
 */
@SuppressLint("TrimLambda")
fun String.trimControlChars(): String = trim { it <= ' ' }
