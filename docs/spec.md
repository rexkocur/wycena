# Wycena działki w Wiśle

## Cel

Skrypt [wycen_dzialke.py](../wycen_dzialke.py) pobiera transakcje działek z Rejestru Cen Nieruchomości (RCN) GUGiK dla obszaru Wisły, oblicza orientacyjną wartość działki i tworzy raport HTML z mapą.

## Zweryfikowana integracja RCN

- Endpoint WFS/WMS: `https://mapy.geoportal.gov.pl/wss/service/rcn`
- WFS: `2.0.0`
- Warstwa WFS: `ms:dzialki`
- Format WFS: `application/gml+xml; version=3.2` (usługa nie obsługuje GeoJSON)
- Warstwa WMS dla mapy: `dzialki`
- Układ filtra: `EPSG:4326`; kolejność osi WFS 2.0: `minLat,minLon,maxLat,maxLon`
- Pola używane do obliczeń: `dzi_pow_ewid` lub `nier_pow_gruntu` (hektary) oraz `dzi_cena_brutto` lub `nier_cena_brutto` (zł)

Domyślny obszar Wisły to `49.60,18.75,49.70,18.90,EPSG:4326`.

## Metoda wyceny

1. Pobierz rekordy RCN w BBOX Wisły.
2. Zachowaj dodatnie ceny oraz powierzchnie.
3. Przelicz powierzchnię z hektarów na m² i wyznacz cenę jednostkową.
4. Usuń wartości odstające regułą $1.5 \times IQR$.
5. Podaj estymacje metodą mediany i średniej.

Wynik ma charakter informacyjny i nie jest operatem szacunkowym.

## Uruchomienie

Wymagany jest Python 3.10 lub nowszy. Skrypt używa wyłącznie biblioteki standardowej.

```bash
python3 wycen_dzialke.py
```

Parametry opcjonalne:

```bash
python3 wycen_dzialke.py --powierzchnia 1000 --raport raport_1000m2.html
python3 wycen_dzialke.py --bbox "49.61,18.80,49.66,18.90,EPSG:4326"
```

## Raport HTML i mapa

Domyślny raport to `raport_wisla.html`. Zawiera podsumowanie estymacji, zakres cen, liczbę analizowanych transakcji oraz mapę Wisły.

Mapa używa kafelków OpenStreetMap przez Leaflet. W kontrolce warstw można włączyć nakładkę WMS RCN „działki” GUGiK. Raport wymaga połączenia z internetem, aby pobrać Leaflet i kafelki mapy.

## Ograniczenia

- Dane zależą od bieżącej dostępności i kompletności usługi RCN.
- Analiza nie uwzględnia przeznaczenia działki, uzbrojenia, dostępu do drogi, nachylenia ani cech prawnych.
- Nakładka RCN prezentuje dane rejestrowe, a nie wskazuje działki będącej przedmiotem wyceny.