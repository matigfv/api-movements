package api.m2.movements.unit.keep

import api.m2.movements.infrastructure.keep.KeepClientConfig
import api.m2.movements.shared.exception.BusinessException
import com.sun.net.httpserver.HttpServer
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Duration

class KeepClientTest extends Specification {

    HttpServer server
    Map received = [:]
    int status = 200

    def setup() {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            received.path = exchange.requestURI.path
            received.key = exchange.requestHeaders.getFirst("X-API-Key")
            received.auth = exchange.requestHeaders.getFirst("Authorization")
            received.body = exchange.requestBody.getText("UTF-8")
            def json = '{"id":"8","name":"Ticket.pdf","detail":"Sin espacio"}'.bytes
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, json.length)
            exchange.responseBody.write(json)
            exchange.close()
        }
        server.start()
    }

    def cleanup() {
        server.stop(0)
    }

    private client() {
        new KeepClientConfig().keepClient("http://127.0.0.1:${server.address.port}", Duration.ofSeconds(2),
                Duration.ofSeconds(2), JsonMapper.builder().build())
    }

    private static part() {
        def headers = new HttpHeaders()
        headers.contentType = MediaType.APPLICATION_PDF
        new HttpEntity<>(new ByteArrayResource("contenido".bytes) {
            @Override
            String getFilename() { "ticket.pdf" }
        }, headers)
    }

    def "uploads the file as multipart, with the key and no user token"() {
        when:
        def stored = client().upload("key_abc", 4L, part())

        then:
        stored.id() == 8L
        received.path == "/v1/connected/folders/4/files"
        received.key == "key_abc"
        received.auth == null
        received.body.contains('name="file"; filename="ticket.pdf"')
        received.body.contains("Content-Type: application/pdf")
        received.body.contains("contenido")
    }

    def "a rejected upload keeps the reason Keep gave"() {
        given:
        status = 400

        when:
        client().upload("key_abc", 4L, part())

        then:
        def error = thrown(BusinessException)
        error.message == "Sin espacio"
    }

    def "a revoked key becomes a readable error"() {
        given:
        status = 401

        when:
        client().folders("key_old")

        then:
        def error = thrown(BusinessException)
        error.message.contains("revocada")
    }
}
