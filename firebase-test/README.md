# Lokalne środowisko Firebase

Ten katalog zawiera konfigurację emulatorów dla nowej implementacji kont. Uruchom z tego katalogu przy użyciu Firebase CLI:

```powershell
firebase emulators:start --project demo-focushydrate --only auth,firestore
```

Projekt `demo-focushydrate` izoluje próby od danych produkcyjnych. Test Androida korzysta z lokalnych portów przekierowanych przez ADB. Główna aplikacja nadal korzysta z istniejącego mechanizmu kont.

## Kryteria sprawdzenia

- Konto A może zapisać i odczytać własną historię. Konto B oraz sesja anonimowa otrzymują odmowę dla tej historii.
- Klient otrzymuje odmowę odczytu starej kolekcji kont.
- Konto A tworzy punkt z własnym UID. Konto B czyta punkt, dodaje własną opinię i głosuje, lecz otrzymuje odmowę przy próbie modyfikacji cudzych głosów lub usunięcia cudzego punktu.
- Weryfikacja nowego adresu e-mail musi zakończyć się przed pokazaniem go w ustawieniach jako aktualnego.

## Przełączenie istniejących kont

Ustal z administratorem zakres danych i wykonaj kopię na środowisku testowym. W uprzywilejowanym narzędziu uzgodnij mapowanie dotychczasowych identyfikatorów kont i anonimowych UID na nowe UID. Sprawdź sposób importu haseł lub procedurę resetu. Przenieś historię, punkty, opinie i klucze głosów. Lokalne dane aplikacji wymagają przepisania na nowy identyfikator po potwierdzonym zalogowaniu. Porównaj liczebność historii i jej wybrane wpisy przed i po próbie. Wdrożenie wymaga decyzji właściciela środowiska po pozytywnych testach migracji i opisaniu powrotu do poprzedniej wersji.

## Automatyczna weryfikacja reguł

Uruchom w tym katalogu z JDK 25 i Node 22:

```powershell
npx --yes firebase-tools emulators:exec --project demo-focushydrate --only auth,firestore "node verify-rules.mjs"
```

Skrypt tworzy konta wyłącznie w lokalnym emulatorze. Sprawdza izolację historii, odmowę dostępu do starej kolekcji kont oraz uprawnienia właściciela punktu, autora opinii i głosującego. Test nie uruchamia klienta Androida ani migracji danych.

## Weryfikacja klienta Android

Przed uruchomieniem testu podłącz emulator Android, wykonaj przekierowanie portów i uruchom skrypt z tego katalogu.

```powershell
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
npx --yes firebase-tools emulators:exec --project demo-focushydrate --only auth,firestore '..\project\gradlew.bat -p ..\project --offline :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.focushydrate.FirebaseAccountsEmulatorTest -Pandroid.testInstrumentationRunnerArguments.firebaseEmulators=true'
```

Test korzysta z osobnej instancji Firebase o identyfikatorze projektu demo. Zgoda na lokalne HTTP dotyczy adresu pętli zwrotnej w wariancie debug.

## Próba mapowania i decyzja o hasłach

Uruchom `node verify-migration-plan.mjs`, aby odtworzyć próbę mapowania na fikcyjnych danych. Zachowanie starego identyfikatora profilu jako nowego Firebase UID utrzymuje klucze danych lokalnych oraz autorstwo punktów i opinii. Kopie z różnych anonimowych UID zbierz według identyfikatora profilu. Rozbieżne wpisy tego samego dnia wymagają decyzji przed zapisaniem kopii, również gdy jedna wersja zawiera zero.

Obecny klient używa PBKDF2-HMAC-SHA1 z 210 000 iteracji. Firebase Import Users dokumentuje limit 120 000 dla importu PBKDF_SHA1. Plan produkcyjny zakłada utworzenie kont pod dotychczasowymi UID i nadanie nowych haseł przez odzyskiwanie dostępu po potwierdzeniu adresów z właścicielami kont. Dotychczasowe adresy nie były weryfikowane. Przed przełączeniem administrator musi potwierdzić, którzy użytkownicy mogą odzyskać konto pocztą, i zapewnić osobną ścieżkę dla pozostałych.

[Dokumentacja importu Firebase Authentication](https://firebase.google.com/docs/auth/admin/import-users)

## Kompilacja z nowym logowaniem

Przełącznik kompilacji dla środowiska testowego działa w wariantach debug i release. Umieść konfigurację osobnego projektu Firebase w `project/app/src/debug/google-services.json` i włącz logowanie Email/Password oraz przetestowane reguły w tym projekcie. Użyj fikcyjnych danych. Komenda z katalogu repozytorium:

```powershell
.\project\gradlew.bat -p project :app:assembleDebug '-PfocusHydrate.firebaseAccounts=true'
```

Tak zbudowany klient wybiera mechanizm Firebase Authentication w normalnym ekranie logowania i ustawieniach konta. Bez przełącznika oba warianty używają dotychczasowego mechanizmu. APK testowy jest zapisywany w standardowym katalogu debug, więc przed przygotowaniem APK do oddania zbuduj ponownie wybraną konfigurację.

Do sprawdzenia minifikacji użyj `:app:assembleRelease` z tym samym przełącznikiem. Dla próby uruchomienia wersji release wskaż konfigurację osobnego projektu w `project/app/src/release/google-services.json` i użyj uzgodnionego klucza podpisującego. Domyślna konfiguracja repozytorium buduje APK release bez podpisu.
