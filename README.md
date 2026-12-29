<div align="center">

<img src="docs/banner.png" alt="City Slagalica: photos of Belgrade as puzzle pieces, with the Hotel Moskva piece dropping into place" width="100%" />

# City Slagalica

**Walk the city. Solve it piece by piece.**

An Android game that turns a city into a puzzle. Walk to a place on the map, answer the question that waits there,
and its photo becomes the next piece of your puzzle.

![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Firestore%20%2B%20Functions-DD2C00?logo=firebase&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-28-3DDC84?logo=android&logoColor=white)

[Features](#features) · [How points work](#how-points-work) · [Tech](#tech-stack) · [Getting started](#getting-started) · [Docs](#documentation)

</div>

---

## The game

Players put places on the map, each with a question and usually a photo. The question stays locked until you stand
next to the place, so the only way to play is to go there. A correct answer brings points and a puzzle piece, and
*slagalica* is Serbian for exactly that: a jigsaw puzzle. The app itself is in Serbian.

## Features

### 🧩 Walk there, answer, collect the piece

<table>
  <tr>
    <td width="25%"><img src="docs/screenshots/map.png" alt="Map of Belgrade with puzzle pieces as markers and two other players" /></td>
    <td width="25%"><img src="docs/screenshots/place.png" alt="Hotel Moskva on the map with a photo, a description and the button for the question" /></td>
    <td width="25%"><img src="docs/screenshots/question.png" alt="Question about the year Hotel Moskva opened, with the answer typed in" /></td>
    <td width="25%"><img src="docs/screenshots/solved.png" alt="Correct answer: the photo as a puzzle piece and 10 points" /></td>
  </tr>
  <tr>
    <td>A <b>full piece</b> is waiting for you, a <b>checked</b> one is solved, an <b>empty</b> one is yours.</td>
    <td>Within 50 m of the place, the button for the question appears.</td>
    <td>Type the answer. A wrong one costs nothing, so try again.</td>
    <td>The photo turns into a piece of your puzzle, with 10 points on top.</td>
  </tr>
</table>

### 🏆 See how much of the city is yours

<table>
  <tr>
    <td width="25%"><img src="docs/screenshots/puzzle.png" alt="Profile with a puzzle made of photos of solved places" /></td>
    <td width="25%"><img src="docs/screenshots/ranking.png" alt="Ranking with the current player highlighted" /></td>
    <td width="25%"><img src="docs/screenshots/list.png" alt="List of places sorted by distance" /></td>
    <td width="25%"><img src="docs/screenshots/filters.png" alt="Filters for category, author and distance" /></td>
  </tr>
  <tr>
    <td>Every place is one piece. The gray ones show what is left.</td>
    <td>The top 20 players by points, with your row highlighted.</td>
    <td>All places, nearest first, with the same marks as on the map.</td>
    <td>Filter by category, author or distance, on the map and in the list.</td>
  </tr>
</table>

### 📍 Add your own places

<table>
  <tr>
    <td width="33%"><img src="docs/screenshots/add.png" alt="Form for a new place with a photo, name, category and description" /></td>
    <td width="33%"><img src="docs/screenshots/added.png" alt="Map with the new place and a message about 5 points" /></td>
    <td width="33%"><img src="docs/screenshots/own.png" alt="A player's own place, with a note that the question is for the others" /></td>
  </tr>
  <tr>
    <td>A photo, a few words and a question only a visitor can answer.</td>
    <td>The place goes on the map right where you stand and brings 5 points.</td>
    <td>Your own question is for the others, so you can't collect its points.</td>
  </tr>
</table>

### 🌙 Light and dark

<table>
  <tr>
    <td width="25%"><img src="docs/screenshots/map-dark.png" alt="Map in the dark theme" /></td>
    <td width="25%"><img src="docs/screenshots/own-dark.png" alt="Place details in the dark theme" /></td>
    <td width="25%"><img src="docs/screenshots/list-dark.png" alt="List of places in the dark theme" /></td>
    <td width="25%"><img src="docs/screenshots/puzzle-dark.png" alt="Profile and puzzle in the dark theme" /></td>
  </tr>
  <tr>
    <td>The map has its own dark style.</td>
    <td>One purple marks everything you can tap.</td>
    <td>The theme follows the phone's setting.</td>
    <td>Photos keep their colors.</td>
  </tr>
</table>

### ✨ Also included

- **Sign in with Google**, or with an email and password.
- **Nearby alerts:** a notification when an unsolved place is within 100 m, while the app is open.
- **Other players on the map**, but only those who chose to share their location. Sharing is off until you turn it on.
- **Delete your account** and all personal data, right from the profile.
- **Small and quick:** the optimized APK is about 6 MB, and blurred previews hold the place of photos while they load.

> **Demo data.** The players in the screenshots are made up, and the photos of Belgrade come from Wikimedia Commons.

## How points work

| You | Points | Why |
|---|---|---|
| Add a new place | **+5** | There is one more place to find |
| Answer correctly | **+10** | Once per place |
| Answer the same place again | 0 | Already solved |
| Answer your own question | 0 | The author knows the answer |
| Answer wrong | 0 | You can try again |

What you can do depends on how far you are from an unsolved place:

| Distance | What happens |
|---|---|
| up to 100 m | A notification tells you how far the question is |
| up to 50 m | The question unlocks |
| over 150 m | The app forgets the notification, so it can remind you next time |

Capital letters don't matter in answers. The phone never gets the correct answer and never writes points: Cloud Functions
check every answer and count the points, and the database rules refuse everything else.

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose, Material 3, Inter font, Lucide icons |
| Map and location | Google Maps Compose with marker clustering, Fused Location Provider |
| State | One `ViewModel` with coroutines and `StateFlow` |
| Accounts | Firebase Authentication, Credential Manager for Google sign-in |
| Data | Cloud Firestore, Cloud Storage for photos, DataStore for settings on the phone |
| Server | Cloud Functions in JavaScript (Node 24), Firestore and Storage rules |
| Photos | Checked and compressed on the server with sharp, shown with Coil |
| Quality | JUnit, Android Lint, backend tests on the Firebase emulators |
| Build | Gradle 9, AGP 9, R8 for optimized builds |

```
app/src/main/java/com/example/cityslagalica/
  data/           Firestore, functions and settings on the phone
  location/       GPS updates while the app is open
  notification/   alerts about nearby places
  ui/             navigation, screens, shared components and theme
  util/           distances, filters, input rules and photos
  viewmodel/      the state of the whole app
functions/        Cloud Functions and backend tests
firestore.rules   who can read and write which data
storage.rules     closed, only the functions save photos
```

## Getting started

**You need** Android Studio (latest stable) or JDK 17+ with the Android SDK (platform 37), and a
[Google Maps API key](https://developers.google.com/maps/documentation/android-sdk/get-api-key).

```bash
git clone https://github.com/sstjepa/City-Slagalica.git
cd City-Slagalica
cp secrets.properties.example secrets.properties   # then add your MAPS_API_KEY
./gradlew installDebug                             # builds and installs on a running emulator or phone
```

Without the key the map stays empty. Google sign-in works only in builds signed with a key registered in Firebase,
so in your own build sign in with an email and password. The server side is described in [docs/BACKEND.md](docs/BACKEND.md).

| Command | What it does |
|---|---|
| `./gradlew testDebugUnitTest` | Unit tests |
| `./gradlew lintDebug` | Android Lint |
| `./gradlew installFast` | Optimized build that installs without a release key |
| `cd functions && npm ci && npm test` | Backend tests on a local Firebase (Node 24 and Java 21) |

## Documentation

The documentation and policies are in Serbian.

| Doc | What's inside |
|---|---|
| [BACKEND.md](docs/BACKEND.md) | Who can read and write what, points, account deletion, tests and deployment |
| [SECRETS.md](docs/SECRETS.md) | Where keys are kept and how to restrict them |
| [Privacy policy](app/src/main/assets/legal/politika-privatnosti.md) | What the app stores, where and for how long |
| [Terms of use](app/src/main/assets/legal/uslovi-koriscenja.md) | Rules for using the app |
| [Community rules](app/src/main/assets/legal/pravila-zajednice.md) | What belongs on the map and what doesn't |
| [Account deletion](app/src/main/assets/legal/brisanje-naloga.md) | How to delete an account and what stays |

## Roadmap

- Reporting places and players from the app
- Nearby alerts when the app is closed
- Comments and ratings for places
- Sign in with Apple
- Release on Google Play

## Credits

Built by [**sstjepa**](https://github.com/sstjepa) as a university project for the RMAS course, 2024/25.

- Font: [Inter](https://rsms.me/inter/) (SIL Open Font License 1.1)
- Icons: [Lucide](https://lucide.dev) (ISC License)
- Photos from Wikimedia Commons, all free to use (CC0 or public domain):
  [Hotel Moskva](https://commons.wikimedia.org/wiki/File:Hotel_Moskva_and_the_fountain_in_Belgrade.jpg),
  [National Museum](https://commons.wikimedia.org/wiki/File:National_Museum_of_Serbia_at_the_Republic_Square,_Belgrade_2022.jpg),
  [Kalemegdan](https://commons.wikimedia.org/wiki/File:Belgrade_%E2%80%93_Kalemegdan_%282021%29_02.jpg) and
  [Nikola Pašić Square](https://commons.wikimedia.org/wiki/File:Trg_Nikole_Pa%C5%A1i%C4%87a_u_Beogradu_2022.jpg) by Imeao,
  [Skadarlija](https://commons.wikimedia.org/wiki/File:Beograd_-_Skadarlija_-_2025-03_-_p13.jpg) by Александр Сигачёв,
  [Botanical Garden](https://commons.wikimedia.org/wiki/File:Greenhouse_of_Belgrade_Botanical_garden.jpg) by Faust002,
  [Knez Mihailova](https://commons.wikimedia.org/wiki/File:Knez_Mihailova_Street_%28October_2026,_2%29.jpg) by DKjellby and
  [Gardoš Tower](https://commons.wikimedia.org/wiki/File:Gardos_kula6.jpg) by CrniBombarder!!!
- Everything else in the app: [licences](app/src/main/assets/legal/licence.md)

© 2026 sstjepa. All rights reserved. The code is public to read, but it isn't open source, see [LICENSE](LICENSE).
