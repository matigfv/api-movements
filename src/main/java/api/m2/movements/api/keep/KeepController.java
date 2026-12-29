package api.m2.movements.api.keep;

import api.m2.movements.application.keep.KeepService;
import api.m2.movements.dto.keep.ExportedReport;
import api.m2.movements.dto.keep.KeepConnectionStatus;
import api.m2.movements.dto.keep.SaveKeepConnection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;


@RestController
@RequiredArgsConstructor
@RequestMapping("/v1")
@Tag(name = "Keep", description = "Conexión y resúmenes en Keep — requieren ROLE_ADMIN")
public class KeepController {

    private final KeepService keepService;

    @Operation(summary = "Estado de la conexión del espacio y carpetas visibles")
    @GetMapping("/keep/connection")
    public KeepConnectionStatus status(@RequestParam Long workspaceId) {
        return keepService.status(workspaceId);
    }

    @Operation(summary = "Guarda la API key de Keep del espacio")
    @PutMapping("/keep/connection")
    public KeepConnectionStatus connect(@Valid @RequestBody SaveKeepConnection request) {
        return keepService.connect(request);
    }

    @Operation(summary = "Olvida la API key")
    @DeleteMapping("/keep/connection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@RequestParam Long workspaceId) {
        keepService.disconnect(workspaceId);
    }

    @Operation(summary = "Genera el resumen del mes en PDF y lo sube a Keep")
    @PostMapping("/keep/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ExportedReport export(@RequestParam Long workspaceId,
                                 @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return keepService.export(workspaceId, month);
    }
}
