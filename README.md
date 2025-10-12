# Gradska Slagalica - City Puzzle App

Mobilna aplikacija koja gamifikuje istraživanje grada kroz interaktivne tačke interesa (POI) i kviz sistem.

## 📱 Funkcionalnosti

### ✅ Implementirano

1. **Firebase Authentication**
   - Registracija korisnika sa email/password
   - Prijava na sistem
   - Reset lozinke kroz email
   - Automatsko čuvanje stanja prijave

2. **Bottom Navigation Pattern**
   - Mapa - Prikaz svih POI-eva na Google Maps
   - Dodaj - Kreiranje novih lokacija
   - Rang Lista - Takmičenje sa drugim korisnicima
   - Profil - Korisnički podaci i statistika

3. **Google Maps Integracija**
   - Prikaz trenutne lokacije korisnika
   - Markeri za sve POI-eve
   - Radius pretraga (1000m)
   - Info kartice za svaku lokaciju

4. **Kviz Sistem**
   - Otključavanje kviza kada korisnik dođe na lokaciju (50m radius)
   - Provera tačnosti odgovora
   - Automatsko dodavanje poena

5. **Dodavanje POI-eva**
   - Dodavanje fotografije
   - Unos naziva, opisa i kategorije
   - Kreiranje kviz pitanja i odgovora
   - Automatsko dodavanje poena (5 poena)

6. **Rang Lista**
   - Prikaz svih korisnika sortirano po poenima
   - Highlighting trenutnog korisnika
   - Medalje za prva tri mesta (🥇🥈🥉)

7. **Korisničk Profil**
   - Statistika korisnika (poeni, broj dodanih lokacija)
   - Odjava sa sistema
   - Pravila korišćenja

8. **Room Database (Lokalno)**
   - POI entiteti sa svim atributima
   - UserScore entiteti za rang listu
   - DAO objekti za CRUD operacije

9. **DataStore**
   - Čuvanje korisničkog imena lokalno

## 🏗️ Arhitektura

```
app/
├── data/
│   ├── AppDatabase.kt          # Room database
│   ├── PoiEntity.kt            # POI model
│   ├── PoiDao.kt               # POI DAO
│   ├── UserScore.kt            # User score model
│   ├── UserScoreDao.kt         # User score DAO
│   ├── Repository.kt           # Data repository
│   └── UserPrefs.kt            # DataStore preferences
├── location/
│   └── LocationTracker.kt      # GPS tracking
├── ui/
│   ├── AppNavHost.kt           # Navigation setup
│   ├── screens/
│   │   ├── AuthenticationScreen.kt  # Login/Register
│   │   ├── MapScreen.kt             # Map with POIs
│   │   ├── AddPoiScreen.kt          # Add new POI
│   │   ├── LeaderboardScreen.kt     # Ranking
│   │   └── ProfileScreen.kt         # User profile
│   └── theme/
│       └── Theme.kt            # Material3 theme
├── util/
│   └── Geo.kt                  # Geo calculations
├── viewmodel/
│   └── AppViewModel.kt         # Main ViewModel
└── MainActivity.kt             # Entry point
```

## 🚀 Setup

### 1. Kloniraj projekat

```bash
cd /Users/sstjepa/AndroidStudioProjects/CitySlagalica
```

### 2. Konfiguriši Firebase

1. Idi na [Firebase Console](https://console.firebase.google.com/)
2. Firebase Authentication je već konfigurisan u `google-services.json`
3. Omogući Email/Password authentication u Firebase Console

### 3. Dodaj Google Maps API Key

Projekat već ima placeholder za API key. Dodaj svoj key na dva načina:

**Opcija A: Environment varijabla (preporučeno)**
```bash
export MAPS_API_KEY="tvoj_api_key_ovde"
./gradlew assembleDebug
```

**Opcija B: Direktno u build.gradle.kts**
Promeni liniju u `app/build.gradle.kts`:
```kotlin
manifestPlaceholders["MAPS_API_KEY"] = "tvoj_api_key_ovde"
```

### 4. Sync i Build

U Android Studio:
1. **File → Sync Project with Gradle Files**
2. Sačekaj da se završi sinhronizacija
3. **Build → Rebuild Project**
4. **Run → Run 'app'**

Ili iz terminala:
```bash
./gradlew clean assembleDebug
```

## 📊 Bodovni Sistem

- **+5 poena** - Dodavanje nove lokacije
- **+10 poena** - Tačan odgovor na kviz pitanje

## 🗺️ Kako Funkcioniše

1. **Registracija/Prijava**
   - Korisnik se registruje sa email-om i lozinkom
   - Bira korisničko ime koje će biti vidljivo na rang listi

2. **Istraživanje Mape**
   - Aplikacija prikazuje sve POI-eve na mapi
   - Korisnik vidi svoju trenutnu lokaciju
   - Klikom na marker dobija informacije o lokaciji

3. **Otključavanje Kviza**
   - Kada korisnik dođe u blizinu (50m) POI-a
   - Može da otvori kviz pitanje
   - Unosi odgovor i osvaja poene za tačan odgovor

4. **Dodavanje Lokacija**
   - Korisnik dodaje novu zanimljivu lokaciju
   - Unosi naziv, opis, kategoriju
   - Dodaje fotografiju (opciono)
   - Kreira kviz pitanje sa tačnim odgovorom
   - Osvaja 5 poena odmah

5. **Rang Lista**
   - Prikaz svih korisnika
   - Sortiranje po broju poena
   - Top 3 korisnika dobijaju medalje

## 🔧 Tehnologije

- **Kotlin** - Programski jezik
- **Jetpack Compose** - UI framework
- **Material 3** - Design system
- **Firebase Auth** - Autentikacija
- **Google Maps Compose** - Mapa
- **Room** - Lokalna baza podataka
- **DataStore** - Preferences storage
- **Coroutines & Flow** - Async programming
- **Navigation Compose** - Bottom navigation
- **Coil** - Image loading
- **Play Services Location** - GPS

## 📝 Napomene

### Trenutno Radi

✅ Kompletna autentikacija (login, register, password reset)
✅ Bottom navigation sa 4 ekrana
✅ Google Maps sa POI markerima
✅ Dodavanje novih lokacija sa fotografijom
✅ Kviz sistem sa provera udaljenosti
✅ Rang lista sa real-time ažuriranjem
✅ Korisnički profil sa statistikom
✅ Room database za lokalne podatke
✅ GPS tracking

### Moguća Poboljšanja

- 🔄 Firebase Firestore sync (trenutno samo lokalno u Room)
- 🔄 Firebase Storage za upload fotografija
- 🔄 Push notifikacije kada korisnik prođe pored POI-a
- 🔄 Filtriranje POI-eva po kategoriji
- 🔄 Pretraga lokacija
- 🔄 Komentari i ocene za POI-eve
- 🔄 Deljenje lokacija sa prijateljima

## 📞 Kontakt

Projekat za kurs RMAS 2024/25

---

**Verzija:** 1.0.0  
**Datum:** Januar 2025

