# Interfejs Android

Wspólne kryteria F2–F6. Zachowaj paletę, komponenty Compose i lokalizację PL/EN. Używaj ról kolorów motywu, czytelnych stanów wyboru i obszarów dotyku co najmniej 48 dp. Po każdym zadaniu skompiluj i ręcznie sprawdź typowy ekran oraz wąski ekran przy dużej czcionce.

## F1 — Audyt emulatora

Przejdź logowanie, licznik, statystyki, mapę, ustawienia i zegar. Sprawdź PL/EN, skalę tekstu 100% i 200%, stan pusty, błąd oraz typową udaną akcję. Oddaj listę usterek z ekranem, krokami, wynikiem, priorytetem i zrzutem, jeśli możliwy. Wskaż elementy do poprawy w F2–F6.

## F2 — Licznik i motyw

`ui/screens/TrackerScreen.kt`, `ui/theme/`. Zachowaj animowaną butelkę, dodawanie jednym dotknięciem, cofanie i własną porcję. Zestaw czytelnie ilość, cel i tekstowy procent. Przy małej wysokości pierwszeństwo ma akcja dodawania. Sprawdź 0%, osiągnięcie i przekroczenie celu. Zachowaj uproszczony nagłówek bez ikony informacji, wersji i statusu Firebase.

## F3 — Statystyki

`ui/screens/StatisticsScreen.kt`. Uporządkuj filtry, sumę, średnią i wykres. Zapewnij odkrywalność wszystkich okresów przy dużym tekście. Uczytelnij szczegóły dnia i odróżnij zaznaczony dzień, dzisiaj, brak wpisu, zapisane zero oraz datę przyszłą. Porównaj liczby z przygotowaną historią i sprawdź pusty okres.

## F4 — Ustawienia i formularze

`ui/screens/SettingsScreen.kt`, `AuthScreen.kt`, `AccountUi.kt`. Zgrupuj cel, przypomnienia, język i konto. Zachowaj jasny podział między resetem dnia, wylogowaniem i usunięciem konta. W logowaniu wyeksponuj tytuł i akcję, pokaż błędy przy odpowiednich polach, sprawdź klawiaturę. Dopasuj opis przechowywania kont po D1.

## F5 — Przypomnienia

`ui/screens/ReminderSettings.kt`, `reminders/ReminderPlan.kt`, `ReminderSettingsTest`. Przypomnienia działają codziennie w ustawionych godzinach. Zaznaczony interwał ma stały obrys. Pole Od/Do utrzymuje obrys po zapisie, anulowanie zachowuje poprzedni wybór i godziny. Pokaż błąd niepoprawnego zakresu bez samoczynnej zmiany drugiej godziny. Sprawdź harmonogram po zalogowaniu porcji, odmowie zgody i restarcie urządzenia.

## F6 — Dostępność i języki

Przejdź wszystkie zmienione ekrany z TalkBack. Sprawdź fokus po dialogach, nazwy ikon, odczyt stanu wyboru i wyniku po dodaniu wody. Uzupełnij PL/EN, usuń widoczne teksty prototypowe, sprawdź format daty, czasu i jednostek oraz przewijanie przy 200%.
