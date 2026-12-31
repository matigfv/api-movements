package api.movements.application.keep;

import org.apache.commons.lang3.StringUtils;
import api.movements.application.balance.MonthlySummaryService;
import api.movements.application.identity.UserService;
import api.movements.application.identity.WorkspaceQueryService;
import api.movements.domain.keep.KeepConnection;
import api.movements.domain.keep.KeepConnectionRepository;
import api.movements.dto.keep.ExportedReport;
import api.movements.dto.keep.KeepConnectionStatus;
import api.movements.dto.keep.SaveKeepConnection;
import api.movements.infrastructure.balance.datasource.jpa.MovementReportRepository;
import api.movements.infrastructure.keep.KeepClient;
import api.movements.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;


@Service
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class KeepService {

    private static final String WRITE_PERMISSION = "READ_WRITE";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final KeepClient keepClient;
    private final KeepKeyCipher cipher;
    private final KeepConnectionRepository connectionRepository;
    private final MonthlySummaryService summaryService;
    private final MovementReportRepository reportRepository;
    private final MonthlyReportPdf reportPdf;
    private final Clock clock;
    private final UserService userService;
    private final WorkspaceQueryService workspaceQueryService;

    public KeepConnectionStatus status(Long workspaceId) {
        verifyMember(workspaceId);
        return connectionRepository.findById(workspaceId)
                .map(connection -> KeepConnectionStatus.builder()
                        .connected(true)
                        .folders(keepClient.folders(cipher.decrypt(connection.getApiKey())))
                        .build())
                .orElseGet(() -> KeepConnectionStatus.builder()
                        .connected(false)
                        .folders(List.of())
                        .build());
    }

    public KeepConnectionStatus connect(SaveKeepConnection request) {
        var userId = verifyWriter(request.workspaceId());
        var key = StringUtils.strip(request.apiKey());
        var folders = keepClient.folders(key);
        connectionRepository.save(new KeepConnection(request.workspaceId(), cipher.encrypt(key), userId));
        return KeepConnectionStatus.builder()
                .connected(true)
                .folders(folders)
                .build();
    }

    public void disconnect(Long workspaceId) {
        verifyWriter(workspaceId);
        connectionRepository.findById(workspaceId).ifPresent(connectionRepository::delete);
    }

    public ExportedReport export(Long workspaceId, YearMonth month) {
        verifyWriter(workspaceId);
        var key = connectionRepository.findById(workspaceId)
                .map(connection -> cipher.decrypt(connection.getApiKey()))
                .orElseThrow(() -> new BusinessException("Este espacio no está conectado con Keep"));
        var folder = keepClient.folders(key).stream()
                .filter(candidate -> WRITE_PERMISSION.equals(candidate.permission()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "Compartí en Keep una carpeta con permiso de lectura y escritura"));

        var summary = summaryService.computeSummary(workspaceId, month.getYear(), month.getMonthValue());
        var movements = reportRepository.getMovementsByMonth(workspaceId, month.getYear(), month.getMonthValue());
        var content = reportPdf.render(month, summary.perCurrency(), movements);
        var name = "resumen-" + month + "-" + STAMP.format(LocalDateTime.now(clock)) + ".pdf";

        var stored = keepClient.upload(key, folder.folderId(), pdfPart(content, name));
        return ExportedReport.builder()
                .name(stored.name())
                .folder(folder.name())
                .build();
    }

    private Long verifyMember(Long workspaceId) {
        var userId = userService.getMe().id();
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId);
        return userId;
    }

    private Long verifyWriter(Long workspaceId) {
        var userId = verifyMember(workspaceId);
        workspaceQueryService.verifyCanWrite(workspaceId);
        return userId;
    }

    private static HttpEntity<Resource> pdfPart(byte[] content, String name) {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        return new HttpEntity<>(new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return name;
            }
        }, headers);
    }
}
