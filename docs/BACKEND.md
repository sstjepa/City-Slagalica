# Server: pravila i funkcije

Telefon ne upisuje poene, mesta, fotografije ni korisnička imena. To rade funkcije u `functions/index.js`, a `firestore.rules` i `storage.rules` odbijaju sve ostalo.

| Putanja | Sadržaj | Ko čita | Ko upisuje |
|---|---|---|---|
| `users/{uid}` | korisničko ime, poeni, statistika, slika | prijavljeni | funkcije |
| `users/{uid}/private/profile` | ime, prezime, telefon (prezime i telefon mogu biti prazni) | vlasnik | vlasnik |
| `usernames/{ime malim slovima}` | čije je ime | niko | funkcije |
| `pois/{id}` | mesto i pitanje, `answeredBy` je lista uid-ova, `imagePreview` je sličica od 24 px (Base64) koja se vidi dok se fotografija učitava | prijavljeni | funkcije |
| `pois/{id}/private/quiz` | tačan odgovor | niko | funkcije |
| `user_locations/{uid}` | poslednja lokacija | prijavljeni | vlasnik |
| Storage | fotografije, vidi dole | ko ima adresu sa tokenom | funkcije |

## Fotografije

Telefon šalje fotografiju funkciji, a ne u Storage. `functions/photo.js` prima samo JPEG do 3 MB i 16 megapiksela. Ne veruje imenu ni tipu, nego otvara sam fajl, a čitanje SVG-a, PDF-a i svega ostalog je isključeno. Poslati fajl se nikad ne čuva: server od njega crta nove, pa u njima nema skripti ni podatka gde je slikano.

| Fajl | Veličina | Gde se vidi |
|---|---|---|
| `poi_photos/{id mesta}.jpg` | do 1600 px | otvoreno mesto |
| `poi_photos/{id mesta}_small.jpg` | do 480 px | lista i slagalica |
| `user_photos/{uid}/profile.jpg` | do 256 px | profil i rang lista |

Fajlovi su u `city-slagalica-eu`, u Evropi. Podrazumevani Storage projekta je u Americi i fotografije odatle stižu dva do tri puta sporije. Pravila važe za oba, vidi `.firebaserc`.

Mesta dodata pre 29.12.2026. imaju vreme umesto id-a u imenu fajla.

Telefon pre slanja smanji fotografiju, ali samo da bi brže stigla. Galerija može da sadrži i PNG, HEIC ili WebP: telefon ih otvori i pošalje kao JPEG.

## Poeni

Novo mesto donosi 5 poena, a tačan odgovor 10, jednom po mestu. Autor zna odgovor, pa `answerQuiz` odbija njegove odgovore na pitanje o sopstvenom mestu (`permission-denied`).

## Brisanje naloga

Funkcija `deleteAccount` briše nalog za prijavu, `users/{uid}`, privatni profil, korisničko ime, lokaciju, profilnu fotografiju i uid iz `answeredBy`. Mesta koja je igrač dodao ostaju, sa autorom „Obrisan igrač" i praznim `authorUid`, a ostaju i njihove fotografije. Radi samo uz `{ confirm: true }`, jer aplikacija praznim zahtevom budi funkcije.

## Prijava preko Google-a

Google nalog radi samo iz aplikacije potpisane ključem čiji je otisak (SHA-1) upisan u Firebase. Novi računar ili ključ za objavu:

1. Otisak: `./gradlew signingReport`
2. Upis: Firebase Console → Project settings → Your apps → Add fingerprint
3. Preuzmi novi `google-services.json` u `app/`.

Aplikacija sa Google Play-a ima svoj otisak: Play Console → App signing.

## Testovi

Potrebni su Node 24 i Java 21. Testovi rade na lokalnom Firebase-u i ne diraju pravu bazu.

```
cd functions
npm ci
npm test
```

## Puštanje

Verzije aplikacije pre 29.12.2026. šalju fotografije pravo u Storage, što pravila sada odbijaju. U njima mesto može da se doda samo bez fotografije.

1. Prijava: `npx firebase-tools@14 login`
2. Pravila i funkcije, iz korena projekta: `npx firebase-tools@14 deploy --only firestore:rules,storage,functions`
