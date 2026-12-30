package api.m2.movements;
import api.m2.movements.shared.config.CorsProperties;
import api.m2.movements.shared.config.JwtConverterProperties;
import api.m2.movements.shared.config.JwtProperties;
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
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class, JwtConverterProperties.class})
@ReflectiveScan("api.m2.movements")
public class MovementsApplication {
    static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MovementsApplication.class, args);
    }
}
