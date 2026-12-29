package api.m2.movements.unit.keep

import api.m2.movements.application.balance.MonthlySummaryService
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceQueryService
import api.m2.movements.application.keep.KeepKeyCipher
import api.m2.movements.application.keep.KeepService
import api.m2.movements.application.keep.MonthlyReportPdf
import api.m2.movements.domain.keep.KeepConnection
import api.m2.movements.domain.keep.KeepConnectionRepository
import api.m2.movements.dto.balance.MonthlySummaryResponse
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.dto.keep.KeepFile
import api.m2.movements.dto.keep.KeepFolder
import api.m2.movements.dto.keep.SaveKeepConnection
import api.m2.movements.infrastructure.balance.datasource.jpa.MovementReportRepository
import api.m2.movements.infrastructure.keep.KeepClient
import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.shared.exception.PermissionDeniedException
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
        service.connect(new SaveKeepConnection(3L, " key_secret "))

        then:
        1 * client.folders("key_secret") >> []
        1 * connections.save(_) >> { KeepConnection c -> saved = c; c }
        saved.apiKey != "key_secret"
        cipher.decrypt(saved.apiKey) == "key_secret"
    }

    def "uploads the month report to the first writable folder"() {
        given:
        connections.findById(3L) >> Optional.of(new KeepConnection(3L, cipher.encrypt("key_x"), 1L))
        client.folders("key_x") >> [new KeepFolder(1L, "solo", "READ"), new KeepFolder(2L, "docs", "READ_WRITE")]
        summaries.computeSummary(3L, 2026, 12) >> new MonthlySummaryResponse(2026, 12, null, [])
        report.getMovementsByMonth(3L, 2026, 12) >> []

        when:
        def exported = service.export(3L, YearMonth.of(2026, 12))

        then:
        1 * client.upload("key_x", 2L, { it.body.filename == "resumen-2026-12-20261229-113000.pdf" }) >>
                new KeepFile(8L, "resumen-2026-12-20261229-113000.pdf")
        exported.folder() == "docs"
    }

    def "exporting needs a folder shared with write permission"() {
        given:
        connections.findById(3L) >> Optional.of(new KeepConnection(3L, cipher.encrypt("key_x"), 1L))
        client.folders("key_x") >> [new KeepFolder(1L, "docs", "READ")]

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
        action << [{ it.export(3L, YearMonth.of(2026, 12)) }, { it.connect(new SaveKeepConnection(3L, "key_x")) }]
    }

    def "the cipher refuses to work without a secret"() {
        when:
        new KeepKeyCipher("").encrypt("key")

        then:
        thrown(BusinessException)
    }
}
