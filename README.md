# Wycena Wisła - aplikacja webowa

## Uruchomienie

W pierwszym terminalu uruchom API Spring Boot:

```bash
cd backend
mvn spring-boot:run
```

W drugim terminalu uruchom Angular:

```bash
cd frontend
npm start
```

Otwórz `http://localhost:4200`.

### Błąd certyfikatu RCN

Jeżeli endpoint RCN zwraca `PKIX path building failed`, JVM nie ufa łańcuchowi Certum używanemu przez `mapy.geoportal.gov.pl`. Przygotuj lokalny truststore projektu:

```bash
bash scripts/setup-rcn-truststore.sh
```

Następnie uruchom backend poleceniem wypisanym przez skrypt. Skrypt kopiuje domyślny truststore JVM, dodaje wyłącznie zweryfikowany certyfikat pośredni `Certum DV TLS G2 R39 CA` i nie wyłącza weryfikacji TLS.

Jeżeli środowisko używa firmowego proxy TLS, zamiast Certum trzeba zaimportować do truststore certyfikat CA tego proxy, zgodnie z polityką IT.

## Dostępne przepływy

- **Analizuj RCN**: pobiera bieżące transakcje działek z WFS GUGiK.
- **Analizuj CSV ASK**: analizuje wcześniej wyeksportowane oferty Otodom z pliku CSV.
- **Parsuj HTML Otodom**: wyciąga widoczne oferty z zapisanego pliku HTML do tabeli aplikacji.

Backend udostępnia odpowiednio endpointy `GET /api/rcn/analyze`, `POST /api/ask/analyze` oraz `POST /api/otodom/parse`. Filtrowanie cen stosuje regułę $1.5 \times IQR$.