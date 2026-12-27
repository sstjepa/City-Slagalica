# Politika privatnosti

Važi od 28. decembra 2026.

Gradska Slagalica je igra u kojoj obilazite mesta u gradu i odgovarate na pitanja o njima. Ovde piše koje podatke o vama čuvamo, zašto, ko ih vidi i kako da ih obrišete. Rukovalac podacima je sstjepa, autor aplikacije.

## Ukratko

- Nema reklama, analitike ni prodaje podataka.
- Drugi igrači vide gde ste samo ako sami uključite deljenje lokacije.
- Ime, prezime, telefon i email drugi igrači ne vide.
- Nalog i podatke o sebi možete da obrišete u svakom trenutku, u profilu.

## Koje podatke čuvamo

- Prijava: email i lozinka. Lozinku čuva Google u zaštićenom obliku i mi je ne vidimo. Ako se prijavite Google nalogom, od njega dobijamo email, ime i adresu profilne slike.
- Profil: korisničko ime, poeni, broj tačnih odgovora i dodatih mesta, i fotografija ako je dodate. Vide ih svi prijavljeni igrači.
- Lični podaci: ime, a ako želite i prezime i telefon. Drugi igrači ih ne vide. Autor aplikacije može da im pristupi samo radi održavanja i odgovora na vaše zahteve.
- Mesta koja dodate: naziv, opis, fotografija, pitanje, odgovor, položaj, vreme i vaše korisničko ime. Vide ih svi prijavljeni igrači, osim tačnog odgovora.
- Rešena mesta: uz svako mesto čuva se oznaka naloga koji su ga rešili. Aplikacija taj spisak ne prikazuje drugima, ali on nije tajan.
- Deljena lokacija: poslednji položaj, njegova tačnost i vreme, samo dok je deljenje uključeno.
- Tehnički podaci: IP adresa i vrsta uređaja, koje Google beleži radi bezbednosti.

Fotografije se pre slanja smanjuju, a podaci o uređaju i mestu snimanja se uklanjaju iz njih. Fotografiju može da otvori svako ko ima njenu tačnu adresu na internetu.

## Lokacija

Aplikacija traži preciznu lokaciju da bi pokazala mesta oko vas i otključala pitanje kad ste na manje od 50 metara od mesta. To računa vaš telefon, pa se lokacija zbog toga ne šalje na server. Kad dodate novo mesto, čuva se položaj na kom stojite.

Deljenje lokacije je isključeno dok ga sami ne uključite u profilu. Dok je uključeno i koristite aplikaciju, drugi igrači na mapi vide vaše korisničko ime i gde ste. Sa mape nestajete pet minuta posle poslednjeg javljanja, ali poslednja lokacija ostaje na serveru dok ne isključite deljenje, odjavite se ili obrišete nalog.

Aplikacija nema dozvolu za lokaciju u pozadini i ne prati vas dok je ne koristite. Poslednji položaj pamti i vaš telefon, da bi se mapa brže otvorila. On se briše kad se odjavite.

## Zašto smemo da koristimo podatke

- Prijava, profil, mesta i poeni: bez njih igra ne radi, pa su potrebni da bismo ispunili uslove korišćenja.
- Lokacija, deljenje lokacije, obaveštenja, fotografija, prezime i telefon: samo uz vaš pristanak. Dajete ga kad ih uključite ili upišete, a povlačite ga u podešavanjima telefona ili u profilu.
- Tehnički podaci: imamo opravdan interes da zaštitimo naloge i sprečimo zloupotrebu.

## Ko još obrađuje podatke

Podaci se čuvaju u Google servisima, koji ih obrađuju za nas:

- Firebase Authentication, za prijavu, u Sjedinjenim Američkim Državama
- Cloud Firestore, za profile i mesta, u Evropskoj uniji
- Cloud Functions, za bodovanje, u Belgiji
- Cloud Storage, za fotografije

Mapu prikazuje Google Maps. Google pri tome dobija IP adresu i deo mape koji gledate i obrađuje ih po svojoj politici privatnosti: https://policies.google.com/privacy

Kad podaci izađu iz Evrope, štite ih standardne ugovorne klauzule iz Google ugovora o obradi podataka: https://firebase.google.com/terms/data-processing-terms

Podatke ne prodajemo i ne dajemo nikom drugom, osim kad to traži zakon.

## Koliko dugo čuvamo podatke

Podatke čuvamo dok imate nalog. Kad ga obrišete, profil i lični podaci nestaju odmah, a iz Google rezervnih kopija najkasnije za 180 dana. IP adrese sa prijave Google čuva nekoliko nedelja. Kopija javnih podataka, kao što su mesta i rang lista, ostaje u memoriji vašeg telefona dok ne uklonite aplikaciju.

## Vaša prava

Imate pravo da vidite svoje podatke, da ih ispravite, preuzmete i obrišete, da povučete pristanak, ograničite obradu i uložite prigovor. Ime, prezime, telefon i fotografiju menjate u profilu, a tamo se briše i nalog. Za sve ostalo nam pišite. Odgovaramo najkasnije za 30 dana.

Ako mislite da ne poštujemo zakon, možete da podnesete pritužbu Povereniku za informacije od javnog značaja i zaštitu podataka o ličnosti: https://www.poverenik.rs

## Uzrast

Nalog mogu da naprave osobe koje imaju bar 15 godina. Ako saznamo da je nalog napravilo mlađe dete, obrisaćemo ga.

## Izmene i kontakt

Kad se ova politika promeni, menja se i datum na vrhu, a prethodne verzije ostaju na stranici projekta.

Pišite nam ovde: https://github.com/sstjepa/City-Slagalica/issues

Poruke na toj stranici su javne, pa u njima ne pišite lične podatke. Napišite samo šta vam treba, a mi ćemo predložiti kako da nastavimo privatno.
