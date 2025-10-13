# Firebase Storage Rules - Uputstvo za postavljanje

## Problem
Firebase Storage odbija upload slika jer nije konfigurisano ko ima pravo da upload-uje fajlove.

## Rešenje

### 1. Kopiraj Storage Rules u Firebase Console

1. Otvori [Firebase Console](https://console.firebase.google.com/)
2. Izaberi svoj projekat (`CitySlagalica`)
3. Idi na **Storage** u levom meniju
4. Klikni na tab **Rules**
5. **Obriši sve** što piše u editoru
6. **Kopiraj i nalepi** sledeći kod:

```
rules_version = '2';

service firebase.storage {
  match /b/{bucket}/o {
    
    // Pravila za korisničke fotografije
    match /user_photos/{username}.jpg {
      // Dozvoli čitanje svima (za prikaz profilnih slika)
      allow read: if true;
      
      // Dozvoli pisanje samo autentifikovanim korisnicima
      allow write: if request.auth != null 
                   && request.auth.token.name == username;
    }
    
    // Pravila za POI slike
    match /poi_images/{imageId} {
      // Dozvoli čitanje svima (za prikaz slika na mapi i u listi)
      allow read: if true;
      
      // Dozvoli pisanje samo autentifikovanim korisnicima
      allow write: if request.auth != null;
      
      // Dodatna validacija: ograniči veličinu fajla na 5MB
      allow create: if request.auth != null 
                    && request.resource.size < 5 * 1024 * 1024
                    && request.resource.contentType.matches('image/.*');
    }
    
    // Blokiraj sve ostalo
    match /{allPaths=**} {
      allow read, write: if false;
    }
  }
}
```

7. Klikni **Publish** (plavo dugme gore desno)

### 2. Šta ova pravila rade?

#### Korisničke fotografije (`user_photos/{username}.jpg`)
- ✅ **Čitanje**: Svi mogu da vide profilne slike
- ✅ **Pisanje**: Samo vlasnik profila može da upload-uje svoju sliku
- 🔒 **Sigurnost**: Korisnik ne može da promeni tuđu profilnu sliku

#### POI slike (`poi_images/{imageId}`)
- ✅ **Čitanje**: Svi mogu da vide slike POI-eva
- ✅ **Pisanje**: Samo autentifikovani korisnici mogu da upload-uju
- 📏 **Ograničenja**: 
  - Maksimalna veličina fajla: **5MB**
  - Dozvoljeni tipovi: Samo slike (`image/*`)

#### Sve ostalo
- 🚫 **Blokirano**: Pristup svim ostalim putanjama je zabranjen

### 3. Kako proveriti da li radi?

1. Pokreni aplikaciju
2. Dodaj novi POI sa fotografijom (kamera ili galerija)
3. Proveri Logcat za poruke:
   ```
   D/FirestoreRepository: === STARTING POI IMAGE UPLOAD ===
   D/FirestoreRepository: Image URI: content://...
   D/FirestoreRepository: Upload progress: 25%
   D/FirestoreRepository: Upload progress: 50%
   D/FirestoreRepository: Upload progress: 100%
   D/FirestoreRepository: Image uploaded successfully!
   D/FirestoreRepository: Download URL obtained: https://...
   D/FirestoreRepository: === POI IMAGE UPLOAD COMPLETED SUCCESSFULLY ===
   ```

### 4. Ako i dalje ne radi - proveri:

#### Logcat greške:
```bash
# Filter samo za Storage greške
adb logcat | grep -i storage
```

#### Moguće greške:

**Error: Permission denied**
- Problem: Storage pravila nisu primenjena
- Rešenje: Ponovo objavi pravila u Firebase Console

**Error: User not authenticated**
- Problem: Korisnik nije ulogovan
- Rešenje: Proveri da li je korisnik ulogovan pre upload-a

**Error: File too large**
- Problem: Slika je veća od 5MB
- Rešenje: Aplikacija bi trebalo da kompresuje sliku ili povećaj limit u pravilima

**Error: Invalid content type**
- Problem: Pokušavaš da upload-uješ ne-sliku
- Rešenje: Proveri da li je izabrani fajl zaista slika

### 5. Alternativna pravila (SAMO ZA DEVELOPMENT)

Ako hoćeš da testiraš bez autentifikacije (NESIGURNO, samo za development):

```
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /{allPaths=**} {
      allow read, write: if true;
    }
  }
}
```

⚠️ **UPOZORENJE**: Ovo dozvoljava svima da upload-uju i brišu fajlove! 
Koristi SAMO za testiranje, a zatim vrati sigurna pravila!

### 6. Firebase Storage Dashboard

Možeš videti upload-ovane fajlove u Firebase Console:
1. Storage > Files
2. Videćeš folder strukture:
   - `/user_photos/` - Profilne slike korisnika
   - `/poi_images/` - Slike POI-eva

### 7. Brisanje test fajlova

Ako hoćeš da obrišeš test slike:
1. Idi u Firebase Console > Storage > Files
2. Klikni na folder (`user_photos` ili `poi_images`)
3. Izaberi fajl i klikni na tri tačke > Delete

## Zaključak

Nakon što postaviš ova pravila u Firebase Console, upload slika će raditi i za kameru i za galeriju!

