# Rešenje za Notification Probleme

## 🔧 Problemi koji su bili:
1. ❌ Aplikacija nije tražila notification permisiju svaki put
2. ❌ Notifikacije nisu radile kada se približiš objektu

## ✅ Implementovana rešenja:

### 1. **Notification Permission Dialog u MapScreen**
- Dodao sam LaunchedEffect koji proverava da li korisnik ima location permisiju ali nema notification permisiju
- Ako je to slučaj, prikazuje se AlertDialog koji nudi korisniku da odobri notifikacije
- Dialog se prikazuje **svaki put** kada korisnik uđe na MapScreen bez notification permisije

### 2. **Inicijalna Provera Permisije u MainActivity**
- U `onCreate()` dodao sam `NotificationHelper.hasNotificationPermission(this)`
- Ovo postavlja inicijalno stanje notification permisije u ViewModel
- Ako korisnik već ima permisiju, automatski se pokreće proximity checking

### 3. **Real-time Proximity Checks u ViewModelu**
- Nova funkcija `startProximityChecks()` koja se izvršava INSTANT (ne čeka 15 minuta kao WorkManager)
- Koristi `combine(myLocation, allPois)` da prati promene u realnom vremenu
- Svaki put kada se lokacija promeni ili se doda novi POI, proverava distancu
- Ako je POI < 100m daleko, šalje notifikaciju ODMAH

### 4. **Smart Notification Tracking**
- `notifiedPois` set pamti koje POI-eve je već notifikovao
- Hysteresis logika: Briše iz liste tek kada se udaljis > 150m
- Nema spam notifikacija za isti POI

### 5. **Debug Logging**
- U MapScreen dodao sam logging koji ispisuje distancu do svakog POI-a
- U ViewModel dodao sam logging kada se šalju notifikacije
- Možeš pratiti u Logcat sa filterom `MapScreen` i `AppViewModel`

## 📱 Kako testirati:

### A) Testiranje Permission Dialoga:
1. Deinstaliraj aplikaciju (da resetuješ permisije)
2. Instaliraj ponovo
3. Uloguj se
4. Odobri **SAMO** location permisiju (NE odobri notifications)
5. Idi na MapScreen
6. **Trebalo bi da se pojavi AlertDialog** koji traži notification permisiju
7. Klikni "Odobri" → Otvoriće se system permission dialog
8. Odobri notifikacije

### B) Testiranje Instant Notifikacija:
1. Osiguraj da imaš odobrene sve permisije
2. Idi na MapScreen
3. Otvori Logcat i filtriraj po `MapScreen` ili `AppViewModel`
4. U Android Studio Device Location Settings (ili Developer Options):
   - **Mock Location App** → Postavi svoju aplikaciju
   - Ili koristi Extended Controls (... dugme) → Location
5. Unesi koordinate blizu nekog POI-a (< 100m)
6. **Trebalo bi da odmah** vidiš:
   - Logcat: "Checking POI '...' : XXm away"
   - Logcat: "POI '...' is nearby! Sending notification..."
   - **NOTIFIKACIJU na uređaju** 🎉

### C) Debug Komande za Logcat:
```bash
# Filtriraj samo proximity provere
adb logcat -s AppViewModel:D MapScreen:D

# Ili direktno u Android Studio Logcat:
# Filter: package:mine tag:AppViewModel|MapScreen
```

## 🐛 Ako notifikacije i dalje ne rade:

### Proveri sledeće:

1. **Da li aplikacija ima sve permisije?**
   - Settings → Apps → CitySlagalica → Permissions
   - Location: ✓ Allow all the time (ili While using)
   - Notifications: ✓ Allow

2. **Da li je Battery Optimization isključen?**
   - Settings → Apps → CitySlagalica → Battery
   - Battery optimization: Not optimized

3. **Da li radi location tracking?**
   - Otvori Logcat i traži: `"Checking POI"`
   - Ako nema ovih logova, location se ne ažurira

4. **Da li POI postoji u bazi?**
   - Otvori MapScreen i proveri da li se markeri prikazuju
   - Logcat: Traži "POI count: X"

5. **Testiraj manual notifikaciju:**
   Dodaj ovaj kod u MapScreen ispod proximity check LaunchedEffect-a:
   ```kotlin
   // TEST BUTTON
   Button(onClick = {
       NotificationHelper.showPoiProximityNotification(
           context = android.app.LocalContext.current,
           poiTitle = "Test POI",
           distance = 50
       )
   }) {
       Text("Test Notification")
   }
   ```

## 📊 Monitoring:

U Logcat trebaš da vidiš ovako nešto kad radi:
```
D/MapScreen: POI count: 3
D/MapScreen: POI: Kalemegdan at 44.8228, 20.4504
D/MapScreen: Distance to Kalemegdan: 156m
D/AppViewModel: Checking POI 'Kalemegdan': 156m away
D/AppViewModel: Checking POI 'Skadarlija': 45m away
D/AppViewModel: POI 'Skadarlija' is nearby! Sending notification...
```

## ✅ Očekivani rezultat:

- ✅ **Dialog se pojavljuje** kada nema notification permisije
- ✅ **Notifikacije stižu INSTANT** kada se približiš (<100m)
- ✅ **Nema spam notifikacija** - svaki POI se notifikuje samo jednom
- ✅ **Hysteresis radi** - tek nakon 150m se resetu
- ✅ **Real-time tracking** - ne čeka 15 minuta

Rebuild projekat i testiraj! 🚀

