# DEBUG: Problem sa Upload-om Fotografije na Firebase Storage

## ŠTA SAM URADIO:

### 1. Dodao DETALJNO LOGOVANJE u `uploadUserPhoto` metodu:

Sada ćete videti **svaki korak** upload procesa u Logcat-u:

```
=== STARTING PHOTO UPLOAD ===
Username: [username]
Photo URI: [uri]
URI scheme: content
URI path: [path]
Firebase Storage is initialized
Storage reference created: user_photos/username.jpg
Storage bucket: [bucket name]
Starting file upload...
Upload progress: 25%
Upload progress: 50%
Upload progress: 75%
Upload progress: 100%
File uploaded successfully!
Getting download URL...
Download URL obtained: [url]
=== PHOTO UPLOAD COMPLETED SUCCESSFULLY ===
```

### 2. Dodao DETALJNO ERROR LOGOVANJE:

Ako upload ne uspe, videćete **TAČAN RAZLOG**:

**Firebase Storage Exception:**
```
=== FIREBASE STORAGE EXCEPTION ===
Error code: [kod greške]
HTTP result code: [HTTP status]
Error message: [poruka]
```

**Ostale greške:**
```
=== GENERAL EXCEPTION DURING UPLOAD ===
Exception type: [tip greške]
Error message: [poruka]
Stack trace: [detaljan trace]
```

---

## KAKO TESTIRATI I NAĆI PROBLEM:

### Korak 1: Pokrenite aplikaciju i testirajte registraciju

1. Otvorite **Logcat** u Android Studio-u
2. Postavite filter na: `FirestoreRepository`
3. Registrujte se sa fotografijom
4. Pratite logove

### Korak 2: Analizirajte logove

#### ✅ Ako vidite:
```
=== STARTING PHOTO UPLOAD ===
Firebase Storage is initialized
Storage reference created: user_photos/username.jpg
Starting file upload...
Upload progress: 100%
=== PHOTO UPLOAD COMPLETED SUCCESSFULLY ===
```
**REZULTAT:** Upload radi! Problem je negde drugde.

#### ❌ Ako vidite:
```
=== FIREBASE STORAGE EXCEPTION ===
Error code: ERROR_NOT_AUTHORIZED
HTTP result code: 403
```
**PROBLEM:** Firebase Storage nije omogućen ili nisu podešena pravila.

**REŠENJE:**
1. Idite na [Firebase Console](https://console.firebase.google.com/)
2. Vaš projekat → **Storage** → **Get Started**
3. Ako je Storage već omogućen, idite na **Rules** tab
4. Zamenite pravila sa:

```javascript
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

5. Kliknite **Publish**

#### ❌ Ako vidite:
```
Error code: ERROR_OBJECT_NOT_FOUND
```
**PROBLEM:** Folder ne postoji ili putanja nije ispravna.

**REŠENJE:** Firebase Storage automatski kreira foldere, ali proverite pravila.

#### ❌ Ako vidite:
```
URI scheme: null
URI path: null
```
**PROBLEM:** Fotografija nije pravilno snimljena ili izabrana.

**REŠENJE:** Problem je u `AuthenticationScreen.kt` - URI nije pravilno kreiran.

#### ❌ Ako uopšte NE VIDITE:
```
=== STARTING PHOTO UPLOAD ===
```
**PROBLEM:** Metoda `uploadUserPhoto` se uopšte ne poziva!

**UZROK:** `photoUri` je `null` kada stigne do `createUser` ili `updateUserProfile`.

**REŠENJE:** Proverite logove u `AuthScreen` i `AppViewModel`:
```
AuthScreen: Photo captured successfully: [uri]
AppViewModel: Starting sign up with photoUri: [uri]
FirestoreRepository: Creating user, photoUri=[uri]
FirestoreRepository: Uploading photo for user
```

---

## NAJČEŠĆI PROBLEMI I REŠENJA:

### Problem 1: Firebase Storage nije omogućen
**Simptom:** Error code: ERROR_NOT_AUTHORIZED
**Rešenje:** Omogućite Storage u Firebase Console

### Problem 2: Storage pravila blokiraju upload
**Simptom:** HTTP result code: 403
**Rešenje:** Ažurirajte Storage rules (videti gore)

### Problem 3: photoUri je null
**Simptom:** Log kaže "No photo provided for user"
**Rešenje:** Proverite `AuthenticationScreen` - fotografija se gubi između snimanja i registracije

### Problem 4: Kamera ne snima fotografiju pravilno
**Simptom:** Camera result: success=false
**Rešenje:** Dodajte CAMERA permisiju u AndroidManifest.xml

### Problem 5: Fotografija je prevelika
**Simptom:** Upload se zaustavlja na nekim procentima
**Rešenje:** Kompresirajte fotografiju pre upload-a

---

## DODATNE PROVERE:

### 1. Proverite da li je Gradle sync prošao:
```
File → Sync Project with Gradle Files
```

### 2. Proverite da li je Firebase Storage SDK dodat:
U `app/build.gradle.kts` treba da postoji:
```kotlin
implementation("com.google.firebase:firebase-storage-ktx")
```

### 3. Proverite internet permisiju:
U `AndroidManifest.xml`:
```xml
<uses-permission android:name="android.permission.INTERNET" />
```

### 4. Proverite da li je Firebase inicijalizovan:
U `google-services.json` treba da postoji `storage_bucket` vrednost.

---

## ŠTA DA URADITE SADA:

1. **Pokrenite aplikaciju**
2. **Otvorite Logcat** i postavite filter na `FirestoreRepository`
3. **Testirajte registraciju** sa fotografijom
4. **Kopirajte SVE logove** koji počinju sa `FirestoreRepository`
5. **Pošaljite mi logove** i ja ću vam reći tačno šta je problem

---

## BRZI TEST:

Umesto kompletne registracije, možete testirati samo upload:

```kotlin
// U MainActivity.kt onCreate() dodajte:
viewModel.getUserData("testuser") { userData ->
    if (userData != null) {
        Log.d("TEST", "User photo URL: ${userData.photoUrl}")
    }
}
```

Ovo će vam pokazati da li se URL fotografije čuva u Firestore-u.

---

## OČEKIVANI LOGOVI (uspešan upload):

```
FirestoreRepository: Creating user: testuser, photoUri=content://...
FirestoreRepository: Uploading photo for user: testuser
FirestoreRepository: === STARTING PHOTO UPLOAD ===
FirestoreRepository: Username: testuser
FirestoreRepository: Photo URI: content://media/external/images/media/1234
FirestoreRepository: URI scheme: content
FirestoreRepository: URI path: /external/images/media/1234
FirestoreRepository: Firebase Storage is initialized
FirestoreRepository: Storage reference created: user_photos/testuser.jpg
FirestoreRepository: Storage bucket: your-project.appspot.com
FirestoreRepository: Starting file upload...
FirestoreRepository: Upload progress: 25%
FirestoreRepository: Upload progress: 50%
FirestoreRepository: Upload progress: 75%
FirestoreRepository: Upload progress: 100%
FirestoreRepository: File uploaded successfully!
FirestoreRepository: Upload result: bytesTransferred=12345, totalByteCount=12345
FirestoreRepository: Getting download URL...
FirestoreRepository: Download URL obtained: https://firebasestorage.googleapis.com/...
FirestoreRepository: === PHOTO UPLOAD COMPLETED SUCCESSFULLY ===
FirestoreRepository: Photo upload result: https://firebasestorage.googleapis.com/...
FirestoreRepository: Saving user to Firestore: UserScoreEntity(username=testuser, photoUrl=https://...)
```

**POŠALJITE MI LOGOVE I JA ĆU VAS VODITI KROZ REŠENJE!** 🔧

