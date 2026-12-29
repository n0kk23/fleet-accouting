package ru.x5.practice.fleet.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.x5.practice.fleet.persistence.FleetRepository;

@RestController
public class HealthController {

    private final FleetRepository repository;

    public HealthController(FleetRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/health")
    public Health health() {
        return new Health("ok", repository.counts());
    }

    public record Health(String status, Map<String, Long> records) {

        public Health {
            records = Map.copyOf(records);
        }
    }
}
