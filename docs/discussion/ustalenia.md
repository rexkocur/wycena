# Ustalenia z dyskusji

## Cel

Przygotować skrypt wyceniający orientacyjną wartość działki o powierzchni 875 m² w Wiśle na podstawie danych Rejestru Cen Nieruchomości (RCN) GUGiK oraz wygenerować czytelny raport z mapą.

## Zweryfikowane fakty techniczne

- Endpoint usług RCN: `https://mapy.geoportal.gov.pl/wss/service/rcn`.
- Usługa WFS 2.0.0 udostępnia warstwy `ms:budynki`, `ms:lokale`, `ms:dzialki` i `ms:powiaty`.
- Do analizy działek używana jest warstwa `ms:dzialki`.
- WFS nie obsługuje `application/json`; wymagany format to `application/gml+xml; version=3.2`.
- WFS 2.0 z `EPSG:4326` stosuje kolejność osi `latitude,longitude`; działający BBOX Wisły to `49.60,18.75,49.70,18.90,EPSG:4326`.
- Pola powierzchni to `dzi_pow_ewid` i alternatywnie `nier_pow_gruntu`; wartości są w hektarach.
- Pola ceny to `dzi_cena_brutto` i alternatywnie `nier_cena_brutto`; wartości są w złotych.
- WMS RCN udostępnia warstwę `dzialki`, używaną w raporcie jako opcjonalna nakładka na OpenStreetMap.

## Wdrożone rozwiązanie

- [Skrypt wyceny](../../wycen_dzialke.py) używa wyłącznie standardowej biblioteki Pythona.
- Skrypt pobiera GML, przelicza hektary na m², usuwa wartości odstające metodą $1.5 \times IQR$ i podaje estymację medianą oraz średnią.
- Skrypt generuje [raport HTML](../../raport_wisla.html) z metrykami, opisem metody, mapą OpenStreetMap oraz przełączalną nakładką WMS RCN.

## Wynik uruchomienia z 2026-08-25

Dla powierzchni 875 m² skrypt pobrał 1 532 rekordy i wykorzystał 232 po filtrowaniu odstających obserwacji.

- Mediana: 175,36 zł/m²; estymacja: 153 436,19 zł.
- Średnia: 282,61 zł/m²; estymacja: 247 280,56 zł.
- Zakres cen po filtracji: 0,14–1 535,09 zł/m².

## Zastrzeżenia

Wynik ma charakter informacyjny, nie jest operatem szacunkowym i nie uwzględnia m.in. przeznaczenia działki, uzbrojenia, dostępu do drogi, nachylenia terenu ani ograniczeń prawnych. Raport potrzebuje internetu, aby pobrać bibliotekę Leaflet, kafelki OpenStreetMap i nakładkę WMS RCN.
