# POI Kamera i Slika - Implementacija

## Pregled promene

Implementiran je rad sa kamerom i slikama za POI (Points of Interest) na isti način kao što je već implementirano za korisničke profile.

## Šta je urađeno?

### 1. **AddPoiScreen.kt** - Uniformisan pristup kameri i galeriji

**Promene:**
- Dodat `tempCameraUri` state za čuvanje privremenog URI-ja kamere
- Promenjen `cameraLauncher` da koristi `TakePicture()` contract sa callback mehanizmom
- Dodato `createTempImageUri()` funkciju koja koristi **MediaStore API** umesto FileProvider
- Slike se sada čuvaju u: `Pictures/CitySlagalica/POI/`
- Dodati detaljni logovi za debugging

**Ključne razlike:**

#### STARI pristup (FileProvider):
```kotlin
val photoFile = File.createTempFile("poi_photo_...", ".jpg", context.cacheDir)
val photoUri = FileProvider.getUriForFile(context, "...", photoFile)
```

#### NOVI pristup (MediaStore):
```kotlin
val contentValues = ContentValues().apply {
    put(MediaStore.Images.Media.DISPLAY_NAME, "poi_photo_$timeStamp.jpg")
    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CitySlagalica/POI")
}
val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
```

**Prednosti MediaStore pristupa:**
- Automatsko čuvanje slika u galeriji korisnika
- Bolja kompatibilnost sa Android 10+ (Scoped Storage)
- Konzistentan sa user profile implementacijom
- Ne zahteva FILE permisije

### 2. **Repository.kt** - Ažuriran storage path

**Promena:**
```kotlin
// STARO:
firestore.uploadImageToStorage(imageUri, "poi_images/$poiId.jpg")

// NOVO:
firestore.uploadImageToStorage(imageUri, "poi_photos/$poiId.jpg")
```

**Razlog:** Usklađivanje sa Firebase Storage pravilima koja definišu `poi_photos` folder.

### 3. **FirestoreRepository.kt** - Već implementirano!

Funkcija `uploadImageToStorage()` već postoji i radi upload na Firebase Storage sa detaljnim logovima.

## Firebase Storage Pravila

Storage pravila su već konfigurisana pravilno:

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    // Korisničke fotografije
    match /user_photos/{filename} {
      allow read: if true;
      allow write: if request.auth != null;
    }
    
    // POI fotografije
    match /poi_photos/{filename} {
      allow read: if true;
      allow write: if request.auth != null;
    }
  }
}
```

## Tok rada sa kamerom/galerijom za POI

1. **Korisnik klikne na Card za dodavanje fotografije**
   - Otvara se dialog sa opcijama: "Snimi fotografiju" ili "Izaberi iz galerije"

2. **Opcija 1: Kamera**
   - Poziva se `createTempImageUri()` koja kreira URI preko MediaStore
   - URI se čuva u `tempCameraUri`
   - Pokreće se `cameraLauncher.launch(uri)`
   - Kada korisnik uslikaj, callback vraća `success=true`
   - URI se prebacuje u `selectedImageUri` i prikazuje se slika

3. **Opcija 2: Galerija**
   - Pokreće se `imagePickerLauncher.launch("image/*")`
   - Korisnik bira sliku iz galerije
   - URI se direktno postavlja u `selectedImageUri`

4. **Upload na Firebase Storage**
   - Kada korisnik klikne "Dodaj lokaciju"
   - `viewModel.addPoi()` se poziva sa `imageUri`
   - U Repository sloju, `uploadPoiImage()` se poziva
   - Slika se uploaduje na: `poi_photos/{timestamp}.jpg`
   - Dobija se download URL
   - POI se čuva u Firestore sa `imageUrl` poljem

## Konzistentnost kroz aplikaciju

Sada je implementacija kamere **ista** za:
- ✅ Registraciju korisnika (AuthenticationScreen)
- ✅ Izmenu profila (ProfileScreen)
- ✅ Dodavanje POI-a (AddPoiScreen)

## Testiranje

Testiraj sledeće scenarije:

1. **Dodavanje POI-a sa kamerom:**
   - Otvori "Dodaj novu lokaciju"
   - Klikni na Card za fotografiju
   - Izaberi "Snimi fotografiju"
   - Uslikaj nešto
   - Proveri da li se slika prikazuje u preview-u
   - Dodaj POI
   - Proveri logove da vidiš upload proces

2. **Dodavanje POI-a iz galerije:**
   - Otvori "Dodaj novu lokaciju"
   - Klikni na Card za fotografiju
   - Izaberi "Izaberi iz galerije"
   - Izaberi postojeću sliku
   - Proveri da li se slika prikazuje
   - Dodaj POI

3. **Proveri Firebase Storage:**
   - Nakon uspešnog dodavanja, idi u Firebase Console
   - Storage → poi_photos/
   - Trebalo bi da vidiš novu sliku sa timestamp imenom

4. **Proveri Firestore:**
   - Firebase Console → Firestore → pois collection
   - Novi POI treba da ima `imageUrl` polje sa download URL-om

## Logovi za debugging

Dodati su detaljni logovi u `AddPoiScreen`:
- `"Gallery selected: $uri"`
- `"Camera result: success=$success, tempUri=$tempCameraUri"`
- `"Photo captured successfully: $selectedImageUri"`
- `"Failed to create temp URI for camera"`

U `FirestoreRepository` već postoje logovi:
- `"=== STARTING POI IMAGE UPLOAD ==="`
- Upload progress
- `"=== POI IMAGE UPLOAD COMPLETED SUCCESSFULLY ==="`

## Zaključak

✅ Implementacija kamere i galerije za POI je sada uniformna sa user profile implementacijom
✅ Koristi se MediaStore API umesto FileProvider
✅ Storage path je usklađen sa Firebase pravilima (`poi_photos`)
✅ Dodati su detaljni logovi za lakše debugovanje
✅ Slika se automatski čuva u galeriji korisnika

Sve je spremno za testiranje! 🎉

