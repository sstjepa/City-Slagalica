// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

// Usernames are Firestore document IDs, so "/" and names like "__x__" must be rejected. Same format as functions/rules.js
private val USERNAME = Regex("""[\p{L}\p{N}][\p{L}\p{N}_-]{2,19}""")

fun isValidUsername(username: String): Boolean = USERNAME.matches(username)

// Firebase counts only these as special characters, "+" and "=" for example are not enough
private const val SPECIAL_CHARACTERS = "^$*.[]{}()?\"!@#%&/\\,><':;|_~`-"

/**
 * What the password still needs, empty when it is good enough. Firebase enforces the same rules, so change them together:
 * Firebase Console > Authentication > Settings > Password policy.
 */
fun missingPasswordRules(password: String): List<String> = buildList {
    if (password.length < 8) add("najmanje 8 znakova")
    if (password.none { it in 'A'..'Z' }) add("veliko slovo (A-Z)")
    if (password.none { it in 'a'..'z' }) add("malo slovo (a-z)")
    if (password.none { it in '0'..'9' }) add("broj")
    if (password.none { it in SPECIAL_CHARACTERS }) add("specijalni znak (npr. ! ? @ #)")
}
