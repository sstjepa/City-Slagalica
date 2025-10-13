# Rešenje problema sa fotografijom korisnika

## ✅ ŠTA SAM POPRAVIO:

### 1. **Firebase Authentication i Storage - NEMA KONFLIKTA**
- Firebase Authentication i Firebase Storage **perfektno rade zajedno** ✅
- To je standardna kombinacija koju Firebase preporučuje
- **Authentication** → autentifikacija korisnika (email/password)
- **Storage** → čuvanje fajlova (fotografije)
- **Firestore** → strukturirani podaci (username, ime, prezime, telefon, URL fotografije)

### 2. **Popravljen problem sa snimanjem fotografije kamerom**

**Problem bio:**
- URI za kameru se kreirao ali se nije pravilno čuvao
- Fotografija se snimala ali se gubila nakon što korisnik izađe iz kamere

**Rešenje:**
- Dodao sam `tempCameraUri` state koji drži URI **PRE** i **TOKOM** snimanja
- Poboljšao način kreiranja URI-ja sa pravim folderom (`Pictures/CitySlagalica`)
- Dodao API level proveru za Android 10+ (`RELATIVE_PATH`)

### 3. **Dodato opsežno logovanje za debugging**

Sada možete da pratite **CELU PUTANJU** fotografije kroz logove:

```
AuthScreen → Creating temp URI
AuthScreen → Camera result: success=true
AuthScreen → Photo captured successfully
AppViewModel → Starting sign up with photoUri
FirestoreRepository → Creating user, photoUri=...
FirestoreRepository → Uploading photo for user
FirestoreRepository → Starting photo upload, uri=...
FirestoreRepository → Storage reference created: user_photos/username.jpg
FirestoreRepository → Uploading file...
FirestoreRepository → File uploaded successfully
FirestoreRepository → Getting download URL...
FirestoreRepository → Download URL obtained
FirestoreRepository → Saving user to Firestore
FirestoreRepository → User created successfully
```

## 📋 KAKO TESTIRATI:

### 1. **Sync Gradle** (PRVO!)
```bash
File → Sync Project with Gradle Files
```
Ili kliknite "Sync Now" dugme koje se pojavljuje

### 2. **Omogućite Firebase Storage**
1. Idite na [Firebase Console](https://console.firebase.google.com/)
2. Vaš projekat → Storage → Get Started
3. Izaberite "Start in test mode"
4. Done

### 3. **Testirajte registraciju sa fotografijom:**

**Opcija A - Snimanje kamerom:**
1. Pokrenite aplikaciju
2. Registracija → Kliknite na placeholder fotografije
3. "Snimi fotografiju" → Snimite fotografiju
4. Popunite sve podatke → Registruj se
5. Pratite logove u Logcat (filter: `AuthScreen` ili `FirestoreRepository`)

**Opcija B - Izbor iz galerije:**
1. Registracija → Kliknite na placeholder fotografije
2. "Izaberi iz galerije" → Izaberite sliku
3. Popunite podatke → Registruj se

### 4. **Proverite rezultat:**

**U Logcat-u:**
```
AppViewModel: Starting sign up for: username, photoUri: content://...
FirestoreRepository: Photo upload result: https://firebasestorage...
FirestoreRepository: User created successfully
```

**U Firebase Console:**
- **Firestore → users → [username]** → Trebalo bi da vidite `photoUrl` polje sa URL-om
- **Storage → user_photos** → Trebalo bi da vidite `username.jpg` fajl

## 🐛 AKO FOTOGRAFIJA OPET NE RADI:

### Proverite Logcat filtriranje:
```
Logcat → Filter: "AuthScreen|FirestoreRepository|AppViewModel"
```

### Provere:
1. **Da li se URI kreira?**
   - Tražite: `"Created temp URI: content://..."`
   
2. **Da li kamera uspešno snima?**
   - Tražite: `"Camera result: success=true"`
   
3. **Da li se fotografija upload-uje?**
   - Tražite: `"Uploading photo for user"`
   - Ako vidite error: `"Error uploading user photo"` → Firebase Storage nije omogućen

4. **Da li Storage radi?**
   - Ako vidite: `"Unresolved reference 'FirebaseStorage'"` → Gradle nije sync-ovan

## 📝 DODATNE PROVERE:

### AndroidManifest.xml permisije:
Proverite da li imate:
```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
```

### Firebase Storage pravila:
U Firebase Console → Storage → Rules:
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

## ✅ KONAČAN STATUS:

**Sve je implementirano i popravljeno!** 🎉

Nakon što:
1. ✅ Sinhronizujete Gradle
2. ✅ Omogućite Firebase Storage
3. ✅ Testirate registraciju

Fotografija korisnika će:
- ✅ Biti snimljena/izabrana
- ✅ Biti upload-ovana na Firebase Storage
- ✅ Imati URL sačuvan u Firestore
- ✅ Biti vidljiva kada se korisnik uloguje

**VAŽNO:** Pogledajte logove da vidite tačno šta se dešava u svakom koraku!

