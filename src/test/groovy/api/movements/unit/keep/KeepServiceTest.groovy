package api.movements.unit.keep

import api.movements.application.balance.MonthlySummaryService
import api.movements.application.identity.UserService
import api.movements.application.identity.WorkspaceQueryService
import api.movements.application.keep.KeepKeyCipher
import api.movements.application.keep.KeepService
import api.movements.application.keep.MonthlyReportPdf
import api.movements.domain.keep.KeepConnection
import api.movements.domain.keep.KeepConnectionRepository
import api.movements.dto.balance.MonthlySummaryResponse
import api.movements.dto.identity.UserMe
import api.movements.dto.keep.KeepFile
import api.movements.dto.keep.KeepFolder
import api.movements.dto.keep.SaveKeepConnection
import api.movements.infrastructure.balance.datasource.jpa.MovementReportRepository
import api.movements.infrastructure.keep.KeepClient
import api.movements.shared.exception.BusinessException
import api.movements.shared.exception.PermissionDeniedException
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

class KeepServiceTest extends Specification {

    KeepClient client = Mock()
    KeepConnectionRepository connections = Mock()
    UserService users = Mock()
    WorkspaceQueryService workspaces = Mock()
    MonthlySummaryService summaries = Mock()
    MovementReportRepository report = Mock()
    KeepKeyCipher cipher = new KeepKeyCipher("test-secret")
    Clock clock = Clock.fixed(Instant.parse("2026-12-29T11:30:00Z"), ZoneOffset.UTC)
    KeepService service = new KeepService(client, cipher, connections, summaries, report,
            new MonthlyReportPdf(), clock, users, workspaces)

    def setup() {
        users.getMe() >> UserMe.builder().id(1L).build()
    }

    def "stores the key encrypted, after Keep accepts it"() {
        given:
        KeepConnection saved = null

        when:
        service.connect(SaveKeepConnection.builder()
                .workspaceId(3L)
                .apiKey(" key_secret ")
                .build())

        then:
        1 * client.folders("key_secret") >> []
        1 * connections.save(_) >> { KeepConnection c -> saved = c; c }
        saved.apiKey != "key_secret"
        cipher.decrypt(saved.apiKey) == "key_secret"
    }

    def "uploads the month report to the first writable folder"() {
        given:
        connections.findById(3L) >> Optional.of(new KeepConnection(3L, cipher.encrypt("key_x"), 1L))
        client.folders("key_x") >> [KeepFolder.builder()
                .folderId(1L)
                .name("solo")
                .permission("READ")
                .build(), KeepFolder.builder()
                        .folderId(2L)
                        .name("docs")
                        .permission("READ_WRITE")
                        .build()]
        summaries.computeSummary(3L, 2026, 12) >> MonthlySummaryResponse.builder()
                .year(2026)
                .month(12)
                .totalUsd(null)
                .perCurrency([])
                .build()
        report.getMovementsByMonth(3L, 2026, 12) >> []

        when:
        def exported = service.export(3L, YearMonth.of(2026, 12))

        then:
        1 * client.upload("key_x", 2L, { it.body.filename == "resumen-2026-12-20261229-113000.pdf" }) >>
                KeepFile.builder()
                        .id(8L)
                        .name("resumen-2026-12-20261229-113000.pdf")
                        .build()
        exported.folder() == "docs"
    }

    def "exporting needs a folder shared with write permission"() {
        given:
        connections.findById(3L) >> Optional.of(new KeepConnection(3L, cipher.encrypt("key_x"), 1L))
        client.folders("key_x") >> [KeepFolder.builder()
                .folderId(1L)
                .name("docs")
                .permission("READ")
                .build()]

        when:
        service.export(3L, YearMonth.of(2026, 12))

        then:
        thrown(BusinessException)
        0 * client.upload(*_)
    }

    def "read-only members cannot export or replace the key"() {
        given:
        workspaces.verifyCanWrite(3L) >> { throw new PermissionDeniedException("solo lectura") }

        when:
        action.call(service)

        then:
        thrown(PermissionDeniedException)
        0 * client._
        0 * connections.save(_)

        where:
        action << [{ it.export(3L, YearMonth.of(2026, 12)) }, { it.connect(SaveKeepConnection.builder()
                .workspaceId(3L)
                .apiKey("key_x")
                .build()) }]
    }

    def "the cipher refuses to work without a secret"() {
        when:
        new KeepKeyCipher("").encrypt("key")

        then:
        thrown(BusinessException)
    }
}
