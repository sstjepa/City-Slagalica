# Stavka 1 - Registracija na sistemu

## Status implementacije: ✅ IMPLEMENTIRANO (sa manjim korakom za dovršavanje)

## Šta je implementirano:

### 1. ✅ Proširena baza podataka
- **UserScoreEntity** model sada sadrži:
  - `username` - Korisničko ime
  - `firstName` - Ime
  - `lastName` - Prezime  
  - `phoneNumber` - Broj telefona
  - `photoUrl` - URL fotografije korisnika na Firebase Storage
  - `points` - Poeni korisnika

### 2. ✅ Potpuno prepravljen AuthenticationScreen
- **Polja za registraciju:**
  - Email
  - Lozinka
  - Korisničko ime
  - Ime i prezime (odvojeni inputi)
  - Broj telefona
  - Fotografija (snimanje kamerom ili izbor iz galerije)

- **Funkcionalnosti fotografije:**
  - Opcija za snimanje fotografije kamerom
  - Opcija za izbor fotografije iz galerije
  - Preview izabrane fotografije
  - Opcija za uklanjanje fotografije

### 3. ✅ Firebase Storage integracija
- Dodato Firebase Storage SDK u `app/build.gradle.kts`
- Kreirana `uploadUserPhoto()` metoda u `FirestoreRepository`
- Fotografija se upload-uje na Firebase Storage u folder `user_photos/`
- URL fotografije se čuva u Firestore dokumentu korisnika

### 4. ✅ Ažuriran signUp proces
- `AppViewModel.signUp()` metoda sada prima sve potrebne parametre
- `Repository.createUser()` metoda kreira korisnika sa svim podacima
- Automatski upload fotografije ako je izabrana
- Validacija svih obaveznih polja

### 5. ✅ Prijavljivanje
- Korisnik mora da se registruje pre korišćenja aplikacije
- Prijava sa email-om i lozinkom
- Reset lozinke preko email-a

## Šta treba da uradite da dovršite implementaciju:

### Korak 1: Sinhronizujte Gradle
1. U Android Studio-u, kliknite na dugme **"Sync Now"** koje bi trebalo da se pojavi na vrhu editora
2. Ili idite na: `File → Sync Project with Gradle Files`
3. Sačekajte da se završi sinhronizacija

**Zašto je ovo potrebno?**
- Dodao sam `implementation("com.google.firebase:firebase-storage-ktx")` u build.gradle.kts
- Ova biblioteka omogućava upload fotografija na Firebase Storage
- Gradle mora da preuzme ovu zavisnost

### Korak 2: Konfigurirajte Firebase Storage
1. Idite na [Firebase Console](https://console.firebase.google.com/)
2. Izaberite vaš projekat
3. U levom meniju kliknite na **"Storage"**
4. Kliknite **"Get Started"**
5. Izaberite **"Start in production mode"** ili **"Start in test mode"**
6. Kliknite **"Done"**

**Napomena:** Ako koristite "test mode", dodajte ova pravila:
```
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /user_photos/{filename} {
      allow read: if true;
      allow write: if request.auth != null;
    }
  }
}
```

### Korak 3: Dodajte permisije u AndroidManifest.xml (ako već nisu)
```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
```

## Kako testirati:

1. Pokrenite aplikaciju
2. Na ekranu za prijavu, kliknite **"Nemate nalog? Registrujte se"**
3. Popunite sva polja:
   - Ime i prezime
   - Korisničko ime (unikalno)
   - Broj telefona
   - Email
   - Lozinka
4. Kliknite na placeholder za fotografiju
5. Izaberite **"Snimi fotografiju"** ili **"Izaberi iz galerije"**
6. Kliknite **"Registruj se"**
7. Proverite Firebase Console:
   - U **Firestore → users** kolekciji bi trebalo da vidite novog korisnika sa svim podacima
   - U **Storage → user_photos** bi trebalo da vidite upload-ovanu fotografiju

## Tehnički detalji:

### Tok registracije:
1. Korisnik popuni formu
2. Klikne "Registruj se"
3. Validacija svih polja
4. Firebase Authentication kreira nalog (email + password)
5. Fotografija se upload-uje na Firebase Storage
6. Korisnik se kreira u Firestore sa svim podacima uključujući URL fotografije
7. Korisnik je automatski prijavljen

### Čuvanje podataka:
- **Firebase Authentication**: Email, lozinka (enkriptovano)
- **Firestore (users kolekcija)**: Svi korisnički podaci
- **Firebase Storage (user_photos folder)**: Fotografije korisnika

## Zaključak:
✅ **SVE FUNKCIONALNOSTI IZ STAVKE 1 SU IMPLEMENTIRANE**

Nakon što sinhronizujete Gradle i konfigurišete Firebase Storage, registracija će u potpunosti raditi sa svim traženim funkcionalnostima.

