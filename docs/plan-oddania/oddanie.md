# Zakres i oddanie

## Z1 — Zakres zaliczenia

Porównaj aktualne kryteria prowadzącego, jeśli są dostępne, z `../../README.md` oraz `M1-Brief.docx` w katalogu nad repozytorium. Udokumentuj rezygnację z Mineral Waters. Ustal, czy pilotaż Water Checkera na mapie spełnia wymagania. Wypisz wymagane formaty oddania. Odbiór: tabela „wymaganie / dowód / brak / decyzja”. Oznacz brakujące materiały jako niepotwierdzone.

## Z2 — Testy końcowe

Z katalogu repozytorium wykonaj:

```powershell
.\project\gradlew.bat -p project :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\project\gradlew.bat -p project :app:connectedDebugAndroidTest --no-configuration-cache
```

Sprawdź na wąskim emulatorze i na telefonie, jeśli dostępny. Przejdź rejestrację, logowanie i błędne hasło, pierwszy start, dodawanie i cofanie porcji, cel, restart, statystyki, mapę online/offline, Water Checker, uprawnienia do powiadomień, harmonogram, zmianę języka, wylogowanie i usunięcie testowego konta. Uwzględnij minimalne API projektu oraz aktualny emulator. W raporcie podaj urządzenie, wersję, komendę i wynik. Oddanie wymaga usunięcia błędów blokujących główne scenariusze.

## Z3 — Materiały

Uaktualnij główny README i istniejące diagramy, jeśli przepływy się zmieniły. Opisz uruchomienie z czystego checkoutu, zakres M1 i stan końcowy, dane i prywatność, offline, źródła mapy oraz ograniczenia pokrycia. Przygotuj APK odpowiedni do wymagań, zrzuty i scenariusz demonstracji. Dodaj nagranie lub prezentację, jeśli wymaga tego Z1. Sprawdź instalację APK i odtworzenie demonstracji na czystym środowisku. Przekaż lokalizację plików właścicielowi repozytorium.
