# Gradska Slagalica - City Puzzle App

Mobilna aplikacija koja gamifikuje istraživanje grada kroz interaktivne tačke interesa (POI) i kviz sistem.

## 📱 Funkcionalnosti

### ✅ Implementirano

1. **Firebase Authentication**
   - Registracija i prijava preko Google naloga ili sa email/password
   - Reset lozinke kroz email
   - Automatsko čuvanje stanja prijave

2. **Bottom Navigation Pattern**
   - Mapa - Prikaz svih POI-eva na Google Maps
   - Lista - Svi POI-evi sa pretragom i filterima
   - Dodaj - Kreiranje novih lokacija
   - Rang Lista - Takmičenje sa drugim korisnicima
   - Profil - Korisnički podaci i statistika

3. **Google Maps Integracija**
   - Prikaz trenutne lokacije korisnika
   - Markeri za sve POI-eve
   - Pretraga po nazivu i opisu, filteri: kategorija, autor i udaljenost (100 do 1000m)
   - Lokacije drugih igrača koji su uključili deljenje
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
   - Prvih 20 korisnika po poenima
   - Istaknut trenutni korisnik

7. **Korisnički Profil**
   - Izmena imena, telefona i fotografije
   - Slagalica od fotografija rešenih mesta
   - Statistika korisnika (poeni, dodate lokacije, tačni odgovori)
   - Prekidač za deljenje lokacije sa drugim igračima
   - Brisanje naloga i svih ličnih podataka

8. **Obaveštenja**
   - Kada je nerešen kviz na manje od 100m, dok je aplikacija otvorena

9. **Podaci**
   - Firestore i Storage čuvaju podatke, a poene i odgovore vode Cloud Functions ([docs/BACKEND.md](docs/BACKEND.md))
   - DataStore na telefonu pamti poslednju poziciju i izbor za deljenje lokacije

## 🏗️ Arhitektura

```
app/src/main/java/com/example/cityslagalica/
├── data/            # Firestore, Storage, funkcije i DataStore
├── location/        # GPS praćenje
├── notification/    # Obaveštenja o mestima u blizini
├── ui/              # Navigacija, ekrani, zajednički delovi (components) i tema
├── util/            # Udaljenost, filteri, pravila, fotografije
├── viewmodel/       # AppViewModel
├── worker/          # Periodična provera okoline
└── MainActivity.kt
functions/           # Cloud Functions, prenos podataka i testovi
firestore.rules
storage.rules
docs/
```

## 🚀 Setup

### 1. Kloniraj projekat

```bash
git clone https://github.com/sstjepa/City-Slagalica.git
cd City-Slagalica
```

### 2. Konfiguriši Firebase

1. Idi na [Firebase Console](https://console.firebase.google.com/)
2. Firebase Authentication je već konfigurisan u `google-services.json`
3. Omogući Email/Password i Google authentication u Firebase Console
4. Pusti pravila i funkcije: [docs/BACKEND.md](docs/BACKEND.md)

### 3. Dodaj Google Maps API Key

```bash
cp secrets.properties.example secrets.properties
```

Upiši svoj ključ u `secrets.properties`. Taj fajl se ne komituje. Detalji su u [docs/SECRETS.md](docs/SECRETS.md).

### 4. Sync i Build

U Android Studio:
1. **File → Sync Project with Gradle Files**
2. Sačekaj da se završi sinhronizacija
3. **Build → Rebuild Project**
4. **Run → Run 'app'**

Ili iz terminala:
```bash
./gradlew assembleDebug
```

### 5. Testovi

```bash
./gradlew testDebugUnitTest      # aplikacija
cd functions && npm test         # pravila, funkcije i prenos podataka
```

## 📊 Bodovni Sistem

- **+5 poena** - Dodavanje nove lokacije
- **+10 poena** - Tačan odgovor na kviz pitanje

## 🗺️ Kako Funkcioniše

1. **Registracija/Prijava**
   - Korisnik se registruje preko Google naloga ili sa email-om i lozinkom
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
   - Prvih 20 korisnika po broju poena

## 🔧 Tehnologije

- **Kotlin** - Programski jezik
- **Jetpack Compose** - UI framework
- **Material 3** - Design system
- **Firebase Auth** - Autentikacija
- **Firestore, Storage, Cloud Functions** - Podaci, fotografije i bodovanje
- **Google Maps Compose** - Mapa
- **DataStore** - Preferences storage
- **Coroutines & Flow** - Async programming
- **Navigation Compose** - Bottom navigation
- **Coil** - Image loading
- **Play Services Location** - GPS

## 📝 Moguća Poboljšanja

- 🔄 Obaveštenja o obližnjim mestima i kada je aplikacija zatvorena
- 🔄 Komentari i ocene za POI-eve
- 🔄 Deljenje lokacija sa prijateljima

## 📄 Politike i autorska prava

© 2026 sstjepa. Sva prava zadržana, vidi [LICENSE](LICENSE).

- [Politika privatnosti](app/src/main/assets/legal/politika-privatnosti.md)
- [Uslovi korišćenja](app/src/main/assets/legal/uslovi-koriscenja.md)
- [Pravila zajednice](app/src/main/assets/legal/pravila-zajednice.md)
- [Brisanje naloga i podataka](app/src/main/assets/legal/brisanje-naloga.md)
- [Licence drugih autora](app/src/main/assets/legal/licence.md)

Iste tekstove prikazuje i aplikacija, u profilu. Kad se menjaju podaci koje aplikacija čuva, menja se i politika privatnosti.

## 📞 Kontakt

Projekat za kurs RMAS 2024/25
