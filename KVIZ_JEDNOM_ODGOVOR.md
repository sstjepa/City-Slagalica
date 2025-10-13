# Sprečavanje višestrukih odgovora na kviz

## Implementacija sistema koji sprečava da isti korisnik odgovori na isti kviz više puta

### Problem
Korisnici su mogli da odgovaraju na isti kviz više puta i da dobijaju poene svaki put kada tačno odgovore.

### Rešenje
Implementiran je sistem praćenja korisnika koji su tačno odgovorili na svaki kviz.

---

## 1. **PoiEntity.kt** - Dodato polje `answeredBy`

```kotlin
data class PoiEntity(
    // ...existing fields...
    val answeredBy: List<String> = emptyList() // Lista korisnika koji su tačno odgovorili
)
```

**Opis:**
- `answeredBy` je lista username-ova korisnika koji su tačno odgovorili na kviz
- Čuva se u Firestore za svaki POI
- Prazna lista po default-u

---

## 2. **Repository.kt** - Ažurirana `answerQuiz` funkcija

### Promena logike:

```kotlin
suspend fun answerQuiz(firestoreId: String, username: String, answer: String): Boolean {
    return try {
        Log.d(TAG, "Answering quiz for POI: $firestoreId, user: $username")
        val poi = firestore.getPoiById(firestoreId) ?: run {
            Log.e(TAG, "POI not found: $firestoreId")
            return false
        }

        // ✅ NOVA PROVERA: Da li je korisnik već odgovorio?
        if (poi.answeredBy.contains(username)) {
            Log.d(TAG, "User $username has already answered this quiz correctly")
            return false // Ne može ponovo da odgovara
        }

        Log.d(TAG, "POI found: ${poi.title}, correct answer: ${poi.quizAnswer}, user answer: $answer")
        val correct = poi.quizAnswer.trim().equals(answer.trim(), ignoreCase = true)

        if (correct) {
            Log.d(TAG, "Answer is correct! Adding ${poi.scoreValue} points to $username")
            ensureUser(username)
            firestore.addPoints(username, poi.scoreValue)
            
            // ✅ DODAJ KORISNIKA U LISTU: Sačuvaj da je ovaj korisnik tačno odgovorio
            val updatedAnsweredBy = poi.answeredBy + username
            firestore.updatePoi(
                poi.copy(
                    lastInteractionAt = System.currentTimeMillis(),
                    answeredBy = updatedAnsweredBy
                )
            )
        } else {
            Log.d(TAG, "Answer is incorrect")
        }
        correct
    } catch (e: Exception) {
        Log.e(TAG, "Error answering quiz", e)
        false
    }
}
```

**Logika:**
1. **Pre odgovaranja:** Proverava se da li je `username` već u listi `poi.answeredBy`
2. **Ako jeste:** Vraća se `false` i korisnik ne može ponovo da odgovara
3. **Ako nije i odgovor je tačan:**
   - Dodaju se poeni korisniku
   - Username se dodaje u `answeredBy` listu
   - POI se ažurira u Firestore sa novom listom

---

## 3. **MapScreen.kt** - Ažuriran `QuizDialog`

### Dodato praćenje stanja `alreadyAnswered`:

```kotlin
@Composable
fun QuizDialog(
    poi: PoiEntity,
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    var userAnswer by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var alreadyAnswered by remember { mutableStateOf(false) } // ✅ NOVO
    val username by viewModel.username.collectAsState()

    // ✅ PROVERA: Da li je korisnik već odgovorio?
    LaunchedEffect(poi, username) {
        if (username != null) {
            alreadyAnswered = poi.answeredBy.contains(username)
        }
    }

    AlertDialog(
        // ...
        text = {
            Column {
                Text(poi.quizQuestion, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))

                // ✅ PRIKAZ: Ako je već odgovorio
                if (alreadyAnswered && result == null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Već ste tačno odgovorili na ovaj kviz!",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (result == null) {
                    // TextField za unos odgovora
                    OutlinedTextField(...)
                }
            }
        },
        confirmButton = {
            // ✅ DUGME: Sakrij "Potvrdi" ako je već odgovorio
            if (result == null && !alreadyAnswered) {
                Button(onClick = { /* Submit answer */ }) {
                    Text("Potvrdi")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Zatvori")
                }
            }
        },
        dismissButton = {
            // ✅ DUGME: Sakrij "Odustani" ako je već odgovorio
            if (result == null && !alreadyAnswered) {
                TextButton(onClick = onDismiss) {
                    Text("Odustani")
                }
            }
        }
    )
}
```

**UI logika:**
- **Ako je korisnik već odgovorio:** Prikazuje se Card sa porukom "Već ste tačno odgovorili na ovaj kviz!"
- **TextField je sakriven:** Korisnik ne može da unese novi odgovor
- **Dugme "Potvrdi" je sakriveno:** Prikazuje se samo "Zatvori"

---

## Tok rada

### Scenario 1: Prvi put odgovara na kviz

1. Korisnik otvara kviz dialog
2. `alreadyAnswered = false` (nije u `poi.answeredBy` listi)
3. Prikazuje se TextField za unos odgovora
4. Korisnik unese tačan odgovor
5. Klikne "Potvrdi"
6. **U Repository:**
   - Proverava se da nije već odgovorio ✅
   - Dodaju se poeni (+10)
   - Username se dodaje u `poi.answeredBy` listu
   - POI se ažurira u Firestore
7. Prikazuje se poruka: "✓ Tačno! Osvojili ste 10 poena!"

### Scenario 2: Pokušava ponovo da odgovori

1. Korisnik otvara kviz dialog
2. `alreadyAnswered = true` (username je u `poi.answeredBy` listi)
3. **Prikazuje se Card sa ikonom ✓:** "Već ste tačno odgovorili na ovaj kviz!"
4. TextField je sakriven
5. Dugme "Potvrdi" je sakriveno, prikazuje se samo "Zatvori"
6. Korisnik ne može da unese novi odgovor

### Scenario 3: Netačan odgovor

1. Korisnik unese netačan odgovor
2. **U Repository:** Username **NIJE** dodat u `poi.answeredBy`
3. Prikazuje se: "✗ Netačno. Pokušajte ponovo kasnije."
4. Korisnik **MOŽE** pokušati ponovo kasnije (jer nije u listi)

---

## Firebase Firestore struktura

### POI dokument sa `answeredBy` poljem:

```json
{
  "firestoreId": "poi_123",
  "title": "Kalemegdan",
  "quizQuestion": "Kada je izgrađena tvrđava?",
  "quizAnswer": "1717",
  "answeredBy": ["marko123", "ana456", "petar789"],
  // ...ostala polja...
}
```

- `answeredBy` je array string-ova
- Svaki string je username korisnika
- Automatski se ažurira kada korisnik tačno odgovori

---

## Logovi za debugging

Dodati su detaljni logovi u `Repository.answerQuiz()`:

```
D/Repository: Answering quiz for POI: poi_123, user: marko123
D/Repository: User marko123 has already answered this quiz correctly
```

ili

```
D/Repository: Answering quiz for POI: poi_123, user: marko123
D/Repository: POI found: Kalemegdan, correct answer: 1717, user answer: 1717
D/Repository: Answer is correct! Adding 10 points to marko123
```

---

## Testiranje

### Test 1: Prvi put odgovara
1. Otvori kviz za neki POI
2. Unesi tačan odgovor
3. Klikni "Potvrdi"
4. ✅ Trebalo bi da vidiš: "Tačno! Osvojili ste 10 poena!"
5. ✅ Proveri Firestore: `answeredBy` array sadrži tvoj username

### Test 2: Pokušaj ponovo
1. Zatvori i ponovo otvori isti kviz
2. ✅ Trebalo bi da vidiš Card: "Već ste tačno odgovorili na ovaj kviz!"
3. ✅ TextField je sakriven
4. ✅ Dugme "Potvrdi" je sakriveno

### Test 3: Netačan odgovor
1. Otvori kviz gde nisi odgovorio
2. Unesi netačan odgovor
3. ✅ Trebalo bi da vidiš: "Netačno. Pokušajte ponovo kasnije."
4. ✅ Proveri Firestore: `answeredBy` ne sadrži tvoj username
5. ✅ Možeš ponovo da pokušaš

### Test 4: Drugi korisnik
1. Odjavi se i uloguj kao drugi korisnik
2. Otvori isti kviz
3. ✅ Drugi korisnik može da odgovori (nije u `answeredBy` listi)

---

## Prednosti implementacije

✅ **Pravednost:** Svaki korisnik može da osvoji poene samo jednom po kvizu
✅ **Jednostavnost:** Lista username-ova je lako razumljiva i efikasna
✅ **Real-time:** Ažurira se odmah u Firestore, vidljivo svim klijentima
✅ **UX:** Jasna poruka korisniku da je već odgovorio
✅ **Bez dupliranja poena:** Sistem sprečava abuse

---

## Zaključak

✅ Isti korisnik **NE MOŽE** da odgovori na isti kviz više puta nakon tačnog odgovora
✅ Sistem pamti sve korisnike koji su tačno odgovorili u `answeredBy` polju
✅ UI jasno prikazuje korisniku da je već odgovorio
✅ Netačan odgovor **NE BLOKIRA** buduće pokušaje

Sistem je spreman za testiranje! 🎉

