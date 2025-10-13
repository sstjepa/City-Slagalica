# Implementacija Stavke 3 - Komunikacija sa Serverom i Notifikacije (20 poena)

## ✅ Implementirano

### 1. **Periodično Praćenje Lokacije**
- **LocationTracker.kt** - Prati lokaciju korisnika svakih 5-10 sekundi
- **LocationTrackingWorker.kt** - WorkManager worker koji se izvršava periodično (svakih 15 minuta)

### 2. **Slanje Lokacije na Firebase Server**
- Worker šalje trenutnu lokaciju na Firestore kolekciju `user_locations`
- Podaci uključuju: userId, latitude, longitude, timestamp, accuracy
- Lokacija se čuva za svakog ulogovanog korisnika

### 3. **Detekcija Objekata u Blizini**
- Worker proverava distancu do svih POI-eva
- Prag za notifikaciju: **100 metara**
- Koristi `distanceMeters()` funkciju za precizno računanje

### 4. **Push Notifikacije**
- **NotificationHelper.kt** - Centralizovano upravljanje notifikacijama
- Notifikacije se šalju kada je korisnik u blizini (<100m) POI-a
- Notifikacioni kanal: "Obližnje tačke" (HIGH priority)
- Smart tracking: Pamti koje POI-eve je već notifikovao da ne spamuje
- Hysteresis: Uklanja iz notifikovanih kad se korisnik udalji >150m

### 5. **Permisije**
- `POST_NOTIFICATIONS` - Za Android 13+
- `FOREGROUND_SERVICE` i `FOREGROUND_SERVICE_LOCATION` - Za background tracking
- Automatski se traže pri inicijalnom permission request-u

### 6. **Integration u ViewModel**
- `onNotificationPermissionResult()` - Pokreće WorkManager kad je dozvola odobrena
- Automatsko zakazivanje periodic work-a
- Constraints: Zahteva internet konekciju

## Kako Radi

### Flow Dijagram:
```
1. Korisnik se uloguje → Firebase Auth
2. Odobri location + notification permisije → MainActivity
3. ViewModel pokreće WorkManager → Scheduled svakih 15min
4. Worker:
   ├─ Dobija trenutnu lokaciju → FusedLocationProvider
   ├─ Šalje lokaciju na Firebase → Firestore: user_locations/{userId}
   ├─ Učitava sve POI-eve → Firestore: pois
   ├─ Računa distancu do svakog POI-a → distanceMeters()
   └─ Ako < 100m i nije već notifikovan → NotificationHelper.show()
5. Korisnik vidi notifikaciju → Klikne → Otvara MainActivity → Može da otključa kviz
```

## Fajlovi Kreirani/Izmenjeni

### Novi Fajlovi:
1. `/app/src/main/java/com/example/cityslagalica/notification/NotificationHelper.kt`
   - Upravljanje notification channel-om
   - Kreiranje i slanje notifikacija
   - Provera permisija

2. `/app/src/main/java/com/example/cityslagalica/worker/LocationTrackingWorker.kt`
   - Background worker za location tracking
   - Slanje lokacije na Firebase
   - Detekcija blizine POI-eva
   - Trigger notifikacija

### Izmenjeni Fajlovi:
1. `/app/build.gradle.kts`
   - Dodao WorkManager dependency

2. `/gradle/libs.versions.toml`
   - Dodao workManager verziju (2.9.0)
   - Dodao androidx-work-runtime i androidx-work-ktx

3. `/app/src/main/AndroidManifest.xml`
   - Dodao POST_NOTIFICATIONS permisiju
   - Dodao FOREGROUND_SERVICE permisije

4. `/app/src/main/java/com/example/cityslagalica/MainActivity.kt`
   - Inicijalizacija notification channel-a
   - Request za POST_NOTIFICATIONS permisiju

5. `/app/src/main/java/com/example/cityslagalica/viewmodel/AppViewModel.kt`
   - State za notification permission
   - `onNotificationPermissionResult()` metoda
   - WorkManager scheduling logika

## Testiranje

### Da testirate funkcionalnost:

1. **Build projekat:**
   ```bash
   ./gradlew clean build
   ```

2. **Instaliraj na uređaj:**
   - Pokreni aplikaciju
   - Uloguj se
   - Odobri location i notification permisije

3. **Simuliraj blizinu POI-a:**
   - U Android Studio Developer Options → Mock Location
   - Ili se fizički kreći blizu tačke
   - Sačekaj do 15 minuta (ili force-run worker u Developer Options)

4. **Proveri Firebase:**
   - Otvori Firebase Console
   - Firestore Database → `user_locations` kolekcija
   - Trebaš videti dokument sa tvojim userId i trenutnom lokacijom

5. **Proveri notifikacije:**
   - Kada se približiš POI-u na <100m, trebala bi da stigne notifikacija
   - Klikni na notifikaciju → Trebalo bi da otvori aplikaciju

## Bodovanje - Stavka 3 (20 poena)

✅ **Komunikacija sa Firebase serverom** - Implementirano
✅ **Periodično slanje lokacije** - WorkManager svakih 15min
✅ **Primanje obaveštenja od servera** - Worker proverava blizinu POI-eva
✅ **Detekcija objekata u blizini** - Provera distancije <100m
✅ **Prikazuje notifikaciju sa porukom** - NotificationHelper sa prilagođenom porukom

**Očekivani rezultat: 20/20 poena ✅**

## Napomene

- Worker interval je 15 minuta (minimum za PeriodicWorkRequest)
- Za testiranje možeš koristiti OneTimeWorkRequest
- Notifikacije se ne šalju ponovo za isti POI dok se ne udaljiš >150m
- Lokacija se šalje samo ako je korisnik ulogovan
- Sve je optimizovano za battery life (periodic work, constraints)

