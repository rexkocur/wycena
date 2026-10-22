import { Component, computed, effect, signal, viewChild } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { SafeUrlPipe } from './safe-url.pipe';

interface Oferta { tytul: string; adres: string; cena: number; cenaZaM2: number; powierzchnia: number; url: string; data: string; numerDzialki: string; rodzaj: string; sposobUzytkowania: string; idDzialki: string; }
interface Analiza { liczbaZrodlowa: number; liczbaPoFiltracji: number; minimum: number; maksimum: number; srednia: number; mediana: number; estymacjaSrednia: number; estymacjaMediana: number; oferty: Oferta[]; }
interface Miasto { nazwa: string; bbox: string; }
interface Statystyki { liczbaPoFiltracji: number; minimum: number; maksimum: number; srednia: number; mediana: number; estymacjaSrednia: number; estymacjaMediana: number; }

@Component({
  imports: [FormsModule, MatSortModule, MatTableModule, SafeUrlPipe],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {
  readonly powierzchnia = signal(875); readonly analiza = signal<Analiza | null>(null); readonly blad = signal(''); readonly ladowanie = signal(false); readonly frazaMiasta = signal(''); readonly miasta = signal<Miasto[]>([]); readonly wybraneMiasto = signal<Miasto | null>(null);
  readonly frazaOtodom = signal('');
  readonly fotoPopup = signal(false);
  readonly zrodlo = signal<'rcn' | 'ask' | 'otodom'>('ask');
  readonly mapaUrl = computed(() => {
    const bbox = this.wybraneMiasto()?.bbox.split(',');
    if (!bbox || bbox.length < 4) return '';
    const [minLat, minLon, maxLat, maxLon] = bbox;
    return `https://www.openstreetmap.org/export/embed.html?bbox=${minLon},${minLat},${maxLon},${maxLat}&layer=mapnik`;
  });
  readonly displayedColumns = computed(() => this.zrodlo() === 'rcn'
    ? ['data', 'numerDzialki', 'rodzaj', 'sposobUzytkowania', 'powierzchnia', 'cena', 'cenaZaM2']
    : ['tytul', 'adres', 'cena', 'cenaZaM2', 'powierzchnia', 'link']);
  readonly dataSource = new MatTableDataSource<Oferta>([]);
  readonly rodzaje = computed(() => [...new Set((this.analiza()?.oferty ?? []).map(oferta => oferta.rodzaj).filter(Boolean))]);
  readonly sposoby = computed(() => [...new Set((this.analiza()?.oferty ?? []).map(oferta => oferta.sposobUzytkowania).filter(Boolean))]);
  readonly wybraneRodzaje = signal<string[]>([]); readonly wybraneSposoby = signal<string[]>([]);
  readonly percentylDolny = signal(0); readonly percentylGorny = signal(0);
  readonly widoczneOferty = computed(() => {
    const result = this.analiza(); if (!result) return [];
    const rodzaje = this.wybraneRodzaje(), sposoby = this.wybraneSposoby();
    const base = result.oferty.filter(oferta => (!rodzaje.length || rodzaje.includes(oferta.rodzaj)) && (!sposoby.length || sposoby.includes(oferta.sposobUzytkowania)));
    if (!base.length) return [];
    const sorted = base.map(oferta => oferta.cenaZaM2).sort((a, b) => a - b);
    const low = this.quantile(sorted, this.percentylDolny() / 100), high = this.quantile(sorted, 1 - this.percentylGorny() / 100);
    return base.filter(oferta => oferta.cenaZaM2 >= low && oferta.cenaZaM2 <= high);
  });
  readonly statystyki = computed<Statystyki>(() => {
    const values = this.widoczneOferty().map(oferta => oferta.cenaZaM2).sort((a, b) => a - b), area = this.powierzchnia();
    if (!values.length) return { liczbaPoFiltracji: 0, minimum: 0, maksimum: 0, srednia: 0, mediana: 0, estymacjaSrednia: 0, estymacjaMediana: 0 };
    const srednia = values.reduce((sum, value) => sum + value, 0) / values.length;
    const mediana = this.quantile(values, .5);
    return { liczbaPoFiltracji: values.length, minimum: values[0], maksimum: values.at(-1) ?? values[0], srednia, mediana, estymacjaSrednia: srednia * area, estymacjaMediana: mediana * area };
  });
  private readonly sort = viewChild(MatSort);
  constructor(private readonly http: HttpClient) { effect(() => { const sort = this.sort(); if (sort) this.dataSource.sort = sort; }); effect(() => { this.dataSource.data = this.widoczneOferty(); }); }
  szukajMiasta(): void { const query = this.frazaMiasta().trim(); if (!query) return; this.ladowanie.set(true); this.http.get<Miasto[]>(`/api/miasta?query=${encodeURIComponent(query)}`).subscribe({ next: value => { this.miasta.set(value); this.ladowanie.set(false); }, error: error => this.fail(error) }); }
  wybierzMiasto(miasto: Miasto): void { this.wybraneMiasto.set(miasto); this.frazaMiasta.set(miasto.nazwa); this.miasta.set([]); this.resetujAnalize(); }
  rcn(): void { const miasto = this.wybraneMiasto(); if (!miasto) { this.blad.set('Najpierw wyszukaj i wybierz miasto.'); return; } this.ladowanie.set(true); const bbox = encodeURIComponent(miasto.bbox); this.http.get<Analiza>(`/api/rcn/analyze?powierzchnia=${this.powierzchnia()}&bbox=${bbox}`).subscribe({ next: value => this.ustawAnalize(value, 'rcn'), error: error => this.fail(error) }); }
  ask(event: Event): void { const file = (event.target as HTMLInputElement).files?.[0]; if (!file) return; const body = new FormData(); body.append('file', file); this.ladowanie.set(true); this.http.post<Analiza>(`/api/ask/analyze?powierzchnia=${this.powierzchnia()}`, body).subscribe({ next: value => this.ustawAnalize(value, 'ask'), error: error => this.fail(error) }); }
  otodom(event: Event): void { const file = (event.target as HTMLInputElement).files?.[0]; if (!file) return; const body = new FormData(); body.append('file', file); this.ladowanie.set(true); this.http.post<Oferta[]>('/api/otodom/parse', body).subscribe({ next: value => this.ustawAnalize({ liczbaZrodlowa: value.length, liczbaPoFiltracji: value.length, minimum: 0, maksimum: 0, srednia: 0, mediana: 0, estymacjaSrednia: 0, estymacjaMediana: 0, oferty: value }, 'otodom'), error: error => this.fail(error) }); }
  otodomUrl(): void { const url = this.frazaOtodom().trim(); if (!url) return; this.ladowanie.set(true); this.http.post<Oferta[]>('/api/otodom/parse-url', null, { params: { url } }).subscribe({ next: value => this.ustawAnalize({ liczbaZrodlowa: value.length, liczbaPoFiltracji: value.length, minimum: 0, maksimum: 0, srednia: 0, mediana: 0, estymacjaSrednia: 0, estymacjaMediana: 0, oferty: value }, 'otodom'), error: error => this.fail(error) }); }
  cityName(): string { return this.wybraneMiasto()?.nazwa.split(',')[0] ?? 'miasto'; }
  private ustawAnalize(wynik: Analiza, zrodlo: 'rcn' | 'ask' | 'otodom'): void { this.zrodlo.set(zrodlo); this.wybraneRodzaje.set([]); this.wybraneSposoby.set([]); this.percentylDolny.set(0); this.percentylGorny.set(0); this.analiza.set(wynik); this.blad.set(''); this.ladowanie.set(false); }
  private resetujAnalize(): void { this.analiza.set(null); this.dataSource.data = []; }
  toggleRodzaj(rodzaj: string): void { this.wybraneRodzaje.update(values => values.includes(rodzaj) ? values.filter(value => value !== rodzaj) : [...values, rodzaj]); }
  toggleSposob(sposob: string): void { this.wybraneSposoby.update(values => values.includes(sposob) ? values.filter(value => value !== sposob) : [...values, sposob]); }
  private quantile(values: number[], position: number): number { if (!values.length) return 0; const index = (values.length - 1) * position, low = Math.floor(index), high = Math.ceil(index); return values[low] + (values[high] - values[low]) * (index - low); }
  drukujPdf(): void { window.print(); }
  private fail(error: any): void {
    const details = error.error?.message ?? error.error?.error ?? error.message ?? 'Nie udało się wykonać analizy.';
    this.blad.set(error.status ? `Błąd ${error.status}: ${details}` : details);
    this.ladowanie.set(false);
  }
  money(value: number): string { return new Intl.NumberFormat('pl-PL', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value); }
}
