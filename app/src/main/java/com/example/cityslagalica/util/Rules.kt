package com.example.cityslagalica.util

// Usernames are Firestore document IDs, so "/" and names like "__x__" must be rejected.
private val USERNAME = Regex("""[\p{L}\p{N}][\p{L}\p{N}_-]{2,19}""")

fun isValidUsername(username: String): Boolean = USERNAME.matches(username)

fun isCorrectAnswer(expected: String, given: String): Boolean =
    expected.trim().equals(given.trim(), ignoreCase = true)
