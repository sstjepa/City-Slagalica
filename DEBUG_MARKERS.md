# Debug Guide - POI Markeri Se Ne Pojavljuju

## 🔍 Šta sam popravio:

### 1. **Poboljšano renderovanje markera**
- Zamenio `rememberMarkerState()` sa `MarkerState()` za bolji recomposition
- Dodao `key(poi.firestoreId)` da bi Compose znao kada da recompose markere
- Ovo osigurava da se markeri ažuriraju kada se `allPois` lista promeni

### 2. **Dodato debug logovanje**
```kotlin
LaunchedEffect(allPois.size) {
    Log.d("MapScreen", "POI count: ${allPois.size}")
    allPois.forEach { poi ->
        Log.d("MapScreen", "POI: ${poi.title} at ${poi.lat}, ${poi.lng}")
    }
}
```

## 📊 Kako proveriti šta se dešava:

### Korak 1: Proveri Logcat
Otvori Logcat u Android Studio i filtriraj:
```
tag:MapScreen|FirestoreRepository|Repository
```

**Šta da tražiš:**
- `"POI count: X"` - koliko POI-eva ima
- `"POI: [naziv] at [lat], [lng]"` - koji POI-evi su učitani
- `"POI added: [ID]"` - da li je POI uspešno dodat u Firestore

### Korak 2: Proveri Firestore konzolu
1. Idi na Firebase Console → Firestore Database
2. Otvori `pois` kolekciju
3. Proveri da li postoje dokumenti unutra

### Korak 3: Proveri koordinate
Problem može biti da:
- POI je dodat na potpuno drugoj lokaciji (daleko od tvoje trenutne pozicije)
- Zoom je veliki ali POI je udaljen

## 🐛 Česti problemi i rešenja:

### Problem 1: POI se ne čuva u Firestore
**Simptomi:** U Logcat-u vidiš `"Error adding POI"`

**Rešenje:**
1. Proveri internet konekciju
2. Proveri Firestore Security Rules:
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /pois/{poiId} {
      allow read: if true;
      allow write: if true; // Privremeno za testiranje
    }
  }
}
```

### Problem 2: POI se čuva ali se ne prikazuje
**Simptomi:** U Firebase konzoli vidiš POI, ali ne na mapi

**Mogući uzroci:**
1. **firestoreId je prazan** - proveri u Logcat-u
2. **Koordinate su pogrešne** - proveri lat/lng u Firestore
3. **Compose ne recompose-uje** - trebao sam da popravim sa `key()`

### Problem 3: Firestore listener ne radi
**Simptomi:** Stari POI-evi se vide, novi ne

**Rešenje:**
```kotlin
// U FirestoreRepository.kt, trebalo bi da vidiš:
Log.d(TAG, "Error observing POIs", error)
// Ili
Log.d(TAG, "POI listener removed")
```

### Problem 4: Marker je daleko od tebe
**Simptomi:** Marker je dodat ali ne vidiš ga na ekranu

**Rešenje:**
- Idi na Firestore i proveri `lat` i `lng` vrednosti
- Možda je GPS koordinata bila pogrešna kada si dodao POI
- Proveri da li je zoom dovoljno veliki (trenutno 17f)

## 🧪 Test Procedura:

### Test 1: Ručno dodaj POI u Firestore
1. Idi na Firebase Console → Firestore
2. Klikni na `pois` kolekciju → "Add document"
3. Koristi ove vrednosti:
```
Document ID: test123
Fields:
  - title: "Test POI"
  - description: "Test opis"
  - lat: 44.8125 (tvoja lokacija)
  - lng: 20.4612 (tvoja lokacija)
  - author: "Test"
  - category: "test"
  - quizQuestion: "Test?"
  - quizAnswer: "Test"
  - createdAt: 1700000000000
  - lastInteractionAt: 1700000000000
  - scoreValue: 10
```
4. Osvježi aplikaciju - trebao bi da vidiš marker!

### Test 2: Loguj broj POI-eva
Kada uđeš na mapu, u Logcat-u bi trebalo da vidiš:
```
D/MapScreen: POI count: 1
D/MapScreen: POI: Test POI at 44.8125, 20.4612
```

### Test 3: Dodaj novi POI kroz app
1. Idi na "Dodaj" tab
2. Popuni sve podatke
3. Klikni "Dodaj lokaciju"
4. Prati Logcat:
```
D/Repository: Error adding POI ili
D/FirestoreRepository: POI added: [ID]
```
5. Klikni "U redu" - trebalo bi da te vrati na mapu
6. U Logcat-u bi trebalo da vidiš:
```
D/MapScreen: POI count: 2
```

## 🔧 Dodatni Debug Code

Ako i dalje ne radi, dodaj ovo u `MapScreen.kt` ispod `GoogleMap {`:

```kotlin
// Privremeno - prikaži broj POI-eva na ekranu
Text(
    text = "POI count: ${allPois.size}",
    modifier = Modifier
        .align(Alignment.TopStart)
        .padding(16.dp)
        .background(Color.White)
        .padding(8.dp)
)
```

## 📝 Šta treba da vidiš:

**USPEŠAN SCENARIO:**
1. Dodaš POI → vidiš success dialog
2. Klikneš "U redu" → vratiš se na mapu
3. U Logcat-u vidiš:
   ```
   D/FirestoreRepository: POI added: abc123xyz
   D/MapScreen: POI count: 1
   D/MapScreen: POI: [naziv] at [lat], [lng]
   ```
4. Na mapi vidiš crveni marker!

**PROBLEM SCENARIO:**
1. Dodaš POI → vidiš success dialog
2. Klikneš "U redu" → vratiš se na mapu
3. U Logcat-u vidiš:
   ```
   D/FirestoreRepository: POI added: abc123xyz
   D/MapScreen: POI count: 0  ← PROBLEM!
   ```
4. Markera nema

## 🚀 Sledeći koraci:

1. **Build projekat ponovo** - Sync Gradle
2. **Reinstaliraj app** - potpuno nova instalacija
3. **Proveri Logcat** - prati sve logove
4. **Proveri Firebase Console** - da li POI postoji u bazi
5. **Pošalji Logcat output** - ako ne radi, kopiraj sve iz Logcat-a

---

## ⚡ BRZI FIX - Probaj ovo prvo:

1. **Uninstall app sa uređaja**
2. **Build > Clean Project**
3. **Build > Rebuild Project**
4. **Reinstaliraj app**
5. **Dodaj POI ponovo**

Ovo često rešava probleme sa Compose recomposition-om!

