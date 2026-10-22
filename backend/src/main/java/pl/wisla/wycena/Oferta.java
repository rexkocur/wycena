package pl.wisla.wycena;

public record Oferta(String tytul, String adres, double cena, double cenaZaM2, double powierzchnia, String url,
					 String data, String numerDzialki, String rodzaj, String sposobUzytkowania, String idDzialki) {
	public Oferta(String tytul, String adres, double cena, double cenaZaM2, double powierzchnia, String url) {
		this(tytul, adres, cena, cenaZaM2, powierzchnia, url, "", "", "", "", "");
	}
}