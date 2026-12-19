# Stan prac i źródła Water Checkera

| Wymaganie | Stan i dowód | Co pozostaje |
|---|---|---|
| Mineral Waters | Wyłączone decyzją zespołu | Odnotować w materiale oddawanym |
| Water Checker | M1 opisuje wyszukiwanie miejscowości. README wyłącza je z M2. Poniżej dane pilotażowe | Potwierdzić kryteria końcowe, wdrożyć M2 i M3 |
| Przypomnienia | Harmonogram codzienny bez wyboru dni | Sprawdzić restart i dostarczenie powiadomienia |
| Materiały końcowe | W repozytorium jest README i dokumentacja architektury | Potwierdzić wymagany format oddania i przygotować aktualne materiały |

W dostępnych materiałach projektu nie znaleziono końcowej rubryki M3.

## Pilotaż Warszawy

| Źródło | Zakres i okres | Format i zastosowanie |
|---|---|---|
| [MPWiK Warszawa – twardość wody](https://www.mpwik.com.pl/view/twardosc-wody) | Woda uzdatniona w I półroczu 2026 r. Wyniki osobno dla zakładów, bez przypisania do adresów | Tabela HTML. Link do źródła i jednostkowe wartości jako dane historyczne |
| [WSSE Warszawa – woda do spożycia](https://www.gov.pl/web/wsse-warszawa/hk-woda-do-spozycia) | Właściwy miejscowo PPIS wydaje oceny sanitarne | Strona informacyjna. Nie dostarcza bieżącej klasyfikacji konkretnych zakładów |

Rekord pilotażowy. Warszawa, MPWiK, Zakład Centralny, SUW Filtry, średnia twardość 244,0 mg CaCO₃/l, maksymalna 285,0 mg CaCO₃/l, I półrocze 2026. Alternatywne rekordy z tej samej tabeli obejmują SUW Praga (241,3 / 282,0) i Zakład Północny (260,0 / 302,0). Data dotyczy okresu pomiarów. Brak zweryfikowanej aktualnej oceny sanitarnej dla tych rekordów. W aplikacji należy przedstawić to tekstowo.

Na potrzeby pilotażu można wersjonować pojedyncze fakty z odsyłaczem, bez kopiowania całych raportów i map. Warunki automatycznego importu, API i aktualne granice stref do osobnego sprawdzenia. Przy aktualizacji ręcznej porównaj nowy okres na stronie wydawcy i zachowaj źródło poprzedniego rekordu.

## Weryfikacja pilotażu mapy

Test MapOfflineTest przeszedł na emulatorze Android API 37. Obejmuje stan mapy punktów bez łączności, wyszukanie Warszawy i nieobjętego miasta oraz obecność etykiety Warszawy wyrenderowanej przez Leaflet w WebView. Po otwarciu mapy wyniki twardości pozostają dostępne. Zakres pilotażu to trzy zakłady MPWiK w Warszawie, jeden historyczny okres pomiarów i neutralny znacznik miejscowości.

## Przygotowanie artefaktu

Standardowy APK debug zbudowano lokalnie. Bieżące polecenia assembleDebug, testDebugUnitTest i lintDebug zakończyły się powodzeniem. Na API 37 przeszło 14 zwykłych testów, bez błędów i pominięć. Testy Firebase są wyłączone z przebiegu domyślnego i przeszły osobno z uruchomionymi lokalnymi usługami.

Gotowy jest [scenariusz demonstracji](demonstracja.md). Testy na fizycznym telefonie i minimalnym API, ręczny audyt TalkBack, kryteria prowadzącego oraz migracja produkcyjna nadal wymagają osobnego potwierdzenia.

## Rozszerzenie pilotażu o Kraków

Oficjalny komunikat Wodociągów Miasta Krakowa podaje średnią twardość od marca do maja 2026 r. dla ZUW Raba, Rudawa, Dłubnia i Bielany. W aplikacji pokazano średnie i neutralny znacznik miasta. Test offline na API 37 potwierdził wyszukanie KRAKOW, Warszawy i brak danych dla Lublina. [Komunikat Wodociągów Miasta Krakowa](https://wodociagi.krakow.pl/pl/aktualnosci/komunikat-o-jakosci-wody)
