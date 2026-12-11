package pe.edu.utp.crisol.cotizacion.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

public interface CotizacionRepository extends JpaRepository<Cotizacion, Integer> {

    boolean existsByCode(String code);

    boolean existsByRequestIdAndVersion(Integer requestId, int version);

    Integer findMaxVersionByRequestId(Integer requestId);

    boolean existsByRequestIdAndStatus(Integer requestId, QuoteStatus status);

    @EntityGraph(attributePaths = {"request", "request.client", "advisor"})
    List<Cotizacion> findByStatusInOrderByIssueDateAsc(Collection<QuoteStatus> statuses);

    @EntityGraph(attributePaths = {"request", "request.client", "advisor"})
    List<Cotizacion> findAllByOrderByIssueDateDesc();

    @EntityGraph(attributePaths = {"request", "request.client", "advisor"})
    List<Cotizacion> findByRequestClientIdOrderByIssueDateDesc(Integer clientId);

    @EntityGraph(attributePaths = {"request", "request.client", "advisor", "details", "details.product", "response"})
    Optional<Cotizacion> findWithDetailsById(Integer id);

    @EntityGraph(attributePaths = {"request", "request.client", "advisor", "details", "details.product", "response", "response.user"})
    List<Cotizacion> findByRequestIdAndStatusInOrderByVersionAsc(Integer requestId, Collection<QuoteStatus> statuses);

    boolean existsByIdAndRequestClientId(Integer id, Integer clientId);

    @Query("select quote.status, count(quote), coalesce(sum(quote.subtotal), 0), "
            + "coalesce(sum(quote.igv), 0), coalesce(sum(quote.total), 0) from Cotizacion quote "
            + "where quote.issueDate >= :from and quote.issueDate < :until "
            + "and quote.status not in :excluded and (:status is null or quote.status = :status) "
            + "group by quote.status")
    List<Object[]> aggregateByStatusAndIssuePeriod(@Param("from") LocalDateTime from,
                                                   @Param("until") LocalDateTime until,
                                                   @Param("excluded") Collection<QuoteStatus> excluded,
                                                   @Param("status") QuoteStatus status);

    @Query("select count(quote), coalesce(sum(quote.subtotal), 0), coalesce(sum(quote.igv), 0), "
            + "coalesce(sum(quote.total), 0) from Cotizacion quote "
            + "where quote.issueDate >= :from and quote.issueDate < :until "
            + "and quote.status not in :excluded and (:status is null or quote.status = :status)")
    Object[] aggregateIssuePeriod(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until,
                                  @Param("excluded") Collection<QuoteStatus> excluded,
                                  @Param("status") QuoteStatus status);

    @Query("select function('date', quote.issueDate), count(quote), coalesce(sum(quote.total), 0) "
            + "from Cotizacion quote where quote.issueDate >= :from and quote.issueDate < :until "
            + "and quote.status not in :excluded and (:status is null or quote.status = :status) "
            + "group by function('date', quote.issueDate) order by function('date', quote.issueDate)")
    List<Object[]> aggregateIssueDate(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until,
                                      @Param("excluded") Collection<QuoteStatus> excluded,
                                      @Param("status") QuoteStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select quote from Cotizacion quote join fetch quote.request where quote.id = :id")
    Optional<Cotizacion> findByIdForUpdate(@Param("id") Integer id);
}
