package com.example.cityslagalica.util

// Usernames are Firestore document IDs, so "/" and names like "__x__" must be rejected. Same format as functions/rules.js
private val USERNAME = Regex("""[\p{L}\p{N}][\p{L}\p{N}_-]{2,19}""")

fun isValidUsername(username: String): Boolean = USERNAME.matches(username)
