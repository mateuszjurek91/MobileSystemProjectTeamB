# Stan odbioru FocusHydrate

| Zadanie | Dowód i pokrycie | Otwarte |
|---|---|---|
| Z1 Zakres | Opis M1 porównany z README. Mineral Waters skreślone decyzją zespołu. | Potwierdzenie finalnych kryteriów i formatu oddania. |
| M1 Źródła | Oficjalne historyczne pomiary dla Warszawy i Krakowa. Okres i źródło są przypisane do wyniku. | Pilotaż nie zawiera aktualnych ocen sanitarnych i oficjalnych granic stref. |
| M2 Wyszukiwanie | Test API 37 sprawdza Warszawę, Kraków bez znaków diakrytycznych i brak wyniku dla Lublina. Dane są lokalne. | Pozostałe źródła i automatyczny import zależą od dostępności danych. |
| M3 Mapa | Test WebView potwierdza renderowanie etykiety Warszawy. Test offline obejmuje zachowanie mapy punktów. | Ręczny przegląd mapy z TalkBackiem i sprawdzenie Krakowa na ekranie. |
| F1 Audyt | Testy UI rejestracji, statystyk, przypomnień i mapy na API 37. | Ręczny audyt wszystkich ekranów w obu językach. |
| F2 Licznik | Wariant 400 ml i komunikat 20% potwierdzone testem semantyki. | Odsłuch komunikatu i przegląd na wąskim fizycznym telefonie. |
| F3 Statystyki | Wybór okresu i odczyt kalendarza przy skali tekstu 200% sprawdzone testem. | Ręczna weryfikacja układu i fokusu. |
| F4 Ustawienia i formularze | Test rejestracji i walidacji haseł przy skali tekstu 200%. Przepływ Firebase otwiera licznik i zapisuje porcję. | Ręczna weryfikacja ustawień z dużym tekstem. |
| F5 Przypomnienia | Zapis, anulowanie, dostarczenie powiadomienia i odmowa zgody. Obsługa zdarzeń boot, czasu i strefy odtwarza alarm w teście. | Pełny restart urządzenia oraz próba na fizycznym telefonie. |
| F6 Dostępność | Semantyka licznika, wybór dni kalendarza oraz polskie i angielskie zasoby. | Pełna próba z aktywnym TalkBackiem. |
| D1 Konta | Reguły i klient Android zweryfikowane w lokalnym Firebase. Udana próba migracji identyfikatorów na fikcyjnych danych. | Wybór projektu docelowego, uzgodnienie resetu haseł i migracji historii, przełączenie domyślnego logowania. |
| D2 Offline i synchronizacja | Test zapisu lokalnego po ponownym otwarciu oraz dwóch niezależnych sesji na emulatorach usług. Zmiany różnych dni są zachowane. | Próba na dwóch urządzeniach. Jeżeli oba zapiszą ten sam dzień, lokalna zmiana przesłana w późniejszej transakcji ma pierwszeństwo. |
| Z2 Testy | Standardowy APK debug oraz wybrany zestaw testów dla API 37. | API 24 i fizyczny telefon. |
| Z3 Materiały | README, diagramy, [scenariusz](demonstracja.md), APK debug i niepodpisana próba release. | Docelowa konfiguracja Firebase, podpis wydania i materiały wymagane przez prowadzącego. |

Dostępny sprzęt testowy obejmuje emulator Android API 37. ADB nie wykrywa fizycznego telefonu. Lokalnie nie ma obrazu API 24. Wersja standardowa nadal używa dotychczasowego mechanizmu kont. Szczegóły lokalnych prób Firebase i przełącznika kompilacji są w [instrukcji Firebase](../../firebase-test/README.md).
