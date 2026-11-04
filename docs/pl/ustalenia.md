# Rytli — ustalenia projektu

Stan na **4 listopada 2026**: dokumentacja i przygotowanie repozytorium.
Aplikacja nie jest jeszcze zaimplementowana ani wdrożona.

## Co budujemy

Osobistą aplikację łączącą zadania, zapisywanie okresowych czynności, wishlistę
większych zakupów i kolejkę gier. Ma zastąpić Todoist. Obecne zadania właściciel
przepisze ręcznie; synchronizacja z Todoist nie jest potrzebna.

Na telefonie ma działać natywne APK. Urządzenie to Google Pixel z Androidem 17
według informacji właściciela; dokładny model i wersja systemu wymagają sprawdzenia.
Na komputerze korzystamy z przeglądarki. Dane przechowuje prywatny serwer w homelabie,
dostępny również poza domem bez VPN. Początkowo aplikacja jest dla jednej osoby.

## Zadania

Najważniejsze jest bardzo szybkie zapisywanie myśli. Sam tytuł wystarcza do zapisu;
wybieranie projektu czy daty jest opcjonalne. Telefon zapisuje lokalnie i synchronizuje
w tle. Można od razu wpisywać kolejne zadanie bez ponownego otwierania formularza.

Potrzebne są projekty i sekcje, tagi, priorytety, podzadania, filtry, cykliczność,
historia i natywne przypomnienia. Osobno przechowujemy:

- kiedy chcę się tym zająć;
- do kiedy musi być gotowe, czyli deadline;
- kiedy aplikacja ma przypomnieć.

Przesunięcie planu nie przesuwa automatycznie deadline'u. Nie ma wymogu nadawania
daty każdemu zadaniu. Długie tematy, np. nauka Vima lub Dvoraka, mogą zawierać kroki
i notatkę; krótkie czynności, np. odkurzanie czy zmywarka, trafiają szybko do Inboxu
lub widoku Dziś. Dziś jest widokiem aplikacji, a nie tagiem utrzymywanym ręcznie.

## Rytmy

Zapisujemy pojedyncze wykonania: golenie, obcięcie paznokci, pranie kołdry,
ścieranie kurzu czy czyszczenie komputera. Pokazujemy czas od ostatniego wykonania,
historię oraz częstotliwość wynikającą z danych. Można dopisać wcześniejsze wykonanie,
poprawić datę i cofnąć przypadkowe kliknięcie.

Przypomnienia są opcjonalne i domyślnie wyłączone. Sam upływ czasu nie zamienia
obserwowanej czynności w zaległe zadanie. Ilości, czas ćwiczeń i codzienne serie
nie są obecnym zakresem.

Wybrany kierunek projektu: czynność można zaplanować jako zadanie. Zaplanowanie
nie zapisuje wykonania; odhaczenie zadania zapisuje je raz także w historii rytmu.

## Większe zakupy i Sure

Chodzi o rzeczy takie jak telefon, monitor, komputer, waga czy myszka.
W pierwszej wersji korzystamy z salda jednego wybranego konta w Sure i ceny rzeczy.
Każdy cel porównujemy z tym saldem osobno: procent pokrycia ceny, brakująca kwota
lub hipotetyczne saldo po tym jednym zakupie. Kwoty w przykładach dokumentacji
są fikcyjne.

Nie wdrażamy rozdzielania pieniędzy na skarbonki, rezerw na wydatki, budżetowania,
prognozowania daty zakupu ani kolejności finansowania celów. To wcześniejsze pomysły,
które zostały uproszczone. Oznaczenie rzeczy jako kupionej nie tworzy transakcji
w Sure i nie odejmuje ręcznie kwoty od pobranego salda.

Pokazujemy stan i aktualność danych. Zgodność API z konkretną instalacją Sure
wymaga sprawdzenia; nie połączono jeszcze żadnego prawdziwego konta.

## Gry

Własna kolejka gier z ich statusem oraz dostępnymi danymi Steam: czasem gry
i osiągnięciami. Osiągnięcia i ukończenie fabuły są różnymi informacjami.
Automatyczne ukończenie fabuły na podstawie samych godzin nie jest wiarygodną funkcją.

Pożądana jest integracja z HowLongToBeat. Nie potwierdzono jednak oficjalnego
publicznego API ani stabilnej ścieżki automatycznego dostępu. Trzeba to zbadać;
link i ręczne wpisanie szacowanego czasu pozostają ścieżką awaryjną.

## Wygląd i obsługa

Material Design 3 jest jednym z najważniejszych wymagań. Styl ma być dopracowany,
spójny i umiarkowany. Istotne są animacje, interaktywność i oderwana od dolnej
krawędzi kapsułka nawigacyjna. Motyw ma być ciemny, ale nie musi być czarny.
Szczegóły projektu wizualnego właściciel pozostawił projektantowi.

Wybrany punkt wyjścia: grafit z przygaszoną zielenią i cztery zakładki — Zadania,
Rytmy, Zakupy, Gry. Dziś jest wewnątrz Zadań. To decyzje projektowe do zweryfikowania
na prototypie, a nie gotowe, zaakceptowane zrzuty ekranu.

Przewidujemy dopasowanie wybranych kolorów, gęstości list, widocznych szczegółów,
filtrów, widoku startowego i zachowania przypomnień. Domyślna konfiguracja ma być
od razu wygodna. Potrzebne są też natywne widżety oraz akcja w panelu szybkich ustawień.

## Dalsza praca

Nazwa wybrana na potrzeby repozytorium: **Rytli**. Kod i dokumentacja są publiczne;
dane, klucze integracji i szczegóły prywatnej instalacji pozostają prywatne.
Commity są po angielsku w formacie Conventional Commits.

Następne etapy to projekt interakcji, wspólne kontrakty danych, natywny rdzeń zadań,
synchronizacja i przeglądarka, przypomnienia oraz kolejne sekcje. Dodatkowe pomysły
są oddzielone od obowiązującego zakresu. Szczegóły zawierają
[plan etapów](../../ROADMAP.md), [rejestr decyzji](../product/decisions.md)
i [przekazanie pracy agentom](../handoff.md).
