package app.config;

import app.domain.RentalService;
import app.repository.CustomerRepository;
import app.repository.VehicleRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import tools.jackson.core.StreamReadFeature;
import java.time.Clock;

@Configuration
public class AppConfig {
    @Bean
    JsonMapperBuilderCustomizer rejectDuplicateFields() {
        return builder -> builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    VehicleRepository vehicleRepository() {
        return new VehicleRepository();
    }

    @Bean
    CustomerRepository customerRepository() {
        return new CustomerRepository();
    }

    @Bean
    RentalService rentalService(Clock clock, VehicleRepository vehicles, CustomerRepository customers) {
        return new RentalService(clock, vehicles, customers);
    }
}
