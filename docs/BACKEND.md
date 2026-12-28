# Server: pravila, funkcije i prenos podataka

Telefon ne upisuje poene, lokacije ni korisnička imena. To rade funkcije u `functions/index.js`, a `firestore.rules` i `storage.rules` odbijaju sve ostalo.

| Putanja | Sadržaj | Ko čita | Ko upisuje |
|---|---|---|---|
| `users/{uid}` | korisničko ime, poeni, statistika, slika | prijavljeni | funkcije; vlasnik samo `photoUrl` |
| `users/{uid}/private/profile` | ime, prezime, telefon (prezime i telefon mogu biti prazni) | vlasnik | vlasnik |
| `usernames/{ime malim slovima}` | čije je ime | niko | funkcije |
| `pois/{id}` | mesto i pitanje, `answeredBy` je lista uid-ova, `imagePreview` je sličica od 24 px (Base64) koja se vidi dok se fotografija učitava | prijavljeni | funkcije |
| `pois/{id}/private/quiz` | tačan odgovor | niko | funkcije |
| `user_locations/{uid}` | poslednja lokacija | prijavljeni | vlasnik |
| Storage `user_photos/{uid}/`, `poi_photos/{uid}/` | JPEG do 3 MB | prijavljeni | vlasnik |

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

Stare verzije aplikacije posle ovoga ne rade, jer koriste stari oblik podataka.

1. Prijava: `npx firebase-tools@14 login`
2. Pravila i funkcije, iz korena projekta: `npx firebase-tools@14 deploy --only firestore:rules,storage,functions`
3. Prenos postojećih podataka (dole).
4. Instaliranje nove verzije aplikacije.

## Prenos postojećih podataka

Jednom, posle koraka 2. Skripta traži privremeni ključ: Firebase Console → Project settings → Service accounts → Generate new private key. Sačuvaj ga van projekta.

```
cd functions
export GOOGLE_APPLICATION_CREDENTIALS=~/Downloads/ime-fajla.json
npm run migrate                # samo prikazuje šta bi uradila
npm run migrate -- --apply     # pravi rezervnu kopiju, pa upisuje
```

- `MOVE`: profil prelazi na nalog sa istim imenom, uz sve poene.
- `CHECK`: više naloga ima isto ime, pa profil dobija najnoviji. Proveri da li je to pravi.
- `PARK`: profil nema nalog ili je ime zauzeto. Ostaje u `legacy_users`, ništa se ne briše.
- `PLACE`: tačan odgovor se sklanja iz javnog dela mesta.

Ako se prekine, pokreni je ponovo: nastavlja gde je stala.

Posle prenosa obriši ključ u Google Cloud Console → IAM → Service accounts → Keys, kao i fajl. Fajl `migration-backup-*.json` sadrži telefone, pa ga čuvaj na sigurnom i ne šalji dalje.
