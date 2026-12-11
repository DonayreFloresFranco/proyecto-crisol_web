package pe.edu.utp.crisol.solicitud.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

public interface SolicitudCotizacionRepository extends JpaRepository<SolicitudCotizacion, Integer> {

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"client", "registeredBy"})
    List<SolicitudCotizacion> findByStatusInOrderByRegistrationDateAsc(Collection<RequestStatus> statuses);

    @EntityGraph(attributePaths = {"client", "registeredBy", "details", "details.product"})
    Optional<SolicitudCotizacion> findWithDetailsById(Integer id);

    @EntityGraph(attributePaths = {"client", "registeredBy", "details", "details.product"})
    List<SolicitudCotizacion> findByClientIdOrderByRegistrationDateDesc(Integer clientId);

    @EntityGraph(attributePaths = {"client", "registeredBy", "details", "details.product"})
    Optional<SolicitudCotizacion> findByIdAndClientId(Integer id, Integer clientId);

    boolean existsByIdAndClientId(Integer id, Integer clientId);

    @Query("select request.status, count(request) from SolicitudCotizacion request "
            + "where request.registrationDate >= :from and request.registrationDate < :until "
            + "and (:status is null or request.status = :status) group by request.status")
    List<Object[]> countByStatusAndRegistrationPeriod(@Param("from") LocalDateTime from,
                                                       @Param("until") LocalDateTime until,
                                                       @Param("status") RequestStatus status);

    @Query("select count(request) from SolicitudCotizacion request "
            + "where request.registrationDate >= :from and request.registrationDate < :until "
            + "and (:status is null or request.status = :status)")
    long countByRegistrationPeriod(@Param("from") LocalDateTime from,
                                   @Param("until") LocalDateTime until,
                                   @Param("status") RequestStatus status);

    @Query("select function('date', request.registrationDate), count(request) from SolicitudCotizacion request "
            + "where request.registrationDate >= :from and request.registrationDate < :until "
            + "and (:status is null or request.status = :status) "
            + "group by function('date', request.registrationDate) order by function('date', request.registrationDate)")
    List<Object[]> countByRegistrationDate(@Param("from") LocalDateTime from,
                                           @Param("until") LocalDateTime until,
                                           @Param("status") RequestStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select solicitud from SolicitudCotizacion solicitud where solicitud.id = :id")
    Optional<SolicitudCotizacion> findByIdForUpdate(@Param("id") Integer id);
}
