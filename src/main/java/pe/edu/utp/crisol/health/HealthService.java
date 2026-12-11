package pe.edu.utp.crisol.health;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final JdbcTemplate jdbcTemplate;

    public HealthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public HealthStatus check() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return new HealthStatus(true, result != null && result == 1);
        } catch (DataAccessException exception) {
            return new HealthStatus(true, false);
        }
    }

    public record HealthStatus(boolean api, boolean database) {
    }
}
