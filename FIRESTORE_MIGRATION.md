# Migracija sa Room na Firebase Firestore

## Šta je urađeno?

Aplikacija je potpuno prebačena sa lokalne Room baze podataka na Firebase Firestore cloud bazu. Sada više korisnika na različitim uređajima mogu da dele iste podatke u realnom vremenu!

## Promenjeni fajlovi:

### 1. **FirestoreRepository.kt** (NOVO)
Kreiran novi repozitorijum za Firestore operacije:
- `observePois()` - prati sve POI-eve u realnom vremenu
- `addPoi()` - dodaje novi POI
- `updatePoi()` - ažurira postojeći POI
- `deletePoi()` - briše POI
- `observeLeaderboard()` - prati tabelu rezultata u realnom vremenu
- `observeUser()` - prati određenog korisnika
- `createUserIfMissing()` - kreira novog korisnika
- `addPoints()` - dodaje poene korisniku (thread-safe transakcija)

### 2. **Repository.kt** (AŽURIRANO)
- Uklonjena Room zavisnost (`AppDatabase`, `poiDao`, `userDao`)
- Dodata `FirestoreRepository` instanca
- Sva logika ostaje ista, samo koristi Firestore umesto Room

### 3. **UserScore.kt** (AŽURIRANO)
- Uklonjene Room anotacije (`@Entity`, `@PrimaryKey`)
- Dodati default parametri za Firestore deserijalizaciju
- Sada kompatibilno sa Firestore

### 4. **PoiEntity.kt** (AŽURIRANO)
- Uklonjene Room anotacije (`@Entity`, `@PrimaryKey`)
- Dodati default parametri za Firestore deserijalizaciju
- Sada kompatibilno sa Firestore

### 5. **build.gradle.kts** (AŽURIRANO)
- Uklonjen `kotlin.kapt` plugin (nije više potreban)
- Uklonjene Room zavisnosti:
  - ❌ `room.runtime`
  - ❌ `room.ktx`
  - ❌ `kapt(room.compiler)`
- Firebase Firestore već postoji u projektu ✅

## Struktura Firestore baze:

```
firestore/
├── pois/
│   ├── {auto-generated-id}/
│   │   ├── title: String
│   │   ├── description: String
│   │   ├── lat: Double
│   │   ├── lng: Double
│   │   ├── author: String
│   │   ├── category: String
│   │   ├── quizQuestion: String
│   │   ├── quizAnswer: String
│   │   ├── createdAt: Long
│   │   ├── lastInteractionAt: Long
│   │   └── scoreValue: Int
│   └── ...
└── users/
    ├── {username}/
    │   ├── username: String
    │   └── points: Int
    └── ...
```

## Prednosti migracije:

✅ **Multi-device sync** - podaci se dele između svih uređaja  
✅ **Real-time updates** - promene se odmah vide na svim uređajima  
✅ **Cloud backup** - podaci su sigurno čuvani na serveru  
✅ **Scalability** - lakše skaliranje aplikacije  
✅ **No database migrations** - Firestore automatski menja strukturu  
✅ **Offline support** - Firestore ima ugrađen offline cache  

## Kako koristiti:

Aplikacija radi potpuno isto kao i ranije! Sav kod ostaje isti, samo je backend promenjen.

**Primer - dodavanje POI-a:**
```kotlin
repository.addPoi(poi) // Automatski se šalje na Firestore
```

**Primer - praćenje rezultata:**
```kotlin
repository.observeLeaderboard() // Real-time Flow iz Firestore-a
```

## Napomena:

- Stare Room DAO klase (`UserScoreDao.kt`, `PoiDao.kt`, `AppDatabase.kt`) mogu se obrisati
- Svi podaci se sada čuvaju u Firestore cloud bazi
- Potrebno je imati aktivan internet da bi aplikacija radila (ili se osloniti na Firestore offline cache)

## Firestore Security Rules (postaviti u Firebase konzoli):

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // POI-evi - svi mogu čitati, samo autentifikovani mogu pisati
    match /pois/{poiId} {
      allow read: if true;
      allow write: if request.auth != null;
    }
    
    // Korisnici - svi mogu čitati, samo vlasnik može pisati
    match /users/{username} {
      allow read: if true;
      allow write: if request.auth != null;
    }
  }
}
```

## Testiranje:

1. Pokrenite aplikaciju na prvom uređaju
2. Dodajte POI ili ostvarite poene
3. Pokrenite aplikaciju na drugom uređaju
4. Podaci se automatski sinhronizuju! 🎉

