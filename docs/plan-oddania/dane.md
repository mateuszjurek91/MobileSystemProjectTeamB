# Konta i dane

## D1 — Konta i dostęp

Zacznij od `data/FirestoreAccountStorage.kt`, `data/Accounts.kt`, `data/HydrationBackup.kt` i `MainActivity.kt`. Obecny klient próbuje pobrać kolekcję kont wraz ze skrótami haseł. Najpierw ustal właściciela środowiska Firebase, dostępność reguł i sposób zachowania istniejących danych. Przygotuj migrację do Firebase Authentication i dokumentów przypisanych do UID. Podziel wdrożenie na implementację lokalną, sprawdzenie na środowisku testowym oraz osobną decyzję o produkcji. Nie zmieniaj reguł produkcyjnych ani danych użytkowników w ramach tego zadania.

Odbiór: rejestracja i logowanie działają w środowisku testowym, klient nie pobiera kolekcji kont ani skrótów haseł, dane prywatne są ograniczone do właściciela, a usunięcie konta ma sprawdzony zakres. Przetestuj izolację dwóch kont i udokumentuj migrację albo jej konkretny blocker.

## D2 — Offline i synchronizacja

Sprawdź `MainActivity.kt`, `data/HydrationBackup.kt` i `data/HydrationStore.kt`. Przejdź otwarcie po wcześniejszym zalogowaniu, zapis offline, restart procesu i ponowne połączenie. Ustal i przetestuj zachowanie dla równoczesnych zmian historii na dwóch urządzeniach, cofnięcia lub resetu przed synchronizacją, północy i zmiany strefy czasowej. Komunikat o faktycznym błędzie zapisu ma być zrozumiały dla użytkownika. Odbiór obejmuje zachowane wpisy po restarcie i przewidywalne rozstrzygnięcie konfliktu bez cichej utraty zapisów.
