# Tend — ustalenia projektu

Stan na **8 grudnia 2026**: plan zatwierdzony, trwa implementacja. Nic nie jest
jeszcze gotowe do codziennego użytku, dopóki [roadmapa](../../ROADMAP.md) nie powie inaczej.

## Co budujemy

Osobistą aplikację „Tend” (ang. *dbać, doglądać*): zadania, „kiedy ostatnio”
(rytmy), wishlista większych zakupów i kolejka gier. Zastępuje Todoist; obecne
zadania właściciel przepisze ręcznie.

- Telefon: **w pełni natywna** aplikacja (Kotlin + Jetpack Compose), bez WebView i PWA.
- Komputer: strona w przeglądarce.
- Dane: jeden kontener Dockera w homelabie (serwer + SQLite), dostęp z zewnątrz
  przez Cloudflare Tunnel, bez VPN.
- Dla jednej osoby.

## Zasada nr 1: spokojnie i bez obowiązków (ADHD)

Aplikacja nie może stać się kolejnym obowiązkiem ani ścianą funkcji, ale ma mieć
fajne, przyjemne rzeczy.

- Zapis to tytuł + Enter. Reszta jest opcjonalna.
- Bez streaków, czerwonych stosów zaległości i liczników na ikonie.
- Rytmy tylko obserwują; przypomnienia włącza się samemu.
- Zaawansowane rzeczy (podzadania, sekcje, filtry) nie zaśmiecają ekranu, dopóki
  się ich nie użyje.
- Fajne rzeczy nagradzają, a nie wymagają: animacja i haptyka przy odhaczeniu,
  „stać cię już na monitor”, losowanie gry.

Właściciel uważa, że zbyt restrykcyjne podejście też byłoby złe — dostroimy to
na prawdziwym używaniu.

## Zadania

Bardzo szybki zapis, lokalnie na telefonie, synchronizacja w tle. Projekty, tagi,
priorytety, podzadania, cykliczność, natywne przypomnienia w czasie rzeczywistym,
widżet i kafelek w panelu szybkich ustawień. Osobno: kiedy się zajmę, deadline
i przypomnienie. Dziś jest widokiem, nie tagiem. Długie plany (Vim, Dvorak) mają
notatkę i kroki.

## Rytmy

Pojedyncze wykonania: golenie, paznokcie, kołdra, kurze, czyszczenie komputera.
„Ostatnio 6 dni temu · zwykle co 8–11 dni”. Dopisywanie wstecz, poprawianie, cofanie.
Rytm można zaplanować jako zadanie; odhaczenie zapisuje wykonanie raz.

## Zakupy

Większe rzeczy. Każda porównywana osobno z saldem jednego konta w Sure: procent,
brakująca kwota albo saldo po zakupie. Bez skarbonek i planowania wydatków.

## Gry

Własna kolejka ze statusem, czas gry i osiągnięcia ze Steama. Długość gry z
HowLongToBeat albo IGDB — do sprawdzenia, co da się legalnie i stabilnie pobierać.

## Wygląd

Material 3, z wyczuciem. Ciemny grafit z przygaszoną zielenią. Pływająca,
półprzezroczysta kapsułka z rozmyciem tła („Liquid Glass, ale MD3”). Płynne,
szybkie animacje, które nigdy nie blokują kolejnej akcji.

## Logowanie i dostęp

Strona schowana za Cloudflare Access (logowanie Google). Aplikacja na telefonie
ma w ustawieniach adres serwera i dane tokenu serwisowego Access, które wysyła
w nagłówkach. Serwer dodatkowo sprawdza token Access, więc obejście tunelu nic nie da.

## Powiadomienia

Przypomnienia ustawia telefon (systemowe alarmy) — działają co do minuty, także
offline. Zmiany z komputera docierają przez pusty sygnał „zsynchronizuj się”
z Firebase (bez treści zadań).

Szczegóły: [decyzje](../product/decisions.md), [architektura](../engineering/architecture.md),
[self-hosting](../operations/self-hosting.md).
