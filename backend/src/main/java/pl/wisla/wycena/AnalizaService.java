package pl.wisla.wycena;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;

@Service
public class AnalizaService {
    private final ObjectMapper objectMapper;
    public AnalizaService(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }

    public List<Miasto> szukajMiast(String query) throws IOException {
        String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&countrycodes=pl&q="
                + URLEncoder.encode(query, StandardCharsets.UTF_8);
        var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url))
                .header("User-Agent", "WycenaWisla/1.0 (lokalny-projekt)").build();
        java.net.http.HttpResponse<String> response;
        try {
            response = java.net.http.HttpClient.newHttpClient().send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Przerwano wyszukiwanie miasta.", exception);
        }
        if (response.statusCode() != 200) throw new IOException("Nominatim zwrócił HTTP " + response.statusCode());
        var root = objectMapper.readTree(response.body());
        List<Miasto> miasta = new ArrayList<>();
        for (var item : root) {
            var bounds = item.path("boundingbox");
            if (bounds.size() != 4) continue;
            String bbox = bounds.get(0).asText() + "," + bounds.get(2).asText() + "," + bounds.get(1).asText() + "," + bounds.get(3).asText() + ",EPSG:4326";
            miasta.add(new Miasto(item.path("display_name").asText(), bbox));
        }
        return miasta;
    }
    public List<Oferta> parsujOtomdom(MultipartFile plik) throws IOException {
        var document = Jsoup.parse(plik.getInputStream(), "UTF-8", "https://www.otodom.pl");
        List<Oferta> wynik = new ArrayList<>();
        for (Element article : document.select("article")) {
            if (article.parents().stream().anyMatch(parent -> parent.attr("style").toLowerCase().contains("display: none"))) continue;
            Element link = article.selectFirst("a[data-cy=listing-item-link]");
            Element title = article.selectFirst("[data-cy=listing-item-title]");
            Element address = article.selectFirst("[data-cy=advert-card-address]");
            Element price = article.selectFirst("[data-cy=listing-item-price]");
            if (link == null || title == null || address == null || price == null) continue;
            String total = price.select("span").eachText().stream().filter(value -> !value.contains("zł/m²")).findFirst().orElse("");
            String unit = price.select("span").eachText().stream().filter(value -> value.contains("zł/m²")).findFirst().orElse("");
            String area = article.select("dd").eachText().stream().filter(value -> value.contains("m²")).findFirst().orElse("");
            double cena = liczba(total), cenaM2 = liczba(unit), powierzchnia = liczba(area);
            if (cena > 0 && cenaM2 > 0 && powierzchnia > 0) wynik.add(new Oferta(title.text(), address.text(), cena, cenaM2, powierzchnia, link.absUrl("href")));
        }
        return wynik;
    }

    public List<Oferta> wczytajCsv(MultipartFile plik) throws IOException {
        List<Oferta> wynik = new ArrayList<>();
        List<String> rows = new String(plik.getBytes()).replaceFirst("^\\uFEFF", "").lines().toList();
        for (int index = 1; index < rows.size(); index++) {
            List<String> fields = csv(rows.get(index));
            if (fields.size() < 6) continue;
            double cena = liczba(fields.get(2)), cenaM2 = liczba(fields.get(3)), powierzchnia = liczba(fields.get(4));
            if (cena > 0 && cenaM2 > 0 && powierzchnia > 0) wynik.add(new Oferta(fields.get(0), fields.get(1), cena, cenaM2, powierzchnia, fields.get(5)));
        }
        return wynik;
    }

    public Analiza analizuj(List<Oferta> oferty, double powierzchnia) {
        List<Oferta> czyste = filtrujIqr(oferty);
        if (czyste.isEmpty()) throw new IllegalArgumentException("Brak kompletnych rekordów do analizy.");
        List<Double> values = czyste.stream().map(Oferta::cenaZaM2).sorted().toList();
        double average = values.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        double median = values.size() % 2 == 0 ? (values.get(values.size() / 2 - 1) + values.get(values.size() / 2)) / 2 : values.get(values.size() / 2);
        return new Analiza(oferty.size(), czyste.size(), values.get(0), values.get(values.size() - 1), average, median, average * powierzchnia, median * powierzchnia, czyste);
    }

    public Analiza analizujRcn(double powierzchnia, String bbox) throws Exception {
        String url = "https://mapy.geoportal.gov.pl/wss/service/rcn?service=WFS&version=2.0.0&request=GetFeature&typeNames=ms%3Adzialki&count=2000&outputFormat="
                + URLEncoder.encode("application/gml+xml; version=3.2", StandardCharsets.UTF_8)
                + "&bbox=" + URLEncoder.encode(bbox, StandardCharsets.UTF_8);
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var document = factory.newDocumentBuilder().parse(new URL(url).openStream());
        var nodes = document.getElementsByTagNameNS("http://mapserver.gis.umn.edu/mapserver", "dzialki");
        List<Oferta> oferty = new ArrayList<>();
        for (int index = 0; index < nodes.getLength(); index++) {
            var dzialka = (org.w3c.dom.Element) nodes.item(index);
            String rodzaj = xml(dzialka, "nier_rodzaj");
            if (!rodzaj.contains("nieruchomoscGruntowa")) continue;
            double pow = liczba(xml(dzialka, "dzi_pow_ewid"));
            if (pow == 0) pow = liczba(xml(dzialka, "nier_pow_gruntu"));
            double cena = liczba(xml(dzialka, "dzi_cena_brutto"));
            if (cena == 0) cena = liczba(xml(dzialka, "nier_cena_brutto"));
            double powM2 = pow < 20 ? pow * 10_000 : pow;
            if (cena > 0 && powM2 >= 10) {
                String rodzajTabeli = rodzaj.contains("Niezabudowana") ? "niezabudowana" : "zabudowana";
                String data = xml(dzialka, "dok_data");
                oferty.add(new Oferta("Działka RCN", xml(dzialka, "dzi_adres"), cena, cena / powM2, powM2, "",
                        data.length() >= 10 ? data.substring(0, 10) : data,
                        xml(dzialka, "dzi_nr_dzialki"), rodzajTabeli, xml(dzialka, "dzi_sposob_uzyt")));
            }
        }
        return analizuj(oferty, powierzchnia);
    }

    private List<Oferta> filtrujIqr(List<Oferta> oferty) {
        if (oferty.size() < 4) return oferty;
        List<Double> values = oferty.stream().map(Oferta::cenaZaM2).sorted().toList();
        double q1 = quantile(values, .25), q3 = quantile(values, .75), iqr = q3 - q1;
        return oferty.stream().filter(oferta -> oferta.cenaZaM2() >= q1 - 1.5 * iqr && oferta.cenaZaM2() <= q3 + 1.5 * iqr).toList();
    }

    private double quantile(List<Double> values, double quantile) { double index = (values.size() - 1) * quantile; int low = (int) index; int high = Math.min(low + 1, values.size() - 1); return values.get(low) + (values.get(high) - values.get(low)) * (index - low); }
    private String xml(org.w3c.dom.Element element, String field) {
        var nodes = element.getElementsByTagNameNS("http://mapserver.gis.umn.edu/mapserver", field);
        if (nodes.getLength() > 0) return nodes.item(0).getTextContent().trim();
        var plain = element.getElementsByTagName(field);
        return plain.getLength() == 0 ? "" : plain.item(0).getTextContent().trim();
    }
    private double liczba(String raw) { try { String value = raw.replace("\u00a0", "").replace(" ", ""); if (value.contains(",") && value.contains(".")) value = value.replace(".", "").replace(",", "."); else value = value.replace(",", "."); return Double.parseDouble(value.replaceAll("[^0-9.-]", "")); } catch (Exception ignored) { return 0; } }
    private List<String> csv(String line) { List<String> fields = new ArrayList<>(); StringBuilder current = new StringBuilder(); boolean quoted = false; for (int i = 0; i < line.length(); i++) { char c = line.charAt(i); if (c == '"') quoted = !quoted; else if (c == ',' && !quoted) { fields.add(current.toString()); current.setLength(0); } else current.append(c); } fields.add(current.toString()); return fields; }
}