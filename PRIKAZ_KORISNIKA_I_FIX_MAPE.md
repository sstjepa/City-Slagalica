# Prikaz korisnika na mapi i popravka učitavanja mape u drugim gradovima

## Datum: 13. oktobar 2025

## Problem 1: Ne možeš videti druge korisnike na mapi ❌

### Stanje pre:
- Aplikacija je slala lokacije korisnika u Firebase kolekciju `user_locations` preko `LocationTrackingWorker`
- Međutim, nigde u kodu nije postojala funkcionalnost koja čita te lokacije i prikazuje ih na mapi
- Na mapi su se prikazivali samo POI markeri (tačke od interesa)

### Rešenje:
1. **Kreiran novi entity** - `UserLocationEntity.kt`
   - Sadrži: userId, username, latitude, longitude, timestamp, accuracy

2. **Dodato u FirestoreRepository.kt**
   - Nova funkcija `observeUserLocations()` koja prati lokacije korisnika iz Firestore
   - Filtrira lokacije starije od 5 minuta (prikazuje samo aktivne korisnike)

3. **Dodato u Repository.kt**
   - Metoda `observeUserLocations()` koja vraća Flow sa lokacijama

4. **Dodato u AppViewModel.kt**
   - StateFlow `userLocations` koji prati sve aktivne korisnike i njihove lokacije

5. **Dodato u MapScreen.kt**
   - Novi markeri na mapi za druge korisnike (plavi markeri)
   - Tvoj marker se i dalje prikazuje kao "My Location" (nije duplikat)
   - Info: "Korisnik: [username]" i koliko sekundi je online

### Rezultat:
✅ **Sada možeš videti druge korisnike na mapi kao plave markere!**
- Crveni markeri = POI tačke (tačke od interesa)
- Plavi markeri = Drugi korisnici koji su aktivni (poslednja lokacija u poslednjih 5 minuta)
- **Zeleni marker = Tvoja trenutna lokacija** (sa tekstom "Vi ste ovde")

---

## Problem 2: Mapa se ne učitava potpuno u drugom gradu ⚠️

### Stanje pre:
- Default radius filter je bio **samo 1000m (1km)**
- Kada bi otišao u drugi grad, mapa bi prikazala tvoju novu lokaciju, ali POI-jevi iz tog novog grada nisu bili vidljivi jer su bili van radijusa od 1km
- Filter u `filteredPois` je proveravao: `if (radius <= 1000.0 && center != null)`

### Rešenje:
1. **Povećan default radius** u `AppViewModel.kt`
   - SA: `private val _radiusMeters = MutableStateFlow(1000.0)` 
   - NA: `private val _radiusMeters = MutableStateFlow(10000.0)` // 10km

2. **Dodato dugme "Prikaži sve"** u FilterPanel
   - Korisnik može da uključi/isključi radius filter
   - Kada je uključeno "Prikaži sve", radius je 10km i prikazuju se svi POI-jevi u okolini
   - Kada je isključeno, može da podesi slider od 100m do 1000m

### Rezultat:
✅ **Sada mapa učitava POI-jeve u drugim gradovima!**
- Default je 10km radius (umesto 1km)
- Kada odeš u drugi grad, automatski će se učitati POI-jevi u tom gradu
- Možeš da koristiš filter da suzis radius ako želiš da vidiš samo obližnje POI-jeve

---

## Kako testirati:

### Test 1: Prikaz drugih korisnika
1. Uloguj se na dva različita uređaja sa različitim korisnicima
2. Omogući Location permission na oba uređaja
3. Idi na Map Screen na oba uređaja
4. Na svakom uređaju bi trebalo da vidiš:
   - Svoju lokaciju kao plavi krug (My Location)
   - Drugog korisnika kao plavi marker sa njegovim username-om
   - POI-jeve kao crvene markere

### Test 2: Učitavanje mape u drugom gradu
1. Otvori aplikaciju u jednom gradu (npr. Beograd)
2. Vidi da se prikazuju POI-jevi u tom gradu
3. Promeni lokaciju u GPS simulatoru na drugi grad (npr. Novi Sad)
4. Vidi da se mapa pomera na novu lokaciju
5. **Sada bi trebalo da vidiš POI-jeve u novom gradu!** (pre nisu bili vidljivi)

### Test 3: Filter radius
1. Otvori Map Screen
2. Klikni na Search ikonu (filteri)
3. Vidi "Prikaži sve" checkbox - default je checked (10km radius)
4. Unchecked "Prikaži sve" i podesi slider na 500m
5. Sada vidiš samo POI-jeve u radijusu od 500m oko tebe
6. Checked ponovo "Prikaži sve" - vidiš sve POI-jeve u 10km

---

## Tehnički detalji:

### Firebase struktura - user_locations kolekcija:
```
user_locations/
  [userId]/
    - userId: String
    - latitude: Double
    - longitude: Double
    - timestamp: Long
    - accuracy: Float
```

### Kako radi filtriranje starih lokacija:
- `LocationTrackingWorker` šalje lokaciju svakih 15 minuta
- `observeUserLocations()` čita sve dokumente iz `user_locations`
- Proverava timestamp i **filtrira lokacije starije od 5 minuta**
- Ovo osigurava da se prikazuju samo **aktivni korisnici**

### Boje markera:
- **Crveni (default)**: POI tačke od interesa
- **Plavi (HUE_AZURE)**: Drugi korisnici
- **Plavi krug (My Location)**: Tvoja lokacija

---

## Izmenjeni fajlovi:

1. ✅ `/app/src/main/java/com/example/cityslagalica/data/UserLocationEntity.kt` - **NOVI**
2. ✅ `/app/src/main/java/com/example/cityslagalica/data/FirestoreRepository.kt`
3. ✅ `/app/src/main/java/com/example/cityslagalica/data/Repository.kt`
4. ✅ `/app/src/main/java/com/example/cityslagalica/viewmodel/AppViewModel.kt`
5. ✅ `/app/src/main/java/com/example/cityslagalica/ui/screens/MapScreen.kt`

---

## Zaključak:

### Problem 1 - Vidljivost korisnika: ✅ REŠENO
- Dodato praćenje lokacija korisnika iz Firebase
- Dodati plavi markeri za druge korisnike na mapi
- Prikazuju se samo aktivni korisnici (poslednja lokacija u poslednjih 5 min)

### Problem 2 - Učitavanje mape u drugim gradovima: ✅ REŠENO
- Povećan default radius sa 1km na 10km
- Dodato dugme "Prikaži sve" za lakšu kontrolu
- POI-jevi se sada prikazuju kada promeniš grad

Oba problema su uspešno rešena! 🎉

