package com.example.myapplication.util

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

/**
 * Blank is allowed (user picks recipient in email app).
 * Non-blank must match a basic email pattern.
 */
fun isValidEmailOrBlank(email: String): Boolean {
    val trimmed = email.trim()
    return trimmed.isEmpty() || EMAIL_REGEX.matches(trimmed)
}
