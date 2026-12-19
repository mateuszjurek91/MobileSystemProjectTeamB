# Water Checker

## M1 — Weryfikacja źródeł

Zadanie badawcze. Wybierz 1–3 miejscowości z dokumentami publicznymi. Zacznij od [GIS](https://www.gov.pl/web/gis/woda-uzytkowa-i-kranowka) i [MPWiK Warszawa](https://www.mpwik.com.pl/view/warszawska-kranowka--jak-czytac-wyniki-badan-mpwik). Sprawdź lokalny sanepid i wodociągi.

Dla każdego źródła zapisz URL, wydawcę, datę, rodzaj dokumentu, zakres terytorialny, dostępny format, warunki ponownego użycia oraz sposób odświeżania. Oddziel wyniki pomiarów od oceny sanitarnej i komunikatów o ograniczeniach. Poszukaj oficjalnych danych przestrzennych dla stref. Wynikiem ma być tabela źródeł i propozycja pilotażu z przynajmniej jednym sprawdzonym rekordem albo opisem konkretnej luki. API, granice i pokrycie Polski wymagają potwierdzenia.

## M2 — Dane i wyszukiwarka

Po M1 przygotuj mały wersjonowany zbiór danych i wyszukiwanie po miejscowości. Zacznij od `ui/screens/MapScreen.kt`. Rekord powinien zawierać miejscowość, wodociąg lub strefę, zakres, typ dokumentu, datę publikacji lub pomiaru, URL i fakty dostępne w źródle. Jednostki zapisuj jawnie. Wyszukiwanie obsługuje polskie znaki, wielkość liter, kilka stref w jednej miejscowości i brak wyników.

Odbiór: użytkownik otwiera źródło z wyniku i widzi datę oraz zakres. Dane archiwalne mają widoczną datę. Brak aktualnej oceny wyświetla „Brak aktualnych danych”. Twardość i pH nie wyznaczają statusu sanitarnego. Sprawdź miejscowość z wynikiem, bez wyniku i z kilkoma strefami. Zacznij od zasobu lokalnego. Import automatyczny lub Firestore uzasadnij po weryfikacji źródeł.

## M3 — Mapa

Wejście: `ui/screens/MapScreen.kt` i `project/app/src/main/assets/map/index.html`. Dodaj przełączanie „Punkty wody” i „Jakość wody”. W pierwszej warstwie zachowaj dodawanie punktów, opinie i grupowanie. Drugą warstwę oprzyj na zweryfikowanych rekordach. Dokładne poligony wyświetlaj tam, gdzie źródło publikuje właściwe granice. W pozostałych miejscach pokaż neutralny marker miejscowości z opisem zakresu. Usuń fikcyjną warstwę z normalnego widoku.

Odbiór: wyszukanie miasta prowadzi do wyniku i szczegółów. Źródło i data są widoczne. Komunikat sanitarny ma też etykietę tekstową. Bez sieci widoczne dane lokalne zachowują datę, a brak kafelków ma czytelny stan. Sprawdź dodanie punktu, opinię, przełączanie warstw i istniejący `MapOfflineTest`.
