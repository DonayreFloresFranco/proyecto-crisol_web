package pe.edu.utp.crisol.historial.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;

import java.time.LocalDateTime;
import java.util.List;

public interface HistorialEstadoRepository extends JpaRepository<HistorialEstado, Integer> {

    List<HistorialEstado> findByTipoEntidadAndIdEntidadOrderByFechaCambioAscIdAsc(
            String tipoEntidad, Integer idEntidad);

    List<HistorialEstado> findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
            String tipoEntidad, Integer idEntidad, LocalDateTime desde, LocalDateTime hasta);

    List<HistorialEstado> findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualOrderByFechaCambioAscIdAsc(
            String tipoEntidad, Integer idEntidad, LocalDateTime desde);

    List<HistorialEstado> findByTipoEntidadAndIdEntidadAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
            String tipoEntidad, Integer idEntidad, LocalDateTime hasta);
}
