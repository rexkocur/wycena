package pl.wisla.wycena;

import java.util.List;

public record Analiza(int liczbaZrodlowa, int liczbaPoFiltracji, double minimum, double maksimum,
                      double srednia, double mediana, double estymacjaSrednia, double estymacjaMediana,
                      List<Oferta> oferty) { }