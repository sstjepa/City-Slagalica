# Rešenje problema sa slikama POI-eva

## Problem
Slike koje su dodavane na POI-eve nisu se upload-ovale na Firebase Storage i nisu se prikazivale ni na mapi ni u listi.

## Uzrok problema
U metodi `addPoi()` u `AppViewModel.kt`, POI se dodavao **dva puta** u Firestore:
1. Prvi put bez slike
2. Drugi put sa slikom (ali to je kreiralo **novi** POI umesto da ažurira postojeći)

Takođe, korišćen je generisani `poiId` umesto pravog Firestore document ID-a.

## Rešenje

### 1. Ispravljena logika u AppViewModel.kt
**Stara verzija (POGREŠNA):**
```kotlin
// Dodaj POI u Firestore i dobij ID
repo.addPoi(poi)

// Ako postoji slika, upload-uj je i ažuriraj POI
if (imageUri != null) {
    val poiId = System.currentTimeMillis().toString()
    val imageUrl = repo.uploadPoiImage(imageUri, poiId)
    if (imageUrl != null) {
        // Ovo kreira NOVI POI!
        repo.addPoi(poi.copy(imageUrl = imageUrl))
    }
}
```

**Nova verzija (ISPRAVNA):**
```kotlin
// Ako postoji slika, PRVO je upload-uj
var imageUrl = ""
if (imageUri != null) {
    Log.d(TAG, "Uploading POI image: $imageUri")
    val poiImageId = System.currentTimeMillis().toString()
    imageUrl = repo.uploadPoiImage(imageUri, poiImageId) ?: ""
    Log.d(TAG, "Image uploaded, URL: $imageUrl")
}

// Kreiraj POI sa URL-om slike (ako postoji)
val poi = PoiEntity(
    title = title.trim(),
    description = description.trim(),
    lat = lat,
    lng = lng,
    author = author.trim(),
    category = category.trim().ifBlank { "opšte" },
    quizQuestion = question.trim(),
    quizAnswer = answer.trim(),
    imageUrl = imageUrl  // Već ima URL slike!
)

// Dodaj POI u Firestore JEDNOM
repo.addPoi(poi)
```

### 2. Dodato prikazivanje slika na mapi (MapScreen.kt)
```kotlin
// Fotografija POI-a ako postoji
if (poi.imageUrl.isNotBlank()) {
    androidx.compose.foundation.Image(
        painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
        contentDescription = "POI fotografija",
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop
    )
    Spacer(Modifier.height(12.dp))
}
```

### 3. Dodato prikazivanje slika u listi (PoiListScreen.kt)

**U PoiListItem komponenti:**
```kotlin
Row(
    modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
) {
    // Fotografija POI-a ako postoji
    if (poi.imageUrl.isNotBlank()) {
        androidx.compose.foundation.Image(
            painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
            contentDescription = "POI fotografija",
            modifier = Modifier
                .size(80.dp)
                .padding(end = 12.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
    }
    
    Column(modifier = Modifier.weight(1f)) {
        // Ostali detalji POI-a
    }
}
```

**U PoiDetailsDialog komponenti:**
```kotlin
// Fotografija POI-a ako postoji
if (poi.imageUrl.isNotBlank()) {
    androidx.compose.foundation.Image(
        painter = coil.compose.rememberAsyncImagePainter(poi.imageUrl),
        contentDescription = "POI fotografija",
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop
    )
    Spacer(Modifier.height(8.dp))
}
```

## Rezultat
✅ Slike se sada uspešno upload-uju na Firebase Storage
✅ URL slike se čuva u Firestore bazi
✅ Slike se prikazuju na mapi kada se klikne na marker
✅ Slike se prikazuju u listi POI-eva (thumbnail 80x80dp)
✅ Slike se prikazuju u detalj dijalogu (full width, 200dp visina)

## Testiranje
1. Dodaj novi POI sa fotografijom (kamera ili galerija)
2. Proveri da li se POI prikazuje na mapi
3. Klikni na marker - fotografija treba da bude vidljiva
4. Idi na "Lista" tab - fotografija treba da bude vidljiva kao thumbnail
5. Klikni na POI u listi - fotografija treba da bude vidljiva u detaljima

## Napomena
- Sve postojeće POI-eve koji su dodati PRE ovog fix-a NEĆE imati fotografije jer nisu upload-ovani na Storage
- Novi POI-evi će imati fotografije koje se upload-uju na Firebase Storage putanju: `poi_images/{timestamp}.jpg`

