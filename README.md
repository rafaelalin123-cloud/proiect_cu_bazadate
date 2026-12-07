# Asistent Nutriție (versiunea beta)

Proiect făcut în Java cu Maven. Este o aplicație web care rulează local, în browser, și ne ajută să vedem ce conține un aliment (proteine, grăsimi, zaharuri, sare etc.).

Datele despre produse vin de pe **Open Food Facts** (un API gratuit, fără cheie). Conturile, istoricul și favoritele se salvează într-o bază de date **SQLite**, într-un fișier local.

## Ce poate face aplicația

- **Conturi:** te poți înregistra și poți face login cu nume de utilizator și parolă. Fiecare cont are datele lui.
- **Căutare de produse:** scrii numele unui produs și vezi valorile nutriționale la 100 g, Nutri-Score, grupul NOVA și ingredientele.
- **Indicatori „semafor":** pentru grăsimi, grăsimi saturate, zaharuri și sare aplicația arată dacă valoarea e scăzută, medie sau ridicată.
- **Istoric:** produsele deschise se salvează automat (ultimele 50). Istoricul se poate șterge.
- **Favorite:** poți adăuga un produs la favorite și îl găsești într-o listă separată.

## Cum rulez proiectul

Ai nevoie de IntelliJ IDEA, JDK 17 sau mai nou și internet.

1. Deschide în IntelliJ fișierul `pom.xml` (File → Open → alegi `pom.xml` → Open as Project).
2. Așteaptă să se descarce dependențele Maven.
3. Deschide `src/main/java/com/nutriai/Main.java` și apasă săgeata verde de lângă `main`.
4. Se deschide singur browserul la `http://localhost:8080`. Dacă nu se deschide, intri tu manual pe adresa afișată în consolă.
5. Creezi un cont și te conectezi.

Pentru oprire, apeși butonul roșu Stop din IntelliJ.

## Scenariu demo (3 facilități)

Așa arătăm aplicația la prezentare:

1. **Cont:** creăm un cont nou și facem login. Parola nu se salvează în clar, ci ca hash.
2. **Căutare produs:** căutăm un produs (de exemplu „nutella" sau „lapte") și arătăm valorile nutriționale și indicatorii semafor.
3. **Istoric și favorite:** adăugăm produsul la favorite, apoi oprim și pornim din nou aplicația. După un nou login, istoricul și favoritele sunt tot acolo, pentru că sunt salvate în SQLite.

## Baza de date

- Fișierul se creează automat la prima pornire: `data/nutriai.db`.
- Locul se poate schimba cu variabila de mediu `NUTRIAI_DB`.
- Tabele:
  - `users` – id, username, password_hash, created_at
  - `history` – produsele deschise de fiecare utilizator
  - `favorites` – produsele favorite ale fiecărui utilizator
- Produsele se salvează și ca JSON, în coloana `product_json`.
- Pentru a șterge totul, oprim aplicația și ștergem folderul `data/`.

## Securitate (pe scurt)

- Parolele sunt hash-uite cu PBKDF2-HMAC-SHA256, cu salt aleatoriu și 120.000 de iterații.
- După login, serverul trimite un cookie de sesiune (`HttpOnly`, `SameSite=Strict`). Sesiunile sunt ținute în memorie 12 ore, deci după repornire trebuie să ne logăm din nou.
- Serverul ascultă doar pe `localhost`.
- Nu există recuperare de parolă în această versiune.

## Teste unitare

Am adăugat teste cu **JUnit 5**, în folderul `src/test/java`. În total sunt **46 de teste** și toate trec.

| Clasa de test | Ce verifică | Nr. teste |
|---|---|---|
| `PasswordHasherTest` | parola corectă/greșită, salt-ul diferit la fiecare hash, formatul hash-ului, date invalide | 11 |
| `ProductTest` | metoda `hasNutritionData` (cu și fără valori nutriționale) | 8 |
| `NutritionServiceTest` | pragurile semaforului (scăzut / mediu / ridicat) pentru grăsimi, grăsimi saturate, zaharuri și sare, inclusiv valorile de la limită | 27 |

Cum rulăm testele:

- în IntelliJ: panoul **Maven** din dreapta → Lifecycle → dublu-click pe **test**;
- sau apăsăm săgeata verde de lângă o clasă de test.

La final trebuie să apară `Tests run: 46, Failures: 0, Errors: 0` și `BUILD SUCCESS`.

Testele nu au nevoie de internet și nu ating baza de date reală.

## Rulare din terminal (opțional)

Funcționează doar dacă Maven este instalat și adăugat în PATH.

```
mvn test
mvn compile exec:java

mvn package
java -jar target/nutrition-assistant-1.0.0-beta.jar
```

## Structura proiectului

```
├── pom.xml
├── README.md
└── src
    ├── main
    │   ├── java/com/nutriai
    │   │   ├── Main.java                        # pornește baza de date, serverul și browserul
    │   │   ├── web/WebServer.java               # serverul local și endpoint-urile JSON
    │   │   ├── web/SessionManager.java          # sesiunile (cookie)
    │   │   ├── service/NutritionService.java    # căutare și indicatori semafor
    │   │   ├── service/AuthService.java         # înregistrare și login
    │   │   ├── client/OpenFoodFactsClient.java  # comunicarea cu API-ul Open Food Facts
    │   │   ├── db/Database.java                 # conexiunea și crearea tabelelor
    │   │   ├── db/UserRepository.java           # tabelul users
    │   │   ├── db/ProductRepository.java        # istoric și favorite
    │   │   ├── security/PasswordHasher.java     # hash de parole
    │   │   ├── model/                           # Product, NutrientIndicator, Account
    │   │   └── exception/                       # ApiException, StorageException
    │   └── resources/web/index.html             # interfața (HTML, CSS, JS)
    └── test/java/com/nutriai
        ├── model/ProductTest.java
        ├── security/PasswordHasherTest.java
        └── service/NutritionServiceTest.java
```

## Probleme frecvente

- **Nu se deschide browserul:** intrăm manual pe adresa din consolă (de obicei `http://localhost:8080`).
- **Portul 8080 e ocupat:** aplicația încearcă automat porturile 8081–8090. Adresa corectă apare în consolă.
- **Eroare 503 de la Open Food Facts:** serverul lor e uneori suprasolicitat. Aplicația reîncearcă singură, iar dacă tot nu merge, încercăm peste câteva minute.
- **Eroare la baza de date la pornire:** verificăm dacă avem drept de scriere în folderul proiectului sau setăm `NUTRIAI_DB`.
- **`mvn` nu este recunoscut în terminal:** Maven nu e instalat global. Folosim panoul Maven din IntelliJ.

## Pe viitor

Trebuie sa implementez AI, rețete și înlocuitori pentru alimente.

