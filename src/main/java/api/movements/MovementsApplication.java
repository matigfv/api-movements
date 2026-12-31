package api.movements;
import api.movements.shared.config.CorsProperties;
import api.movements.shared.config.IdentityProperties;
import api.movements.shared.config.JwtConverterProperties;
import org.springframework.context.annotation.ReflectiveScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableCaching
@EnableScheduling
@EnableConfigurationProperties({CorsProperties.class, JwtConverterProperties.class,
        IdentityProperties.class})
@ReflectiveScan("api.movements")
public class MovementsApplication {
    static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MovementsApplication.class, args);
    }
}
