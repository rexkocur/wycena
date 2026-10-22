package pl.wisla.wycena;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:4200")
public class AnalizaController {
    private final AnalizaService service;
    public AnalizaController(AnalizaService service) { this.service = service; }
    @PostMapping("/otodom/parse") public List<Oferta> parse(@RequestParam MultipartFile file) throws Exception { return service.parsujOtomdom(file); }
    @PostMapping("/otodom/parse-url") public List<Oferta> parseUrl(@RequestParam String url) throws Exception { return service.parsujOtomdomUrl(url); }
    @PostMapping("/ask/analyze") public Analiza ask(@RequestParam MultipartFile file, @RequestParam(defaultValue = "875") double powierzchnia) throws Exception { return service.analizuj(service.wczytajCsv(file), powierzchnia); }
    @GetMapping("/miasta") public List<Miasto> miasta(@RequestParam String query) throws Exception { return service.szukajMiast(query); }
    @GetMapping("/rcn/analyze") public Analiza rcn(@RequestParam(defaultValue = "875") double powierzchnia, @RequestParam(defaultValue = "49.60,18.75,49.70,18.90,EPSG:4326") String bbox) throws Exception { return service.analizujRcn(powierzchnia, bbox); }
    @ExceptionHandler(Exception.class) public ResponseEntity<Map<String, String>> error(Exception error) { return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName())); }
}