# Plan oddania FocusHydrate

Zlecaj po jednym identyfikatorze. Wklej modelowi poniższy prompt i dołącz ten indeks oraz plik wskazany w tabeli.

> Wykonaj wyłącznie zadanie [ID] z załączonego pliku. Zacznij od wskazanych plików. Zachowaj istniejące zmiany w katalogu roboczym. Uruchom wskazane sprawdzenia. Na końcu podaj zmienione pliki, wyniki z komend oraz przypadki bez weryfikacji. Nie wykonuj push ani wdrożenia.

| Zadanie | Plik | Kolejność |
|---|---|---|
| Z1 Zakres zaliczenia | [Oddanie](oddanie.md#z1--zakres-zaliczenia) | Najpierw |
| M1 Źródła jakości wody | [Mapa](mapa.md#m1--weryfikacja-źródeł) | Równolegle z Z1 |
| F1 Audyt ekranów | [Interfejs](interfejs.md#f1--audyt-emulatora) | Przed F2–F6 |
| D1 Konta | [Dane](dane.md#d1--konta-i-dostęp) | Przed testami końcowymi |
| F2–F6 Poprawki ekranów | [Interfejs](interfejs.md) | Zlecaj pojedynczo po F1 |
| M2–M3 Wyszukiwarka i integracja | [Mapa](mapa.md) | Po M1 i decyzji Z1 |
| D2 Offline i synchronizacja | [Dane](dane.md#d2--offline-i-synchronizacja) | Po D1 |
| Z2–Z3 Testy i materiały | [Oddanie](oddanie.md) | Po ukończeniu zmian |

Mineral Waters jest usunięte z zakresu decyzją zespołu. Water Checker ma wykorzystywać prawdziwe źródła i istniejący ekran mapy. Zakres geograficzny zależy od danych. Wymagania końcowe prowadzącego pozostają do potwierdzenia.

Polecenia z katalogu repozytorium. Do szybkiego sprawdzenia zmian użyj `.\project\gradlew.bat -p project :app:compileDebugKotlin`. Zestaw końcowy jest w Z2. Ścieżki Kotlin w zadaniach są względne wobec `project/app/src/main/java/com/example/focushydrate/`.

[Macierz odbioru](odbior.md) wskazuje pokrycie testów i otwarte kryteria. [Scenariusz demonstracji](demonstracja.md) zawiera kolejność prezentowania funkcji.

> Cel zbiorczy został anulowany. Dalsze zmiany są zlecane pojedynczo. Water Checker, wyszukiwanie jakości wody i obszary wody pitnej zostały usunięte z aplikacji. Zadania M1–M3 poniżej są archiwalne.
