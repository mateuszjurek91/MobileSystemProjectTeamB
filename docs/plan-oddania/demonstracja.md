# Demonstracja FocusHydrate

Użyj emulatora lub telefonu zgodnego z wymaganiami projektu. W próbie z Firebase Authentication użyj wyłącznie osobnego środowiska testowego i fikcyjnego konta. Konfigurację tej wersji opisuje [katalog Firebase](../../firebase-test/README.md).

1. Otwórz aplikację i zarejestruj konto testowe. Pomiń kalkulator celu albo przejdź przez niego z przykładowymi danymi.
2. Dodaj 250 ml. Pokaż zmianę licznika, wypełnienia butelki i procentu celu. Dodaj inną ilość i cofnij ostatnią porcję.
3. Otwórz statystyki. Zmień okres i wybierz dzień w kalendarzu. Przełącz język w ustawieniach, jeżeli prezentujesz oba tłumaczenia.
4. Włącz przypomnienia, wybierz odstęp i godziny. Wyślij testowe powiadomienie. Przypomnienia obowiązują codziennie w ustawionym przedziale godzinowym.
5. Na mapie pokaż punkty uzupełniania wody i opinie.
6. Wyłącz sieć. W otwartej aplikacji zapisz porcję. Włącz sieć po demonstracji. Potwierdź zachowanie wpisu po ponownym otwarciu.

## Granice prezentacji

Zweryfikowana jest synchronizacja dwóch sesji na emulatorach usług, a produkcyjne przejście istniejących kont wymaga migracji. Standardowy APK debug używa dotychczasowego logowania.

Lokalny artefakt po kompilacji to `project/app/build/outputs/apk/debug/app-debug.apk`. Linki do poleceń, kryteriów i stanu prac znajdują się w [indeksie oddania](README.md).
