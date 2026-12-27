# Ključevi i tokeni

Pravilo: sve što se ugradi u APK može da se izvuče iz njega. U aplikaciju zato idu samo ključevi koji su ograničeni i bezbedni i kada su vidljivi.

| Šta | Gde se čuva | Šta ga štiti |
|---|---|---|
| `MAPS_API_KEY` | `secrets.properties` lokalno, promenljiva okruženja na CI | Ograničenje na paket, SHA-1 i Maps SDK for Android |
| Firebase API ključ | `app/google-services.json`, u gitu | Firestore i Storage pravila (`docs/BACKEND.md`). Ključ samo označava projekat. |
| Lozinke za potpisivanje, `*.jks` | Van repoa, u password manageru | Nikad u git |
| Serverski tokeni, service account | Firebase Secret Manager (`firebase functions:secrets:set IME`) | Nikad u aplikaciju ni u git |

## Podešavanje

1. `cp secrets.properties.example secrets.properties`
2. Upiši vrednosti.
3. Na CI serveru umesto fajla postavi promenljivu istog imena. Ona ima prednost nad fajlom.

Ako ključ nedostaje, build ispiše upozorenje, a mapa u aplikaciji ostaje prazna.

`local.properties` se ne koristi za ključeve, jer ga Android Studio sam generiše i može da obriše dopisane redove.

## Dodavanje novog ključa

1. Dodaj prazan red u `secrets.properties.example`.
2. Pročitaj ga u `app/build.gradle.kts` pomoću `secret("IME")`.

## Ograničavanje Maps ključa

Google Cloud Console → APIs & Services → Credentials → ključ:

- **Application restrictions:** Android apps, paket `com.example.cityslagalica` i SHA-1 iz `./gradlew signingReport`. Za Google Play dodaj i SHA-1 iz Play App Signing.
- **API restrictions:** samo Maps SDK for Android.

## Ako ključ iscuri

Napravi nov, obriši stari u konzoli. Brisanje iz koda nije dovoljno, jer ostaje u git istoriji.
