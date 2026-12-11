package pe.edu.utp.crisol.health;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthServiceTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final HealthService healthService = new HealthService(jdbcTemplate);

    @Test
    void reportsDatabaseAvailableWhenSelectOneSucceeds() {
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

        assertThat(healthService.check()).isEqualTo(new HealthService.HealthStatus(true, true));
    }

    @Test
    void reportsDatabaseUnavailableWhenQueryFails() {
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("private connection detail"));

        assertThat(healthService.check()).isEqualTo(new HealthService.HealthStatus(true, false));
    }
}
