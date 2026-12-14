# PazarMK - agregator na ceni od makedonskite supermarketi

Proekt za diplomska rabota. PazarMK sekoja nokj gi prezema javnite cenovnici na **Vero, Ramstore, Kam i Zur**,
go povrzuva istiot proizvod megju marketite i im ovozmozuva na kupuvacite da sporeduvaat ceni, da ja sledat
istorijata na cenite, da zacuvuvaat omileni proizvodi, da postavuvaat izvestuvanja za ceni i da go najdat
najevtiniot market za cela lista za pazaruvanje.

| Sloj     | Tehnologija |
|----------|-------------|
| Frontend | React 19 (Vite 8), React Router 7, TanStack React Query 5, Zustand 5, Axios, Recharts, Lucide ikoni |
| Backend  | Spring Boot 4 (Java 21), Spring Security 7 + JWT (JJWT), Spring Data JPA / Hibernate 7, Spring Scheduler |
| Baza     | PostgreSQL 17/18, Flyway migracii, `pg_trgm` za brzo prebaruvanje na kirilica |
| Scraping | Jsoup (HTML cenovnici), Apache PDFBox (dnevnite PDF cenovnici na Kam) |

---

## Funkcionalnosti

**Za kupuvacite**
- Okolu 32.000 prezemeni ceni, od koi okolu 4.400 proizvodi gi prodavaat dva ili povekje marketi; se prikazuvaat samo tie, pa sekoj proizvod ima vistinska sporedba. Proizvodite se raspredeleni vo 17 kategorii i ~100 potkategorii, a sekoja karticka ja pokazuva cenata vo sekoj market, so istaknata najevtina.
- Tabela za sporedba na ceni za sekoj proizvod: tekovna cena, akcija (redovna cena, popust, datum na kraj), presmetana cena po kg/l, posledna promena i dostapnost.
- Grafikon so istorija na ceni po market (30 / 60 / 90 dena), koj se vcituva nezavisno od ostatokot od stranicata.
- Momentalno prebaruvanje so predlozi. Rezultatite se rangiraat po slicnost i prebaruvanjeto raboti na dvete azbuki i so cestite varijanti vo pisuvanjeto: sekoj proizvod ima fonetski *kluc za prebaruvanje* ("Нутела" -> `NUTELA`), pa "mleko", "nutella" i "coca cola" gi naogjaat "Млеко", "Нутела" i "Кока Кола".
- Filterite pokazuvaat brojki vo zivo: pokraj sekoj market, kolku proizvodi od tekovnata lista prodava.
- Stranici za kategorii, za potkategorii i filteri (marketi, lizgac za opseg na ceni, "samo na akcija", "vo site marketi"), podreduvanje i skrolanje. Filterite se cuvaat vo URL-to, pa filtriranite prikazi mozat da se spodelat.
- Stranica so akcii, stranici za marketite i pocetna stranica so padovi na ceni, najgolemite razliki vo cenite megju marketite, tekovnite akcii i novite proizvodi.
- **Lista za pazaruvanje** (ne e potrebna smetka). Pokazuva kolku cini celata lista vo sekoj market, go preporacuva najevtiniot poedinecen market i ja presmetuva optimalnata podelba megju marketite.
- Smetki: omileni proizvodi (optimisticki azuriranja), izvestuvanja za ceni so brojac vo navbar-ot i kontrolna tabla.

**Za administratorite**
- Statistiki i status na scrape-ot po market, so kopcinja "azuriraj sega" (stranicata se osvezuva sama dodeka trae scrape).
- Dnevnik na scrape-ovite so traenje, brojki i greski.
- Upravuvanje so proizvodi: menuvanje na ime, brend, URL na slika, kategorija, opis i barkod, direktno i od stranicata na proizvodot (kopce "Уреди"). Dve alatki za povrzuvanje:
  - **spojuvanje** na dva proizvoda (racno povrzuvanje na istiot proizvod od razlicni marketi);
  - **odvojuvanje** na pogresno povrzana ponuda.
- Povtorno izvrsuvanje na avtomatskata kategorizacija po promena na pravilata.
- Proben (dry run) i vistinski fuzzy matching, i pozadinsko prebaruvanje sliki za proizvodite.

---

## Arhitektura

```
market-aggregator/
├── backend/                       Spring Boot (Maven)
│   └── src/main/java/com/aleksandar/marketaggregator/
│       ├── config/                AppProperties, SecurityConfig, SchedulingConfig, DataInitializer, CatalogMaintenance
│       ├── controller/            REST controllers (auth, products, categories, markets, favourites, alerts, admin, basket)
│       ├── dto/                   Records za baranja/odgovori
│       ├── exception/             ApiException + GlobalExceptionHandler (JSON greski na makedonski)
│       ├── model/                 JPA entiteti
│       ├── repository/            Spring Data repositories + prebaruvanje proizvodi so Criteria API
│       ├── scheduler/             Nokjen scrape (02:00) i cistenje na tokenite
│       ├── scraper/               MarketScraper implementacii (Vero, Ramstore, Kam + PDF parser, Zur)
│       ├── security/              JWT servis, filter, UserDetailsService, JSON 401/403 handlers
│       ├── service/               Biznis logika (uvoz, povrzuvanje, klasifikacija, izvestuvanja, kosnicka, admin)
│       └── util/                  citanje ceni/kolicini, normalizacija kirilica/latinica, iminja na proizvodi
│   └── src/main/resources/
│       ├── application.yml
│       ├── category-rules.txt     Pravila so klucni zborovi za avtomatska kategorizacija
│       └── db/migration/          Flyway migracija (sema + pocetni podatoci)
├── frontend/                      React (Vite)
│   └── src/
│       ├── api/                   Po eden Axios modul za resurs + client so JWT interceptor
│       ├── components/            common/, layout/, product/, listing/, admin/
│       ├── hooks/                 useAuth, useFavourites, useListingParams, useDebounce, useCatalog
│       ├── pages/                 Po edna lazy stranica za sekoja ruta
│       ├── store/                 Zustand: auth, lista za pazaruvanje (zapametena), toast poraki
│       └── utils/                 Formatiranje na makedonski, ikoni/boi na kategoriite
└── docker-compose.yml             PostgreSQL + backend + frontend (nginx)
```

### Tek na scrape-uvanjeto

1. **Scrape** (`MarketScraper.scrapeAll`). Sekoj market ima sopstven scraper. Megju baranjata ima slucajna pauza od 300-500 ms, realisticen User-Agent i povtoruvanja so back-off. Sekoj market se izvrsuva vo svoj try/catch, pa sajt sto ne raboti nikogas ne gi zapira drugite.

   | Market   | Izvor | Zabeleski |
   |----------|-------|-----------|
   | Vero     | `pricelist.vero.com.mk/97_N.html` | Staticni stranici od ~500 redovi; se citaat do HTTP 404 ili dodeka ima link "sledna". Dava kategorija "GROUP - SUBGROUP". |
   | Ramstore | `ramstore.com.mk/marketi/ramstore-ohrid/` | Edna tabela od ~10.800 redovi generirana na serverot. |
   | Zur      | `ceni.zur.mk/wp-admin/admin-ajax.php` (`action=load_prices_data`) | WordPress AJAX, celiot cenovnik vo eden povik (stranicite nemaat stabilen redosled, pa pri stranicenje se gubat artikli), prodavnica 21 (Ѓорче Петров); sifrite na artiklite se koristat kako external id. |
   | Kam      | `ShopsWeb/LoadShopList` JSON → dneven PDF | PDF tabelata se rekonstruira od poziciite na znacite i liniite na tabelata (vidi `KamPdfParser`). |

2. **Uvoz** (`ScrapeImportService`, edna transakcija po market).
   - Upsert na ponudite po (market, external id).
   - Red vo `price_history` se zapisuva samo koga kje se promeni cenata.
   - Ponudite sto gi nema vo scrape-ot se oznacuvaat kako nedostapni.
   - Se osvezuvaat denormaliziranite agregati na ceni (`min_price`, `max_price`, `offer_count`, `max_discount`, generiranoto `savings`).
3. **Povrzuvanje megju marketite** se odviva vo dva cekora.
   - **Pri uvozot**, ponudata se prikacuva kon postoecki proizvod koga nivnite *match keys* (podredeni, transliterirani zborovi + normalizirana golemina na pakuvanjeto) se identicni.
   - **Po sekoja grupa scrape-ovi**, `ProductMatchingService` izvrsuva *fuzzy* matcher za preostanatite iminja:
     - sekoe ime stanuva signatura: tokeni fonetski kanonizirani taka sto NUTELLA = НУТЕЛА, zapamteni skratenici ("ТОРТ." ~ "ТОРТИЧКИ") i brojki kako procent masti sto se cuvaat posebno;
     - goleminata na pakuvanjeto se zema od imeto ili, ako ja nema, od edinecnata cena ("100 гр = 26.78 ден." pri 75 ден. = 280 g, "1 ПАРЧЕ =20.28ДЕН" pri 365 ден. = 18 parcinja). Broj na parcinja zapisan kako "N/1" ("ТАБЛЕТИ 120/1") e goleminata koga imeto nema tezina ili volumen;
     - se sporeduvaat samo proizvodi so ista golemina na pakuvanjeto;
     - slicnosta e Dice koeficient ponderiran so IDF, pa brendovite vredat mnogu povekje od opstite zborovi kako "крем";
     - parovite se odbivaat koga dvete iminja sodrzat razlicni zborovi za tip na proizvod (млеко nasproti јогурт), koga vkus postoi samo na ednata strana (кока кола nasproti кока кола вишна), koga sekoja strana ima redok zbor sto go nema drugata (Дак пајн nasproti Дак марин) ili koga brojkite se razlikuvaat ("ЕДНО" se smeta za 1);
     - parovite se odbivaat i koga nivnite redovni ceni (bez akcija) se razlikuvaat povekje od 2.5 pati, ili 1.8 pati koga samo ednoto ime e mal multipack ("6/1", "5+1"). Vo katalogot 86% od povrzanite proizvodi se vo ramki od 1.2x; nad 2.5x recisi sekoe povrzuvanje bilo poedinecen proizvod nasproti pakuvanje;
     - parovite so rezultat najmalku `app.catalog.match-threshold` (0.75) se spojuvaat lakomo (greedy), od najdobriot rezultat nadolu. Proizvodot nikogas ne dobiva dve ponudi od ist market, a sekoj par vo grupata mora da bide slicen.
   - **Pred povrzuvanjeto**, sekoj postoecki proizvod se proveruva za ponudi sto si protivrecat (razlicno pakuvanje ili ceni nad gornite granici). Ostanuva najgolemata konzistentna grupa ponudi, a ostatokot se odvojuva (`ProductSplitter`) za da moze povtorno da se povrze so vistinskite partneri - na pr. "ФИНИШ ... 120/1" od Vero bil spoen so pakuvanja od 18 tableti, a sega e zaedno so pakuvanjeto od 120 tableti od Ramstore. Istite granici vazat i pri spojuvanje, pa slednoto izvrsuvanje nikogas ne go ponistuva spojuvanjeto.
   - Administratorite mozat da go probaat izvrsuvanjeto (dry run vo admin panelot, koj gi naveduva planiranite spojuvanja i razdvojuvanja) i racno da spojuvaat ili odvojuvaat ponudi. Odvoeniot proizvod se oznacuva so `match_locked`, pa podocneznite avtomatski izvrsuvanja nikogas ne go spojuvaat nazad.
4. **Popravka na iminjata.** Nekoi cenovnici sè uste go koristat staroto YUSCII kodiranje na tastaturata ("ШЕ}ЕР" = "ШЕЌЕР", "^AR[AV" = "ČARŠAV"). Iminjata se popravaat pri uvozot (external id-to go zadrzuva originalniot tekst), a `CatalogMaintenance` gi popravuva postarite iminja pri startuvanje.
5. **Kategorizacija** (`CategoryClassifier` + `category-rules.txt`). Klucnite zborovi se *silni* (tip na proizvod) ili *slabi* (vkusovi, ovosje). Prvo se proba kategorijata od marketot, a potoa imeto. Pobeduva najranoto sovpaganje, a na ista pozicija podolgata fraza. Na primer, "ЈОГУРТ ЈАГОДА" e jogurt, a "ЧОКОЛАДЕН СЛАДОЛЕД" e sladoled.
6. **Izvestuvanjata za ceni** se proveruvaat po sekoj scrape. Aktiviranoto izvestuvanje se deaktivira, se zapisuva vo log-ot i se prikazuva kako brojac na izvestuvanja.

### Avtentikacija

- `POST /api/auth/login` vrakja kratkotraen **JWT access token** (15 min) vo teloto. Frontend-ot go cuva **samo vo memorija** (Zustand), nikogas vo localStorage, pa XSS greska ne moze da ukrade dolgotraen pristap.
- **Refresh tokenot** e slucajna 256-bitna vrednost postavena kako **httpOnly, SameSite=Strict cookie** ograniceno na `/api/auth`. Bazata go cuva samo negoviot SHA-256 hash. Se rotira pri sekoj refresh; ako rotiran token nekogas povtorno se iskoristi, site sesii na toj korisnik se ponistuvaat.
- Pri vcituvanje na stranicata aplikacijata go povikuva `/api/auth/refresh` za da ja vrati sesijata. Axios ednas go povtoruva baranjeto po nevidliv refresh koga baranje kje vrati 401.

---

## Lokalno startuvanje

### Preduslovi
Java 21, Node.js 20+, PostgreSQL 15+ (so standardnata ekstenzija `pg_trgm`).

### Backend
```bash
cd backend
cp .env.example .env          # postavete DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, ADMIN_PASSWORD
./mvnw spring-boot:run        # http://localhost:8080
```
Flyway ja kreira semata i gi vnesuva marketite i kategoriite. Administratorskata smetka od
`ADMIN_EMAIL`/`ADMIN_PASSWORD` se kreira pri prvoto startuvanje. **Na prazna baza prviot scrape na site
marketi pocnuva avtomatski vo pozadina** (nekolku minuti); potoa cenite se osvezuvaat sekoja nokj vo
02:00 (Europe/Skopje).

### Frontend
```bash
cd frontend
npm install
npm run dev                   # http://localhost:5173 (/api se proksira na :8080)
```

### Docker Compose
```bash
cp .env.example .env          # postavete DB_PASSWORD, JWT_SECRET, ADMIN_PASSWORD
docker compose up --build     # aplikacija: http://localhost:3000
```

### Testovi
```bash
cd backend && ./mvnw test
```
- Unit testovite citaat **vistinski, skrateni cenovnici** zacuvani od sekoj market (`src/test/resources/fixtures`) i go pokrivaat citanjeto na ceni, kolicini i datumi, normalizacijata kirilica/latinica, match keys, fuzzy povrzuvanjeto i klasifikatorot na kategorii.
- `MarketaggregatorApplicationTests` go startuva celiot kontekst so konfiguriranata baza; isto taka proveruva dali Flyway semata odgovara na sekoj entitet.

### Konfiguracija (`backend/src/main/resources/application.yml`)
| Promenliva | Znacenje |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Konekcija do PostgreSQL |
| `JWT_SECRET` | Base64 tajna, najmalku 256 bita (`openssl rand -base64 48`) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Poceten administrator |
| `CORS_ORIGINS` | Dozvoleni origin-i na prelistuvacot (po default `http://localhost:5173`) |
| `COOKIE_SECURE` | `true` koga aplikacijata se sluzi preku HTTPS |
| `SCRAPER_ENABLED`, `SCRAPE_ON_EMPTY_DB` | Prekinuvaci za scheduler-ot / scrape-ot pri prvo startuvanje |
| `IMAGES_ENABLED` | Dozvola za pozadinskoto prebaruvanje sliki na proizvodi (po default `true`) |

Sledenite prodavnici (`app.scraper.*`) i rasporedot (`app.scraper.cron`) se postavuvaat vo `application.yml`.

---

## REST API

Site odgovori se JSON. Greskite go imaat oblikot `{status, error, message, path, fieldErrors?}`.

| Metod | Pateka | Pristap | Opis |
|---|---|---|---|
| POST | `/api/auth/register` | - | Registracija (ime, prezime, e-posta, lozinka) |
| POST | `/api/auth/login` | - | Vrakja access token; postavuva refresh cookie |
| POST | `/api/auth/refresh` | cookie | Nov access token (go rotira cookie-to); 204 za anonimen posetitel |
| POST | `/api/auth/logout` | cookie | Go ponistuva refresh tokenot |
| GET | `/api/auth/me` | korisnik | Tekovniot korisnik |
| GET | `/api/products` | - | Lista so paginacija na prikazanite proizvodi; `category, search, market, minPrice, maxPrice, promo, allMarkets, sort, page, size` |
| GET | `/api/products/search?q=` | - | Prebaruvanje, najdobrite rezultati prvo |
| GET | `/api/products/facets` | - | Broj na proizvodi po market za tekovnite filteri; `category, search, minPrice, maxPrice, promo, allMarkets` |
| GET | `/api/products/promotions` | - | Proizvodi na akcija |
| GET | `/api/products/price-drops` | - | Neodamnesni padovi na ceni |
| GET | `/api/products/recent` | - | Neodamna dodadeni proizvodi |
| GET | `/api/products/{id}` | - | Detali za proizvodot so ponudite od site marketi |
| GET | `/api/products/{id}/prices` | - | Samo ponudite (tabela za sporedba) |
| GET | `/api/products/{id}/price-history?days=30` | - | Istorija na ceni po market |
| GET | `/api/products/{id}/related` | - | Proizvodi od istata kategorija |
| GET | `/api/categories` | - | Drvo na kategorii so broj na proizvodi |
| GET | `/api/categories/{slug}/products` | - | Proizvodi od kategorija (zaedno so potkategoriite) |
| GET | `/api/markets` | - | Marketi so brojki i posledno azuriranje |
| GET | `/api/markets/{idOrSlug}/products` | - | Proizvodi dostapni vo market |
| POST | `/api/basket/compare` | - | Sporedba na listata za pazaruvanje `{items: [{productId, quantity}]}` |
| GET | `/api/stats` | - | Statistiki za pocetnata stranica |
| GET / POST / DELETE | `/api/favourites[/{productId}]` | korisnik | Omileni proizvodi (`/ids` za ikonite so srce) |
| GET / POST / PUT / DELETE | `/api/alerts[/{id}]` | korisnik | Izvestuvanja za ceni; `/notifications`, `/mark-seen` |
| POST | `/api/admin/scrape/{marketSlug}` ili `/scrape/all` | admin | Startuva scrape (202, se izvrsuva vo pozadina) |
| GET | `/api/admin/scrape/logs[/{marketSlug}]` | admin | Zapisi od scrape-ovite |
| GET | `/api/admin/stats` | admin | Statistiki za kontrolnata tabla |
| GET / PUT | `/api/admin/products[/{id}]` | admin | Upravuvanje so proizvodi |
| POST | `/api/admin/products/{id}/merge` | admin | Go spojuva `{sourceProductId}` vo `{id}` |
| POST | `/api/admin/market-products/{id}/detach` | admin | Ja odvojuva ponudata vo poseben proizvod |
| POST | `/api/admin/products/reclassify` | admin | Povtorna avtomatska kategorizacija |
| POST | `/api/admin/products/rematch?dryRun=` | admin | Izvrsuva (ili proben prikaz na) fuzzy povrzuvanje megju marketite |
| GET / POST | `/api/admin/images/status`, `/images/start`, `/images/stop` | admin | Pozadinsko prebaruvanje sliki na proizvodi |

---

## Zabeleski

- Scrape-uvanjeto e samo za akademski celi. Scraper-ite se ograniceni po brzina i se izvrsuvaat nokje.
- **Se prikazuvaat samo proizvodi sto gi prodavaat najmalku dva marketa** (`app.catalog.min-markets`). Sekoja cena sepak se prezema i cuva, zatoa sto se potrebni za povrzuvanjeto i istorijata, a administratorite gi gledaat site proizvodi za da mozat da gi povrzat nepovrzanite.
- Marketite ne objavuvaat sliki od proizvodite. Pozadinska zadaca (`ProductImageService`) go zema prviot rezultat od prebaruvanje sliki na Bing za sekoj prikazan proizvod bez slika; baranjeto e najkratkoto ime od marketite bez skratenici ("brend + proizvod + golemina"). Google Images ne moze da se prebaruva avtomatski (gi blokira skriptiranite baranja), pa se koristi Bing. Se koristi originalnata slika ako se vcituva, inaku kesiranata minijatura na Bing. Slikite postaveni od administrator nikogas ne se zamenuvaat, a frontend-ot prikazuva generirana zamenska slika ako nekoja slika ne se vcita.
